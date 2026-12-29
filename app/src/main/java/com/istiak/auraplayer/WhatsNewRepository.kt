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
    FIXED("Fixed"),
    GENERAL("")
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
        title = "Unindexed MKV Seeking",
        description = "Cluster-aligned EBML seek fallback for MKV WEB-DL files with missing or broken cues.",
        category = ReleaseChangeCategory.FIXED
    ),
    ReleaseNote(
        title = "Always-On CBR Seeking",
        description = "Enabled constant-bitrate seeking and safer seek-state settling across large media files.",
        category = ReleaseChangeCategory.IMPROVED
    ),
    ReleaseNote(
        title = "Release Decoder Stability",
        description = "Preserves playback position, play/pause state, and surface binding across HW, HW+, and SW switches.",
        category = ReleaseChangeCategory.FIXED
    ),
    ReleaseNote(
        title = "Seek Preview Reliability",
        description = "Fresh metadata retriever fallback prevents stuck placeholder icons during MKV scrubbing.",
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
            headline = "Unindexed MKV Seeking & Stability",
            releaseDate = "December 2026",
            highlights = currentHighlights,
            isCurrent = true,
            categorizedSections = currentSections
        )

        val pastReleases = listOf(
            VersionReleaseEntry(
                version = "3.0.7",
                headline = "4K/HDR Scrubbing Previews & Fluid Motion",
                releaseDate = "December 2026",
                highlights = listOf(
                    "Fast keyframe seek preview thumbnails for large H.265/HEVC and HDR/DV MKVs.",
                    "60/120fps Liquid Glass tab pill glide, card transitions, press bounce, and seek ripples.",
                    "Dedicated Android TV subtitle size and contrast panel for 10-foot viewing.",
                    "Reliable non-black 4K MKV frame extraction and improved release decoder stability."
                ),
                isCurrent = false
            ),
            VersionReleaseEntry(
                version = "3.0.6",
                headline = "Instant Landscape Launch & PiP Polish",
                releaseDate = "December 2026",
                highlights = listOf(
                    "Instant simultaneous splash logo and branding render on app launch.",
                    "Adaptive 16:9 widescreen Android TV layout with D-Pad remote navigation.",
                    "Clean categorized GitHub Markdown changelog parser and version history view."
                ),
                isCurrent = false
            ),
            VersionReleaseEntry(
                version = "3.0.5",
                headline = "Fast 4K Seeking & Media Playback",
                releaseDate = "December 2026",
                highlights = listOf(
                    "Fast 4K Seeking & Scrubbing: Smooth, instant seeking on large 4K and HEVC files without freezing or lag.",
                    "Folder Scan Optimization: Instant folder loading, fixing \"No videos found\" blank screen on startup.",
                    "Optimized player seek controls and background buffer for high-bitrate media."
                ),
                isCurrent = false
            ),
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
        const val FALLBACK_VERSION_NAME = "3.0.8"
        private const val PREFS_NAME = "aura_whats_new_prefs"
        const val KEY_LAST_SEEN_CHANGELOG_VERSION = "last_seen_changelog_version"
        private const val KEY_CACHED_NOTES_PREFIX = "cached_release_notes_v4_"
        private const val NETWORK_TIMEOUT_MS = 5_000

        const val MAX_POPUP_HIGHLIGHTS = 5
        const val MAX_POPUP_WORDS = 14
        const val MAX_POPUP_CHARS = 88
        const val MAX_CHANGELOG_WORDS = 22
        const val MAX_CHANGELOG_CHARS = 132

        /**
         * Compatibility alias delegating to [MarkdownChangelogParser.parse].
         */
        fun parseMarkdownBody(rawBody: String): List<ReleaseNote> = MarkdownChangelogParser.parse(rawBody)

        /**
         * Groups a list of [ReleaseNote] entries into clean, non-empty categorized sections
         * ordered as `New`, `Improved`, `Fixed`, and (if uncategorized bullets exist) `General`.
         */
        fun groupNotesByCategory(
            notes: List<ReleaseNote>,
            maxItemsPerCategory: Int = Int.MAX_VALUE
        ): List<CategorizedReleaseSection> = MarkdownChangelogParser.groupByCategory(
            notes = notes,
            maxItemsPerCategory = maxItemsPerCategory
        )

        /**
         * Parses a GitHub Release Markdown `body` string into clean, emoji-free categorized
         * sections (`New`, `Improved`, `Fixed`, or general bullets), falling back cleanly to
         * [defaultFallbackNotes] when zero valid change bullets are extracted.
         */
        fun parseCategorizedReleaseChanges(
            rawBody: String,
            maxItemsPerCategory: Int = Int.MAX_VALUE
        ): List<CategorizedReleaseSection> = MarkdownChangelogParser.parseCategorized(
            rawMarkdown = rawBody,
            maxItemsPerCategory = maxItemsPerCategory
        )

        /**
         * Delegates to [MarkdownChangelogParser.parse] to extract clean change bullets only.
         */
        fun parseGitHubReleaseChanges(rawBody: String): List<ReleaseNote> =
            MarkdownChangelogParser.parse(rawBody)

        /**
         * Strips emojis and collapses extra whitespace without any word or character slicing.
         */
        internal fun normalizeHighlightText(raw: String): String =
            MarkdownChangelogParser.normalizeHighlightText(raw)

        /**
         * Kept for binary/source compatibility; normalizes text cleanly with zero string slicing.
         */
        @Suppress("UNUSED_PARAMETER")
        internal fun trimToConciseHighlight(
            raw: String,
            maxWords: Int = MAX_POPUP_WORDS,
            maxChars: Int = MAX_POPUP_CHARS
        ): String = normalizeHighlightText(raw)

        internal fun stripEmojis(text: String): String = MarkdownChangelogParser.stripEmojis(text)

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
                            ?: ReleaseChangeCategory.GENERAL
                        if (title.isNotEmpty()) {
                            add(ReleaseNote(title = title, description = description, category = category))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
