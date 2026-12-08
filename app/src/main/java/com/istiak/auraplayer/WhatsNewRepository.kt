package com.istiak.auraplayer

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class ReleaseChangeCategory(val label: String) {
    NEW("New"),
    IMPROVED("Improved"),
    FIXED("Fixed")
}

data class CategorizedReleaseSection(
    val category: ReleaseChangeCategory,
    val items: List<String>
)

/**
 * Single parsed changelog highlight item rendered inside [WhatsNewDialog], [ChangelogScreen],
 * and [LiquidGlassUpdateDialog].
 */
data class ReleaseNote(
    val title: String,
    val description: String = "",
    val category: ReleaseChangeCategory = ReleaseChangeCategory.IMPROVED
) {
    /**
     * Returns the full, clean bullet text without any word/character slicing.
     */
    fun toConcisePopupBullet(): String = toChangelogBullet()

    /**
     * Returns the full, clean changelog bullet formatted as `"Title: Description"` (or `"Title"`)
     * with zero string clipping or ellipsis truncation.
     */
    fun toChangelogBullet(): String {
        val cleanTitle = WhatsNewRepository.normalizeHighlightText(title)
            .trimEnd(':', '-', '–', '—')
            .trim()
        val cleanDesc = WhatsNewRepository.normalizeHighlightText(description)
        if (cleanTitle.isEmpty()) return cleanDesc
        return if (cleanDesc.isEmpty()) cleanTitle else "$cleanTitle: $cleanDesc"
    }
}

/**
 * Structured release card data rendered in the full-screen [ChangelogScreen].
 */
data class VersionReleaseEntry(
    val version: String,
    val headline: String,
    val releaseDate: String,
    val highlights: List<String>,
    val isCurrent: Boolean = false,
    val categorizedSections: List<CategorizedReleaseSection> = emptyList()
)

/**
 * Instant offline fallback release notes — concise, emoji-free bullets grouped under
 * `New`, `Improved`, and `Fixed` that naturally fit on 1–2 lines at `12.sp` with zero truncation.
 */
val defaultFallbackNotes: List<ReleaseNote> = listOf(
    ReleaseNote(
        title = "Two-Way Aura Share",
        description = "Send and download Movies over Wi-Fi.",
        category = ReleaseChangeCategory.NEW
    ),
    ReleaseNote(
        title = "Night Mode Audio",
        description = "Clarify dialogue and soften loud peaks.",
        category = ReleaseChangeCategory.NEW
    ),
    ReleaseNote(
        title = "Stream History",
        description = "Save, rename, and pin favorite stream links.",
        category = ReleaseChangeCategory.NEW
    ),
    ReleaseNote(
        title = "Instant File Moving",
        description = "Zero-copy folder transfers in milliseconds.",
        category = ReleaseChangeCategory.IMPROVED
    ),
    ReleaseNote(
        title = "Crisp Seek Previews",
        description = "Sharp thumbnails for 4K and vertical videos.",
        category = ReleaseChangeCategory.IMPROVED
    ),
    ReleaseNote(
        title = "Faster Swipe-to-Seek",
        description = "Expanded horizontal scrub range for movies.",
        category = ReleaseChangeCategory.IMPROVED
    ),
    ReleaseNote(
        title = "95% Watched Threshold",
        description = "Accurate watched status and corner checkmark.",
        category = ReleaseChangeCategory.FIXED
    ),
    ReleaseNote(
        title = "Stale Frame Fix",
        description = "Smooth scrubbing on 4K HEVC and vertical files.",
        category = ReleaseChangeCategory.FIXED
    )
)

/**
 * Hybrid Release Notes Repository (`WhatsNewRepository.kt`):
 * - **Primary Source (GitHub Release API + Local Cache):**
 *   Reuses the repository path from [GITHUB_LATEST_RELEASE_API] to fetch
 *   `/releases/tags/v{currentVersion}` (falling back to `/releases/latest`) on [Dispatchers.IO]
 *   inside [runCatching] with a safe 5000ms timeout.
 * - **Intelligent Change Filtering (`parseGitHubReleaseChanges`):**
 *   Focuses on changelog sections, extracts only valid `- ` / `* ` / `• ` change bullets, strictly
 *   discards URLs, checksums, APK/download/install instructions, HTML, tables, and boilerplate,
 *   strips markdown and PR/author suffixes, and caches all clean bullets in `SharedPreferences`.
 * - **Safe Offline Fallback:**
 *   Caps at 5 crisp highlights in [WhatsNewDialog], displays all filtered change bullets in
 *   [ChangelogScreen], and seamlessly falls back to [defaultFallbackNotes] whenever offline or
 *   when zero valid change bullets remain after filtering.
 */
class WhatsNewRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    /**
     * Returns `true` when [currentVersion] differs from `"last_seen_changelog_version"` in
     * [android.content.SharedPreferences], triggering the one-time post-update changelog dialog.
     */
    fun shouldShowAutoChangelog(currentVersion: String = BuildConfig.VERSION_NAME): Boolean {
        val normalized = currentVersion.trim()
        if (normalized.isEmpty()) return false
        val lastSeenVersion = prefs.getString(KEY_LAST_SEEN_CHANGELOG_VERSION, null)
        return normalized != lastSeenVersion
    }

    /**
     * Persists `"last_seen_changelog_version"` immediately upon dismissal so the startup popup
     * only appears once per installed version.
     */
    fun markChangelogSeen(currentVersion: String = BuildConfig.VERSION_NAME) {
        val normalized = currentVersion.trim()
        if (normalized.isEmpty()) return
        prefs.edit()
            .putString(KEY_LAST_SEEN_CHANGELOG_VERSION, normalized)
            .apply()
    }

    /**
     * Synchronously returns cached GitHub notes for [currentVersion] if available, or
     * [defaultFallbackNotes] without slicing away categorized highlights.
     */
    fun getInitialNotes(currentVersion: String = BuildConfig.VERSION_NAME): List<ReleaseNote> {
        return getInitialAllReleaseNotes(currentVersion)
    }

    /**
     * Synchronously returns ALL cached filtered GitHub change notes for [currentVersion], or
     * [defaultFallbackNotes] if no valid cached notes exist.
     */
    fun getInitialAllReleaseNotes(currentVersion: String = BuildConfig.VERSION_NAME): List<ReleaseNote> {
        val cached = readCachedNotes(currentVersion)
        return if (cached.isNotEmpty()) cached else defaultFallbackNotes
    }

    /**
     * Fetches release notes from GitHub Releases API (`/releases/tags/v{currentVersion}` with
     * fallback to `/releases/latest`) on [Dispatchers.IO] with a 5000ms timeout and caches ALL
     * valid filtered change bullets for [WhatsNewDialog] and [ChangelogScreen].
     */
    suspend fun fetchLatestReleaseNotes(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): List<ReleaseNote> {
        return fetchAllReleaseNotes(currentVersion)
    }

    /**
     * Fetches and caches ALL valid filtered GitHub change bullets for [currentVersion], falling
     * back seamlessly to cached notes or [defaultFallbackNotes] if zero valid bullets remain or
     * if offline/network fails.
     */
    suspend fun fetchAllReleaseNotes(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): List<ReleaseNote> = withContext(Dispatchers.IO) {
        val cleanVersion = AppUpdateManager.stripLeadingV(currentVersion)
        val repoBaseApi = GITHUB_LATEST_RELEASE_API.substringBefore("/releases/")
        val tagUrl = "$repoBaseApi/releases/tags/v$cleanVersion"
        val latestUrl = GITHUB_LATEST_RELEASE_API

        val fetchedNotes = fetchReleaseNotesFromUrl(tagUrl, cleanVersion)
            .takeIf { it.isNotEmpty() }
            ?: fetchReleaseNotesFromUrl(latestUrl, cleanVersion)

        if (fetchedNotes.isNotEmpty()) {
            writeCachedNotes(currentVersion, fetchedNotes)
            fetchedNotes
        } else {
            getInitialAllReleaseNotes(currentVersion)
        }
    }

    /**
     * Synchronously returns structured version history (`LATEST RELEASE` + `VERSION HISTORY`)
     * for [ChangelogScreen], showing all filtered cached bullets for the current release or
     * seamless offline fallback highlights.
     */
    fun getInitialVersionHistory(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): List<VersionReleaseEntry> {
        val cachedNotes = readCachedNotes(currentVersion)
        return buildStructuredVersionHistory(
            currentVersion = currentVersion,
            latestNotesOverride = cachedNotes.takeIf { it.isNotEmpty() }
        )
    }

    /**
     * Refreshes the active release highlights from GitHub on [Dispatchers.IO] and merges ALL
     * filtered change bullets into the current release card, seamlessly falling back to built-in
     * offline notes if zero valid change bullets are returned.
     */
    suspend fun fetchVersionHistory(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): List<VersionReleaseEntry> {
        val fetchedAll = fetchAllReleaseNotes(currentVersion)
        return buildStructuredVersionHistory(
            currentVersion = currentVersion,
            latestNotesOverride = fetchedAll.takeIf { it.isNotEmpty() }
        )
    }

    private fun buildStructuredVersionHistory(
        currentVersion: String,
        latestNotesOverride: List<ReleaseNote>? = null
    ): List<VersionReleaseEntry> {
        val cleanCurrent = AppUpdateManager.stripLeadingV(currentVersion)
            .ifEmpty { FALLBACK_VERSION_NAME }

        val resolvedCurrentNotes = latestNotesOverride?.takeIf { it.isNotEmpty() }
            ?: defaultFallbackNotes
        val currentSections = groupNotesByCategory(resolvedCurrentNotes)
        val currentHighlights = resolvedCurrentNotes
            .map { it.toChangelogBullet() }
            .filter { it.isNotBlank() }

        val currentRelease = VersionReleaseEntry(
            version = cleanCurrent,
            headline = "Instant Landscape Launch & PiP Polish",
            releaseDate = "December 2026",
            highlights = currentHighlights,
            isCurrent = true,
            categorizedSections = currentSections
        )

        val pastReleases = listOf(
            VersionReleaseEntry(
                version = "3.0.1",
                headline = "Background Aura Share & Changelog Polish",
                releaseDate = "December 2026",
                highlights = listOf(
                    "Background Aura Share transfers stay active while browsing other apps.",
                    "Improved What's New dialog layout and structured changelog cards.",
                    "Refined Player Picture-in-Picture transitions and resume stability."
                ),
                isCurrent = false
            ),
            VersionReleaseEntry(
                version = "3.0.0",
                headline = "Aura Share, Frame Preview & Night Mode Audio",
                releaseDate = "December 2026",
                highlights = listOf(
                    "Two-Way Aura Share: Send and download Movies over Wi-Fi.",
                    "Night Mode Audio: Clarify dialogue and soften loud peaks.",
                    "Instant File Moving: Zero-copy folder transfers in milliseconds.",
                    "Crisp Seek Previews: Sharp thumbnails for 4K and vertical videos.",
                    "95% Watched Threshold: Accurate watched status and corner checkmark."
                ),
                isCurrent = false
            ),
            VersionReleaseEntry(
                version = "2.9.1",
                headline = "Liquid Glass Polish & 4K Decoder Stability",
                releaseDate = "November 2026",
                highlights = listOf(
                    "Improved 4K and 10-bit HEVC hardware decoder stability on high-bitrate files.",
                    "Polished frosted glass headers and elevated card contrast across library tabs.",
                    "Faster thumbnail caching and smoother scrolling in large video folders.",
                    "Fixed occasional resume position resets when switching background apps."
                ),
                isCurrent = false
            ),
            VersionReleaseEntry(
                version = "2.9.0",
                headline = "Private Vault Security & Gesture Controls",
                releaseDate = "October 2026",
                highlights = listOf(
                    "Hardened Private Vault with biometric unlock, encrypted PIN, and FLAG_SECURE.",
                    "Added interactive Gestures & Shortcuts Guide directly inside Settings.",
                    "Smoother vertical swipe sensitivity for playback brightness and volume.",
                    "Improved Picture-in-Picture aspect ratio handoff when leaving playback."
                ),
                isCurrent = false
            ),
            VersionReleaseEntry(
                version = "2.8.0",
                headline = "Adaptive Themes, Playlists & Network Streams",
                releaseDate = "September 2026",
                highlights = listOf(
                    "Introduced customizable Liquid Glass transparency and accent theme presets.",
                    "Added custom playlists with quick multi-select folder and batch actions.",
                    "Expanded network stream history with one-tap URL paste and resume.",
                    "Added automatic GitHub release checks with in-app update notifications."
                ),
                isCurrent = false
            )
        ).filterNot { it.version.equals(cleanCurrent, ignoreCase = true) }

        return listOf(currentRelease) + pastReleases
    }

    private fun fetchReleaseNotesFromUrl(apiUrl: String, cleanVersion: String): List<ReleaseNote> {
        return runCatching {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(apiUrl)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = NETWORK_TIMEOUT_MS
                    readTimeout = NETWORK_TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "AuraPlayer-Android/$cleanVersion")
                }

                if (connection.responseCode !in 200..299) {
                    return@runCatching emptyList()
                }

                val jsonPayload = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                }
                val root = JSONObject(jsonPayload)
                val body = root.optString("body", "").trim()
                if (body.isEmpty()) {
                    emptyList()
                } else {
                    parseGitHubReleaseChanges(body)
                }
            } finally {
                connection?.disconnect()
            }
        }.getOrDefault(emptyList())
    }

    private fun readCachedNotes(currentVersion: String): List<ReleaseNote> {
        val rawJson = prefs.getString(cacheKeyForVersion(currentVersion), null) ?: return emptyList()
        return deserializeNotesJson(rawJson)
    }

    private fun writeCachedNotes(currentVersion: String, notes: List<ReleaseNote>) {
        if (notes.isEmpty()) return
        val serialized = serializeNotesJson(notes)
        prefs.edit()
            .putString(cacheKeyForVersion(currentVersion), serialized)
            .apply()
    }

    private fun cacheKeyForVersion(version: String): String {
        val clean = AppUpdateManager.stripLeadingV(version).ifEmpty { version.trim() }
        return "$KEY_CACHED_NOTES_PREFIX$clean"
    }

    companion object {
        const val FALLBACK_VERSION_NAME = "3.0.5"
        private const val PREFS_NAME = "aura_whats_new_prefs"
        const val KEY_LAST_SEEN_CHANGELOG_VERSION = "last_seen_changelog_version"
        private const val KEY_CACHED_NOTES_PREFIX = "cached_release_notes_v3_"
        private const val NETWORK_TIMEOUT_MS = 5_000

        const val MAX_POPUP_HIGHLIGHTS = 5
        const val MAX_POPUP_WORDS = 14
        const val MAX_POPUP_CHARS = 88
        const val MAX_CHANGELOG_WORDS = 22
        const val MAX_CHANGELOG_CHARS = 132

        private val CHANGE_SECTION_KEYWORDS = listOf(
            "what's changed",
            "whats changed",
            "what's new",
            "whats new",
            "changelog",
            "changes",
            "new features",
            "features",
            "added",
            "new",
            "improvements",
            "improved",
            "enhancements",
            "performance",
            "bug fixes",
            "fixes",
            "fixed",
            "highlights"
        )

        private val NEW_SECTION_KEYWORDS = listOf(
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
            "changed"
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
            "installation",
            "install",
            "download",
            "checksums",
            "checksum",
            "sha256",
            "sha-256",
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

        private val HEADING_PREFIX_REGEX = Regex("^#+\\s*")
        private val BOLD_ONLY_HEADER_REGEX = Regex("^\\*\\*[^*]{2,64}\\*\\*:?$")
        private val NUMBERED_STEP_REGEX = Regex("^\\d+[.)]\\s+")
        private val HORIZONTAL_RULE_REGEX = Regex("^[-*_═─\\s]{3,}$")
        private val HTML_TAG_REGEX = Regex("</?[a-zA-Z][^>]*>|<!--.*?-->")
        private val MARKDOWN_TABLE_ROW_REGEX = Regex("^\\|.*\\|$|^\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)+$")
        private val URL_REGEX = Regex("(?i)(https?://|www\\.)\\S+")
        private val FILE_SIZE_METADATA_REGEX = Regex("(?i)\\b(file\\s*size|apk\\s*size|package\\s*size|size\\s*:)\\b")
        private val HEX_HASH_REGEX = Regex("\\b[0-9a-fA-F]{32,64}\\b")

        // GitHub auto-generated PR/commit/author trailing references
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
        private val BOLD_LEAD_REGEX = Regex("^\\*\\*(.+?)\\*\\*\\s*(?:[:\\-–—]\\s*)?(.*)$")
        private val CRITICAL_TAG_REGEX = Regex("\\[critical]", RegexOption.IGNORE_CASE)
        private val WHITESPACE_REGEX = Regex("\\s+")

        private val FIXED_INFERENCE_REGEX = Regex(
            "(?i)(^|\\b)(fix(ed|es|ing)?|resolv(e|ed)|bug(s)?|crash(es|ing)?|blurry|stale|falsely|prevent(s|ed)?|repair(ed)?|patch(ed)?|correct(ed)?|no longer)(\\b|$)"
        )
        private val NEW_INFERENCE_REGEX = Regex(
            "(?i)(^|\\b)(add(ed|s)?|new|introduc(e|ed|ing)|support for|built-in|two-way|hybrid|launch(ed)?|enable(d)?)(\\b|$)"
        )

        /**
         * Compatibility alias delegating to [parseGitHubReleaseChanges].
         */
        fun parseMarkdownBody(rawBody: String): List<ReleaseNote> = parseGitHubReleaseChanges(rawBody)

        /**
         * Groups a list of [ReleaseNote] entries into clean, non-empty categorized sections
         * ordered as `New`, `Improved`, and `Fixed`, optionally capping items per category.
         */
        fun groupNotesByCategory(
            notes: List<ReleaseNote>,
            maxItemsPerCategory: Int = Int.MAX_VALUE
        ): List<CategorizedReleaseSection> {
            val source = notes.ifEmpty { defaultFallbackNotes }
            val orderedCategories = listOf(
                ReleaseChangeCategory.NEW,
                ReleaseChangeCategory.IMPROVED,
                ReleaseChangeCategory.FIXED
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
         * Parses a GitHub Release Markdown `body` string into clean, emoji-free categorized
         * sections (`New`, `Improved`, `Fixed`), returning ONLY non-empty categories and falling
         * back cleanly to [defaultFallbackNotes] when zero valid change bullets are extracted.
         */
        fun parseCategorizedReleaseChanges(
            rawBody: String,
            maxItemsPerCategory: Int = Int.MAX_VALUE
        ): List<CategorizedReleaseSection> {
            val parsed = parseGitHubReleaseChanges(rawBody).ifEmpty { defaultFallbackNotes }
            return groupNotesByCategory(parsed, maxItemsPerCategory = maxItemsPerCategory)
        }

        /**
         * Intelligently parses a GitHub Release Markdown `body` string into ONLY actual feature and
         * bug-fix change items:
         * - Focuses on changelog sections when present and stops on non-change sections
         *   (`installation`, `download`, `checksums`, `sha256`, `requirements`, `notes`, `credits`,
         *   `contributors`).
         * - Extracts ONLY bullet lines starting with `- `, `* `, or `• ` (skipping intro paragraphs,
         *   horizontal rules `---`, headers `## ...`, numbered install steps, HTML, and tables).
         * - Strips emojis, backticks, markdown formatting, and trailing GitHub PR/commit/author
         *   references, and classifies each item into `New`, `Improved`, or `Fixed`.
         */
        fun parseGitHubReleaseChanges(rawBody: String): List<ReleaseNote> {
            if (rawBody.isBlank()) return emptyList()

            val lines = rawBody.lines()
            val hasExplicitChangeSection = lines.any { line ->
                extractNormalizedHeader(line)?.let { isChangeSectionHeader(it) } == true
            }

            var inAllowedSection = !hasExplicitChangeSection
            var currentSectionCategory: ReleaseChangeCategory? = null
            var insideCodeFence = false
            val results = mutableListOf<ReleaseNote>()
            val seenKeys = mutableSetOf<String>()

            for (rawLine in lines) {
                val trimmed = rawLine.trim()

                if (trimmed.startsWith("```")) {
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
                            currentSectionCategory = null
                        }
                        isChangeSectionHeader(normalizedHeader) -> {
                            inAllowedSection = true
                            currentSectionCategory = resolveSectionCategory(normalizedHeader)
                        }
                        // Unrecognized subheading: preserve current section state
                    }
                    continue
                }

                if (!inAllowedSection) continue

                // Extract ONLY bullet lines starting with "- ", "* ", or "• "
                val bulletContent = extractBulletContent(trimmed) ?: continue

                // Reject HTML or table fragments embedded in a bullet
                if (HTML_TAG_REGEX.containsMatchIn(bulletContent)) continue

                // Strictly discard download/install/checksum/boilerplate bullets before stripping
                if (containsAlwaysDiscardNoise(bulletContent)) continue

                // Strip trailing GitHub PR/commit/author references first so auto-generated GitHub
                // release bullets like "* Fix seek bar by @user in https://github.com/.../pull/12"
                // are preserved cleanly while real URL bullets are still discarded below.
                var cleaned = stripTrailingGitHubReferences(bulletContent)

                // Convert markdown links [text](url) -> text only if the link target is not a
                // compare/download/apk URL; otherwise discard the bullet.
                if (hasBlockedMarkdownLink(cleaned)) continue
                cleaned = cleaned.replace(MARKDOWN_LINK_REGEX, "$1")

                // Strictly discard if any URL or compare/ link still remains
                if (URL_REGEX.containsMatchIn(cleaned)) continue
                if (containsAlwaysDiscardNoise(cleaned)) continue

                val formatted = formatValidChangeLine(cleaned) ?: continue
                val dedupeKey = formatted.lowercase()
                if (seenKeys.add(dedupeKey)) {
                    val category = currentSectionCategory ?: inferCategoryFromBullet(formatted)
                    results.add(
                        ReleaseNote(
                            title = formatted,
                            description = "",
                            category = category
                        )
                    )
                }
            }

            return results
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
                .trim()
                .trimEnd(':')
                .lowercase()
                .replace(WHITESPACE_REGEX, " ")
            if (normalized.isEmpty()) return null

            // For plain lines without # or **, require a known section keyword match so prose isn't treated as a header
            if (!trimmedLine.startsWith("#") && !BOLD_ONLY_HEADER_REGEX.matches(trimmedLine)) {
                val matchesKnownSection = NON_CHANGE_SECTION_KEYWORDS.any { containsWholeWordPhrase(normalized, it) } ||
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
                normalizedHeader.contains("what's new") ||
                normalizedHeader.contains("whats new") ||
                normalizedHeader == "changelog" ||
                normalizedHeader == "changes" ||
                normalizedHeader == "highlights"
            ) {
                return null
            }
            return when {
                FIXED_SECTION_KEYWORDS.any { containsWholeWordPhrase(normalizedHeader, it) } -> ReleaseChangeCategory.FIXED
                NEW_SECTION_KEYWORDS.any { containsWholeWordPhrase(normalizedHeader, it) } -> ReleaseChangeCategory.NEW
                IMPROVED_SECTION_KEYWORDS.any { containsWholeWordPhrase(normalizedHeader, it) } -> ReleaseChangeCategory.IMPROVED
                else -> null
            }
        }

        private fun inferCategoryFromBullet(bulletText: String): ReleaseChangeCategory {
            return when {
                FIXED_INFERENCE_REGEX.containsMatchIn(bulletText) -> ReleaseChangeCategory.FIXED
                NEW_INFERENCE_REGEX.containsMatchIn(bulletText) -> ReleaseChangeCategory.NEW
                else -> ReleaseChangeCategory.IMPROVED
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
                val lead = sanitizeMarkdownTokens(boldMatch.groupValues[1])
                    .trimEnd(':', '-', '–', '—', ' ')
                val rest = sanitizeMarkdownTokens(boldMatch.groupValues[2])
                    .trimStart(':', '-', '–', '—', ' ')
                when {
                    lead.isNotEmpty() && rest.isNotEmpty() -> "$lead: $rest"
                    lead.isNotEmpty() -> lead
                    else -> rest
                }
            } else {
                sanitizeMarkdownTokens(withoutCritical)
            }

            val normalized = normalizeHighlightText(combined)

            // Reject dividers, bare category/section labels (e.g. "Fixed", "Installation Notes"),
            // and fragments with fewer than 3 letters.
            if (normalized.length < 4 || normalized.count { it.isLetter() } < 3) {
                return null
            }
            if (HORIZONTAL_RULE_REGEX.matches(normalized) || normalized.startsWith("---")) {
                return null
            }
            val lower = normalized.lowercase().trimEnd(':')
            if (lower in setOf(
                    "new",
                    "improved",
                    "fixed",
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
            ) {
                return null
            }
            return normalized
        }

        /**
         * Strips emojis and collapses extra whitespace without any word or character slicing.
         */
        internal fun normalizeHighlightText(raw: String): String {
            return stripEmojis(raw).replace(WHITESPACE_REGEX, " ").trim()
        }

        /**
         * Kept for binary/source compatibility; normalizes text cleanly with zero string slicing.
         */
        @Suppress("UNUSED_PARAMETER")
        internal fun trimToConciseHighlight(
            raw: String,
            maxWords: Int = MAX_POPUP_WORDS,
            maxChars: Int = MAX_POPUP_CHARS
        ): String = normalizeHighlightText(raw)

        private fun sanitizeMarkdownTokens(text: String): String {
            return stripEmojis(text)
                .replace("**", "")
                .replace("__", "")
                .replace("`", "")
                .replace("*", "")
                .replace(HEADING_PREFIX_REGEX, "")
                .replace(WHITESPACE_REGEX, " ")
                .trim()
                .trimStart('-', '*', '•', '#', ':', ' ')
                .trim()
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

        internal fun serializeNotesJson(notes: List<ReleaseNote>): String {
            val array = JSONArray()
            notes.forEach { note ->
                val obj = JSONObject().apply {
                    put("title", note.title)
                    put("description", note.description)
                    put("category", note.category.name)
                }
                array.put(obj)
            }
            return array.toString()
        }

        internal fun deserializeNotesJson(json: String): List<ReleaseNote> {
            return runCatching {
                val array = JSONArray(json)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val title = obj.optString("title", "").trim()
                        val description = obj.optString("description", "").trim()
                        val categoryName = obj.optString("category", "")
                        val category = ReleaseChangeCategory.entries
                            .firstOrNull { it.name.equals(categoryName, ignoreCase = true) }
                            ?: inferCategoryFromBullet(title)
                        if (title.isNotEmpty()) {
                            add(ReleaseNote(title = title, description = description, category = category))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
