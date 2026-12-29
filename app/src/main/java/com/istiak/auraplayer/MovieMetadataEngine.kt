package com.istiak.auraplayer

import android.content.Context
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs

/**
 * Result of Hybrid Smart Movie Detection for a given [VideoItem].
 */
data class MovieDetectionResult(
    val isEligible: Boolean,
    val isDirectPriorityFolder: Boolean = false,
    val isManuallyOverridden: Boolean = false,
    val isExcluded: Boolean = false,
    val reason: String
)

/**
 * Cleaned movie query parsed from a local video filename.
 */
data class ParsedMovieQuery(
    val title: String,
    val year: Int?,
    val languageHints: Set<String> = emptySet(),
    val hasIndianRegionHint: Boolean = false
)

data class MovieCastMember(
    val id: Int,
    val name: String,
    val role: String,
    val profileUrl: String?
)

data class MovieMetadataRecord(
    val tmdbId: Int,
    val title: String,
    val originalTitle: String,
    val releaseYear: Int?,
    val rating: Double,
    val runtimeMinutes: Int,
    val genres: List<String>,
    val certification: String?,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val director: String?,
    val cast: List<MovieCastMember>,
    val fetchedAtMs: Long = System.currentTimeMillis(),
    val originalLanguage: String = "",
    val matcherVersion: Int = 0,
    val isManualMatch: Boolean = false
)

data class TmdbSearchCandidate(
    val tmdbId: Int,
    val title: String,
    val releaseYear: Int?,
    val rating: Double,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val originalTitle: String = title,
    val originalLanguage: String = "",
    val popularity: Double = 0.0,
    val voteCount: Int = 0
)

sealed class MovieMetadataLoadState {
    data object Idle : MovieMetadataLoadState()
    data object Loading : MovieMetadataLoadState()
    data class Enriched(val record: MovieMetadataRecord, val fromCache: Boolean) : MovieMetadataLoadState()
    data class Fallback(val reason: String, val isMissingApiKey: Boolean = false) : MovieMetadataLoadState()
}

object MovieDetectionEngine {
    const val MIN_PRIORITY_MOVIE_DURATION_MS = 35L * 60L * 1000L // 35 minutes
    const val MIN_PRIORITY_TAGGED_MOVIE_DURATION_MS = 20L * 60L * 1000L // 20 minutes with year/release tag
    const val MIN_SMART_MOVIE_DURATION_MS = 45L * 60L * 1000L // 45 minutes

    private val HARD_EXCLUDED_SUBSTRINGS = listOf(
        "screenrecord",
        "screen_recording",
        "screen recording",
        "screenrecordings",
        "screen recordings",
        "screen_recordings",
        "recordings",
        "screenshot",
        "screenshots",
        "whatsapp",
        "telegram",
        "instagram",
        "snapchat",
        "tiktok"
    )

    private val HARD_EXCLUDED_TOKENS = setOf(
        "screenrecord",
        "screenrecordings",
        "screen_recording",
        "screen_recordings",
        "recordings",
        "screenshot",
        "screenshots",
        "dcim",
        "camera",
        "whatsapp",
        "telegram",
        "instagram",
        "snapchat",
        "tiktok",
        "shorts",
        "reels",
        "status",
        "notifications"
    )

    private val TOKEN_SPLIT_REGEX = Regex("""[\s._\-\(\)\[\]/\\]+""")

    private val PRIORITY_MOVIE_SEGMENTS = setOf(
        "movies",
        "films",
        "cinema"
    )

    private val YEAR_REGEX = Regex("""(?<!\d)((?:19|20)\d{2})(?!\d)""")

    private val RELEASE_TAG_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[\(])(2160p|1080p|720p|480p|4k|uhd|web[\s._-]?dl|web[\s._-]?hd|webrip|bluray|blu[\s._-]?ray|bdrip|brrip|hdrip|hdtv|dvdrip|camrip|predvd|remux|hdr10\+?|hdr|dolby[\s._-]?vision|dv|hevc|x265|h[\s._-]?265|x264|h[\s._-]?264|av1|xvid|divx|eac3|e-ac-3|ddp?[\s._-]?5\.?1|ddp?[\s._-]?7\.?1|ddp?[\s._-]?2\.?0|ac3|aac|dts(?:-hd)?|truehd|atmos|flac|esubs?|hcsubs?|msubs?|dual[\s._-]?audio|multi[\s._-]?(?:audio|lang|sub)?|hindi[\s._-]?multi|imax|extended|unrated|uncut|remastered|director'?s[\s._-]?cut|10[\s._-]?bit|8[\s._-]?bit|proper|repack|4khdhub|hdhub4u|moviesmod|tamilmv|tamilrockers|filmyzilla|vegamovies|amzn|nf|dsnp|hmax|atvp|zee5|sonyliv|jiocinema|hotstar|sunnxt|aha)(?:$|[\s._\-\]\)])"""
    )

    // Technical / release boundary tokens that reliably mark the start of the metadata suffix.
    private val TECH_STOP_TOKEN_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[\(])(2160p|1080p|720p|480p|4k|uhd|web[\s._-]?dl|web[\s._-]?hd|webrip|bluray|blu[\s._-]?ray|bdrip|brrip|hdrip|hdtv|dvdrip|camrip|predvd|telesync|remux|hdr10\+?|hdr|dolby[\s._-]?vision|dv|hevc|x265|h[\s._-]?265|x264|h[\s._-]?264|av1|xvid|divx|eac3|e-ac-3|ddp?[\s._-]?5\.?1|ddp?[\s._-]?7\.?1|ddp?[\s._-]?2\.?0|ac3|aac|dts(?:-hd)?|truehd|atmos|flac|esubs?|hcsubs?|msubs?|dual[\s._-]?audio|hindi[\s._-]?multi|multi[\s._-]?audio|imax|extended|unrated|uncut|remastered|10[\s._-]?bit|8[\s._-]?bit|proper|repack|amzn|nf|dsnp|hmax|atvp|zee5|sonyliv|jiocinema|hotstar|sunnxt|aha|yts|yify|rarbg|4khdhub|hdhub4u|moviesmod|tamilmv|tamilrockers|filmyzilla|vegamovies)(?:$|[\s._\-\]\)])"""
    )

    // Secondary stop tokens (including language names and generic Multi) used only when no year/tech tag precedes them.
    private val SECONDARY_STOP_TOKEN_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[\(])(hindi|malayalam|tamil|telugu|kannada|bengali|marathi|punjabi|gujarati|odia|assamese|multi|dual|sub|subs|hq|org|v2)(?:$|[\s._\-\]\)])"""
    )

    val INDIAN_LANGUAGE_CODES = setOf("ml", "hi", "ta", "te", "kn", "bn", "mr", "pa", "gu", "or", "as")

    private val INDIAN_GROUP_OR_PLATFORM_KEYWORDS = setOf(
        "4khdhub", "hdhub4u", "moviesmod", "tamilmv", "tamilrockers",
        "filmyzilla", "vegamovies", "desiscene", "zee5", "sonyliv",
        "jiocinema", "sunnxt", "aha", "hotstar", "bollywood", "tollywood",
        "kollywood", "mollywood", "sandalwood", "indian", "desi", "esub", "esubs"
    )

    private val FULL_LANGUAGE_HINT_MAP = mapOf(
        "hindi" to "hi",
        "malayalam" to "ml",
        "tamil" to "ta",
        "telugu" to "te",
        "kannada" to "kn",
        "bengali" to "bn",
        "bangla" to "bn",
        "marathi" to "mr",
        "punjabi" to "pa",
        "gujarati" to "gu",
        "odia" to "or",
        "assamese" to "as",
        "english" to "en"
    )

    private val SHORT_LANGUAGE_SUFFIX_MAP = mapOf(
        "hin" to "hi",
        "mal" to "ml",
        "tam" to "ta",
        "tel" to "te",
        "kan" to "kn",
        "ben" to "bn",
        "mar" to "mr",
        "pun" to "pa",
        "eng" to "en"
    )

    private val DIACRITICS_REGEX = Regex("""\p{InCombiningDiacriticalMarks}+""")

    private fun normalizePathValue(raw: String?): String {
        return raw.orEmpty()
            .replace('\\', '/')
            .trim()
            .trim('/')
            .lowercase(Locale.US)
    }

    private fun extractPathSegments(video: VideoItem): List<String> {
        val raw = buildString {
            append(video.relativePath)
            append('/')
            append(video.folderName)
            video.filePath?.let {
                append('/')
                append(it.substringBeforeLast('/', ""))
            }
        }
        return raw.replace('\\', '/')
            .split('/')
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotBlank() }
    }

    fun isHardExcludedCapture(video: VideoItem): Boolean {
        val fileNameFromPath = video.filePath
            ?.replace('\\', '/')
            ?.substringAfterLast('/', "")
            .orEmpty()
        val combinedSources = listOf(
            normalizePathValue(video.folderName),
            normalizePathValue(video.relativePath),
            normalizePathValue(video.filePath),
            video.displayName.lowercase(Locale.US),
            video.title.lowercase(Locale.US),
            fileNameFromPath.lowercase(Locale.US)
        ).filter { it.isNotBlank() }

        if (combinedSources.any { source ->
                HARD_EXCLUDED_SUBSTRINGS.any { keyword -> source.contains(keyword) }
            }
        ) {
            return true
        }

        val segments = extractPathSegments(video)
        if (segments.any { it in HARD_EXCLUDED_TOKENS }) {
            return true
        }

        val tokens = buildSet {
            combinedSources.forEach { source ->
                source.split(TOKEN_SPLIT_REGEX).forEach { token ->
                    if (token.isNotBlank()) add(token)
                }
            }
        }
        return tokens.any { it in HARD_EXCLUDED_TOKENS }
    }

    fun isInsidePriorityMovieFolder(video: VideoItem): Boolean {
        if (isHardExcludedCapture(video)) return false
        val segments = extractPathSegments(video)
        if (segments.any { it in PRIORITY_MOVIE_SEGMENTS }) return true
        val folderNorm = normalizePathValue(video.folderName).substringAfterLast('/')
        if (folderNorm in PRIORITY_MOVIE_SEGMENTS) return true
        val relLeaf = normalizePathValue(video.relativePath).substringAfterLast('/')
        return relLeaf in PRIORITY_MOVIE_SEGMENTS
    }

    private fun isUserExcluded(video: VideoItem, excludedFolders: Set<String>): Boolean {
        if (excludedFolders.isEmpty()) return false
        val relNorm = normalizePathValue(video.relativePath)
        val folderNorm = normalizePathValue(video.folderName)
        val pathNorm = normalizePathValue(video.filePath)
        val segments = extractPathSegments(video)
        return excludedFolders.any { entry ->
            val ex = normalizePathValue(entry)
            if (ex.isEmpty()) return@any false
            val matchesFullPath = relNorm == ex ||
                relNorm.startsWith("$ex/") ||
                relNorm.contains("/$ex/") ||
                (pathNorm.isNotEmpty() && (pathNorm == ex || pathNorm.startsWith("$ex/") || pathNorm.contains("/$ex/") || pathNorm.endsWith("/$ex")))
            if (matchesFullPath) return@any true
            if (!ex.contains('/')) {
                folderNorm == ex || ex in segments
            } else {
                false
            }
        }
    }

    private fun isUserMarkedMovieFolder(video: VideoItem, userMovieFolders: Set<String>): Boolean {
        if (userMovieFolders.isEmpty()) return false
        val relNorm = normalizePathValue(video.relativePath)
        val folderNorm = normalizePathValue(video.folderName)
        val pathNorm = normalizePathValue(video.filePath)
        val segments = extractPathSegments(video)
        return userMovieFolders.any { entry ->
            val mk = normalizePathValue(entry)
            if (mk.isEmpty()) return@any false
            val matchesFullPath = relNorm == mk ||
                relNorm.startsWith("$mk/") ||
                relNorm.contains("/$mk/") ||
                (pathNorm.isNotEmpty() && (pathNorm == mk || pathNorm.startsWith("$mk/") || pathNorm.contains("/$mk/") || pathNorm.endsWith("/$mk")))
            if (matchesFullPath) return@any true
            if (!mk.contains('/')) {
                folderNorm == mk || mk in segments
            } else {
                false
            }
        }
    }

    fun evaluate(video: VideoItem, settings: AppSettingsState): MovieDetectionResult {
        if (video.isVaultItem) {
            return MovieDetectionResult(
                isEligible = false,
                isExcluded = true,
                reason = "Private Vault videos are never queried online"
            )
        }
        if (settings.movieMetadataMode == MovieMetadataMode.OFF) {
            return MovieDetectionResult(
                isEligible = false,
                reason = "Movie metadata is turned off"
            )
        }
        if (isHardExcludedCapture(video)) {
            return MovieDetectionResult(
                isEligible = false,
                isExcluded = true,
                reason = "Excluded capture folder or file"
            )
        }
        if (video.id in settings.manualMovieVideoIds) {
            return MovieDetectionResult(
                isEligible = true,
                isManuallyOverridden = true,
                reason = "Marked as movie"
            )
        }
        if (video.id in settings.ignoredMetadataVideoIds) {
            return MovieDetectionResult(
                isEligible = false,
                isExcluded = true,
                isManuallyOverridden = true,
                reason = "Ignored by user"
            )
        }
        if (isUserExcluded(video, settings.movieMetadataExcludedFolders)) {
            return MovieDetectionResult(
                isEligible = false,
                isExcluded = true,
                reason = "Excluded folder"
            )
        }

        val filenameSource = video.displayName.ifBlank { video.title }
        val hasYear = YEAR_REGEX.containsMatchIn(filenameSource)
        val hasReleaseTag = RELEASE_TAG_REGEX.containsMatchIn(filenameSource)
        val hasMovieTag = hasYear || hasReleaseTag

        val isPriorityMovieFolder = isInsidePriorityMovieFolder(video)
        val isUserMarked = isUserMarkedMovieFolder(video, settings.userMarkedMovieFolders)

        if (isPriorityMovieFolder || isUserMarked) {
            val meetsPriorityDuration = video.durationMs >= MIN_PRIORITY_MOVIE_DURATION_MS ||
                (hasMovieTag && video.durationMs >= MIN_PRIORITY_TAGGED_MOVIE_DURATION_MS)
            return if (meetsPriorityDuration) {
                MovieDetectionResult(
                    isEligible = true,
                    isDirectPriorityFolder = true,
                    reason = if (video.durationMs >= MIN_PRIORITY_MOVIE_DURATION_MS) {
                        "Priority movie folder (35m+)"
                    } else {
                        "Priority movie folder (20m+ & movie tag)"
                    }
                )
            } else {
                MovieDetectionResult(
                    isEligible = false,
                    reason = "Short clip inside Movies folder"
                )
            }
        }

        if (settings.movieMetadataMode == MovieMetadataMode.MOVIES_ONLY) {
            return MovieDetectionResult(
                isEligible = false,
                reason = "Outside Movies folder"
            )
        }

        // Smart Auto-Detect for non-excluded folders outside Movies / Films / Cinema.
        val hasMovieDuration = video.durationMs >= MIN_SMART_MOVIE_DURATION_MS
        return if (hasMovieDuration && hasMovieTag) {
            MovieDetectionResult(
                isEligible = true,
                reason = if (hasYear) "Smart match (45m+ & year)" else "Smart match (45m+ & release tag)"
            )
        } else {
            val missingReason = when {
                !hasMovieDuration -> "Duration under 45 minutes"
                else -> "No release year or movie tag found"
            }
            MovieDetectionResult(
                isEligible = false,
                reason = missingReason
            )
        }
    }

    /**
     * Parses a clean movie title, optional 4-digit release year, and language/region hints from a filename.
     * Example: `Hail.Mary.2026.1080p.NF.WEB-DL.Hindi-Multi.DDP5.1.H.265.ESub-4KhdHub.mkv`
     * -> `ParsedMovieQuery(title = "Hail Mary", year = 2026, languageHints = {"hi"}, hasIndianRegionHint = true)`.
     */
    fun parseMovieFilename(rawFileNameOrTitle: String): ParsedMovieQuery {
        val withoutExt = rawFileNameOrTitle
            .trim()
            .replace(Regex("""\.(mkv|mp4|avi|mov|webm|m4v|ts|m2ts|wmv|flv)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^\[[^\]]{1,28}\]\s*"""), "") // strip leading release group tag
            .replace(Regex("""^www\.[^\s\-]+\s*[-._]+\s*""", RegexOption.IGNORE_CASE), "") // strip leading site prefix

        val yearMatches = YEAR_REGEX.findAll(withoutExt).toList()
        val pickedYearMatch = yearMatches.lastOrNull { match ->
            val yr = match.groupValues[1].toIntOrNull() ?: 0
            yr in 1900..2035 && match.range.first > 0
        }
        val parsedYear = pickedYearMatch?.groupValues?.get(1)?.toIntOrNull()

        val techStopMatch = TECH_STOP_TOKEN_REGEX.find(withoutExt)
        val secondaryStopMatch = SECONDARY_STOP_TOKEN_REGEX.find(withoutExt)
        val primaryCutIndex = when {
            pickedYearMatch != null && techStopMatch != null ->
                minOf(pickedYearMatch.range.first, techStopMatch.range.first)
            pickedYearMatch != null -> pickedYearMatch.range.first
            techStopMatch != null -> techStopMatch.range.first
            secondaryStopMatch != null -> secondaryStopMatch.range.first
            else -> withoutExt.length
        }.coerceAtLeast(0)

        var candidateTitle = if (primaryCutIndex >= 2) withoutExt.substring(0, primaryCutIndex) else withoutExt
        candidateTitle = candidateTitle
            .replace(Regex("""[\[\]\(\)\{\}]"""), " ")
            .replace(Regex("""[._]+"""), " ")
            .replace(Regex("""\s*-\s*"""), " ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim(' ', '-', '.', '_', ':')

        // Clean any trailing release tag fragments that might remain attached when year appeared late.
        if (candidateTitle.length > 2) {
            val cleanedTrailing = candidateTitle
                .replace(Regex("""(?i)\s+(2160p|1080p|720p|480p|4k|uhd|web[\s-]?dl|webrip|bluray|hdrip|hdr10\+?|hdr|dv|hevc|x265|h\.?265|x264|h\.?264|esubs?|hindi[\s-]?multi|multi[\s-]?audio|multi|ddp?5\.?1|amzn|nf|4khdhub|hdhub4u)+$"""), "")
                .trim(' ', '-', '.', '_', ':')
            if (cleanedTrailing.isNotBlank()) candidateTitle = cleanedTrailing
        }

        if (candidateTitle.isBlank()) {
            candidateTitle = withoutExt
                .replace(Regex("""[._]+"""), " ")
                .replace(Regex("""\s{2,}"""), " ")
                .trim()
        }

        // Extract language & region hints from the release suffix (after title/year cut).
        val suffixRaw = if (primaryCutIndex < withoutExt.length) withoutExt.substring(primaryCutIndex) else ""
        val suffixLower = suffixRaw.lowercase(Locale.US)
        val suffixTokens = suffixLower.split(TOKEN_SPLIT_REGEX).filter { it.isNotBlank() }

        val langHints = linkedSetOf<String>()
        var hasIndianHint = false

        suffixTokens.forEach { tok ->
            FULL_LANGUAGE_HINT_MAP[tok]?.let { iso ->
                langHints.add(iso)
                if (iso in INDIAN_LANGUAGE_CODES) hasIndianHint = true
            }
            SHORT_LANGUAGE_SUFFIX_MAP[tok]?.let { iso ->
                langHints.add(iso)
                if (iso in INDIAN_LANGUAGE_CODES) hasIndianHint = true
            }
            if (tok in INDIAN_GROUP_OR_PLATFORM_KEYWORDS || tok.contains("4khdhub") || tok.contains("hdhub4u")) {
                hasIndianHint = true
            }
        }
        if (Regex("""(?i)\bhindi[\s._-]?multi\b""").containsMatchIn(suffixRaw)) {
            langHints.add("hi")
            hasIndianHint = true
        }
        if (!hasIndianHint && suffixTokens.any { it == "multi" || it == "dual" } &&
            suffixLower.contains("esub")
        ) {
            hasIndianHint = true
        }

        return ParsedMovieQuery(
            title = candidateTitle,
            year = parsedYear,
            languageHints = langHints,
            hasIndianRegionHint = hasIndianHint
        )
    }

    /**
     * Parses a numeric TMDb movie ID either directly (e.g. `123456`) or from a TMDb movie URL.
     */
    fun parseTmdbIdInput(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.all { it.isDigit() }) {
            return trimmed.toIntOrNull()?.takeIf { it > 0 }
        }
        val urlMatch = Regex("""(?i)themoviedb\.org/movie/(\d+)""").find(trimmed)
        return urlMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
    }

    /**
     * Unclamped ranking score combining exact/normalized title match, year proximity,
     * filename language/region hints, runtime proximity, and a tiny popularity tie-breaker.
     */
    fun scoreCandidateForRanking(
        parsed: ParsedMovieQuery,
        candidate: TmdbSearchCandidate,
        videoDurationMs: Long = 0L,
        candidateRuntimeMinutes: Int = 0
    ): Double {
        val titleScore = maxOf(
            computeRawTitleSimilarity(parsed.title, candidate.title),
            computeRawTitleSimilarity(parsed.title, candidate.originalTitle)
        )
        var score = titleScore

        // Year proximity
        if (parsed.year != null && candidate.releaseYear != null) {
            val diff = abs(parsed.year - candidate.releaseYear)
            score += when {
                diff == 0 -> 0.35
                diff == 1 -> 0.12
                diff == 2 -> -0.10
                else -> -0.35
            }
        }

        // Language / region hints from filename (e.g. Hindi-Multi, Multi, Malayalam, ESub, 4KhdHub)
        val candLang = candidate.originalLanguage.lowercase(Locale.US)
        val nonEnglishHints = parsed.languageHints.filter { it != "en" }.toSet()
        if (nonEnglishHints.isNotEmpty() || parsed.hasIndianRegionHint) {
            when {
                candLang.isNotEmpty() && candLang in nonEnglishHints -> score += 0.34
                candLang in INDIAN_LANGUAGE_CODES -> score += 0.24
                candLang == "en" && nonEnglishHints.isNotEmpty() -> score -= 0.12
            }
        } else if (candLang.isNotEmpty() && candLang in parsed.languageHints) {
            score += 0.16
        }

        // Runtime proximity against the actual local file duration
        val videoMinutes = if (videoDurationMs > 60_000L) videoDurationMs / 60_000.0 else 0.0
        if (videoMinutes > 0.0 && candidateRuntimeMinutes > 0) {
            val diffMin = abs(candidateRuntimeMinutes - videoMinutes)
            score += when {
                diffMin <= 2.0 -> 0.32
                diffMin <= 5.0 -> 0.24
                diffMin <= 10.0 -> 0.14
                diffMin <= 15.0 -> 0.05
                diffMin <= 25.0 -> -0.06
                else -> -0.22
            }
        }

        // Tiny popularity tie-breaker only — never enough to beat exact title/year/language/runtime.
        score += (kotlin.math.ln(1.0 + candidate.popularity.coerceAtLeast(0.0)) * 0.004).coerceAtMost(0.025)

        return score
    }

    /**
     * Normalized 0..1 title/year confidence check used to reject completely unrelated results.
     */
    fun computeTitleConfidence(
        queryTitle: String,
        queryYear: Int?,
        candidateTitle: String,
        candidateYear: Int?,
        candidateOriginalTitle: String = candidateTitle
    ): Double {
        val rawTitle = maxOf(
            computeRawTitleSimilarity(queryTitle, candidateTitle),
            computeRawTitleSimilarity(queryTitle, candidateOriginalTitle)
        )
        var score = rawTitle * 0.72
        if (queryYear != null && candidateYear != null) {
            when {
                queryYear == candidateYear -> score += 0.22
                abs(queryYear - candidateYear) == 1 -> score += 0.08
                else -> score -= 0.22
            }
        }
        return score.coerceIn(0.0, 1.0)
    }

    private fun computeRawTitleSimilarity(queryTitle: String, candidateTitle: String): Double {
        val qNorm = normalizeTitleText(queryTitle)
        val cNorm = normalizeTitleText(candidateTitle)
        if (qNorm.isEmpty() || cNorm.isEmpty()) return 0.0

        val qTokens = tokenizeForMatch(queryTitle)
        val cTokens = tokenizeForMatch(candidateTitle)
        if (qTokens.isEmpty() || cTokens.isEmpty()) return 0.0

        val overlap = qTokens.count { it in cTokens }.toDouble()
        val recall = overlap / qTokens.size.toDouble()
        val precision = overlap / cTokens.size.toDouble()
        var score = (recall * 0.55) + (precision * 0.45)

        val extraTokens = (cTokens.size - overlap.toInt()).coerceAtLeast(0)
        if (extraTokens > 0) {
            score -= (extraTokens * 0.16).coerceAtMost(0.45)
        }

        if (qNorm == cNorm) {
            score += 0.55
        } else if (qTokens == cTokens) {
            score += 0.42
        }

        return score
    }

    private fun normalizeTitleText(text: String): String {
        val decomposed = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "")
            .lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun tokenizeForMatch(text: String): List<String> {
        return normalizeTitleText(text)
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() && it != "the" && it != "a" && it != "an" }
    }
}

/**
 * Dual-layer (process-wide in-memory [LruCache] + persistent JSON disk) cache for TMDb movie metadata
 * (`filesDir/movie_metadata_cache.json`).
 *
 * Lookups check the exact file key (`video.id|path`) first, then fall back to normalized `title_year`
 * (auto-matches only, so a manual edit on one file never cross-contaminates another file).
 */
class MovieMetadataCacheStore(private val context: Context) {
    private val appContext = context.applicationContext
    private val cacheFile: File
        get() = File(appContext.filesDir, "movie_metadata_cache.json")

    companion object {
        private val fileMutex = Mutex()
        private val memoryLock = Any()
        private const val MEMORY_CACHE_MAX_ENTRIES = 256
        private val memoryCache = LruCache<String, CachedMovieEntry>(MEMORY_CACHE_MAX_ENTRIES)
        @Volatile
        private var isDiskLoaded = false

        const val HIT_TTL_MS = 30L * 24L * 60L * 60L * 1000L // 30 days
        private const val MISS_TTL_MS = 24L * 60L * 60L * 1000L // retry missed items after 24h
    }

    fun stableKeyFor(video: VideoItem): String {
        val path = video.filePath?.takeIf { it.isNotBlank() } ?: video.uri.toString()
        return "${video.id}|$path"
    }

    fun titleYearKeyFor(video: VideoItem): String? {
        val parsed = MovieDetectionEngine.parseMovieFilename(video.displayName.ifBlank { video.title })
        val normalized = parsed.title
            .lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9]+"""), "_")
            .trim('_')
        if (normalized.length < 2) return null
        val yearPart = parsed.year?.toString().orEmpty()
        return if (yearPart.isNotEmpty()) "ty:${normalized}_$yearPart" else "ty:$normalized"
    }

    private fun isEntryFresh(entry: CachedMovieEntry, nowMs: Long = System.currentTimeMillis()): Boolean {
        return when (entry) {
            is CachedMovieEntry.Hit -> {
                val r = entry.record
                if (r.isManualMatch) {
                    true
                } else {
                    r.matcherVersion >= TmdbMetadataRepository.CURRENT_MATCHER_VERSION &&
                        (nowMs - r.fetchedAtMs) < HIT_TTL_MS
                }
            }
            is CachedMovieEntry.Miss -> (nowMs - entry.fetchedAtMs) < MISS_TTL_MS
        }
    }

    private fun ensureMemoryLoadedSync() {
        if (isDiskLoaded) return
        synchronized(memoryLock) {
            if (isDiskLoaded) return
            val root = readRootLocked()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val obj = root.optJSONObject(k) ?: continue
                parseEntryJson(obj)?.let { entry ->
                    memoryCache.put(k, entry)
                }
            }
            isDiskLoaded = true
        }
    }

    suspend fun warmUp() = withContext(Dispatchers.IO) {
        ensureMemoryLoadedSync()
    }

    /**
     * Synchronous cache-first lookup (0ms from in-memory [LruCache] once hydrated) for instant Compose render.
     * Returns only fresh (non-expired, current matcher version) entries.
     */
    fun getCachedFreshSync(video: VideoItem): CachedMovieEntry? {
        ensureMemoryLoadedSync()
        val nowMs = System.currentTimeMillis()
        val primaryKey = stableKeyFor(video)
        synchronized(memoryLock) {
            memoryCache.get(primaryKey)?.let { entry ->
                return if (isEntryFresh(entry, nowMs)) entry else null
            }
            val tyKey = titleYearKeyFor(video)
            if (tyKey != null) {
                memoryCache.get(tyKey)?.let { entry ->
                    // Secondary title_year key only returns enriched movie hits (never negative misses).
                    if (entry is CachedMovieEntry.Hit && isEntryFresh(entry, nowMs)) {
                        return entry
                    }
                }
            }
        }
        return null
    }

    /**
     * Returns any cached hit (even if expired/older matcher version) so UI can stay populated offline
     * or during background refresh without flashing a loading state.
     */
    fun getAnyCachedHitSync(video: VideoItem): MovieMetadataRecord? {
        ensureMemoryLoadedSync()
        val primaryKey = stableKeyFor(video)
        synchronized(memoryLock) {
            (memoryCache.get(primaryKey) as? CachedMovieEntry.Hit)?.record?.let { return it }
            val tyKey = titleYearKeyFor(video)
            if (tyKey != null) {
                (memoryCache.get(tyKey) as? CachedMovieEntry.Hit)?.record?.let { return it }
            }
        }
        return null
    }

    suspend fun getCached(video: VideoItem): CachedMovieEntry? = withContext(Dispatchers.IO) {
        ensureMemoryLoadedSync()
        val primaryKey = stableKeyFor(video)
        val tyKey = titleYearKeyFor(video)
        synchronized(memoryLock) {
            memoryCache.get(primaryKey)?.let { entry ->
                if (entry is CachedMovieEntry.Miss) {
                    if ((System.currentTimeMillis() - entry.fetchedAtMs) < MISS_TTL_MS) {
                        return@withContext entry
                    }
                } else {
                    return@withContext entry
                }
            }
            if (tyKey != null) {
                val tyEntry = memoryCache.get(tyKey)
                if (tyEntry is CachedMovieEntry.Hit) {
                    return@withContext tyEntry
                }
            }
        }
        null
    }

    suspend fun putHit(video: VideoItem, record: MovieMetadataRecord) = withContext(Dispatchers.IO) {
        val primaryKey = stableKeyFor(video)
        // Store manual overrides strictly under the file's primary key to avoid cross-contaminating other files.
        val tyKey = if (!record.isManualMatch) titleYearKeyFor(video) else null
        val entry = CachedMovieEntry.Hit(record)
        ensureMemoryLoadedSync()
        synchronized(memoryLock) {
            memoryCache.put(primaryKey, entry)
            if (tyKey != null) {
                memoryCache.put(tyKey, entry)
            }
        }
        fileMutex.withLock {
            val root = readRootLocked()
            val json = recordToJson(record)
            root.put(primaryKey, json)
            if (tyKey != null) {
                root.put(tyKey, JSONObject(json.toString()))
            }
            writeRootLocked(root)
        }
    }

    suspend fun putMiss(video: VideoItem, reason: String) = withContext(Dispatchers.IO) {
        val primaryKey = stableKeyFor(video)
        val nowMs = System.currentTimeMillis()
        val entry = CachedMovieEntry.Miss(reason, nowMs)
        ensureMemoryLoadedSync()
        synchronized(memoryLock) {
            memoryCache.put(primaryKey, entry)
        }
        fileMutex.withLock {
            val root = readRootLocked()
            val missObj = JSONObject().apply {
                put("isMiss", true)
                put("reason", reason)
                put("fetchedAtMs", nowMs)
            }
            root.put(primaryKey, missObj)
            writeRootLocked(root)
        }
    }

    suspend fun removeEntry(video: VideoItem) = withContext(Dispatchers.IO) {
        val primaryKey = stableKeyFor(video)
        ensureMemoryLoadedSync()
        synchronized(memoryLock) {
            memoryCache.remove(primaryKey)
        }
        fileMutex.withLock {
            val root = readRootLocked()
            root.remove(primaryKey)
            writeRootLocked(root)
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        synchronized(memoryLock) {
            memoryCache.evictAll()
            isDiskLoaded = true
        }
        fileMutex.withLock {
            runCatching { cacheFile.delete() }
        }
    }

    private fun parseEntryJson(obj: JSONObject): CachedMovieEntry? {
        return if (obj.optBoolean("isMiss", false)) {
            val ts = obj.optLong("fetchedAtMs", 0L)
            CachedMovieEntry.Miss(obj.optString("reason", "No confident match"), ts)
        } else {
            parseRecordJson(obj)?.let { CachedMovieEntry.Hit(it) }
        }
    }

    private fun readRootLocked(): JSONObject {
        val file = cacheFile
        if (!file.exists()) return JSONObject()
        return runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())
    }

    private fun writeRootLocked(root: JSONObject) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            cacheFile.writeText(root.toString())
        }
    }

    private fun recordToJson(r: MovieMetadataRecord): JSONObject {
        return JSONObject().apply {
            put("isMiss", false)
            put("tmdbId", r.tmdbId)
            put("title", r.title)
            put("originalTitle", r.originalTitle)
            if (r.releaseYear != null) put("releaseYear", r.releaseYear)
            put("rating", r.rating)
            put("runtimeMinutes", r.runtimeMinutes)
            put("genres", JSONArray(r.genres))
            if (!r.certification.isNullOrBlank()) put("certification", r.certification)
            put("overview", r.overview)
            if (!r.posterUrl.isNullOrBlank()) put("posterUrl", r.posterUrl)
            if (!r.backdropUrl.isNullOrBlank()) put("backdropUrl", r.backdropUrl)
            if (!r.director.isNullOrBlank()) put("director", r.director)
            put("fetchedAtMs", r.fetchedAtMs)
            if (r.originalLanguage.isNotBlank()) put("originalLanguage", r.originalLanguage)
            put("matcherVersion", r.matcherVersion)
            put("isManualMatch", r.isManualMatch)
            val castArr = JSONArray()
            r.cast.forEach { member ->
                castArr.put(
                    JSONObject().apply {
                        put("id", member.id)
                        put("name", member.name)
                        put("role", member.role)
                        if (!member.profileUrl.isNullOrBlank()) put("profileUrl", member.profileUrl)
                    }
                )
            }
            put("cast", castArr)
        }
    }

    private fun parseRecordJson(obj: JSONObject): MovieMetadataRecord? {
        val id = obj.optInt("tmdbId", 0)
        val title = obj.optString("title", "")
        if (id <= 0 || title.isBlank()) return null

        val genresArr = obj.optJSONArray("genres") ?: JSONArray()
        val genres = buildList {
            for (i in 0 until genresArr.length()) {
                val g = genresArr.optString(i, "")
                if (g.isNotBlank()) add(g)
            }
        }
        val castArr = obj.optJSONArray("cast") ?: JSONArray()
        val cast = buildList {
            for (i in 0 until castArr.length()) {
                val c = castArr.optJSONObject(i) ?: continue
                val name = c.optString("name", "")
                if (name.isBlank()) continue
                add(
                    MovieCastMember(
                        id = c.optInt("id", i),
                        name = name,
                        role = c.optString("role", ""),
                        profileUrl = c.optString("profileUrl").takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        return MovieMetadataRecord(
            tmdbId = id,
            title = title,
            originalTitle = obj.optString("originalTitle", title),
            releaseYear = if (obj.has("releaseYear")) obj.optInt("releaseYear").takeIf { it > 1880 } else null,
            rating = obj.optDouble("rating", 0.0),
            runtimeMinutes = obj.optInt("runtimeMinutes", 0),
            genres = genres,
            certification = obj.optString("certification").takeIf { it.isNotBlank() },
            overview = obj.optString("overview", ""),
            posterUrl = obj.optString("posterUrl").takeIf { it.isNotBlank() },
            backdropUrl = obj.optString("backdropUrl").takeIf { it.isNotBlank() },
            director = obj.optString("director").takeIf { it.isNotBlank() },
            cast = cast,
            fetchedAtMs = obj.optLong("fetchedAtMs", System.currentTimeMillis()),
            originalLanguage = obj.optString("originalLanguage", ""),
            matcherVersion = obj.optInt("matcherVersion", 0),
            isManualMatch = obj.optBoolean("isManualMatch", false)
        )
    }
}

sealed class CachedMovieEntry {
    data class Hit(val record: MovieMetadataRecord) : CachedMovieEntry()
    data class Miss(val reason: String, val fetchedAtMs: Long = System.currentTimeMillis()) : CachedMovieEntry()
}

/**
 * Lightweight, R8-safe TMDb API v3 repository backed by `HttpURLConnection` and offline-first caching.
 */
class TmdbMetadataRepository(private val context: Context) {
    private val cacheStore = MovieMetadataCacheStore(context.applicationContext)

    companion object {
        private const val TAG = "TmdbMetadata"
        private const val API_BASE = "https://api.themoviedb.org/3"
        private const val IMG_POSTER_BASE = "https://image.tmdb.org/t/p/w500"
        private const val IMG_BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280"
        private const val IMG_PROFILE_BASE = "https://image.tmdb.org/t/p/w185"
        private const val PLACEHOLDER_KEY = "TMDB_API_KEY_DEFAULT_VALUE"
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000
        private const val MIN_CONFIDENCE_SCORE = 0.55
        const val CURRENT_MATCHER_VERSION = 2

        @Volatile
        private var lastLoggedKeyStatus: String? = null

        private fun logKeyPresenceOnce(source: String, present: Boolean, length: Int) {
            val status = "source=$source present=$present length=$length"
            if (lastLoggedKeyStatus != status) {
                lastLoggedKeyStatus = status
                if (present) {
                    Log.d(TAG, "TMDB_API_KEY check: $status")
                } else {
                    Log.w(TAG, "TMDB_API_KEY check: $status")
                }
            }
        }

        private fun sanitizeApiKey(raw: String): String {
            return raw.trim().removeSurrounding("\"").trim()
        }

        private fun isUsableApiKey(candidate: String): Boolean {
            return candidate.isNotEmpty() && !candidate.equals(PLACEHOLDER_KEY, ignoreCase = true)
        }

        fun hasBuiltInApiKey(): Boolean {
            val builtIn = sanitizeApiKey(runCatching { BuildConfig.TMDB_API_KEY }.getOrDefault(""))
            return isUsableApiKey(builtIn)
        }

        fun resolveApiKey(customKey: String): String {
            val builtIn = sanitizeApiKey(runCatching { BuildConfig.TMDB_API_KEY }.getOrDefault(""))
            if (isUsableApiKey(builtIn)) {
                logKeyPresenceOnce(source = "build_config", present = true, length = builtIn.length)
                return builtIn
            }
            val custom = sanitizeApiKey(customKey)
            if (isUsableApiKey(custom)) {
                logKeyPresenceOnce(source = "custom_settings", present = true, length = custom.length)
                return custom
            }
            logKeyPresenceOnce(source = "none", present = false, length = 0)
            return ""
        }
    }

    fun getCachedFreshSync(video: VideoItem): CachedMovieEntry? = cacheStore.getCachedFreshSync(video)

    fun getAnyCachedHitSync(video: VideoItem): MovieMetadataRecord? = cacheStore.getAnyCachedHitSync(video)

    suspend fun loadOrFetchMovieMetadata(
        video: VideoItem,
        settings: AppSettingsState,
        forceRefresh: Boolean = false
    ): MovieMetadataLoadState = withContext(Dispatchers.IO) {
        var staleCachedRecord: MovieMetadataRecord? = null
        if (!forceRefresh) {
            when (val cached = cacheStore.getCached(video)) {
                is CachedMovieEntry.Hit -> {
                    val isFreshMatcher = cached.record.isManualMatch ||
                        (cached.record.matcherVersion >= CURRENT_MATCHER_VERSION &&
                            (System.currentTimeMillis() - cached.record.fetchedAtMs) < MovieMetadataCacheStore.HIT_TTL_MS)
                    if (isFreshMatcher) {
                        return@withContext MovieMetadataLoadState.Enriched(
                            record = cached.record,
                            fromCache = true
                        )
                    } else {
                        staleCachedRecord = cached.record
                    }
                }
                is CachedMovieEntry.Miss -> return@withContext MovieMetadataLoadState.Fallback(
                    reason = cached.reason,
                    isMissingApiKey = false
                )
                null -> Unit
            }
        }

        val apiKey = resolveApiKey(settings.customTmdbApiKey)
        if (apiKey.isBlank()) {
            if (staleCachedRecord != null) {
                return@withContext MovieMetadataLoadState.Enriched(staleCachedRecord, fromCache = true)
            }
            return@withContext MovieMetadataLoadState.Fallback(
                reason = "Add a TMDb API key in AI Studio Secrets or Settings to fetch posters, cast & ratings",
                isMissingApiKey = true
            )
        }

        val parsed = MovieDetectionEngine.parseMovieFilename(video.displayName.ifBlank { video.title })
        if (parsed.title.isBlank()) {
            return@withContext MovieMetadataLoadState.Fallback("Could not parse a movie title from filename")
        }

        val primaryCandidates = runCatching { searchMovies(parsed.title, parsed.year, apiKey) }
            .getOrElse { err ->
                Log.w(TAG, "TMDb search failed for \"${parsed.title}\": ${err.javaClass.simpleName}: ${err.message}")
                if (staleCachedRecord != null) {
                    return@withContext MovieMetadataLoadState.Enriched(staleCachedRecord, fromCache = true)
                }
                return@withContext MovieMetadataLoadState.Fallback(
                    reason = "Offline or TMDb unavailable — showing local media info"
                )
            }

        val bestPrimaryTitleConf = primaryCandidates.maxOfOrNull {
            MovieDetectionEngine.computeTitleConfidence(parsed.title, parsed.year, it.title, it.releaseYear, it.originalTitle)
        } ?: 0.0

        val candidates = if (parsed.year != null && (primaryCandidates.isEmpty() || bestPrimaryTitleConf < 0.78)) {
            val yearless = runCatching { searchMovies(parsed.title, null, apiKey) }.getOrDefault(emptyList())
            (primaryCandidates + yearless).distinctBy { it.tmdbId }
        } else {
            primaryCandidates
        }

        if (candidates.isEmpty()) {
            if (staleCachedRecord != null) {
                return@withContext MovieMetadataLoadState.Enriched(staleCachedRecord, fromCache = true)
            }
            cacheStore.putMiss(video, "No matching movie found for \"${parsed.title}\"")
            return@withContext MovieMetadataLoadState.Fallback("No TMDb match found for \"${parsed.title}\"")
        }

        pickAndFetchBestCandidate(video, parsed, candidates, apiKey, staleCachedRecord)
    }

    private suspend fun pickAndFetchBestCandidate(
        video: VideoItem,
        parsed: ParsedMovieQuery,
        candidates: List<TmdbSearchCandidate>,
        apiKey: String,
        fallbackRecord: MovieMetadataRecord? = null
    ): MovieMetadataLoadState {
        val prelimRanked = candidates.map { c ->
            val titleConf = MovieDetectionEngine.computeTitleConfidence(
                queryTitle = parsed.title,
                queryYear = parsed.year,
                candidateTitle = c.title,
                candidateYear = c.releaseYear,
                candidateOriginalTitle = c.originalTitle
            )
            val prelimScore = MovieDetectionEngine.scoreCandidateForRanking(
                parsed = parsed,
                candidate = c
            )
            Triple(c, titleConf, prelimScore)
        }.sortedByDescending { it.third }

        val topPrelim = prelimRanked.firstOrNull()
            ?: return MovieMetadataLoadState.Fallback("No matching movie found")

        if (topPrelim.second < MIN_CONFIDENCE_SCORE) {
            cacheStore.putMiss(video, "Low-confidence match skipped — tap edit to match manually")
            return MovieMetadataLoadState.Fallback("Low-confidence match skipped — tap edit to match manually")
        }

        // Disambiguate close candidates using actual TMDb runtime vs video.durationMs.
        val needsRuntimeCheck = video.durationMs > 60_000L && prelimRanked.size > 1 &&
            (prelimRanked[0].third - prelimRanked[1].third) < 0.75

        if (needsRuntimeCheck) {
            val shortlist = prelimRanked
                .filter { it.second >= MIN_CONFIDENCE_SCORE }
                .take(5)

            var bestRecord: MovieMetadataRecord? = null
            var bestFinalScore = Double.NEGATIVE_INFINITY
            var bestCandidate: TmdbSearchCandidate? = null

            for ((cand, _, _) in shortlist) {
                val details = runCatching {
                    fetchMovieDetails(
                        tmdbId = cand.tmdbId,
                        apiKey = apiKey,
                        matcherVersion = CURRENT_MATCHER_VERSION,
                        isManualMatch = false
                    )
                }.getOrNull() ?: continue

                val enrichedCand = cand.copy(
                    originalLanguage = details.originalLanguage.ifBlank { cand.originalLanguage },
                    originalTitle = details.originalTitle.ifBlank { cand.originalTitle }
                )
                val finalScore = MovieDetectionEngine.scoreCandidateForRanking(
                    parsed = parsed,
                    candidate = enrichedCand,
                    videoDurationMs = video.durationMs,
                    candidateRuntimeMinutes = details.runtimeMinutes
                )
                Log.i(
                    TAG,
                    "Candidate id=${cand.tmdbId} \"${cand.title}\" (${cand.releaseYear}, lang=${enrichedCand.originalLanguage}, rt=${details.runtimeMinutes}m vs ${video.durationMs / 60_000L}m) score=${"%.3f".format(Locale.US, finalScore)}"
                )
                if (finalScore > bestFinalScore) {
                    bestFinalScore = finalScore
                    bestRecord = details
                    bestCandidate = enrichedCand
                }
            }

            if (bestRecord != null && bestCandidate != null) {
                Log.i(
                    TAG,
                    "Selected match for videoId=${video.id} query=\"${parsed.title}\" (${parsed.year}) hints=${parsed.languageHints} indian=${parsed.hasIndianRegionHint} -> id=${bestRecord.tmdbId} \"${bestRecord.title}\" (${bestRecord.releaseYear}, lang=${bestRecord.originalLanguage}, rt=${bestRecord.runtimeMinutes}m)"
                )
                cacheStore.putHit(video, bestRecord)
                return MovieMetadataLoadState.Enriched(record = bestRecord, fromCache = false)
            }
        }

        val fetched = fetchAndCacheMovieById(video, topPrelim.first.tmdbId, apiKey, isManualMatch = false)
        if (fetched is MovieMetadataLoadState.Fallback && fallbackRecord != null) {
            return MovieMetadataLoadState.Enriched(fallbackRecord, fromCache = true)
        }
        return fetched
    }

    suspend fun fetchAndCacheMovieById(
        video: VideoItem,
        tmdbId: Int,
        apiKey: String,
        isManualMatch: Boolean = true
    ): MovieMetadataLoadState = withContext(Dispatchers.IO) {
        val record = runCatching {
            fetchMovieDetails(
                tmdbId = tmdbId,
                apiKey = apiKey,
                matcherVersion = CURRENT_MATCHER_VERSION,
                isManualMatch = isManualMatch
            )
        }.getOrElse { err ->
            Log.w(TAG, "TMDb details fetch failed for id=$tmdbId: ${err.javaClass.simpleName}: ${err.message}")
            return@withContext MovieMetadataLoadState.Fallback("Could not load movie details right now")
        }
        cacheStore.putHit(video, record)
        MovieMetadataLoadState.Enriched(record = record, fromCache = false)
    }

    suspend fun fetchMovieCandidateById(
        tmdbId: Int,
        apiKey: String
    ): TmdbSearchCandidate = withContext(Dispatchers.IO) {
        val url = "$API_BASE/movie/$tmdbId?api_key=$apiKey&language=en-US"
        val obj = httpGetJson(url)
        val id = obj.optInt("id", 0)
        val title = obj.optString("title", "").ifBlank { obj.optString("original_title", "") }
        if (id <= 0 || title.isBlank()) {
            throw IllegalStateException("Movie ID $tmdbId not found")
        }
        val releaseDate = obj.optString("release_date", "")
        val relYear = releaseDate.take(4).toIntOrNull()?.takeIf { it in 1880..2040 }
        val posterPath = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
        val backdropPath = obj.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
        TmdbSearchCandidate(
            tmdbId = id,
            title = title,
            originalTitle = obj.optString("original_title", title),
            releaseYear = relYear,
            rating = obj.optDouble("vote_average", 0.0),
            overview = obj.optString("overview", ""),
            posterUrl = posterPath?.let { "$IMG_POSTER_BASE$it" },
            backdropUrl = backdropPath?.let { "$IMG_BACKDROP_BASE$it" },
            originalLanguage = obj.optString("original_language", ""),
            popularity = obj.optDouble("popularity", 0.0),
            voteCount = obj.optInt("vote_count", 0)
        )
    }

    suspend fun searchMovies(
        query: String,
        year: Int?,
        apiKey: String
    ): List<TmdbSearchCandidate> = withContext(Dispatchers.IO) {
        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val yearParam = if (year != null && year in 1900..2035) "&year=$year" else ""
        val url = "$API_BASE/search/movie?api_key=$apiKey&query=$encodedQuery$yearParam&include_adult=false&language=en-US"
        val json = httpGetJson(url)
        val results = json.optJSONArray("results") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until minOf(results.length(), 20)) {
                val obj = results.optJSONObject(i) ?: continue
                val id = obj.optInt("id", 0)
                val title = obj.optString("title", "").ifBlank { obj.optString("original_title", "") }
                if (id <= 0 || title.isBlank()) continue
                val originalTitle = obj.optString("original_title", title).ifBlank { title }
                val releaseDate = obj.optString("release_date", "")
                val relYear = releaseDate.take(4).toIntOrNull()?.takeIf { it in 1880..2040 }
                val posterPath = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                val backdropPath = obj.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
                add(
                    TmdbSearchCandidate(
                        tmdbId = id,
                        title = title,
                        originalTitle = originalTitle,
                        releaseYear = relYear,
                        rating = obj.optDouble("vote_average", 0.0),
                        overview = obj.optString("overview", ""),
                        posterUrl = posterPath?.let { "$IMG_POSTER_BASE$it" },
                        backdropUrl = backdropPath?.let { "$IMG_BACKDROP_BASE$it" },
                        originalLanguage = obj.optString("original_language", ""),
                        popularity = obj.optDouble("popularity", 0.0),
                        voteCount = obj.optInt("vote_count", 0)
                    )
                )
            }
        }
    }

    private fun fetchMovieDetails(
        tmdbId: Int,
        apiKey: String,
        matcherVersion: Int = CURRENT_MATCHER_VERSION,
        isManualMatch: Boolean = false
    ): MovieMetadataRecord {
        val url = "$API_BASE/movie/$tmdbId?api_key=$apiKey&append_to_response=credits,release_dates&language=en-US"
        val obj = httpGetJson(url)

        val title = obj.optString("title", "").ifBlank { obj.optString("original_title", "Movie") }
        val originalTitle = obj.optString("original_title", title)
        val originalLanguage = obj.optString("original_language", "")
        val releaseDate = obj.optString("release_date", "")
        val relYear = releaseDate.take(4).toIntOrNull()?.takeIf { it in 1880..2040 }
        val rating = obj.optDouble("vote_average", 0.0)
        val runtime = obj.optInt("runtime", 0)
        val overview = obj.optString("overview", "")
        val posterPath = obj.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
        val backdropPath = obj.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }

        val genresArr = obj.optJSONArray("genres") ?: JSONArray()
        val genres = buildList {
            for (i in 0 until genresArr.length()) {
                val g = genresArr.optJSONObject(i)?.optString("name", "").orEmpty()
                if (g.isNotBlank()) add(g)
            }
        }

        // Certification (prefer US, fallback to first non-empty theatrical/digital cert)
        val certification = extractCertification(obj.optJSONObject("release_dates"))

        val creditsObj = obj.optJSONObject("credits")
        val crewArr = creditsObj?.optJSONArray("crew") ?: JSONArray()
        var director: String? = null
        for (i in 0 until crewArr.length()) {
            val member = crewArr.optJSONObject(i) ?: continue
            if (member.optString("job", "").equals("Director", ignoreCase = true)) {
                director = member.optString("name").takeIf { it.isNotBlank() }
                break
            }
        }

        val castArr = creditsObj?.optJSONArray("cast") ?: JSONArray()
        val cast = buildList {
            for (i in 0 until minOf(castArr.length(), 16)) {
                val c = castArr.optJSONObject(i) ?: continue
                val name = c.optString("name", "")
                if (name.isBlank()) continue
                val profilePath = c.optString("profile_path").takeIf { it.isNotBlank() && it != "null" }
                add(
                    MovieCastMember(
                        id = c.optInt("id", i),
                        name = name,
                        role = c.optString("character", ""),
                        profileUrl = profilePath?.let { "$IMG_PROFILE_BASE$it" }
                    )
                )
            }
        }

        return MovieMetadataRecord(
            tmdbId = tmdbId,
            title = title,
            originalTitle = originalTitle,
            releaseYear = relYear,
            rating = rating,
            runtimeMinutes = runtime,
            genres = genres,
            certification = certification,
            overview = overview,
            posterUrl = posterPath?.let { "$IMG_POSTER_BASE$it" },
            backdropUrl = backdropPath?.let { "$IMG_BACKDROP_BASE$it" },
            director = director,
            cast = cast,
            originalLanguage = originalLanguage,
            matcherVersion = matcherVersion,
            isManualMatch = isManualMatch
        )
    }

    private fun extractCertification(releaseDatesObj: JSONObject?): String? {
        val results = releaseDatesObj?.optJSONArray("results") ?: return null
        var fallbackCert: String? = null
        for (i in 0 until results.length()) {
            val countryObj = results.optJSONObject(i) ?: continue
            val iso = countryObj.optString("iso_3166_1", "")
            val dates = countryObj.optJSONArray("release_dates") ?: continue
            for (j in 0 until dates.length()) {
                val cert = dates.optJSONObject(j)?.optString("certification", "")?.trim().orEmpty()
                if (cert.isNotBlank()) {
                    if (iso.equals("US", ignoreCase = true)) return cert
                    if (fallbackCert == null) fallbackCert = cert
                }
            }
        }
        return fallbackCert
    }

    private fun httpGetJson(urlString: String): JSONObject {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("TMDb HTTP $code")
            }
            JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun clearCacheForVideo(video: VideoItem) {
        cacheStore.removeEntry(video)
    }

    suspend fun clearAllCache() {
        cacheStore.clearAll()
    }
}
