package com.istiak.auraplayer

import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.istiak.auraplayer.ui.components.AuraLiquidBufferingRing
import com.istiak.auraplayer.ui.components.isAndroidTvMode
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val DetailRoyalBlue = Color(0xFF2563EB)
private val DetailSkyBlue = Color(0xFF4DA3FF)
private val DetailGoldStar = Color(0xFFF59E0B)

data class MovieDetailPlaybackParams(
    val preferredAudioLang: String? = null,
    val preferredSubtitleLang: String? = null,
    val disableSubtitles: Boolean = false
)

@Composable
fun MovieDetailScreen(
    video: VideoItem,
    playlist: List<VideoItem>,
    movieQueue: List<VideoItem> = listOf(video),
    initialIndex: Int = 0,
    settings: AppSettingsState,
    savedPositionMs: Long,
    isFavorite: Boolean,
    isWatched: Boolean,
    savedPositionMsFor: (VideoItem) -> Long = { savedPositionMs },
    isFavoriteFor: (VideoItem) -> Boolean = { isFavorite },
    isWatchedFor: (VideoItem) -> Boolean = { isWatched },
    onCurrentMovieChanged: (VideoItem) -> Unit = {},
    onPlayMovie: (VideoItem, List<VideoItem>, Boolean, MovieDetailPlaybackParams) -> Unit,
    onToggleFavorite: (VideoItem) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onToggleIgnoreMetadata: (VideoItem, Boolean) -> Unit,
    onOpenTechnicalInfo: (VideoItem) -> Unit,
    onShareVideo: (VideoItem) -> Unit,
    onMoveToVault: (VideoItem) -> Unit,
    onBack: () -> Unit,
    onShowCapsuleToast: (String) -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isTvMode = remember(context) { isAndroidTvMode(context) }
    val isInspectionMode = LocalInspectionMode.current
    val isReducedMotion = remember(context, isInspectionMode) {
        if (isInspectionMode) true
        else runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) <= 0f
        }.getOrDefault(false)
    }
    val repository = remember(context) { TmdbMetadataRepository(context.applicationContext) }
    val imageLoader = remember(context) { ThumbnailCacheManager.getSharedImageLoader(context) }
    val thumbRefreshGen by ThumbnailCacheManager.refreshGeneration.collectAsState()

    val effectiveQueue = remember(movieQueue) {
        if (movieQueue.isNotEmpty()) movieQueue else listOf(video)
    }
    val queueKey = remember(effectiveQueue) {
        effectiveQueue.joinToString(",") { it.id.toString() }
    }
    val safeInitialIndex = initialIndex.coerceIn(0, (effectiveQueue.size - 1).coerceAtLeast(0))
    val pagerState = key(queueKey) {
        rememberPagerState(
            initialPage = safeInitialIndex,
            pageCount = { effectiveQueue.size }
        )
    }

    // In-memory session caches strictly keyed by video.id so swiping back is instant and pages never cross-contaminate.
    val metadataCache = remember(queueKey) { mutableStateMapOf<Long, MovieMetadataLoadState>() }
    val mediaInfoCache = remember(queueKey) { mutableStateMapOf<Long, DetailedMediaInfo?>() }
    val forceRefreshTokens = remember(queueKey) { mutableStateMapOf<Long, Int>() }
    val selectedAudioByVideoId = remember(queueKey) { mutableStateMapOf<Long, String>() }
    val selectedSubtitleByVideoId = remember(queueKey) { mutableStateMapOf<Long, String>() }
    val metadataRequestGen = remember(queueKey) { mutableMapOf<Long, Int>() }
    val mediaInfoRequestGen = remember(queueKey) { mutableMapOf<Long, Int>() }

    // Capture the exact VideoItem when any dialog opens so fast pager changes can never target the wrong file.
    var editTargetVideo by remember(queueKey) { mutableStateOf<VideoItem?>(null) }
    var audioTargetVideo by remember(queueKey) { mutableStateOf<VideoItem?>(null) }
    var subtitleTargetVideo by remember(queueKey) { mutableStateOf<VideoItem?>(null) }
    var moreTargetVideo by remember(queueKey) { mutableStateOf<VideoItem?>(null) }

    val totalMovies = effectiveQueue.size
    val hasMultipleMovies = totalMovies > 1
    val anyDialogOpen = editTargetVideo != null || audioTargetVideo != null || subtitleTargetVideo != null || moreTargetVideo != null
    val density = LocalDensity.current
    val localThumbWidthPx = remember(density, isTvMode) {
        with(density) { (if (isTvMode) 206.dp else 122.dp).roundToPx() }
    }
    val localThumbHeightPx = remember(density, isTvMode) {
        with(density) { (if (isTvMode) 308.dp else 182.dp).roundToPx() }
    }

    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapPositionalThreshold = 0.35f
    )

    val tvDisplayIndex by remember(pagerState, totalMovies) {
        derivedStateOf {
            if (totalMovies > 0) (pagerState.settledPage + 1).coerceIn(1, totalMovies) else 0
        }
    }

    LaunchedEffect(pagerState, effectiveQueue, queueKey) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            effectiveQueue.getOrNull(page)?.let { settledVideo ->
                onCurrentMovieChanged(settledVideo)
            }
        }
    }

    val resolvedApiKey = remember(settings.customTmdbApiKey) {
        TmdbMetadataRepository.resolveApiKey(settings.customTmdbApiKey)
    }

    val tvKeyModifier = if (isTvMode && hasMultipleMovies && !anyDialogOpen) {
        Modifier.onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (keyEvent.nativeKeyEvent.keyCode) {
                android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                android.view.KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    val prev = (pagerState.targetPage - 1).coerceAtLeast(0)
                    if (prev != pagerState.targetPage) {
                        coroutineScope.launch { pagerState.animateScrollToPage(prev) }
                        true
                    } else false
                }
                android.view.KeyEvent.KEYCODE_MEDIA_NEXT,
                android.view.KeyEvent.KEYCODE_CHANNEL_UP -> {
                    val next = (pagerState.targetPage + 1).coerceAtMost(effectiveQueue.lastIndex)
                    if (next != pagerState.targetPage) {
                        coroutineScope.launch { pagerState.animateScrollToPage(next) }
                        true
                    } else false
                }
                else -> false
            }
        }
    } else {
        Modifier
    }

    val palette = LocalExtendedPalette.current
    val rootSurfaceColor = if (palette.isDark) Color(0xFF0A1124) else Color(0xFFF2F6FD)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(rootSurfaceColor)
    ) {
    HorizontalPager(
        state = pagerState,
        pageSpacing = 0.dp,
        userScrollEnabled = hasMultipleMovies && !isTvMode && !anyDialogOpen,
        beyondViewportPageCount = 1,
        flingBehavior = pagerFlingBehavior,
        key = { index -> effectiveQueue[index].id },
        modifier = Modifier
            .fillMaxSize()
            .background(rootSurfaceColor)
            .then(tvKeyModifier)
            .testTag("movie_detail_pager")
    ) { pageIndex ->
        val pageVideo = effectiveQueue[pageIndex]
        val pageVideoId = pageVideo.id
        val pageOffsetProvider: () -> Float = remember(pagerState, pageIndex) {
            {
                ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                    .coerceIn(-1f, 1f)
            }
        }
        key(pageVideoId) {
        val isIdleOnPage by remember(pagerState, pageIndex) {
            derivedStateOf { !pagerState.isScrollInProgress && pagerState.settledPage == pageIndex }
        }
        val pageIsIgnored = pageVideoId in settings.ignoredMetadataVideoIds
        val pageRefreshToken = forceRefreshTokens[pageVideoId] ?: 0
        val pageDetection = remember(pageVideoId, pageVideo, settings) { MovieDetectionEngine.evaluate(pageVideo, settings) }
        val pageParsedQuery = remember(pageVideoId, pageVideo.displayName, pageVideo.title) {
            MovieDetectionEngine.parseMovieFilename(pageVideo.displayName.ifBlank { pageVideo.title })
        }

        val syncCachedEntry = remember(
            pageVideoId,
            pageVideo.filePath,
            pageVideo.displayName,
            pageIsIgnored,
            pageDetection.isEligible,
            pageRefreshToken
        ) {
            if (pageIsIgnored || !pageDetection.isEligible || pageRefreshToken > 0) null
            else repository.getCachedFreshSync(pageVideo)
        }
        val staleCachedHit = remember(pageVideoId, pageVideo.filePath, pageVideo.displayName, pageIsIgnored, pageRefreshToken) {
            if (pageIsIgnored || pageRefreshToken > 0) null
            else repository.getAnyCachedHitSync(pageVideo)
        }

        LaunchedEffect(pageVideoId, pageVideo.uri, isIdleOnPage) {
            if (!isIdleOnPage) return@LaunchedEffect
            if (mediaInfoCache.containsKey(pageVideoId)) return@LaunchedEffect
            val reqId = (mediaInfoRequestGen[pageVideoId] ?: 0) + 1
            mediaInfoRequestGen[pageVideoId] = reqId
            val inspected = runCatching { inspectVideoMediaInfo(context, pageVideo) }.getOrNull()
            ensureActive()
            if (mediaInfoRequestGen[pageVideoId] == reqId) {
                mediaInfoCache[pageVideoId] = inspected
            }
        }

        LaunchedEffect(
            pageVideoId,
            isIdleOnPage,
            pageIsIgnored,
            settings.movieMetadataMode,
            settings.customTmdbApiKey,
            pageRefreshToken,
            syncCachedEntry
        ) {
            if (!isIdleOnPage) return@LaunchedEffect
            val reqId = (metadataRequestGen[pageVideoId] ?: 0) + 1
            metadataRequestGen[pageVideoId] = reqId
            if (pageIsIgnored) {
                metadataCache[pageVideoId] = MovieMetadataLoadState.Fallback("Metadata ignored for this file")
                return@LaunchedEffect
            }
            if (!pageDetection.isEligible && pageRefreshToken == 0) {
                metadataCache[pageVideoId] = MovieMetadataLoadState.Fallback(pageDetection.reason)
                return@LaunchedEffect
            }
            // Instant cache-first hit: skip any Loading state or TMDb API request completely.
            if (pageRefreshToken == 0 && syncCachedEntry != null) {
                val resolved = when (syncCachedEntry) {
                    is CachedMovieEntry.Hit -> MovieMetadataLoadState.Enriched(syncCachedEntry.record, fromCache = true)
                    is CachedMovieEntry.Miss -> MovieMetadataLoadState.Fallback(syncCachedEntry.reason)
                }
                if (metadataCache[pageVideoId] != resolved) {
                    metadataCache[pageVideoId] = resolved
                }
                return@LaunchedEffect
            }
            val cached = metadataCache[pageVideoId]
            if (pageRefreshToken == 0 &&
                (cached is MovieMetadataLoadState.Enriched || cached is MovieMetadataLoadState.Fallback)
            ) {
                return@LaunchedEffect
            }
            // Only show Loading when no cached data is available to render immediately.
            if (staleCachedHit == null && pageRefreshToken == 0) {
                metadataCache[pageVideoId] = MovieMetadataLoadState.Loading
            } else if (pageRefreshToken > 0) {
                metadataCache[pageVideoId] = MovieMetadataLoadState.Loading
            }
            val fetched = repository.loadOrFetchMovieMetadata(
                video = pageVideo,
                settings = settings,
                forceRefresh = pageRefreshToken > 0
            )
            ensureActive()
            if (metadataRequestGen[pageVideoId] == reqId) {
                metadataCache[pageVideoId] = fetched
            }
        }

        val pageMediaInfo = mediaInfoCache[pageVideoId]
        val pageMetadataState = metadataCache[pageVideoId] ?: when {
            pageIsIgnored -> MovieMetadataLoadState.Fallback("Metadata ignored for this file")
            !pageDetection.isEligible && pageRefreshToken == 0 -> MovieMetadataLoadState.Fallback(pageDetection.reason)
            syncCachedEntry is CachedMovieEntry.Hit -> MovieMetadataLoadState.Enriched(syncCachedEntry.record, fromCache = true)
            syncCachedEntry is CachedMovieEntry.Miss -> MovieMetadataLoadState.Fallback(syncCachedEntry.reason)
            staleCachedHit != null -> MovieMetadataLoadState.Enriched(staleCachedHit, fromCache = true)
            else -> MovieMetadataLoadState.Idle
        }
        val pageAudioOptions = remember(pageVideoId, pageMediaInfo, pageVideo.audioTrackInfo) {
            buildAudioTrackOptions(pageMediaInfo, pageVideo)
        }
        val pageSubtitleOptions = remember(pageVideoId, pageMediaInfo, pageVideo.hasSubtitles, pageVideo.subtitleInfo) {
            buildSubtitleTrackOptions(pageMediaInfo, pageVideo)
        }
        val pageSelectedAudioId = selectedAudioByVideoId[pageVideoId]
            ?.takeIf { id -> pageAudioOptions.any { it.id == id } }
            ?: pageAudioOptions.firstOrNull()?.id ?: "audio_default"
        val pageSelectedSubtitleId = selectedSubtitleByVideoId[pageVideoId]
            ?.takeIf { id -> pageSubtitleOptions.any { it.id == id } }
            ?: if (pageSubtitleOptions.size > 1) pageSubtitleOptions[1].id else "sub_off"
        val pageSelectedAudio = pageAudioOptions.firstOrNull { it.id == pageSelectedAudioId } ?: pageAudioOptions.firstOrNull()
        val pageSelectedSubtitle = pageSubtitleOptions.firstOrNull { it.id == pageSelectedSubtitleId } ?: pageSubtitleOptions.firstOrNull()

        val pageSavedPosMs = savedPositionMsFor(pageVideo)
        val pageIsFavorite = isFavoriteFor(pageVideo)
        val pageIsWatched = isWatchedFor(pageVideo)
        val pageIsResumable = pageSavedPosMs > 15_000L && (pageVideo.durationMs <= 0L || pageSavedPosMs < (pageVideo.durationMs * 0.92f))

        fun launchPageWithSelectedTracks(forceResume: Boolean) {
            val params = MovieDetailPlaybackParams(
                preferredAudioLang = pageSelectedAudio?.languageCode,
                preferredSubtitleLang = if (pageSelectedSubtitle?.id == "sub_off") null else pageSelectedSubtitle?.languageCode,
                disableSubtitles = pageSelectedSubtitle?.id == "sub_off"
            )
            onPlayMovie(pageVideo, effectiveQueue.ifEmpty { playlist }, forceResume, params)
        }

        val localThumbKey = remember(pageVideo.id, pageVideo.uri, pageVideo.dateModifiedSec, pageVideo.sizeBytes, thumbRefreshGen) {
            VideoThumbnailKey(
                uri = pageVideo.uri,
                filePath = pageVideo.filePath,
                durationMs = pageVideo.durationMs,
                dateModifiedSec = pageVideo.dateModifiedSec,
                isVaultItem = pageVideo.isVaultItem,
                width = pageVideo.width,
                height = pageVideo.height,
                orientationDegrees = pageVideo.rotationDegrees,
                videoId = pageVideo.id,
                fileSizeBytes = pageVideo.sizeBytes
            )
        }
        val localThumbRequest = remember(context, pageVideoId, localThumbKey, localThumbWidthPx, localThumbHeightPx) {
            ImageRequest.Builder(context)
                .data(localThumbKey)
                .size(localThumbWidthPx, localThumbHeightPx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }

        val record = (pageMetadataState as? MovieMetadataLoadState.Enriched)?.record
        val displayTitle = record?.title ?: pageParsedQuery.title.ifBlank { pageVideo.title }
        val displayYear = record?.releaseYear ?: pageParsedQuery.year
        val displayRuntime = when {
            record != null && record.runtimeMinutes > 0 -> formatRuntimeMinutes(record.runtimeMinutes)
            pageVideo.durationMs > 0L -> formatRuntimeMinutes((pageVideo.durationMs / 60_000L).toInt().coerceAtLeast(1))
            else -> ""
        }
        val endsAtText = remember(pageVideoId, pageVideo.durationMs, pageSavedPosMs, record?.runtimeMinutes) {
            val totalMs = pageVideo.durationMs.takeIf { it > 0L } ?: ((record?.runtimeMinutes ?: 0) * 60_000L)
            if (totalMs <= 0L) null
            else {
                val remainingMs = (totalMs - pageSavedPosMs.coerceAtLeast(0L)).coerceAtLeast(60_000L)
                "Ends at ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(System.currentTimeMillis() + remainingMs))}"
            }
        }
        val codecBadge = remember(pageVideoId, pageVideo.resolutionTag, pageVideo.videoCodec, pageMediaInfo) {
            val shortCodec = pageMediaInfo?.videoStreams?.firstOrNull()?.codecShort?.uppercase(Locale.US)
                ?.takeIf { it.isNotBlank() }
                ?: when {
                    pageVideo.videoCodec.contains("HEVC", true) || pageVideo.videoCodec.contains("265", true) -> "HEVC"
                    pageVideo.videoCodec.contains("AV1", true) -> "AV1"
                    pageVideo.videoCodec.contains("264", true) || pageVideo.videoCodec.contains("AVC", true) -> "H.264"
                    else -> pageVideo.extensionLabel
                }
            "${pageVideo.resolutionTag} $shortCodec"
        }

        val queueLabel = if (hasMultipleMovies) "${(pageIndex + 1).coerceIn(1, totalMovies)} / $totalMovies" else null
        val pageCanPrev = pageIndex > 0
        val pageCanNext = pageIndex < effectiveQueue.lastIndex

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(rootSurfaceColor)
        ) {
        if (isTvMode) {
            MovieDetailTvLayout(
                video = pageVideo,
                record = record,
                metadataState = pageMetadataState,
                displayTitle = displayTitle,
                displayYear = displayYear,
                displayRuntime = displayRuntime,
                endsAtText = endsAtText,
                codecBadge = codecBadge,
                localThumbRequest = localThumbRequest,
                imageLoader = imageLoader,
                selectedAudioLabel = pageSelectedAudio?.label ?: "Default",
                selectedSubtitleLabel = pageSelectedSubtitle?.label ?: "Off",
                isResumable = pageIsResumable,
                savedPositionMs = pageSavedPosMs,
                isFavorite = pageIsFavorite,
                isWatched = pageIsWatched,
                queuePositionText = queueLabel,
                currentPageNumber = tvDisplayIndex,
                totalPages = totalMovies,
                pageOffsetProvider = pageOffsetProvider,
                isReducedMotion = isReducedMotion,
                canGoPrevious = pageCanPrev,
                canGoNext = pageCanNext,
                onPreviousMovie = {
                    val prev = (pagerState.targetPage - 1).coerceAtLeast(0)
                    if (prev != pagerState.targetPage) coroutineScope.launch { pagerState.animateScrollToPage(prev) }
                },
                onNextMovie = {
                    val next = (pagerState.targetPage + 1).coerceAtMost(effectiveQueue.lastIndex)
                    if (next != pagerState.targetPage) coroutineScope.launch { pagerState.animateScrollToPage(next) }
                },
                onBack = onBack,
                onPlayClick = { launchPageWithSelectedTracks(pageIsResumable) },
                onEditMetadata = { editTargetVideo = pageVideo },
                onAudioClick = { audioTargetVideo = pageVideo },
                onSubtitleClick = { subtitleTargetVideo = pageVideo },
                onToggleFavorite = { onToggleFavorite(pageVideo) },
                onToggleWatched = { onToggleWatched(pageVideo) },
                onMoreClick = { moreTargetVideo = pageVideo }
            )
        } else {
            MovieDetailPhoneLayout(
                video = pageVideo,
                record = record,
                metadataState = pageMetadataState,
                displayTitle = displayTitle,
                displayYear = displayYear,
                displayRuntime = displayRuntime,
                codecBadge = codecBadge,
                localThumbRequest = localThumbRequest,
                imageLoader = imageLoader,
                selectedAudioLabel = pageSelectedAudio?.label ?: "Default",
                selectedSubtitleLabel = pageSelectedSubtitle?.label ?: "Off",
                isResumable = pageIsResumable,
                savedPositionMs = pageSavedPosMs,
                isFavorite = pageIsFavorite,
                isWatched = pageIsWatched,
                pageOffsetProvider = pageOffsetProvider,
                isReducedMotion = isReducedMotion,
                showInlineTopBar = false,
                onBack = onBack,
                onPlayClick = { launchPageWithSelectedTracks(pageIsResumable) },
                onEditMetadata = { editTargetVideo = pageVideo },
                onAudioClick = { audioTargetVideo = pageVideo },
                onSubtitleClick = { subtitleTargetVideo = pageVideo },
                onToggleFavorite = { onToggleFavorite(pageVideo) },
                onToggleWatched = { onToggleWatched(pageVideo) },
                onMoreClick = { moreTargetVideo = pageVideo }
            )
        }
        }
        }
    }

    // Crisp pinned phone top bar isolated from pager root so page changes never recompose HorizontalPager.
    if (!isTvMode) {
        MovieDetailPinnedTopBar(
            pagerState = pagerState,
            effectiveQueue = effectiveQueue,
            queueKey = queueKey,
            isReducedMotion = isReducedMotion,
            onBack = onBack,
            onPreviousMovie = {
                val prev = (pagerState.targetPage - 1).coerceAtLeast(0)
                if (prev != pagerState.targetPage) coroutineScope.launch { pagerState.animateScrollToPage(prev) }
            },
            onNextMovie = {
                val next = (pagerState.targetPage + 1).coerceAtMost(effectiveQueue.lastIndex)
                if (next != pagerState.targetPage) coroutineScope.launch { pagerState.animateScrollToPage(next) }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
    }

    editTargetVideo?.let { targetVideo ->
        val targetParsedQuery = remember(targetVideo.id, targetVideo.displayName, targetVideo.title) {
            MovieDetectionEngine.parseMovieFilename(targetVideo.displayName.ifBlank { targetVideo.title })
        }
        val targetIsIgnored = targetVideo.id in settings.ignoredMetadataVideoIds
        val targetRecord = (metadataCache[targetVideo.id] as? MovieMetadataLoadState.Enriched)?.record
            ?: (repository.getCachedFreshSync(targetVideo) as? CachedMovieEntry.Hit)?.record
        key(targetVideo.id) {
            EditMovieMetadataDialog(
                video = targetVideo,
                initialTitleQuery = targetRecord?.title ?: targetParsedQuery.title,
                initialYearQuery = (targetRecord?.releaseYear ?: targetParsedQuery.year)?.toString().orEmpty(),
                apiKey = resolvedApiKey,
                isIgnored = targetIsIgnored,
                repository = repository,
                onRefetchAuto = {
                    forceRefreshTokens[targetVideo.id] = (forceRefreshTokens[targetVideo.id] ?: 0) + 1
                    onShowCapsuleToast("Refreshing movie metadata…")
                },
                onSelectCandidate = { candidate ->
                    val reqId = (metadataRequestGen[targetVideo.id] ?: 0) + 1
                    metadataRequestGen[targetVideo.id] = reqId
                    coroutineScope.launch {
                        metadataCache[targetVideo.id] = MovieMetadataLoadState.Loading
                        val result = repository.fetchAndCacheMovieById(
                            video = targetVideo,
                            tmdbId = candidate.tmdbId,
                            apiKey = resolvedApiKey,
                            isManualMatch = true
                        )
                        if (metadataRequestGen[targetVideo.id] == reqId) {
                            metadataCache[targetVideo.id] = result
                            if (result is MovieMetadataLoadState.Enriched) {
                                onShowCapsuleToast("Matched: ${result.record.title}")
                            }
                        }
                    }
                },
                onToggleIgnore = {
                    val nowIgnored = !targetIsIgnored
                    onToggleIgnoreMetadata(targetVideo, nowIgnored)
                    if (!nowIgnored) {
                        forceRefreshTokens[targetVideo.id] = (forceRefreshTokens[targetVideo.id] ?: 0) + 1
                    }
                    onShowCapsuleToast(if (nowIgnored) "Metadata ignored for this file" else "Treating file as movie")
                },
                onOpenTechnicalInfo = { onOpenTechnicalInfo(targetVideo) },
                onDismiss = { editTargetVideo = null }
            )
        }
    }

    audioTargetVideo?.let { targetVideo ->
        val targetMediaInfo = mediaInfoCache[targetVideo.id]
        val options = remember(targetVideo.id, targetMediaInfo, targetVideo.audioTrackInfo) {
            buildAudioTrackOptions(targetMediaInfo, targetVideo)
        }
        val selectedId = selectedAudioByVideoId[targetVideo.id]
            ?.takeIf { id -> options.any { it.id == id } }
            ?: options.firstOrNull()?.id ?: "audio_default"
        TrackSelectionGlassDialog(
            "Audio Track",
            options,
            selectedId,
            { selectedAudioByVideoId[targetVideo.id] = it.id }
        ) {
            audioTargetVideo = null
        }
    }

    subtitleTargetVideo?.let { targetVideo ->
        val targetMediaInfo = mediaInfoCache[targetVideo.id]
        val options = remember(targetVideo.id, targetMediaInfo, targetVideo.hasSubtitles, targetVideo.subtitleInfo) {
            buildSubtitleTrackOptions(targetMediaInfo, targetVideo)
        }
        val selectedId = selectedSubtitleByVideoId[targetVideo.id]
            ?.takeIf { id -> options.any { it.id == id } }
            ?: if (options.size > 1) options[1].id else "sub_off"
        TrackSelectionGlassDialog(
            "Subtitles",
            options,
            selectedId,
            { selectedSubtitleByVideoId[targetVideo.id] = it.id }
        ) {
            subtitleTargetVideo = null
        }
    }

    moreTargetVideo?.let { targetVideo ->
        val targetIsIgnored = targetVideo.id in settings.ignoredMetadataVideoIds
        MovieMoreActionsDialog(
            isIgnored = targetIsIgnored,
            isVaultItem = targetVideo.isVaultItem,
            onOpenTechnicalInfo = { onOpenTechnicalInfo(targetVideo) },
            onShare = { onShareVideo(targetVideo) },
            onMoveToVault = { onMoveToVault(targetVideo) },
            onToggleIgnore = {
                val nowIgnored = !targetIsIgnored
                onToggleIgnoreMetadata(targetVideo, nowIgnored)
                if (!nowIgnored) {
                    forceRefreshTokens[targetVideo.id] = (forceRefreshTokens[targetVideo.id] ?: 0) + 1
                }
            },
            onDismiss = { moreTargetVideo = null }
        )
    }
}

@Composable
private fun MovieDetailPinnedTopBar(
    pagerState: PagerState,
    effectiveQueue: List<VideoItem>,
    queueKey: String,
    isReducedMotion: Boolean,
    onBack: () -> Unit,
    onPreviousMovie: () -> Unit,
    onNextMovie: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val totalMovies = effectiveQueue.size
    val hasMultipleMovies = totalMovies > 1
    val settledIndex by remember(pagerState, totalMovies) {
        derivedStateOf {
            if (totalMovies > 0) pagerState.settledPage.coerceIn(0, totalMovies - 1) else 0
        }
    }
    val displayIndex = if (totalMovies > 0) (settledIndex + 1).coerceIn(1, totalMovies) else 0
    val canGoPrevious = totalMovies > 1 && settledIndex > 0
    val canGoNext = totalMovies > 1 && settledIndex < totalMovies - 1
    val activeTopVideo = effectiveQueue.getOrNull(settledIndex) ?: return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (isDark) Color.Black.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.72f))
                .testTag("movie_detail_back_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.brandTitleColor)
        }
        Spacer(modifier = Modifier.weight(1f))
        if (hasMultipleMovies) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.80f))
                    .border(1.dp, if (isDark) Color.White.copy(alpha = 0.20f) else palette.outlineBorder, CircleShape)
                    .testTag("movie_detail_pager_indicator")
            ) {
                IconButton(
                    onClick = onPreviousMovie,
                    enabled = canGoPrevious,
                    modifier = Modifier
                        .size(48.dp)
                        .alpha(if (canGoPrevious) 1f else 0.30f)
                        .testTag("movie_detail_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous movie",
                        tint = palette.primaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (effectiveQueue.isNotEmpty()) {
                    key(queueKey) {
                        AnimatedContent(
                            targetState = displayIndex to totalMovies,
                            transitionSpec = {
                                if (isReducedMotion || targetState.second != initialState.second) {
                                    fadeIn(snap()) togetherWith fadeOut(snap())
                                } else {
                                    val forward = targetState.first > initialState.first
                                    val slideSpec = tween<IntOffset>(durationMillis = 150, easing = FastOutSlowInEasing)
                                    val fadeSpec = tween<Float>(durationMillis = 150, easing = FastOutSlowInEasing)
                                    (slideInHorizontally(slideSpec) { w -> if (forward) w / 3 else -w / 3 } + fadeIn(fadeSpec)) togetherWith
                                        (slideOutHorizontally(slideSpec) { w -> if (forward) -w / 3 else w / 3 } + fadeOut(fadeSpec))
                                }
                            },
                            label = "movie_detail_counter"
                        ) { (pageNum, pageTotal) ->
                            val safeNum = pageNum.coerceIn(1, pageTotal.coerceAtLeast(1))
                            Text(
                                text = "$safeNum / $pageTotal",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primaryText,
                                maxLines = 1
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onNextMovie,
                    enabled = canGoNext,
                    modifier = Modifier
                        .size(48.dp)
                        .alpha(if (canGoNext) 1f else 0.30f)
                        .testTag("movie_detail_next_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next movie",
                        tint = palette.primaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(CircleShape)
                .background(if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.80f))
                .border(1.dp, if (isDark) Color.White.copy(alpha = 0.20f) else palette.outlineBorder, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("movie_detail_folder_badge")
        ) {
            Icon(Icons.Rounded.Folder, contentDescription = null, tint = DetailRoyalBlue, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = activeTopVideo.folderName.ifBlank { "Movies" },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
    }
}

private fun buildAudioTrackOptions(mediaInfo: DetailedMediaInfo?, video: VideoItem): List<TrackChoiceOption> {
    val streams = mediaInfo?.audioStreams.orEmpty()
    return if (streams.isNotEmpty()) {
        streams.mapIndexed { idx, s ->
            val lang = s.language.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
            val label = s.title.takeIf { it.isNotBlank() }
                ?: listOfNotNull(lang?.uppercase(Locale.US), s.codecShort.takeIf { it.isNotBlank() }).joinToString(" · ")
                    .ifBlank { "Audio ${idx + 1}" }
            val detail = listOfNotNull(
                s.codecShort.takeIf { it.isNotBlank() },
                s.channels.takeIf { it.isNotBlank() },
                s.bitRate.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            TrackChoiceOption("audio_$idx", label, detail, lang)
        }
    } else {
        listOf(TrackChoiceOption("audio_default", video.audioTrackInfo.ifBlank { "Default Audio" }, "Auto-selected by Aura Engine", null))
    }
}

private fun buildSubtitleTrackOptions(mediaInfo: DetailedMediaInfo?, video: VideoItem): List<TrackChoiceOption> {
    val streams = mediaInfo?.subtitleStreams.orEmpty()
    return buildList {
        add(TrackChoiceOption("sub_off", "Off", "No subtitles", null))
        if (streams.isNotEmpty()) {
            streams.forEachIndexed { idx, s ->
                val lang = s.language.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
                val label = s.title.takeIf { it.isNotBlank() }
                    ?: lang?.uppercase(Locale.US)
                    ?: "Subtitle ${idx + 1}"
                val detail = listOfNotNull(
                    s.codecId.takeIf { it.isNotBlank() },
                    if (s.isForced.equals("Yes", true)) "Forced" else null,
                    if (s.isDefault.equals("Yes", true)) "Default" else null
                ).joinToString(" • ")
                add(TrackChoiceOption("sub_$idx", label, detail, lang))
            }
        } else if (video.hasSubtitles) {
            add(TrackChoiceOption("sub_auto", video.subtitleInfo.ifBlank { "Embedded / SRT" }, "Loaded automatically if available", "en"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieDetailPhoneLayout(
    video: VideoItem,
    record: MovieMetadataRecord?,
    metadataState: MovieMetadataLoadState,
    displayTitle: String,
    displayYear: Int?,
    displayRuntime: String,
    codecBadge: String,
    localThumbRequest: ImageRequest,
    imageLoader: coil.ImageLoader,
    selectedAudioLabel: String,
    selectedSubtitleLabel: String,
    isResumable: Boolean,
    savedPositionMs: Long,
    isFavorite: Boolean,
    isWatched: Boolean,
    pageOffsetProvider: () -> Float = { 0f },
    isReducedMotion: Boolean = false,
    showInlineTopBar: Boolean = true,
    queuePositionText: String? = null,
    canGoPrevious: Boolean = false,
    canGoNext: Boolean = false,
    onPreviousMovie: () -> Unit = {},
    onNextMovie: () -> Unit = {},
    onBack: () -> Unit,
    onPlayClick: () -> Unit,
    onEditMetadata: () -> Unit,
    onAudioClick: () -> Unit,
    onSubtitleClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
    onMoreClick: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val surfaceColor = if (isDark) Color(0xFF0A1124) else Color(0xFFF2F6FD)
    val parallaxOffsetPx = remember(density) { with(density) { 12.dp.toPx() } }
    val posterWidthPx = remember(density) { with(density) { 122.dp.roundToPx() } }
    val posterHeightPx = remember(density) { with(density) { 182.dp.roundToPx() } }
    val backdropHeightPx = remember(density) { with(density) { 320.dp.roundToPx() } }
    val cardShape = RoundedCornerShape(20.dp)
    val synopsisBg = if (isDark) {
        palette.sheetBackground.copy(alpha = 0.58f)
    } else {
        Color(0xFFF7FAFF).copy(alpha = 0.90f)
    }
    val backdropUrl = record?.backdropUrl
    val posterUrl = record?.posterUrl
    val backdropRequest = remember(context, video.id, backdropUrl, record?.tmdbId, backdropHeightPx) {
        backdropUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey("movie_backdrop_${record?.tmdbId ?: video.id}_$url")
                .size(960, backdropHeightPx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val posterRequest = remember(context, video.id, posterUrl, record?.tmdbId, posterWidthPx, posterHeightPx) {
        posterUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey("movie_poster_${record?.tmdbId ?: video.id}_$url")
                .size(posterWidthPx, posterHeightPx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaceColor)
            .testTag("movie_detail_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clipToBounds()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!isReducedMotion) {
                            // Slight overscan prevents the 12.dp parallax shift from revealing a vertical strip at the edge.
                            scaleX = 1.08f
                            scaleY = 1.08f
                            translationX = -pageOffsetProvider() * parallaxOffsetPx
                        }
                    }
            ) {
                val blurredImageMod = Modifier
                    .fillMaxSize()
                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(20.dp) else Modifier)
                if (backdropRequest != null) {
                    AsyncImage(
                        model = backdropRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = if (isDark) 0.50f else 0.42f,
                        modifier = blurredImageMod
                    )
                } else {
                    AsyncImage(
                        model = localThumbRequest,
                        imageLoader = imageLoader,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = if (isDark) 0.44f else 0.34f,
                        modifier = blurredImageMod
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                surfaceColor.copy(alpha = if (isDark) 0.28f else 0.22f),
                                surfaceColor.copy(alpha = 0.72f),
                                surfaceColor
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!isReducedMotion) {
                        val pageOffset = pageOffsetProvider()
                        val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                        val scale = lerp(1f, 0.982f, absOffset)
                        scaleX = scale
                        scaleY = scale
                        alpha = lerp(1f, 0.90f, absOffset)
                    }
                }
                .verticalScroll(rememberScrollState())
                .padding(bottom = navBottomDp + 28.dp)
        ) {
            if (showInlineTopBar) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.Black.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.72f))
                            .testTag("movie_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.brandTitleColor)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (queuePositionText != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.80f))
                                .border(1.dp, if (isDark) Color.White.copy(alpha = 0.20f) else palette.outlineBorder, CircleShape)
                                .testTag("movie_detail_pager_indicator")
                        ) {
                            IconButton(
                                onClick = onPreviousMovie,
                                enabled = canGoPrevious,
                                modifier = Modifier
                                    .size(48.dp)
                                    .alpha(if (canGoPrevious) 1f else 0.30f)
                                    .testTag("movie_detail_prev_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous movie",
                                    tint = palette.primaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = queuePositionText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primaryText,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = onNextMovie,
                                enabled = canGoNext,
                                modifier = Modifier
                                    .size(48.dp)
                                    .alpha(if (canGoNext) 1f else 0.30f)
                                    .testTag("movie_detail_next_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next movie",
                                    tint = palette.primaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.80f))
                            .border(1.dp, if (isDark) Color.White.copy(alpha = 0.20f) else palette.outlineBorder, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("movie_detail_folder_badge")
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = DetailRoyalBlue, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = video.folderName.ifBlank { "Movies" },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
            } else {
                Spacer(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(64.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(122.dp)
                        .height(182.dp)
                        .graphicsLayer {
                            if (!isReducedMotion) {
                                translationX = -pageOffsetProvider() * parallaxOffsetPx
                            }
                        }
                        .shadow(14.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color(0xFF1A2540) else Color(0xFFDCE7F9))
                        .border(1.dp, Color.White.copy(alpha = if (isDark) 0.18f else 0.9f), RoundedCornerShape(16.dp))
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = palette.secondaryText.copy(alpha = 0.5f), modifier = Modifier.size(34.dp))
                    if (posterRequest != null) {
                        AsyncImage(model = posterRequest, contentDescription = displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        AsyncImage(model = localThumbRequest, imageLoader = imageLoader, contentDescription = displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.primaryText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onEditMetadata,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("movie_detail_edit_metadata_button")
                        ) {
                            Icon(
                                imageVector = if (metadataState is MovieMetadataLoadState.Fallback) Icons.Rounded.Refresh else Icons.Rounded.Edit,
                                contentDescription = "Edit or refresh movie metadata",
                                tint = DetailRoyalBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        if (record != null && record.rating > 0.0) {
                            DetailMetaPill(String.format(Locale.US, "%.1f", record.rating), Icons.Rounded.Star, DetailGoldStar)
                        }
                        if (displayYear != null) DetailMetaPill("$displayYear")
                        if (displayRuntime.isNotBlank()) DetailMetaPill(displayRuntime)
                        if (!record?.certification.isNullOrBlank()) DetailMetaPill(record?.certification.orEmpty())
                        DetailMetaPill(codecBadge, isAccent = true)
                    }

                    if (!record?.genres.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = record?.genres?.take(3)?.joinToString(" • ").orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (metadataState is MovieMetadataLoadState.Loading) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AuraLiquidBufferingRing(size = 18.dp, strokeWidth = 2.dp, showHalo = false, trackColor = DetailRoyalBlue.copy(alpha = 0.16f))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Fetching movie details…", style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                TrackSelectorPill(Icons.Rounded.Audiotrack, "Audio", selectedAudioLabel, onAudioClick, "movie_detail_audio_pill", Modifier.weight(1f))
                TrackSelectorPill(Icons.Rounded.Subtitles, "Subtitles", selectedSubtitleLabel, onSubtitleClick, "movie_detail_subtitle_pill", Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Button(
                    onClick = onPlayClick,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DetailRoyalBlue, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .shadow(10.dp, RoundedCornerShape(16.dp), ambientColor = DetailRoyalBlue.copy(alpha = 0.35f))
                        .testTag("movie_detail_play_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isResumable) "Resume ${formatDurationMillis(savedPositionMs)}" else "Play Movie",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                }

                DetailCircleAction(
                    icon = if (isWatched) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isWatched) "Mark unwatched" else "Mark watched",
                    tint = if (isWatched) DetailRoyalBlue else palette.primaryText,
                    testTag = "movie_detail_watched_button",
                    onClick = onToggleWatched
                )
                DetailCircleAction(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                    tint = if (isFavorite) Color(0xFFEF4444) else palette.primaryText,
                    testTag = "movie_detail_favorite_button",
                    onClick = onToggleFavorite
                )
                DetailCircleAction(
                    icon = Icons.Rounded.MoreHoriz,
                    contentDescription = "More actions",
                    tint = palette.primaryText,
                    testTag = "movie_detail_more_button",
                    onClick = onMoreClick
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (metadataState is MovieMetadataLoadState.Fallback) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isDark) DetailRoyalBlue.copy(alpha = 0.16f)
                            else Color(0xFFEAF1FF)
                        )
                        .border(
                            1.dp,
                            if (isDark) DetailSkyBlue.copy(alpha = 0.30f)
                            else DetailRoyalBlue.copy(alpha = 0.22f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable(onClick = onEditMetadata)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("movie_detail_fallback_card")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = if (isDark) DetailSkyBlue else DetailRoyalBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Showing local file info",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryText,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = metadataState.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Match",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isDark) DetailSkyBlue else DetailRoyalBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(cardShape)
                    .background(synopsisBg)
                    .padding(16.dp)
                    .testTag("movie_detail_synopsis_card")
            ) {
                Text(
                    text = "| Synopsis",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isDark) DetailSkyBlue else DetailRoyalBlue,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                val bodyText = when {
                    !record?.overview.isNullOrBlank() -> record?.overview.orEmpty()
                    else -> "Local video file • ${video.formattedSize} • ${video.formattedResolution} • ${video.videoCodec}"
                }
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (record != null) palette.primaryText else palette.secondaryText,
                    lineHeight = 21.sp
                )
                if (!record?.director.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Director: ${record?.director}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${video.formattedSize} • ${video.formattedResolution} • ${video.relativePath.ifBlank { video.folderName }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText
                )
            }

            if (!record?.cast.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "| Cast & Crew",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isDark) DetailSkyBlue else DetailRoyalBlue,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                // Consume leftover horizontal scroll/fling so swiping Cast & Crew never flips movie pages.
                val castScrollIsolator = remember {
                    object : NestedScrollConnection {
                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            return Offset(x = available.x, y = 0f)
                        }

                        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                            return Velocity(x = available.x, y = 0f)
                        }
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.nestedScroll(castScrollIsolator)
                ) {
                    items(record?.cast.orEmpty(), key = { "${it.id}_${it.name}" }) { member ->
                        CastMemberCard(member = member, isDark = isDark)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetailMetaPill(
    text: String,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = DetailRoyalBlue,
    isAccent: Boolean = false
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val bg = when {
        isAccent -> DetailRoyalBlue.copy(alpha = if (isDark) 0.28f else 0.12f)
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = 0.80f)
    }
    val textColor = when {
        isAccent -> if (isDark) DetailSkyBlue else DetailRoyalBlue
        else -> palette.primaryText
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, if (isDark) Color.White.copy(alpha = 0.14f) else palette.outlineBorder.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = leadingTint, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(3.dp))
        }
        Text(text = text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = textColor, maxLines = 1)
    }
}

@Composable
internal fun TrackSelectorPill(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    forceDarkSurface: Boolean = false
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark || forceDarkSurface
    val shape = RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .heightIn(min = 48.dp)
            .tvFocusHighlight(shape = shape, scaleOnFocus = 1.04f)
            .clip(shape)
            .background(if (isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.86f))
            .border(1.dp, if (isDark) Color.White.copy(alpha = 0.18f) else palette.outlineBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = null, tint = if (forceDarkSurface) DetailSkyBlue else DetailRoyalBlue, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = if (forceDarkSurface) Color.White.copy(alpha = 0.65f) else palette.secondaryText,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = value,
                fontSize = 12.5.sp,
                color = if (forceDarkSurface) Color.White else palette.primaryText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DetailCircleAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit,
    forceDarkSurface: Boolean = false
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark || forceDarkSurface
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f)
            .clip(CircleShape)
            .background(if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.86f))
            .border(1.dp, if (isDark) Color.White.copy(alpha = 0.20f) else palette.outlineBorder, CircleShape)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(21.dp))
    }
}

@Composable
internal fun CastMemberCard(
    member: MovieCastMember,
    isDark: Boolean,
    widthDp: Int = 86
) {
    val palette = LocalExtendedPalette.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val avatarSizeDp = (widthDp - 16).dp
    val avatarSizePx = remember(density, widthDp) { with(density) { avatarSizeDp.roundToPx() } }
    val profileUrl = member.profileUrl
    val avatarRequest = remember(context, member.id, profileUrl, avatarSizePx) {
        profileUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey("cast_avatar_${member.id}_$url")
                .size(avatarSizePx, avatarSizePx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(widthDp.dp)
            .tvFocusHighlight(shape = shape, scaleOnFocus = 1.05f)
            .clip(shape)
            .padding(vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(avatarSizeDp)
                .clip(CircleShape)
                .background(if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFE3ECFA))
                .border(1.dp, Color.White.copy(alpha = if (isDark) 0.18f else 0.9f), CircleShape)
        ) {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = if (isDark) Color.White.copy(alpha = 0.55f) else palette.secondaryText.copy(alpha = 0.55f), modifier = Modifier.size(28.dp))
            if (avatarRequest != null) {
                AsyncImage(model = avatarRequest, contentDescription = member.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = member.name,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isDark) Color.White else palette.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (member.role.isNotBlank()) {
            Text(
                text = member.role,
                fontSize = 10.sp,
                color = if (isDark) Color.White.copy(alpha = 0.65f) else palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun formatRuntimeMinutes(minutes: Int): String {
    if (minutes <= 0) return ""
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
