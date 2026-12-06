package com.istiak.auraplayer

import java.util.Locale

private val EPISODE_REGEX = Regex(
    """(.*?)[.\s_-]+(?:S(\d{1,2})[\s._-]*E(\d{1,3})|Episode[\s._-]*(\d{1,3})|EP?(\d{1,3}))(?:\b|[.\s_-]|$)""",
    setOf(RegexOption.IGNORE_CASE)
)

private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}]+""")
private val MULTI_SPACE_REGEX = Regex("""\s+""")

enum class VideoWatchStatus {
    COMPLETED,
    IN_PROGRESS,
    UNWATCHED
}

data class VideoWatchState(
    val savedPositionMs: Long,
    val durationMs: Long,
    val safeRatio: Float,
    val remainingMs: Long,
    val status: VideoWatchStatus
) {
    val isWatched: Boolean
        get() = status == VideoWatchStatus.COMPLETED
}

/**
 * Computes crash-safe watch state for any video across standard lists, grids, and Series episode sheets:
 * - Completed (`isWatched == true`): ONLY when `>= 95%` finished (or final 15s of a long video) or `Player.STATE_ENDED`
 * - In Progress: `safeRatio >= 0.05f` and not completed
 * - Unwatched: `< 0.05f` and not completed
 */
fun computeVideoWatchState(
    video: VideoItem,
    playbackProgress: PlaybackProgressSnapshot,
    settings: AppSettingsState
): VideoWatchState {
    val legacyPosMs = settings.playbackPositionsMs[video.id] ?: 0L
    val entry = playbackProgress.findProgress(video)
    val savedPosMs = (entry?.savedPositionMs ?: legacyPosMs).coerceAtLeast(0L)
    val effectiveDurationMs = ((entry?.totalDurationMs ?: 0L).takeIf { it > 0L } ?: video.durationMs)
        .coerceAtLeast(0L)
    val safeRatio = if (effectiveDurationMs > 0L && savedPosMs > 0L) {
        (savedPosMs.toFloat() / effectiveDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val remainingMs = (effectiveDurationMs - savedPosMs).coerceAtLeast(0L)
    val reachedWatchedThreshold = isVideoPositionWatched(savedPosMs, effectiveDurationMs)
    val isWatched = if (entry != null) {
        (entry.isWatched && (effectiveDurationMs <= 0L || reachedWatchedThreshold)) || reachedWatchedThreshold
    } else {
        reachedWatchedThreshold
    }

    val status = when {
        isWatched -> VideoWatchStatus.COMPLETED
        safeRatio >= 0.05f -> VideoWatchStatus.IN_PROGRESS
        else -> VideoWatchStatus.UNWATCHED
    }

    return VideoWatchState(
        savedPositionMs = savedPosMs,
        durationMs = effectiveDurationMs,
        safeRatio = safeRatio,
        remainingMs = remainingMs,
        status = status
    )
}

data class ParsedEpisodeMetadata(
    val seriesKey: String,
    val seriesTitle: String,
    val seasonNumber: Int,
    val episodeNumber: Int
) {
    val episodeCode: String
        get() = String.format(Locale.US, "S%02dE%02d", seasonNumber.coerceAtLeast(1), episodeNumber.coerceAtLeast(1))
}

data class SeriesEpisode(
    val video: VideoItem,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val episodeCode: String,
    val watchState: VideoWatchState
)

data class SeriesGroup(
    val seriesKey: String,
    val title: String,
    val episodes: List<SeriesEpisode>,
    val watchedCount: Int,
    val seasonsCount: Int,
    val singleSeasonNumber: Int?,
    val resumeEpisode: SeriesEpisode,
    val hasInProgressEpisode: Boolean
) {
    val totalEpisodes: Int get() = episodes.size

    val overallProgressFraction: Float
        get() = if (totalEpisodes <= 0) 0f
        else (watchedCount.toFloat() / totalEpisodes.toFloat()).coerceIn(0f, 1f)

    val subtitleLabel: String
        get() = if (seasonsCount <= 1) {
            val sNum = (singleSeasonNumber ?: 1).coerceAtLeast(1)
            String.format(Locale.US, "Season %02d • %d Episodes", sNum, totalEpisodes)
        } else {
            "$seasonsCount Seasons • $totalEpisodes Episodes"
        }

    val watchedSummaryLabel: String
        get() = "$watchedCount/$totalEpisodes watched"

    val coverVideo: VideoItem
        get() = resumeEpisode.video

    val orderedPlaylist: List<VideoItem>
        get() = episodes.map { it.video }
}

sealed interface LibraryDisplayEntry {
    val stableKey: String

    data class Series(val group: SeriesGroup) : LibraryDisplayEntry {
        override val stableKey: String = "series_${group.seriesKey}"
    }

    data class StandaloneVideo(val video: VideoItem) : LibraryDisplayEntry {
        override val stableKey: String = "video_${video.id}"
    }
}

data class GroupedLibraryResult(
    val entries: List<LibraryDisplayEntry>,
    val detectedSeriesCount: Int
)

/**
 * Safely parses episodic metadata from a video's filename/title using [runCatching] so malformed or
 * exotic filenames can never throw an exception.
 */
fun parseEpisodeMetadataSafe(video: VideoItem): ParsedEpisodeMetadata? {
    return runCatching {
        val rawCandidate = video.displayName
            .ifBlank { video.title }
            .substringBeforeLast('.')
            .trim()
            .take(240)
        if (rawCandidate.isBlank()) return@runCatching null

        val match = EPISODE_REGEX.find(rawCandidate) ?: return@runCatching null
        val rawTitle = match.groupValues.getOrNull(1).orEmpty()
        val cleanTitle = rawTitle
            .replace('.', ' ')
            .replace('_', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim { it.isWhitespace() || it == '-' || it == ':' || it == '|' }

        if (cleanTitle.length < 2 || !cleanTitle.any { it.isLetter() }) {
            return@runCatching null
        }

        val seasonStr = match.groupValues.getOrNull(2).orEmpty()
        val epFromSeasonMatch = match.groupValues.getOrNull(3).orEmpty()
        val epFromWordMatch = match.groupValues.getOrNull(4).orEmpty()
        val epFromShortMatch = match.groupValues.getOrNull(5).orEmpty()

        val seasonNumber = (seasonStr.toIntOrNull() ?: 1).coerceIn(1, 99)
        val episodeNumber = (
            epFromSeasonMatch.toIntOrNull()
                ?: epFromWordMatch.toIntOrNull()
                ?: epFromShortMatch.toIntOrNull()
            )?.takeIf { it in 1..999 } ?: return@runCatching null

        val normalizedKey = cleanTitle
            .lowercase(Locale.US)
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        if (normalizedKey.isBlank()) return@runCatching null

        ParsedEpisodeMetadata(
            seriesKey = normalizedKey,
            seriesTitle = cleanTitle,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber
        )
    }.getOrNull()
}

/**
 * Groups 2+ detected episodes sharing a normalized series title into [SeriesGroup] cards while
 * preserving standalone videos in their original order.
 * Also reports [GroupedLibraryResult.detectedSeriesCount] even when [groupingEnabled] is false so the
 * Library/Folder UI can expose the "Group Series" toggle chip cleanly.
 */
fun buildGroupedLibraryEntries(
    videos: List<VideoItem>,
    groupingEnabled: Boolean,
    playbackProgress: PlaybackProgressSnapshot,
    settings: AppSettingsState
): GroupedLibraryResult {
    if (videos.isEmpty()) {
        return GroupedLibraryResult(entries = emptyList(), detectedSeriesCount = 0)
    }

    val parsedByVideoId = LinkedHashMap<Long, ParsedEpisodeMetadata>(videos.size)
    val buckets = LinkedHashMap<String, MutableList<Pair<VideoItem, ParsedEpisodeMetadata>>>()

    videos.forEach { video ->
        val parsed = parseEpisodeMetadataSafe(video)
        if (parsed != null) {
            parsedByVideoId[video.id] = parsed
            buckets.getOrPut(parsed.seriesKey) { mutableListOf() }.add(video to parsed)
        }
    }

    val validSeriesKeys = buckets.filterValues { it.size >= 2 }.keys
    val detectedSeriesCount = validSeriesKeys.size

    if (!groupingEnabled || detectedSeriesCount == 0) {
        return GroupedLibraryResult(
            entries = videos.map { LibraryDisplayEntry.StandaloneVideo(it) },
            detectedSeriesCount = detectedSeriesCount
        )
    }

    val seriesGroupsByKey = HashMap<String, SeriesGroup>(detectedSeriesCount)
    validSeriesKeys.forEach { key ->
        val rawItems = buckets[key].orEmpty()
        val displayTitle = rawItems
            .map { it.second.seriesTitle }
            .firstOrNull { !it.contains('.') && !it.contains('_') }
            ?: rawItems.first().second.seriesTitle

        val sortedEpisodes = rawItems
            .map { (video, meta) ->
                SeriesEpisode(
                    video = video,
                    seasonNumber = meta.seasonNumber,
                    episodeNumber = meta.episodeNumber,
                    episodeCode = meta.episodeCode,
                    watchState = computeVideoWatchState(video, playbackProgress, settings)
                )
            }
            .sortedWith(
                compareBy<SeriesEpisode>(
                    { it.seasonNumber },
                    { it.episodeNumber },
                    { it.video.displayName.lowercase(Locale.US) }
                )
            )

        val distinctSeasons = sortedEpisodes.map { it.seasonNumber }.distinct()
        val watchedCount = sortedEpisodes.count { it.watchState.status == VideoWatchStatus.COMPLETED }

        val inProgressCandidates = sortedEpisodes.filter { it.watchState.status == VideoWatchStatus.IN_PROGRESS }
        val resumeCandidate = if (inProgressCandidates.isNotEmpty()) {
            inProgressCandidates.maxByOrNull { ep ->
                playbackProgress.findProgress(ep.video)?.updatedAtMs ?: 0L
            } ?: inProgressCandidates.first()
        } else {
            sortedEpisodes.firstOrNull { it.watchState.status != VideoWatchStatus.COMPLETED }
                ?: sortedEpisodes.first()
        }

        seriesGroupsByKey[key] = SeriesGroup(
            seriesKey = key,
            title = displayTitle,
            episodes = sortedEpisodes,
            watchedCount = watchedCount,
            seasonsCount = distinctSeasons.size.coerceAtLeast(1),
            singleSeasonNumber = if (distinctSeasons.size == 1) distinctSeasons.first() else null,
            resumeEpisode = resumeCandidate,
            hasInProgressEpisode = inProgressCandidates.isNotEmpty() ||
                resumeCandidate.watchState.savedPositionMs > 5_000L
        )
    }

    val emittedSeriesKeys = HashSet<String>(detectedSeriesCount)
    val resultEntries = ArrayList<LibraryDisplayEntry>(videos.size)
    videos.forEach { video ->
        val parsed = parsedByVideoId[video.id]
        val key = parsed?.seriesKey
        if (key != null && key in seriesGroupsByKey) {
            if (emittedSeriesKeys.add(key)) {
                resultEntries.add(LibraryDisplayEntry.Series(seriesGroupsByKey.getValue(key)))
            }
        } else {
            resultEntries.add(LibraryDisplayEntry.StandaloneVideo(video))
        }
    }

    return GroupedLibraryResult(
        entries = resultEntries,
        detectedSeriesCount = detectedSeriesCount
    )
}
