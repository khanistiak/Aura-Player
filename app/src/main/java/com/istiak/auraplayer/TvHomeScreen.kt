package com.istiak.auraplayer

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.istiak.auraplayer.ui.components.AuraLiquidShimmerPlaceholder
import com.istiak.auraplayer.ui.components.pressBounce
import com.istiak.auraplayer.ui.components.rememberAmbientAccentColor
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TvBgIceWhite = Color(0xFFF2F6FD)
private val TvAuraBlue = Color(0xFF2563EB)
private val TvTextPrimary = Color(0xFF0F172A)
private val TvTextSecondary = Color(0xFF475569)
private val TvTextMuted = Color(0xFF64748B)
private val TvGlassCardBg = Color(0xFFFFFFFF).copy(alpha = 0.86f)
private val TvGlassBorder = Color(0xFFFFFFFF).copy(alpha = 0.95f)
private val TvGlassSubtleBorder = Color(0xFFCBD5E1).copy(alpha = 0.55f)

private enum class TvNavTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    ALL_VIDEOS("All Videos", Icons.Rounded.VideoLibrary),
    FOLDERS("Folders", Icons.Rounded.Folder),
    AURA_SHARE("Aura Share", Icons.Rounded.WifiTethering)
}

/**
 * Dedicated 16:9 widescreen Adaptive Android TV Home Layout (`TvHomeScreen.kt`).
 *
 * Rendered **strictly** when `UiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION`.
 * Phones and tablets continue to use the exact existing mobile `HomeScreen` untouched.
 */
@Composable
fun TvHomeScreen(
    videos: List<VideoItem>,
    folders: List<VideoFolder>,
    settings: AppSettingsState,
    playbackProgress: PlaybackProgressSnapshot,
    searchQuery: String,
    hasMediaPermission: Boolean,
    isLoading: Boolean,
    hasLoadedOnce: Boolean,
    onRequestPermission: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWifiTransfer: () -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onOpenMovieDetails: (VideoItem, List<VideoItem>) -> Unit = { vid, list -> onPlayVideo(vid, list) },
    onResumeContinueWatching: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageLoader = rememberVideoImageLoader()
    var activeTab by rememberSaveable { mutableStateOf(TvNavTab.HOME) }
    var activeFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var showSearchBar by rememberSaveable { mutableStateOf(searchQuery.isNotEmpty()) }
    var showSubtitlePanel by rememberSaveable { mutableStateOf(false) }
    var currentDateTimeText by remember { mutableStateOf(formatTvDateTime()) }
    val searchFocusRequester = remember { FocusRequester() }
    val initialFocusRequester = remember { FocusRequester() }

    // Refresh date/time clock every 30 seconds
    LaunchedEffect(Unit) {
        while (true) {
            currentDateTimeText = formatTvDateTime()
            delay(30_000L)
        }
    }

    LaunchedEffect(showSearchBar) {
        if (showSearchBar) {
            delay(80L)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    // Request initial TV D-Pad focus cleanly once content is ready
    LaunchedEffect(hasLoadedOnce, videos.isNotEmpty()) {
        if (hasLoadedOnce && activeFolderPath == null) {
            delay(120L)
            runCatching { initialFocusRequester.requestFocus() }
        }
    }

    // Handle Back cleanly within TV panel/tabs/search/folders before exiting the Activity
    BackHandler(enabled = showSubtitlePanel || showSearchBar || activeFolderPath != null || activeTab != TvNavTab.HOME) {
        when {
            showSubtitlePanel -> {
                showSubtitlePanel = false
            }
            showSearchBar -> {
                showSearchBar = false
                if (searchQuery.isNotEmpty()) onSearchQueryChange("")
            }
            activeFolderPath != null -> {
                activeFolderPath = null
            }
            activeTab != TvNavTab.HOME -> {
                activeTab = TvNavTab.HOME
            }
        }
    }

    val normalizedQuery = searchQuery.trim().lowercase(Locale.getDefault())
    val filteredVideos = remember(videos, normalizedQuery) {
        if (normalizedQuery.isEmpty()) videos
        else videos.filter {
            it.title.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                it.displayName.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                it.folderName.lowercase(Locale.getDefault()).contains(normalizedQuery)
        }
    }
    val filteredFolders = remember(folders, normalizedQuery) {
        if (normalizedQuery.isEmpty()) folders
        else folders.filter {
            it.name.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                it.videos.any { v -> v.title.lowercase(Locale.getDefault()).contains(normalizedQuery) }
        }
    }

    val continueWatchingItems = remember(filteredVideos, playbackProgress) {
        playbackProgress.continueWatchingItems(filteredVideos, maxCount = 8)
    }

    // Populate the "Continue Watching" carousel with partially watched items first,
    // or recent videos so the widescreen TV showcase always feels rich and inviting.
    val featuredVideos = remember(continueWatchingItems, filteredVideos, playbackProgress) {
        if (continueWatchingItems.isNotEmpty()) {
            continueWatchingItems
        } else {
            filteredVideos.take(8).map { video ->
                val progress = playbackProgress.progressRatioFor(video)
                val duration = video.durationMs.coerceAtLeast(0L)
                val savedPos = (duration * progress).toLong()
                ContinueWatchingItem(
                    video = video,
                    savedPositionMs = savedPos,
                    durationMs = duration,
                    progressRatio = progress,
                    remainingMs = (duration - savedPos).coerceAtLeast(0L),
                    updatedAtMs = video.dateModifiedSec * 1000L
                )
            }
        }
    }

    val selectedFolder = remember(activeFolderPath, filteredFolders) {
        activeFolderPath?.let { path -> filteredFolders.firstOrNull { it.path == path } }
    }

    var focusedBackdropVideo by remember { mutableStateOf<VideoItem?>(null) }
    val activeBackdropVideo = remember(focusedBackdropVideo, featuredVideos, filteredVideos, selectedFolder) {
        focusedBackdropVideo
            ?: selectedFolder?.videos?.firstOrNull()
            ?: featuredVideos.firstOrNull()?.video
            ?: filteredVideos.firstOrNull()
    }
    val rawBackdropAccent = rememberAmbientAccentColor(
        video = activeBackdropVideo,
        imageLoader = imageLoader,
        enabled = settings.showVideoThumbnails && activeBackdropVideo != null,
        fallbackColor = Color(0xFF93C5FD)
    )
    val animatedBackdropAccent by animateColorAsState(
        targetValue = rawBackdropAccent,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "tv_backdrop_ambient_color"
    )

    // Soft ice-white Liquid Glass background (#F2F6FD) with dynamic ambient focus backdrop crossfade
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TvBgIceWhite)
            .testTag("tv_home_screen")
    ) {
        // Heavily blurred, low-opacity movie thumbnail crossfade behind the glass canvas
        if (settings.showVideoThumbnails && activeBackdropVideo != null) {
            val tvContext = LocalContext.current
            val thumbnailRefreshGen by ThumbnailCacheManager.refreshGeneration.collectAsState()
            Crossfade(
                targetState = activeBackdropVideo,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                label = "tv_focus_backdrop_crossfade",
                modifier = Modifier.fillMaxSize()
            ) { backdropVid ->
                val backdropKey = remember(
                    backdropVid.id,
                    backdropVid.uri,
                    backdropVid.filePath,
                    backdropVid.vaultFilePath,
                    backdropVid.durationMs,
                    backdropVid.dateModifiedSec,
                    backdropVid.isVaultItem,
                    backdropVid.width,
                    backdropVid.height,
                    backdropVid.rotationDegrees,
                    backdropVid.sizeBytes
                ) {
                    VideoThumbnailKey(
                        uri = backdropVid.uri,
                        filePath = backdropVid.filePath ?: backdropVid.vaultFilePath,
                        durationMs = backdropVid.durationMs,
                        dateModifiedSec = backdropVid.dateModifiedSec,
                        isVaultItem = backdropVid.isVaultItem,
                        width = backdropVid.width,
                        height = backdropVid.height,
                        orientationDegrees = backdropVid.rotationDegrees,
                        videoId = backdropVid.id,
                        fileSizeBytes = backdropVid.sizeBytes
                    )
                }
                val backdropReq = remember(tvContext, backdropKey, thumbnailRefreshGen) {
                    ImageRequest.Builder(tvContext)
                        .data(backdropKey)
                        .size(640, 360)
                        .memoryCacheKey("${backdropKey.stableDiskKey}_r$thumbnailRefreshGen")
                        .diskCacheKey(backdropKey.stableDiskKey)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = backdropReq,
                    imageLoader = imageLoader,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.22f else 0.10f)
                        .then(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Modifier.blur(radius = 38.dp)
                            } else {
                                Modifier
                            }
                        )
                )
            }
        }

        // Translucent ice-white veil + animated dominant radial tint to guarantee crisp 10-foot legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            TvBgIceWhite.copy(alpha = 0.72f),
                            TvBgIceWhite.copy(alpha = 0.88f),
                            TvBgIceWhite.copy(alpha = 0.96f)
                        )
                    )
                )
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            animatedBackdropAccent.copy(alpha = 0.28f),
                            animatedBackdropAccent.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        radius = 1100f
                    )
                )
        )

        if (showSubtitlePanel) {
            TvSubtitleCustomizationPanel(
                onBack = { showSubtitlePanel = false },
                modifier = Modifier.fillMaxSize()
            )
        } else {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Navigation Bar
            TvTopNavigationBar(
                activeTab = activeTab,
                showSearchBar = showSearchBar,
                homeTabFocusRequester = if (featuredVideos.isEmpty()) initialFocusRequester else null,
                onSelectTab = { tab ->
                    if (tab == TvNavTab.AURA_SHARE) {
                        onOpenWifiTransfer()
                    } else {
                        activeTab = tab
                        activeFolderPath = null
                    }
                },
                onToggleSearch = {
                    if (showSearchBar && searchQuery.isNotEmpty()) {
                        onSearchQueryChange("")
                    } else {
                        showSearchBar = !showSearchBar
                    }
                },
                onOpenSubtitles = { showSubtitlePanel = true },
                onOpenSettings = onOpenSettings
            )

            // Expandable frosted Search Bar
            AnimatedVisibility(
                visible = showSearchBar,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                TvSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onClearOrClose = {
                        if (searchQuery.isNotEmpty()) {
                            onSearchQueryChange("")
                        } else {
                            showSearchBar = false
                        }
                    },
                    focusRequester = searchFocusRequester,
                    modifier = Modifier.padding(horizontal = 40.dp, vertical = 4.dp)
                )
            }

            // Main Widescreen Content with smooth AnimatedContent crossfade/scale
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val tvContentKey = when {
                    !hasMediaPermission -> "PERMISSION"
                    isLoading && !hasLoadedOnce && videos.isEmpty() -> "LOADING"
                    selectedFolder != null -> "FOLDER_${selectedFolder.path}"
                    else -> "TAB_${activeTab.name}"
                }
                AnimatedContent(
                    targetState = tvContentKey,
                    transitionSpec = {
                        val isFolderTransition = targetState.startsWith("FOLDER_") || initialState.startsWith("FOLDER_")
                        if (isFolderTransition) {
                            (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                scaleIn(initialScale = 0.96f, animationSpec = tween(220, easing = FastOutSlowInEasing))) togetherWith
                                (fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                                    scaleOut(targetScale = 0.98f, animationSpec = tween(160, easing = FastOutSlowInEasing)))
                        } else {
                            fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(140, easing = FastOutSlowInEasing))
                        }
                    },
                    label = "tv_main_content_transition"
                ) { contentState ->
                    when {
                        contentState == "PERMISSION" -> {
                            TvPermissionEmptyState(
                                title = "Storage Access Required",
                                subtitle = "Grant media access so Aura Player can display your videos and folders on Android TV.",
                                actionLabel = "Grant Access",
                                onAction = onRequestPermission
                            )
                        }
                        contentState == "LOADING" -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 40.dp, vertical = 16.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    repeat(4) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(16.dp))
                                        ) {
                                            AuraLiquidShimmerPlaceholder(isDark = false, animate = true)
                                        }
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    repeat(4) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(72.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                        ) {
                                            AuraLiquidShimmerPlaceholder(isDark = false, animate = true)
                                        }
                                    }
                                }
                            }
                        }
                        contentState.startsWith("FOLDER_") && selectedFolder != null -> {
                            TvFolderDetailGrid(
                                folder = selectedFolder,
                                settings = settings,
                                imageLoader = imageLoader,
                                playbackProgress = playbackProgress,
                                onBack = { activeFolderPath = null },
                                onPlayVideo = { vid ->
                                    val detection = runCatching { MovieDetectionEngine.evaluate(vid, settings) }.getOrNull()
                                    val isHardExcluded = MovieDetectionEngine.isHardExcludedCapture(vid)
                                    val inMovies = MovieDetectionEngine.isInsidePriorityMovieFolder(vid)
                                    val isIgnored = vid.id in settings.ignoredMetadataVideoIds &&
                                        vid.id !in settings.manualMovieVideoIds
                                    val isExcluded = detection?.isExcluded == true
                                    val shouldOpenDetail = detection?.isEligible == true
                                    val routeTarget = if (shouldOpenDetail) "MovieDetailScreen" else "VideoPlayerScreen"
                                    val callerSuffix = if (!shouldOpenDetail && inMovies && !isHardExcluded) {
                                        val callerTrace = Throwable().stackTrace.drop(1)
                                            .filter { it.className.startsWith("com.istiak.auraplayer") }.take(8)
                                            .joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                                        " caller=[$callerTrace]"
                                    } else ""
                                    android.util.Log.i(
                                        "AuraMovieRoute",
                                        "videoId=${vid.id} title=${vid.displayName.ifBlank { vid.title }} source=tv_folder durationMs=${vid.durationMs} folder=${vid.folderName} rel=${vid.relativePath} inMovies=$inMovies hardExcluded=$isHardExcluded ignored=$isIgnored excluded=$isExcluded mode=${settings.movieMetadataMode.name} reason=\"${detection?.reason.orEmpty()}\" target=$routeTarget$callerSuffix"
                                    )
                                    if (shouldOpenDetail) {
                                        onOpenMovieDetails(vid, selectedFolder.videos)
                                    } else {
                                        onPlayVideo(vid, selectedFolder.videos)
                                    }
                                }
                            )
                        }
                        contentState == "TAB_ALL_VIDEOS" -> {
                            TvVideosGridContent(
                                title = "All Videos",
                                subtitle = "${filteredVideos.size} ${if (filteredVideos.size == 1) "video" else "videos"}",
                                videos = filteredVideos,
                                settings = settings,
                                imageLoader = imageLoader,
                                playbackProgress = playbackProgress,
                                onPlayVideo = { vid ->
                                    val detection = runCatching { MovieDetectionEngine.evaluate(vid, settings) }.getOrNull()
                                    val isHardExcluded = MovieDetectionEngine.isHardExcludedCapture(vid)
                                    val inMovies = MovieDetectionEngine.isInsidePriorityMovieFolder(vid)
                                    val isIgnored = vid.id in settings.ignoredMetadataVideoIds &&
                                        vid.id !in settings.manualMovieVideoIds
                                    val isExcluded = detection?.isExcluded == true
                                    val shouldOpenDetail = detection?.isEligible == true
                                    val routeTarget = if (shouldOpenDetail) "MovieDetailScreen" else "VideoPlayerScreen"
                                    val callerSuffix = if (!shouldOpenDetail && inMovies && !isHardExcluded) {
                                        val callerTrace = Throwable().stackTrace.drop(1)
                                            .filter { it.className.startsWith("com.istiak.auraplayer") }.take(8)
                                            .joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                                        " caller=[$callerTrace]"
                                    } else ""
                                    android.util.Log.i(
                                        "AuraMovieRoute",
                                        "videoId=${vid.id} title=${vid.displayName.ifBlank { vid.title }} source=tv_all_videos durationMs=${vid.durationMs} folder=${vid.folderName} rel=${vid.relativePath} inMovies=$inMovies hardExcluded=$isHardExcluded ignored=$isIgnored excluded=$isExcluded mode=${settings.movieMetadataMode.name} reason=\"${detection?.reason.orEmpty()}\" target=$routeTarget$callerSuffix"
                                    )
                                    if (shouldOpenDetail) {
                                        onOpenMovieDetails(vid, filteredVideos)
                                    } else {
                                        onPlayVideo(vid, filteredVideos)
                                    }
                                },
                                onFocusVideo = { vid -> focusedBackdropVideo = vid }
                            )
                        }
                        contentState == "TAB_FOLDERS" -> {
                            TvFoldersOnlyContent(
                                folders = filteredFolders,
                                onOpenFolder = { folder -> activeFolderPath = folder.path },
                                onFocusFolder = { folder ->
                                    folder.videos.firstOrNull()?.let { focusedBackdropVideo = it }
                                }
                            )
                        }
                        else -> {
                            TvHomeOverviewContent(
                                featuredVideos = featuredVideos,
                                folders = filteredFolders,
                                dateTimeText = currentDateTimeText,
                                settings = settings,
                                imageLoader = imageLoader,
                                firstCardFocusRequester = if (featuredVideos.isNotEmpty()) initialFocusRequester else null,
                                onPlayFeatured = { item ->
                                    val vid = item.video
                                    val detection = runCatching { MovieDetectionEngine.evaluate(vid, settings) }.getOrNull()
                                    val isHardExcluded = MovieDetectionEngine.isHardExcludedCapture(vid)
                                    val inMovies = MovieDetectionEngine.isInsidePriorityMovieFolder(vid)
                                    val isIgnored = vid.id in settings.ignoredMetadataVideoIds &&
                                        vid.id !in settings.manualMovieVideoIds
                                    val isExcluded = detection?.isExcluded == true
                                    val shouldOpenDetail = detection?.isEligible == true
                                    val routeTarget = if (shouldOpenDetail) "MovieDetailScreen" else "VideoPlayerScreen"
                                    val callerSuffix = if (!shouldOpenDetail && inMovies && !isHardExcluded) {
                                        val callerTrace = Throwable().stackTrace.drop(1)
                                            .filter { it.className.startsWith("com.istiak.auraplayer") }.take(8)
                                            .joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                                        " caller=[$callerTrace]"
                                    } else ""
                                    android.util.Log.i(
                                        "AuraMovieRoute",
                                        "videoId=${vid.id} title=${vid.displayName.ifBlank { vid.title }} source=tv_featured durationMs=${vid.durationMs} folder=${vid.folderName} rel=${vid.relativePath} inMovies=$inMovies hardExcluded=$isHardExcluded ignored=$isIgnored excluded=$isExcluded mode=${settings.movieMetadataMode.name} reason=\"${detection?.reason.orEmpty()}\" target=$routeTarget$callerSuffix"
                                    )
                                    if (shouldOpenDetail) {
                                        onOpenMovieDetails(vid, filteredVideos)
                                    } else if (continueWatchingItems.any { it.video.id == vid.id }) {
                                        onResumeContinueWatching(vid)
                                    } else {
                                        onPlayVideo(vid, filteredVideos)
                                    }
                                },
                                onOpenFolder = { folder -> activeFolderPath = folder.path },
                                onFocusVideo = { vid -> focusedBackdropVideo = vid }
                            )
                        }
                    }
                }
            }
        }
        }

        // Bottom Remote Hint Bar
        TvRemoteHintBar(
            versionName = BuildConfig.VERSION_NAME,
            hintPrefix = if (showSubtitlePanel) {
                "[◄►▲▼] Navigate  •  [OK] Select / Adjust  •  [BACK] Return"
            } else {
                "[◄►▲▼] Navigate  •  [OK] Play/Open  •  [BACK] Exit"
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )
    }
}

@Composable
private fun TvTopNavigationBar(
    activeTab: TvNavTab,
    showSearchBar: Boolean,
    homeTabFocusRequester: FocusRequester?,
    onSelectTab: (TvNavTab) -> Unit,
    onToggleSearch: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp, vertical = 20.dp)
            .testTag("tv_top_navigation_bar")
    ) {
        // Left: Aura Player frosted blue "A" logo + bold title + spaced subtitle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.aura_logo),
                contentDescription = "Aura Player logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(12.dp),
                        ambientColor = TvAuraBlue.copy(alpha = 0.28f),
                        spotColor = TvAuraBlue.copy(alpha = 0.34f)
                    )
                    .clip(RoundedCornerShape(12.dp))
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Aura Player",
                    color = TvTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1
                )
                Text(
                    text = "LIQUID GLASS MEDIA ENGINE",
                    color = TvTextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp,
                    maxLines = 1
                )
            }
        }

        // Center: Rounded pill navigation bar [Home | All Videos | Folders | Aura Share] with sliding royal-blue pill
        val density = LocalDensity.current
        val tabBounds = remember { mutableStateOf(mapOf<TvNavTab, Pair<Float, Float>>()) }
        val activeBounds = tabBounds.value[activeTab]
        val indicatorOffsetDp by animateDpAsState(
            targetValue = with(density) { (activeBounds?.first ?: 0f).toDp() },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "tv_tab_pill_offset"
        )
        val indicatorWidthDp by animateDpAsState(
            targetValue = with(density) { (activeBounds?.second ?: 0f).toDp() },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "tv_tab_pill_width"
        )

        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    ambientColor = TvAuraBlue.copy(alpha = 0.08f),
                    spotColor = TvAuraBlue.copy(alpha = 0.12f)
                )
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.80f))
                .border(1.dp, TvGlassBorder, CircleShape)
                .padding(horizontal = 6.dp, vertical = 5.dp)
                .testTag("tv_nav_pill")
        ) {
            if (activeBounds != null && indicatorWidthDp > 0.dp) {
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffsetDp)
                        .width(indicatorWidthDp)
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(TvAuraBlue)
                        .testTag("tv_nav_sliding_indicator")
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TvNavTab.entries.forEach { tab ->
                    val isSelected = activeTab == tab
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) Color.White else TvTextSecondary,
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                        label = "tv_tab_content_color_${tab.name}"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                val x = coords.positionInParent().x
                                val w = coords.size.width.toFloat()
                                val current = tabBounds.value[tab]
                                if (current == null || kotlin.math.abs(current.first - x) > 0.5f || kotlin.math.abs(current.second - w) > 0.5f) {
                                    tabBounds.value = tabBounds.value + (tab to (x to w))
                                }
                            }
                            .then(
                                if (tab == TvNavTab.HOME && homeTabFocusRequester != null) {
                                    Modifier.focusRequester(homeTabFocusRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .tvFocusHighlight(
                                shape = CircleShape,
                                scaleOnFocus = 1.05f,
                                borderWidth = 2.dp,
                                borderColor = TvAuraBlue,
                                glowElevation = 6.dp
                            )
                            .clip(CircleShape)
                            .clickable(role = Role.Tab) { onSelectTab(tab) }
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                            .testTag("tv_nav_tab_${tab.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = tab.label,
                            color = contentColor,
                            fontSize = 13.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Right: Clean Search & Settings icon buttons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onToggleSearch,
                modifier = Modifier
                    .size(44.dp)
                    .tvFocusHighlight(
                        shape = CircleShape,
                        scaleOnFocus = 1.08f,
                        borderWidth = 2.dp,
                        borderColor = TvAuraBlue,
                        glowElevation = 6.dp
                    )
                    .clip(CircleShape)
                    .background(
                        if (showSearchBar) TvAuraBlue.copy(alpha = 0.14f)
                        else Color.White.copy(alpha = 0.80f)
                    )
                    .border(1.dp, TvGlassBorder, CircleShape)
                    .testTag("tv_search_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = if (showSearchBar) TvAuraBlue else TvTextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onOpenSubtitles,
                modifier = Modifier
                    .size(48.dp)
                    .tvFocusHighlight(
                        shape = CircleShape,
                        scaleOnFocus = 1.08f,
                        borderWidth = 2.dp,
                        borderColor = TvAuraBlue,
                        glowElevation = 6.dp
                    )
                    .testTag("tv_subtitles_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.80f))
                        .border(1.dp, TvGlassBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Subtitles,
                        contentDescription = "TV Subtitles and Contrast",
                        tint = TvTextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(44.dp)
                    .tvFocusHighlight(
                        shape = CircleShape,
                        scaleOnFocus = 1.08f,
                        borderWidth = 2.dp,
                        borderColor = TvAuraBlue,
                        glowElevation = 6.dp
                    )
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.80f))
                    .border(1.dp, TvGlassBorder, CircleShape)
                    .testTag("tv_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = TvTextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun TvSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClearOrClose: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, CircleShape, ambientColor = TvAuraBlue.copy(alpha = 0.08f))
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.90f))
            .border(1.dp, TvGlassSubtleBorder, CircleShape)
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .testTag("tv_search_bar")
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = TvAuraBlue,
            modifier = Modifier.size(19.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search videos or folders…",
                    color = TvTextMuted,
                    fontSize = 14.sp
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = TvTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(TvAuraBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("tv_search_input")
            )
        }
        IconButton(
            onClick = onClearOrClose,
            modifier = Modifier
                .size(32.dp)
                .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close search",
                tint = TvTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TvHomeOverviewContent(
    featuredVideos: List<ContinueWatchingItem>,
    folders: List<VideoFolder>,
    dateTimeText: String,
    settings: AppSettingsState,
    imageLoader: ImageLoader,
    firstCardFocusRequester: FocusRequester?,
    onPlayFeatured: (ContinueWatchingItem) -> Unit,
    onOpenFolder: (VideoFolder) -> Unit,
    onFocusVideo: (VideoItem) -> Unit = {}
) {
    val folderRows = remember(folders) { folders.chunked(4) }

    LazyColumn(
        contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 4.dp, bottom = 78.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("tv_home_content")
    ) {
        // Section 1: Continue Watching row with subtle current date & time on the right
        if (featuredVideos.isNotEmpty()) {
            item(key = "tv_continue_watching_section") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Continue Watching",
                            color = TvTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("tv_continue_watching_header")
                        )
                        Text(
                            text = dateTimeText,
                            color = TvTextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.testTag("tv_clock_label")
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tv_continue_watching_row")
                    ) {
                        itemsIndexed(
                            items = featuredVideos,
                            key = { _, item -> item.video.id }
                        ) { index, item ->
                            TvVideoThumbnailCard(
                                video = item.video,
                                progressFraction = item.progressRatio,
                                showThumbnails = settings.showVideoThumbnails,
                                imageLoader = imageLoader,
                                onClick = { onPlayFeatured(item) },
                                onFocused = { onFocusVideo(item.video) },
                                modifier = Modifier
                                    .width(244.dp)
                                    .then(
                                        if (index == 0 && firstCardFocusRequester != null) {
                                            Modifier.focusRequester(firstCardFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "tv_clock_only_header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = dateTimeText,
                        color = TvTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Section 2: Video Folders Grid
        if (folders.isNotEmpty()) {
            item(key = "tv_video_folders_header") {
                Text(
                    text = "Video Folders",
                    color = TvTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("tv_video_folders_header")
                )
            }

            itemsIndexed(
                items = folderRows,
                key = { rowIndex, _ -> "tv_folder_row_$rowIndex" }
            ) { _, rowFolders ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowFolders.forEach { folder ->
                        TvFolderCard(
                            folder = folder,
                            onClick = { onOpenFolder(folder) },
                            onFocused = { folder.videos.firstOrNull()?.let(onFocusVideo) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(4 - rowFolders.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else if (featuredVideos.isEmpty()) {
            item(key = "tv_empty_library") {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 80.dp)
                ) {
                    Text(
                        text = "No videos found",
                        color = TvTextSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun TvFoldersOnlyContent(
    folders: List<VideoFolder>,
    onOpenFolder: (VideoFolder) -> Unit,
    onFocusFolder: (VideoFolder) -> Unit = {}
) {
    val folderRows = remember(folders) { folders.chunked(4) }
    LazyColumn(
        contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 8.dp, bottom = 78.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "tv_all_folders_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Video Folders",
                    color = TvTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${folders.size} ${if (folders.size == 1) "folder" else "folders"}",
                    color = TvTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        itemsIndexed(
            items = folderRows,
            key = { rowIndex, _ -> "tv_only_folder_row_$rowIndex" }
        ) { _, rowFolders ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowFolders.forEach { folder ->
                    TvFolderCard(
                        folder = folder,
                        onClick = { onOpenFolder(folder) },
                        onFocused = { onFocusFolder(folder) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - rowFolders.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TvFolderDetailGrid(
    folder: VideoFolder,
    settings: AppSettingsState,
    imageLoader: ImageLoader,
    playbackProgress: PlaybackProgressSnapshot,
    onBack: () -> Unit,
    onPlayVideo: (VideoItem) -> Unit
) {
    val videoRows = remember(folder.videos) { folder.videos.chunked(4) }
    LazyColumn(
        contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 6.dp, bottom = 78.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "tv_folder_detail_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.06f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.85f))
                        .border(1.dp, TvGlassBorder, CircleShape)
                        .clickable(onClick = onBack)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TvTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Back",
                        color = TvTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = folder.name,
                    color = TvTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = formatTvFolderMeta(folder),
                    color = TvTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        itemsIndexed(
            items = videoRows,
            key = { rowIndex, _ -> "tv_detail_video_row_$rowIndex" }
        ) { _, rowVideos ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowVideos.forEach { video ->
                    TvVideoThumbnailCard(
                        video = video,
                        progressFraction = playbackProgress.progressRatioFor(video),
                        showThumbnails = settings.showVideoThumbnails,
                        imageLoader = imageLoader,
                        onClick = { onPlayVideo(video) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - rowVideos.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TvVideosGridContent(
    title: String,
    subtitle: String,
    videos: List<VideoItem>,
    settings: AppSettingsState,
    imageLoader: ImageLoader,
    playbackProgress: PlaybackProgressSnapshot,
    onPlayVideo: (VideoItem) -> Unit,
    onFocusVideo: (VideoItem) -> Unit = {}
) {
    val videoRows = remember(videos) { videos.chunked(4) }
    LazyColumn(
        contentPadding = PaddingValues(start = 40.dp, end = 40.dp, top = 8.dp, bottom = 78.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "tv_all_videos_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    color = TvTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = TvTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        itemsIndexed(
            items = videoRows,
            key = { rowIndex, _ -> "tv_all_video_row_$rowIndex" }
        ) { _, rowVideos ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowVideos.forEach { video ->
                    TvVideoThumbnailCard(
                        video = video,
                        progressFraction = playbackProgress.progressRatioFor(video),
                        showThumbnails = settings.showVideoThumbnails,
                        imageLoader = imageLoader,
                        onClick = { onPlayVideo(video) },
                        onFocused = { onFocusVideo(video) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - rowVideos.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TvVideoThumbnailCard(
    video: VideoItem,
    progressFraction: Float,
    showThumbnails: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {}
) {
    val context = LocalContext.current
    val thumbShape = RoundedCornerShape(16.dp)
    val safeProgress = progressFraction.coerceIn(0f, 1f)
    val displayTitle = remember(video.displayName, video.title) {
        video.title.ifBlank { video.displayName.substringBeforeLast('.') }
    }

    val cardInteractionSource = remember { MutableInteractionSource() }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .onFocusChanged { if (it.isFocused) onFocused() }
            .tvFocusHighlight(
                shape = RoundedCornerShape(18.dp),
                scaleOnFocus = 1.04f,
                borderWidth = 2.5.dp,
                borderColor = TvAuraBlue,
                glowElevation = 10.dp
            )
            .pressBounce(interactionSource = cardInteractionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = cardInteractionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick
            )
            .padding(4.dp)
            .testTag("tv_video_card_${video.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .shadow(
                    elevation = 6.dp,
                    shape = thumbShape,
                    ambientColor = TvAuraBlue.copy(alpha = 0.12f),
                    spotColor = Color.Black.copy(alpha = 0.14f)
                )
                .clip(thumbShape)
                .background(Color(0xFF1E293B))
        ) {
            if (showThumbnails) {
                val thumbnailKey = remember(
                    video.id,
                    video.uri,
                    video.filePath,
                    video.vaultFilePath,
                    video.durationMs,
                    video.dateModifiedSec,
                    video.isVaultItem,
                    video.width,
                    video.height,
                    video.rotationDegrees,
                    video.sizeBytes
                ) {
                    VideoThumbnailKey(
                        uri = video.uri,
                        filePath = video.filePath ?: video.vaultFilePath,
                        durationMs = video.durationMs,
                        dateModifiedSec = video.dateModifiedSec,
                        isVaultItem = video.isVaultItem,
                        width = video.width,
                        height = video.height,
                        orientationDegrees = video.rotationDegrees,
                        videoId = video.id,
                        fileSizeBytes = video.sizeBytes
                    )
                }
                val thumbnailRefreshGen by ThumbnailCacheManager.refreshGeneration.collectAsState()
                val request = remember(context, thumbnailKey, thumbnailRefreshGen) {
                    ImageRequest.Builder(context)
                        .data(thumbnailKey)
                        .size(480, 270)
                        .memoryCacheKey("${thumbnailKey.stableDiskKey}_r$thumbnailRefreshGen")
                        .diskCacheKey(thumbnailKey.stableDiskKey)
                        .crossfade(180)
                        .build()
                }
                var isThumbLoading by remember(thumbnailKey, thumbnailRefreshGen) { mutableStateOf(true) }
                AuraLiquidShimmerPlaceholder(
                    isDark = false,
                    animate = isThumbLoading
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = TvAuraBlue.copy(alpha = 0.34f),
                        modifier = Modifier.size(34.dp)
                    )
                }
                AsyncImage(
                    model = request,
                    imageLoader = imageLoader,
                    contentDescription = displayTitle,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    onLoading = { isThumbLoading = true },
                    onSuccess = { isThumbLoading = false },
                    onError = { isThumbLoading = false },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = displayTitle,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            // Duration badge bottom-right
            if (video.durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = if (safeProgress > 0.01f) 10.dp else 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = video.formattedDuration,
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Subtle playback progress bar along bottom edge
            if (safeProgress > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.Black.copy(alpha = 0.42f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(safeProgress)
                            .background(TvAuraBlue)
                    )
                }
            }
        }

        // Clean single-line truncated title underneath
        Text(
            text = displayTitle,
            color = TvTextPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun TvFolderCard(
    folder: VideoFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {}
) {
    val cardShape = RoundedCornerShape(18.dp)
    val metadataText = remember(folder) { formatTvFolderMeta(folder) }

    val cardInteractionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .onFocusChanged { if (it.isFocused) onFocused() }
            .tvFocusHighlight(
                shape = cardShape,
                scaleOnFocus = 1.04f,
                borderWidth = 2.5.dp,
                borderColor = TvAuraBlue,
                glowElevation = 10.dp
            )
            .pressBounce(interactionSource = cardInteractionSource, pressedScale = 0.96f)
            .shadow(
                elevation = 4.dp,
                shape = cardShape,
                ambientColor = TvAuraBlue.copy(alpha = 0.07f),
                spotColor = TvAuraBlue.copy(alpha = 0.10f)
            )
            .clip(cardShape)
            .background(TvGlassCardBg)
            .border(1.dp, TvGlassBorder, cardShape)
            .clickable(
                interactionSource = cardInteractionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("tv_folder_card_${folder.name}")
    ) {
        PremiumFolderIcon(
            width = 48.dp,
            height = 40.dp
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = folder.name,
                color = TvTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = metadataText,
                color = TvTextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TvRemoteHintBar(
    versionName: String,
    modifier: Modifier = Modifier,
    hintPrefix: String = "[◄►▲▼] Navigate  •  [OK] Play/Open  •  [BACK] Exit"
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = TvAuraBlue.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.84f))
            .border(1.dp, TvGlassBorder, CircleShape)
            .padding(horizontal = 22.dp, vertical = 8.dp)
            .testTag("tv_remote_hint_bar")
    ) {
        Text(
            text = "$hintPrefix  •  Aura Player v$versionName",
            color = TvTextSecondary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.2.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun TvPermissionEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 64.dp)
    ) {
        Text(
            text = title,
            color = TvTextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = subtitle,
            color = TvTextSecondary,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onAction,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = TvAuraBlue,
                contentColor = Color.White
            ),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
            modifier = Modifier.tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.05f)
        ) {
            Text(
                text = actionLabel,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun PlaybackProgressSnapshot.progressRatioFor(video: VideoItem): Float {
    val entry = findProgress(video) ?: return 0f
    val durationMs = entry.totalDurationMs.takeIf { it > 0L } ?: video.durationMs
    if (durationMs <= 0L || entry.savedPositionMs <= 0L) return 0f
    return (entry.savedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

private fun formatTvFolderMeta(folder: VideoFolder): String {
    val countLabel = "${folder.videoCount} ${if (folder.videoCount == 1) "video" else "videos"}"
    return buildList {
        add(countLabel)
        add(folder.formattedTotalSize)
        if (folder.totalDurationMs > 0L) {
            add(folder.formattedTotalDuration)
        }
    }.joinToString(" • ")
}

private fun formatTvDateTime(): String {
    val formatter = SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault())
    return formatter.format(Date())
}
