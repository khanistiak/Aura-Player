package com.istiak.auraplayer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.istiak.auraplayer.ui.components.ExpressivePullToRefreshBox
import com.istiak.auraplayer.ui.components.ScrollAwareFixedHeader
import com.istiak.auraplayer.ui.components.recordFrostedBackdrop
import com.istiak.auraplayer.ui.components.rememberScrollAwareGlassLayout
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SaRoyalBlue = Color(0xFF2563EB)
private val SaSkyBlue = Color(0xFF4DA3FF)
private val SaWarningAmber = Color(0xFFD97706)
private val SaCriticalCoral = Color(0xFFDC2626)

@Composable
fun StorageAnalyticsScreen(
    videos: List<VideoItem>,
    folders: List<VideoFolder>,
    mountedStorageVolumes: List<StorageVolumeOption>,
    vaultManager: PrivateVaultManager,
    hapticFeedbackEnabled: Boolean = true,
    onOpenFolder: (VideoFolder) -> Unit,
    onOpenLibrary: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onRequestDeleteVideos: (List<VideoItem>) -> Unit,
    onConfirmDeleteVideos: (List<VideoItem>) -> Unit = onRequestDeleteVideos,
    onClearThumbnailCache: suspend () -> Unit,
    onRescanLibrary: () -> Unit,
    onBack: () -> Unit,
    onShowCapsuleToast: (String) -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val imageLoader = remember(context) { ThumbnailCacheManager.getSharedImageLoader(context) }
    val thumbRefreshGen by ThumbnailCacheManager.refreshGeneration.collectAsState()

    var snapshot by remember { mutableStateOf<StorageAnalyticsSnapshot?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showDuplicatesDialog by remember { mutableStateOf(false) }
    var showDownloadsDialog by remember { mutableStateOf(false) }
    var deleteDialogVideo by remember { mutableStateOf<VideoItem?>(null) }

    LaunchedEffect(videos, folders, mountedStorageVolumes, refreshTrigger) {
        val isManualRefresh = snapshot != null && refreshTrigger > 0
        if (isManualRefresh) isRefreshing = true
        val computed = computeStorageAnalytics(
            context = context,
            videos = videos,
            folders = folders,
            mountedVolumes = mountedStorageVolumes,
            vaultManager = vaultManager
        )
        snapshot = computed
        if (isManualRefresh) {
            delay(260)
            isRefreshing = false
        }
    }

    val listState = rememberLazyListState()
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val scrollLayout = rememberScrollAwareGlassLayout(
        listState = listState,
        defaultHeaderHeight = 64.dp,
        extraTopGap = 6.dp,
        bottomPadding = navBottomDp + 28.dp,
        horizontalPadding = 12.dp
    )

    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else palette.outlineBorder.copy(alpha = 0.70f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (isDark) Color(0xFF0A1124).copy(alpha = 0.25f)
                else Color(0xFFF2F6FD).copy(alpha = 0.55f)
            )
            .testTag("storage_analytics_screen")
    ) {
        ExpressivePullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { refreshTrigger++ },
            headerTopPadding = statusTopDp + 66.dp,
            isAtTop = { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 },
            indicatorTestTag = "storage_analytics_pull_refresh"
        ) {
            LazyColumn(
                state = listState,
                contentPadding = scrollLayout.contentPadding,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .recordFrostedBackdrop(
                        backdropState = scrollLayout.backdropState,
                        scrollableState = listState,
                        contentLayerOverride = scrollLayout.contentGraphicsLayer
                    )
            ) {
                val data = snapshot
                if (data == null) {
                    item(key = "shimmer_loading") {
                        StorageAnalyticsShimmerSkeleton()
                    }
                } else {
                    // 1. Storage Volumes Card
                    item(key = "storage_volumes") {
                        StorageFrostedSection(title = "| Storage Volumes") {
                            if (data.volumes.isEmpty()) {
                                EmptyAnalyticsRow(
                                    icon = Icons.Rounded.Storage,
                                    message = "No mounted storage volumes reported"
                                )
                            } else {
                                data.volumes.forEachIndexed { index, vol ->
                                    StorageVolumeRow(volume = vol)
                                    if (index < data.volumes.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = dividerColor,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Aura Player Breakdown Card
                    item(key = "aura_breakdown") {
                        StorageFrostedSection(
                            title = "| Aura Player Breakdown",
                            trailingBadge = formatStorageBytes(data.totalAuraTrackedBytes)
                        ) {
                            BreakdownKeyValueRow(
                                icon = Icons.Rounded.VideoLibrary,
                                iconTint = SaRoyalBlue,
                                label = "Indexed Video Library",
                                subtitle = "${data.indexedVideoCount} video${if (data.indexedVideoCount == 1) "" else "s"}",
                                value = formatStorageBytes(data.indexedLibraryBytes),
                                testTag = "breakdown_row_library",
                                onClick = onOpenLibrary
                            )
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = dividerColor,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                            BreakdownKeyValueRow(
                                icon = Icons.Rounded.Download,
                                iconTint = Color(0xFF0284C7),
                                label = "Offline Downloads",
                                subtitle = if (data.offlineDownloadsCount > 0) {
                                    "${data.offlineDownloadsCount} file${if (data.offlineDownloadsCount == 1) "" else "s"} in Download"
                                } else {
                                    "Unused"
                                },
                                value = formatStorageBytes(data.offlineDownloadsBytes),
                                testTag = "breakdown_row_downloads",
                                onClick = { showDownloadsDialog = true }
                            )
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = dividerColor,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                            BreakdownKeyValueRow(
                                icon = Icons.Rounded.Lock,
                                iconTint = Color(0xFF7C3AED),
                                label = "Private Encrypted Vault",
                                subtitle = if (data.vaultCount > 0) {
                                    "${data.vaultCount} locked video${if (data.vaultCount == 1) "" else "s"}"
                                } else {
                                    "Empty"
                                },
                                value = formatStorageBytes(data.vaultBytes),
                                testTag = "breakdown_row_vault",
                                onClick = onOpenVault
                            )
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = dividerColor,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                            BreakdownKeyValueRow(
                                icon = Icons.Rounded.Cached,
                                iconTint = Color(0xFF0D9488),
                                label = "Thumbnail Cache",
                                subtitle = "Tap to clear cached frames",
                                value = formatStorageBytes(data.thumbnailCacheBytes),
                                testTag = "breakdown_row_thumbnail_cache",
                                onClick = {
                                    if (data.thumbnailCacheBytes <= 0L) {
                                        onShowCapsuleToast("Thumbnail cache is already clean")
                                    } else {
                                        showClearCacheDialog = true
                                    }
                                }
                            )
                        }
                    }

                    // 3. Cleanup Tools Card
                    item(key = "cleanup_tools") {
                        StorageFrostedSection(title = "| Cleanup Tools") {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                CleanupPillChip(
                                    icon = Icons.Rounded.FileCopy,
                                    label = if (data.duplicateGroups.isNotEmpty()) {
                                        "Review Duplicates (${data.duplicateGroups.size})"
                                    } else {
                                        "Review Duplicates"
                                    },
                                    accentColor = if (data.duplicateGroups.isNotEmpty()) SaWarningAmber else SaRoyalBlue,
                                    testTag = "cleanup_chip_duplicates",
                                    onClick = { showDuplicatesDialog = true }
                                )
                                CleanupPillChip(
                                    icon = Icons.Rounded.Download,
                                    label = if (data.downloadVideos.isNotEmpty()) {
                                        "Review Downloads (${data.downloadVideos.size})"
                                    } else {
                                        "Review Downloads"
                                    },
                                    accentColor = Color(0xFF0284C7),
                                    testTag = "cleanup_chip_downloads",
                                    onClick = { showDownloadsDialog = true }
                                )
                                CleanupPillChip(
                                    icon = Icons.Rounded.CleaningServices,
                                    label = if (data.thumbnailCacheBytes > 0L) {
                                        "Clear Cache (${formatStorageBytes(data.thumbnailCacheBytes)})"
                                    } else {
                                        "Clear Cache"
                                    },
                                    accentColor = SaRoyalBlue,
                                    isPrimary = data.thumbnailCacheBytes > 0L,
                                    testTag = "cleanup_chip_clear_cache",
                                    onClick = {
                                        if (data.thumbnailCacheBytes <= 0L) {
                                            onShowCapsuleToast("Thumbnail cache is already clean")
                                        } else {
                                            showClearCacheDialog = true
                                        }
                                    }
                                )
                                CleanupPillChip(
                                    icon = Icons.Rounded.CloudDone,
                                    label = "Rescan Library",
                                    accentColor = Color(0xFF0D9488),
                                    testTag = "cleanup_chip_rescan",
                                    onClick = {
                                        onRescanLibrary()
                                        refreshTrigger++
                                        onShowCapsuleToast("Rescanning video library…")
                                    }
                                )
                            }
                        }
                    }

                    // 4. Largest Folders Section
                    item(key = "largest_folders") {
                        StorageFrostedSection(
                            title = "| Largest Folders",
                            trailingBadge = if (data.largestFolders.isNotEmpty()) "${data.largestFolders.size} shown" else null
                        ) {
                            if (data.largestFolders.isEmpty()) {
                                EmptyAnalyticsRow(
                                    icon = Icons.Rounded.Folder,
                                    message = "No indexed video folders yet"
                                )
                            } else {
                                val maxFolderBytes = data.largestFolders.maxOf { it.totalSizeBytes }.coerceAtLeast(1L)
                                data.largestFolders.forEachIndexed { index, folder ->
                                    LargestFolderRow(
                                        rank = index + 1,
                                        folder = folder,
                                        fractionOfMax = (folder.totalSizeBytes.toFloat() / maxFolderBytes.toFloat())
                                            .coerceIn(0.04f, 1f),
                                        onClick = { onOpenFolder(folder) }
                                    )
                                    if (index < data.largestFolders.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = dividerColor,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Largest Videos Section
                    item(key = "largest_videos") {
                        StorageFrostedSection(
                            title = "| Largest Videos",
                            trailingBadge = if (data.largestVideos.isNotEmpty()) "Top ${data.largestVideos.size}" else null
                        ) {
                            if (data.largestVideos.isEmpty()) {
                                EmptyAnalyticsRow(
                                    icon = Icons.Rounded.Movie,
                                    message = "No videos found in your library"
                                )
                            } else {
                                data.largestVideos.forEachIndexed { index, video ->
                                    key(video.id) {
                                        LargestVideoRow(
                                            video = video,
                                            imageLoader = imageLoader,
                                            thumbRefreshGen = thumbRefreshGen,
                                            hapticFeedbackEnabled = hapticFeedbackEnabled,
                                            onClick = { onPlayVideo(video, data.largestVideos) },
                                            onLongClick = {
                                                if (hapticFeedbackEnabled) {
                                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                                deleteDialogVideo = video
                                            },
                                            onSwipeDelete = {
                                                deleteDialogVideo = video
                                            }
                                        )
                                    }
                                    if (index < data.largestVideos.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = dividerColor,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Frozen Liquid Glass Header
        ScrollAwareFixedHeader(
            layoutState = scrollLayout,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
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
                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.06f)
                        .testTag("storage_analytics_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.brandTitleColor
                    )
                }
                Text(
                    text = "Storage Analytics",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.brandTitleColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { if (!isRefreshing) refreshTrigger++ },
                    modifier = Modifier
                        .size(48.dp)
                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.06f)
                        .testTag("storage_analytics_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh storage stats",
                        tint = if (isRefreshing) SaRoyalBlue else palette.brandTitleColor
                    )
                }
            }
        }
    }

    if (showClearCacheDialog) {
        ClearCacheConfirmDialog(
            cacheBytes = snapshot?.thumbnailCacheBytes ?: 0L,
            onConfirm = {
                showClearCacheDialog = false
                coroutineScope.launch {
                    onClearThumbnailCache()
                    snapshot = snapshot?.copy(thumbnailCacheBytes = 0L)
                    refreshTrigger++
                    onShowCapsuleToast("Thumbnail cache cleared")
                }
            },
            onDismiss = { showClearCacheDialog = false }
        )
    }

    if (showDuplicatesDialog) {
        ReviewDuplicatesDialog(
            groups = snapshot?.duplicateGroups.orEmpty(),
            onPlayVideo = onPlayVideo,
            onRequestDelete = onRequestDeleteVideos,
            onDismiss = { showDuplicatesDialog = false }
        )
    }

    if (showDownloadsDialog) {
        ReviewDownloadsDialog(
            downloads = snapshot?.downloadVideos.orEmpty(),
            onPlayVideo = onPlayVideo,
            onRequestDelete = onRequestDeleteVideos,
            onDismiss = { showDownloadsDialog = false }
        )
    }

    deleteDialogVideo?.let { target ->
        LargestVideoActionDialog(
            video = target,
            onDelete = {
                deleteDialogVideo = null
                onConfirmDeleteVideos(listOf(target))
            },
            onDismiss = { deleteDialogVideo = null }
        )
    }
}

@Composable
private fun StorageFrostedSection(
    title: String,
    trailingBadge: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val cardShape = RoundedCornerShape(20.dp)
    val cardBg = if (isDark) {
        palette.sheetBackground.copy(alpha = 0.84f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }
    val borderBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.22f), SaRoyalBlue.copy(alpha = 0.18f))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.96f), palette.outlineBorder.copy(alpha = 0.72f))
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, bottom = 7.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDark) SaSkyBlue else SaRoyalBlue,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (!trailingBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SaRoyalBlue.copy(alpha = if (isDark) 0.22f else 0.10f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = trailingBadge,
                        fontSize = 11.5.sp,
                        color = if (isDark) SaSkyBlue else SaRoyalBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 6.dp,
                    shape = cardShape,
                    ambientColor = SaRoyalBlue.copy(alpha = if (isDark) 0.28f else 0.08f),
                    spotColor = SaRoyalBlue.copy(alpha = if (isDark) 0.28f else 0.10f)
                )
                .clip(cardShape)
                .background(cardBg)
                .border(1.dp, borderBrush, cardShape),
            content = content
        )
    }
}

@Composable
private fun StorageVolumeRow(volume: StorageVolumeStat) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val animatedProgress by animateFloatAsState(
        targetValue = volume.usedFraction,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "volume_progress"
    )
    val icon = when (volume.kind) {
        StorageVolumeKind.INTERNAL -> Icons.Rounded.Storage
        StorageVolumeKind.SD_CARD -> Icons.Rounded.SdStorage
        StorageVolumeKind.USB_OTG -> Icons.Rounded.Usb
    }
    val barColor = when {
        volume.usedPercent >= 92 -> SaCriticalCoral
        volume.usedPercent >= 80 -> SaWarningAmber
        else -> SaRoyalBlue
    }
    val trackColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFE4ECFA)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnalyticsIconBadge(icon = icon, tint = barColor)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = volume.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.primaryText,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatStorageBytes(volume.freeBytes)} free / ${formatStorageBytes(volume.totalBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(barColor.copy(alpha = if (isDark) 0.22f else 0.11f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${volume.usedPercent}%",
                    fontSize = 12.sp,
                    color = if (isDark && barColor == SaRoyalBlue) SaSkyBlue else barColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(11.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(100.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = if (barColor == SaRoyalBlue) {
                                listOf(SaRoyalBlue, SaSkyBlue)
                            } else {
                                listOf(barColor, barColor.copy(alpha = 0.78f))
                            }
                        )
                    )
            )
        }
    }
}

@Composable
private fun BreakdownKeyValueRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    subtitle: String,
    value: String,
    testTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalExtendedPalette.current
    val rowModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 58.dp)
        .then(
            if (onClick != null) {
                Modifier
                    .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.02f)
                    .clickable(onClick = onClick)
            } else {
                Modifier
            }
        )
        .padding(horizontal = 14.dp, vertical = 10.dp)
        .then(if (!testTag.isNullOrBlank()) Modifier.testTag(testTag) else Modifier)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = rowModifier
    ) {
        AnalyticsIconBadge(icon = icon, tint = iconTint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryText,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.primaryText,
            fontWeight = FontWeight.Bold
        )
        if (onClick != null) {
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CleanupPillChip(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    isPrimary: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 550f),
        label = "cleanup_chip_scale"
    )

    val chipShape = RoundedCornerShape(100.dp)
    val bgColor = when {
        isPrimary -> SaRoyalBlue
        isDark -> accentColor.copy(alpha = 0.16f)
        else -> accentColor.copy(alpha = 0.10f)
    }
    val contentColor = when {
        isPrimary -> Color.White
        isDark && accentColor == SaRoyalBlue -> SaSkyBlue
        else -> accentColor
    }
    val borderColor = if (isPrimary) {
        SaSkyBlue.copy(alpha = 0.45f)
    } else {
        accentColor.copy(alpha = if (isDark) 0.30f else 0.24f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .tvFocusHighlight(shape = chipShape, scaleOnFocus = 1.04f)
            .clip(chipShape)
            .background(bgColor)
            .border(1.dp, borderColor, chipShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = contentColor.copy(alpha = 0.22f)),
                onClick = onClick
            )
            .padding(horizontal = 15.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun LargestFolderRow(
    rank: Int,
    folder: VideoFolder,
    fractionOfMax: Float,
    onClick: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val trackColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE7EFFA)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.02f)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("largest_folder_row_$rank")
    ) {
        Text(
            text = "$rank",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = palette.secondaryText,
            modifier = Modifier.width(18.dp)
        )
        AnalyticsIconBadge(icon = Icons.Rounded.Folder, tint = SaRoyalBlue)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${folder.name} (${folder.videoCount})",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fractionOfMax)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(100.dp))
                        .background(Brush.horizontalGradient(listOf(SaRoyalBlue, SaSkyBlue)))
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = formatStorageBytes(folder.totalSizeBytes),
            style = MaterialTheme.typography.bodySmall,
            color = palette.primaryText,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open folder",
            tint = palette.secondaryText,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun LargestVideoRow(
    video: VideoItem,
    imageLoader: coil.ImageLoader,
    thumbRefreshGen: Int,
    hapticFeedbackEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeDelete: () -> Unit
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val rowSurfaceBg = if (isDark) palette.sheetBackground else Color.White
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                if (hapticFeedbackEnabled) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onSwipeDelete()
            }
            false
        }
    )
    val thumbKey = remember(video.id, video.uri, video.dateModifiedSec, video.sizeBytes, thumbRefreshGen) {
        VideoThumbnailKey(
            uri = video.uri,
            filePath = video.filePath,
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
    val imageRequest = remember(context, thumbKey) {
        ImageRequest.Builder(context)
            .data(thumbKey)
            .crossfade(180)
            .build()
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val isSwipingLeft = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart ||
                dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSwipingLeft) SaCriticalCoral else Color.Transparent)
                    .padding(horizontal = 20.dp)
            ) {
                if (isSwipingLeft) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete video",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Delete",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("largest_video_swipe_${video.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 66.dp)
                .background(rowSurfaceBg)
                .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.02f)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(horizontal = 14.dp, vertical = 9.dp)
                .testTag("largest_video_row_${video.id}")
        ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(66.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE7EFFA))
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = palette.secondaryText.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp)
            )
            AsyncImage(
                model = imageRequest,
                imageLoader = imageLoader,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.displayName.ifBlank { video.title },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryText,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${video.folderName} · ${video.resolutionTag} · ${video.formattedDuration}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = formatStorageBytes(video.sizeBytes),
            style = MaterialTheme.typography.bodySmall,
            color = if (isDark) SaSkyBlue else SaRoyalBlue,
            fontWeight = FontWeight.Bold
        )
        }
    }
}

@Composable
private fun AnalyticsIconBadge(
    icon: ImageVector,
    tint: Color
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.12f))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun EmptyAnalyticsRow(
    icon: ImageVector,
    message: String
) {
    val palette = LocalExtendedPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.secondaryText.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText
        )
    }
}

@Composable
private fun StorageAnalyticsShimmerSkeleton() {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val transition = rememberInfiniteTransition(label = "sa_shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sa_shimmer_shift"
    )
    val baseColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFFE3ECFA)
    val highlightColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFF6F9FF)
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(shift - 300f, 0f),
        end = Offset(shift, 120f)
    )
    val cardShape = RoundedCornerShape(20.dp)
    val cardBg = if (isDark) palette.sheetBackground.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.80f)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf(108.dp, 224.dp, 76.dp, 180.dp).forEach { blockHeight ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(blockHeight)
                    .clip(cardShape)
                    .background(cardBg)
                    .border(
                        1.dp,
                        if (isDark) Color.White.copy(alpha = 0.10f) else palette.outlineBorder.copy(alpha = 0.6f),
                        cardShape
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(shimmerBrush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(shimmerBrush)
                    )
                    if (blockHeight >= 150.dp) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.82f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(shimmerBrush)
                        )
                    }
                }
            }
        }
    }
}
