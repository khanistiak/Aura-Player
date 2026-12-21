package com.istiak.auraplayer

/**
 * Clean, pure-Kotlin GitHub Release Markdown changelog parser for Aura Player.
 *
 * Extracts ONLY bullet list items (`- `, `* `, `• `) grouped under recognized categories:
 * - **New** (`New`, `Added`, `Features`, `What's New`, etc.)
 * - **Improved** (`Improved`, `Updated`, `Enhanced`, `Changed`, etc.)
 * - **Fixed** (`Fixed`, `Bug Fixes`, `Resolved`, etc.)
 * - **General** (bullet points with no matching category heading, rendered cleanly without a label)
 *
 * Strictly ignores prose paragraphs, install instructions, download sections, checksums/hashes,
 * "Full Changelog" compare links, HTML tags and multi-line HTML comments, fenced code blocks,
 * markdown tables, numbered steps, and raw markdown formatting symbols (`**`, `__`, `*`, `_`,
 * backticks, heading `#` markers, and `[Label](url)` link wrappers).
 */
object MarkdownChangelogParser {

    private val CHANGE_SECTION_KEYWORDS = listOf(
        "what's changed",
        "whats changed",
        "what's new",
        "whats new",
        "changelog",
        "changes",
        "changed",
        "new features",
        "features",
        "added",
        "new",
        "improvements",
        "improved",
        "enhancements",
        "enhanced",
        "updated",
        "updates",
        "performance",
        "refinements",
        "polish",
        "bug fixes",
        "bugfixes",
        "fixes",
        "fixed",
        "resolved",
        "stability",
        "highlights"
    )

    private val NEW_SECTION_KEYWORDS = listOf(
        "what's new",
        "whats new",
        "new features",
        "features",
        "added",
        "new"
    )

    private val IMPROVED_SECTION_KEYWORDS = listOf(
        "improvements",
        "improved",
        "enhancements",
        "enhanced",
        "performance",
        "refinements",
        "ui",
        "ux",
        "polish",
        "updated",
        "updates",
        "changed",
        "changes"
    )

    private val FIXED_SECTION_KEYWORDS = listOf(
        "bug fixes",
        "bugfixes",
        "fixes",
        "fixed",
        "resolved",
        "stability"
    )

    private val NON_CHANGE_SECTION_KEYWORDS = listOf(
        "full changelog",
        "installation",
        "install",
        "download",
        "checksums",
        "checksum",
        "sha256",
        "sha-256",
        "md5",
        "requirements",
        "notes",
        "credits",
        "contributors",
        "acknowledgements",
        "verification",
        "hashes",
        "how to",
        "upgrade instructions",
        "instructions",
        "assets",
        "apk"
    )

    private val DISCARD_KEYWORDS = listOf(
        "full changelog",
        "compare/",
        "sha256",
        "sha-256",
        "md5",
        ".apk",
        "download",
        "install",
        "virus",
        "signature",
        "checksum",
        "made their first contribution",
        "welcome to",
        "unknown sources",
        "uninstall"
    )

    private val BARE_SECTION_LABELS = setOf(
        "new",
        "improved",
        "fixed",
        "added",
        "updated",
        "enhanced",
        "changed",
        "resolved",
        "bug fixes",
        "features",
        "improvements",
        "changelog",
        "what's changed",
        "what's new",
        "installation notes",
        "installation",
        "requirements",
        "release notes"
    )

    private val HEADING_PREFIX_REGEX = Regex("^#+\\s*")
    private val BOLD_ONLY_HEADER_REGEX = Regex("^(?:\\*\\*|__)[^*_]{2,64}(?:\\*\\*|__):?$")
    private val NUMBERED_STEP_REGEX = Regex("^\\d+[.)]\\s+")
    private val HORIZONTAL_RULE_REGEX = Regex("^[-*_═─\\s]{3,}$")
    private val HTML_TAG_REGEX = Regex("</?[a-zA-Z][^>]*>")
    private val INLINE_HTML_COMMENT_REGEX = Regex("<!--.*?-->")
    private val MARKDOWN_TABLE_ROW_REGEX = Regex("^\\|.*\\|$|^\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)+$")
    private val URL_REGEX = Regex("(?i)(https?://|www\\.)\\S+")
    private val FILE_SIZE_METADATA_REGEX = Regex("(?i)\\b(file\\s*size|apk\\s*size|package\\s*size|size\\s*:)\\b")
    private val HEX_HASH_REGEX = Regex("\\b[0-9a-fA-F]{32,64}\\b")

    private val TRAILING_BY_AUTHOR_IN_PR_REGEX = Regex(
        "(?i)\\s+by\\s+@[A-Za-z0-9_-]+(?:\\s+in\\s+https?://\\S+)?\\s*$"
    )
    private val TRAILING_IN_GITHUB_URL_REGEX = Regex(
        "(?i)\\s+in\\s+https?://github\\.com/\\S+\\s*$"
    )
    private val TRAILING_PR_NUMBER_REGEX = Regex(
        "\\s*\\(\\s*#\\d+(?:\\s*,\\s*#\\d+)*\\s*\\)\\s*$"
    )
    private val TRAILING_COMMIT_REF_REGEX = Regex(
        "\\s*\\(\\s*\\[?[0-9a-fA-F]{7,12}]?(?:\\([^)]*\\))?\\s*\\)\\s*$"
    )

    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\(([^)]+)\\)")
    private val BOLD_LEAD_REGEX = Regex("^(?:\\*\\*|__)(.+?)(?:\\*\\*|__)\\s*(?:[:\\-–—]\\s*)?(.*)$")
    private val ITALIC_UNDERSCORE_REGEX = Regex("(^|[\\s(\\[])_([^_\\n]+)_([\\s.,;:!?\\])]|$)")
    private val CRITICAL_TAG_REGEX = Regex("\\[critical]", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("\\s+")

    /**
     * Parses a GitHub Release Markdown `body` string into clean [ReleaseNote] bullets.
     */
    fun parse(rawMarkdown: String): List<ReleaseNote> {
        if (rawMarkdown.isBlank()) return emptyList()

        val cleanedLines = stripHtmlComments(rawMarkdown).lines()
        val hasExplicitChangeSection = cleanedLines.any { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                false
            } else {
                extractNormalizedHeader(trimmed)?.let { isChangeSectionHeader(it) } == true
            }
        }

        var inAllowedSection = !hasExplicitChangeSection
        var currentSectionCategory: ReleaseChangeCategory = ReleaseChangeCategory.GENERAL
        var insideCodeFence = false
        val results = mutableListOf<ReleaseNote>()
        val seenKeys = mutableSetOf<String>()

        for (rawLine in cleanedLines) {
            val trimmed = rawLine.trim()

            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                insideCodeFence = !insideCodeFence
                continue
            }
            if (insideCodeFence || trimmed.isEmpty()) continue
            if (HORIZONTAL_RULE_REGEX.matches(trimmed)) continue
            if (trimmed.startsWith(">")) continue
            if (NUMBERED_STEP_REGEX.containsMatchIn(trimmed)) continue
            if (MARKDOWN_TABLE_ROW_REGEX.matches(trimmed)) continue
            if (trimmed.startsWith("<") && HTML_TAG_REGEX.containsMatchIn(trimmed)) continue

            // Check for section header transitions
            val normalizedHeader = extractNormalizedHeader(trimmed)
            if (normalizedHeader != null) {
                when {
                    isNonChangeSectionHeader(normalizedHeader) -> {
                        inAllowedSection = false
                        currentSectionCategory = ReleaseChangeCategory.GENERAL
                    }
                    isChangeSectionHeader(normalizedHeader) -> {
                        inAllowedSection = true
                        currentSectionCategory = resolveSectionCategory(normalizedHeader)
                            ?: ReleaseChangeCategory.GENERAL
                    }
                }
                continue
            }

            if (!inAllowedSection) continue

            // Extract ONLY bullet lines starting with "- ", "* ", or "• "
            val bulletContent = extractBulletContent(trimmed) ?: continue

            // Reject HTML tags embedded in a bullet
            if (HTML_TAG_REGEX.containsMatchIn(bulletContent)) continue

            // Strictly discard download/install/checksum/boilerplate bullets
            if (containsAlwaysDiscardNoise(bulletContent)) continue

            // Strip trailing GitHub PR/commit/author references first so auto-generated GitHub
            // release bullets remain clean while real URL bullets are filtered below.
            var cleaned = stripTrailingGitHubReferences(bulletContent)

            // Convert markdown links [Label](url) -> Label unless the URL is blocked metadata
            if (hasBlockedMarkdownLink(cleaned)) continue
            cleaned = cleaned.replace(MARKDOWN_LINK_REGEX, "$1")

            // Discard if bare URLs or noise metadata still remain
            if (URL_REGEX.containsMatchIn(cleaned)) continue
            if (containsAlwaysDiscardNoise(cleaned)) continue

            val formatted = formatValidChangeLine(cleaned) ?: continue
            val dedupeKey = formatted.lowercase()
            if (seenKeys.add(dedupeKey)) {
                results.add(
                    ReleaseNote(
                        title = formatted,
                        description = "",
                        category = currentSectionCategory
                    )
                )
            }
        }

        return results
    }

    /**
     * Groups parsed [ReleaseNote] entries into clean non-empty sections ordered as
     * `New`, `Improved`, `Fixed`, and (if uncategorized bullets exist) `General`.
     */
    fun groupByCategory(
        notes: List<ReleaseNote>,
        maxItemsPerCategory: Int = Int.MAX_VALUE
    ): List<CategorizedReleaseSection> {
        val source = notes.ifEmpty { defaultFallbackNotes }
        val orderedCategories = listOf(
            ReleaseChangeCategory.NEW,
            ReleaseChangeCategory.IMPROVED,
            ReleaseChangeCategory.FIXED,
            ReleaseChangeCategory.GENERAL
        )
        val safeCap = maxItemsPerCategory.coerceAtLeast(1)
        return orderedCategories.mapNotNull { category ->
            val items = source
                .filter { it.category == category }
                .map { it.toChangelogBullet() }
                .filter { it.isNotBlank() }
                .take(safeCap)
            if (items.isEmpty()) null else CategorizedReleaseSection(category = category, items = items)
        }
    }

    /**
     * Parses raw GitHub Release Markdown directly into non-empty [CategorizedReleaseSection]s,
     * falling back cleanly to [defaultFallbackNotes] if zero valid change bullets are extracted.
     */
    fun parseCategorized(
        rawMarkdown: String,
        maxItemsPerCategory: Int = Int.MAX_VALUE
    ): List<CategorizedReleaseSection> {
        val parsed = parse(rawMarkdown).ifEmpty { defaultFallbackNotes }
        return groupByCategory(parsed, maxItemsPerCategory = maxItemsPerCategory)
    }

    /**
     * Strips raw markdown formatting symbols (`**`, `__`, `*`, `_`, backticks, heading `#`
     * prefixes, and markdown link syntax `[Label](url)` -> `Label`) and collapses whitespace.
     */
    fun stripMarkdownFormatting(raw: String): String {
        var text = INLINE_HTML_COMMENT_REGEX.replace(raw, "")
        text = text.replace(MARKDOWN_LINK_REGEX, "$1")
        text = stripEmojis(text)
        text = text
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace("*", "")
        // Strip italic underscore wrappers (_word_ -> word) while preserving snake_case identifiers
        var prev: String
        do {
            prev = text
            text = ITALIC_UNDERSCORE_REGEX.replace(text, "$1$2$3")
        } while (text != prev)

        return text
            .replace(HEADING_PREFIX_REGEX, "")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
            .trimStart('-', '*', '•', '#', ':', '_', ' ')
            .trimEnd('_')
            .trim()
    }

    internal fun normalizeHighlightText(raw: String): String {
        return stripEmojis(raw).replace(WHITESPACE_REGEX, " ").trim()
    }

    internal fun stripEmojis(text: String): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val charCount = Character.charCount(cp)
            if (!isEmojiCodePoint(cp)) {
                sb.appendCodePoint(cp)
            }
            i += charCount
        }
        return sb.toString()
    }

    /**
     * Removes both single-line and multi-line HTML comments (`<!-- ... -->`) before line parsing.
     */
    private fun stripHtmlComments(input: String): String {
        if (!input.contains("<!--")) return input
        val sb = StringBuilder(input.length)
        var index = 0
        while (index < input.length) {
            val start = input.indexOf("<!--", startIndex = index)
            if (start < 0) {
                sb.append(input, index, input.length)
                break
            }
            sb.append(input, index, start)
            val end = input.indexOf("-->", startIndex = start + 4)
            if (end < 0) {
                // Unclosed comment: discard remainder
                break
            }
            index = end + 3
        }
        return sb.toString()
    }

    private fun extractBulletContent(trimmedLine: String): String? {
        return when {
            trimmedLine.startsWith("- ") -> trimmedLine.removePrefix("- ").trim()
            trimmedLine.startsWith("* ") -> trimmedLine.removePrefix("* ").trim()
            trimmedLine.startsWith("• ") -> trimmedLine.removePrefix("• ").trim()
            else -> null
        }?.takeIf { it.isNotEmpty() }
    }

    private fun extractNormalizedHeader(trimmedLine: String): String? {
        val candidateRaw = when {
            trimmedLine.startsWith("#") -> trimmedLine.replace(HEADING_PREFIX_REGEX, "")
            BOLD_ONLY_HEADER_REGEX.matches(trimmedLine) -> trimmedLine
            !trimmedLine.startsWith("- ") &&
                !trimmedLine.startsWith("* ") &&
                !trimmedLine.startsWith("• ") &&
                !NUMBERED_STEP_REGEX.containsMatchIn(trimmedLine) &&
                trimmedLine.length <= 52 &&
                !trimmedLine.endsWith(".") -> trimmedLine
            else -> return null
        }
        val normalized = stripEmojis(candidateRaw)
            .replace("**", "")
            .replace("__", "")
            .replace("’", "'")
            .replace("`", "")
            .replace("*", "")
            .trim()
            .trimEnd(':')
            .lowercase()
            .replace(WHITESPACE_REGEX, " ")
        if (normalized.isEmpty()) return null

        if (!trimmedLine.startsWith("#") && !BOLD_ONLY_HEADER_REGEX.matches(trimmedLine)) {
            val matchesKnownSection =
                NON_CHANGE_SECTION_KEYWORDS.any { containsWholeWordPhrase(normalized, it) } ||
                    CHANGE_SECTION_KEYWORDS.any { containsWholeWordPhrase(normalized, it) }
            if (!matchesKnownSection) return null
        }
        return normalized
    }

    private fun containsWholeWordPhrase(text: String, phrase: String): Boolean {
        if (text == phrase) return true
        val idx = text.indexOf(phrase)
        if (idx < 0) return false
        val startOk = idx == 0 || !text[idx - 1].isLetterOrDigit()
        val endIdx = idx + phrase.length
        val endOk = endIdx == text.length || !text[endIdx].isLetterOrDigit()
        return startOk && endOk
    }

    private fun isChangeSectionHeader(normalizedHeader: String): Boolean {
        if (normalizedHeader.contains("full changelog")) return false
        if (normalizedHeader.startsWith("welcome")) return false
        if (isNonChangeSectionHeader(normalizedHeader)) return false
        return CHANGE_SECTION_KEYWORDS.any { keyword ->
            containsWholeWordPhrase(normalizedHeader, keyword)
        }
    }

    private fun resolveSectionCategory(normalizedHeader: String): ReleaseChangeCategory? {
        if (normalizedHeader.contains("what's changed") ||
            normalizedHeader.contains("whats changed") ||
            normalizedHeader == "changelog" ||
            normalizedHeader == "highlights"
        ) {
            return null
        }
        return when {
            FIXED_SECTION_KEYWORDS.any { containsWholeWordPhrase(normalizedHeader, it) } ->
                ReleaseChangeCategory.FIXED
            NEW_SECTION_KEYWORDS.any { containsWholeWordPhrase(normalizedHeader, it) } ->
                ReleaseChangeCategory.NEW
            IMPROVED_SECTION_KEYWORDS.any { containsWholeWordPhrase(normalizedHeader, it) } ->
                ReleaseChangeCategory.IMPROVED
            else -> null
        }
    }

    private fun isNonChangeSectionHeader(normalizedHeader: String): Boolean {
        if (normalizedHeader.contains("release notes")) return false
        if (normalizedHeader.startsWith("welcome")) return true
        return NON_CHANGE_SECTION_KEYWORDS.any { keyword ->
            containsWholeWordPhrase(normalizedHeader, keyword)
        }
    }

    private fun containsAlwaysDiscardNoise(text: String): Boolean {
        val lower = text.lowercase()
        if (DISCARD_KEYWORDS.any { lower.contains(it) }) return true
        if (FILE_SIZE_METADATA_REGEX.containsMatchIn(text)) return true
        if (HEX_HASH_REGEX.containsMatchIn(text)) return true
        return false
    }

    private fun hasBlockedMarkdownLink(text: String): Boolean {
        return MARKDOWN_LINK_REGEX.findAll(text).any { match ->
            val url = match.groupValues[2].lowercase()
            url.contains("compare/") ||
                url.contains(".apk") ||
                url.contains("/releases/download/") ||
                url.contains("virustotal")
        }
    }

    private fun stripTrailingGitHubReferences(text: String): String {
        var current = text.trim()
        var previous: String
        do {
            previous = current
            current = current
                .replace(TRAILING_BY_AUTHOR_IN_PR_REGEX, "")
                .replace(TRAILING_IN_GITHUB_URL_REGEX, "")
                .replace(TRAILING_PR_NUMBER_REGEX, "")
                .replace(TRAILING_COMMIT_REF_REGEX, "")
                .trim()
        } while (current != previous)
        return current
    }

    private fun formatValidChangeLine(line: String): String? {
        val withoutCritical = stripEmojis(line).replace(CRITICAL_TAG_REGEX, "").trim()

        val boldMatch = BOLD_LEAD_REGEX.matchEntire(withoutCritical)
        val combined = if (boldMatch != null) {
            val lead = stripMarkdownFormatting(boldMatch.groupValues[1])
                .trimEnd(':', '-', '–', '—', ' ')
            val rest = stripMarkdownFormatting(boldMatch.groupValues[2])
                .trimStart(':', '-', '–', '—', ' ')
            when {
                lead.isNotEmpty() && rest.isNotEmpty() -> "$lead: $rest"
                lead.isNotEmpty() -> lead
                else -> rest
            }
        } else {
            stripMarkdownFormatting(withoutCritical)
        }

        val normalized = normalizeHighlightText(combined)
        if (normalized.length < 4 || normalized.count { it.isLetter() } < 3) {
            return null
        }
        if (HORIZONTAL_RULE_REGEX.matches(normalized) || normalized.startsWith("---")) {
            return null
        }
        val lower = normalized.lowercase().trimEnd(':')
        if (lower in BARE_SECTION_LABELS) {
            return null
        }
        return normalized
    }

    private fun isEmojiCodePoint(cp: Int): Boolean {
        return cp == 0x200D ||
            cp == 0xFE0E ||
            cp == 0xFE0F ||
            cp == 0x20E3 ||
            cp in 0x1F000..0x1FAFF ||
            cp in 0x2600..0x27BF ||
            cp in 0x2300..0x23FF ||
            cp in 0x2B00..0x2BFF ||
            cp in 0x1F1E6..0x1F1FF
    }
}
