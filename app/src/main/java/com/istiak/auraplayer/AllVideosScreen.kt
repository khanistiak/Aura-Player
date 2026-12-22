package com.istiak.auraplayer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import com.istiak.auraplayer.ui.components.ScrollAwareGlassLayoutState
import com.istiak.auraplayer.ui.components.recordFrostedBackdrop
import com.istiak.auraplayer.ui.components.rememberStaggeredEntryTracker
import com.istiak.auraplayer.ui.components.staggeredFirstLoadEntry
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette

/**
 * High-FPS All Videos Library View (`AllVideosScreen.kt`):
 * - Uses stable `key = { it.id }` and `contentType = { "video_item" }` on every `LazyColumn` and
 *   `LazyVerticalGrid` item for zero-jank 60/120fps scrolling.
 * - Remembers per-row click/long-press/action-sheet callbacks so scrolling rows skip unnecessary
 *   recompositions.
 * - Records the live backdrop via `recordFrostedBackdrop` without per-frame state mutations.
 */
@Composable
fun AllVideosScreen(
    videos: List<VideoItem>,
    isFilterActive: Boolean,
    isGridLayout: Boolean,
    listState: LazyListState,
    gridState: LazyGridState,
    scrollLayout: ScrollAwareGlassLayoutState,
    listContentPadding: PaddingValues,
    settings: AppSettingsState,
    imageLoader: ImageLoader,
    playbackProgress: PlaybackProgressSnapshot,
    selectedIds: Set<Long>,
    isMultiSelectMode: Boolean,
    onToggleVideoSelection: (VideoItem) -> Unit,
    onToggleFolderSelection: (List<VideoItem>) -> Unit = {},
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onOpenVideoMenu: (VideoItem) -> Unit,
    groupedLibraryResult: GroupedLibraryResult = buildGroupedLibraryEntries(
        videos = videos,
        groupingEnabled = settings.groupSeriesEnabled,
        playbackProgress = playbackProgress,
        settings = settings
    ),
    onToggleGroupSeries: (Boolean) -> Unit = {},
    onOpenSeries: (SeriesGroup) -> Unit = {},
    continueWatchingItems: List<ContinueWatchingItem> = emptyList(),
    onResumeContinueWatching: (ContinueWatchingItem) -> Unit = {},
    onDismissContinueWatching: (ContinueWatchingItem) -> Unit = {},
    recordBackdrop: Boolean = true,
    modifier: Modifier = Modifier
) {
    val entries = groupedLibraryResult.entries
    val effectiveBackdropState = if (recordBackdrop) scrollLayout.backdropState else null
    val effectiveContentLayer = if (recordBackdrop) scrollLayout.contentGraphicsLayer else null
    val gridEntryTracker = rememberStaggeredEntryTracker("all_videos_grid_$isGridLayout")
    val listEntryTracker = rememberStaggeredEntryTracker("all_videos_list_$isGridLayout")

    if (isGridLayout) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 165.dp),
            contentPadding = listContentPadding,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = modifier
                .fillMaxSize()
                .recordFrostedBackdrop(
                    backdropState = effectiveBackdropState,
                    scrollableState = gridState,
                    contentLayerOverride = effectiveContentLayer
                )
                .testTag("videos_grid")
        ) {
            if (continueWatchingItems.isNotEmpty() && !isFilterActive) {
                item(
                    span = { GridItemSpan(maxLineSpan) },
                    key = "continue_watching_strip",
                    contentType = "continue_watching_strip"
                ) {
                    ContinueWatchingStrip(
                        items = continueWatchingItems,
                        settings = settings,
                        imageLoader = imageLoader,
                        onResumeVideo = onResumeContinueWatching,
                        onDismissItem = onDismissContinueWatching,
                        inGridContainer = true
                    )
                }
            }
            if (videos.isNotEmpty()) {
                item(
                    span = { GridItemSpan(maxLineSpan) },
                    key = "group_series_toggle_row",
                    contentType = "group_series_toggle"
                ) {
                    GroupSeriesToggleChipRow(
                        groupSeriesEnabled = settings.groupSeriesEnabled,
                        detectedSeriesCount = groupedLibraryResult.detectedSeriesCount,
                        onToggleGroupSeries = onToggleGroupSeries,
                        inGridContainer = true
                    )
                }
            }
            if (videos.isEmpty() && isFilterActive) {
                item(
                    span = { GridItemSpan(maxLineSpan) },
                    key = "empty_filter_library_grid",
                    contentType = "empty_notice"
                ) {
                    AllVideosFilteredEmptyNotice()
                }
            }
            itemsIndexed(
                items = entries,
                key = { _, entry -> entry.stableKey },
                contentType = { _, entry ->
                    when (entry) {
                        is LibraryDisplayEntry.Series -> "series_item"
                        is LibraryDisplayEntry.StandaloneVideo -> "video_item"
                    }
                }
            ) { index, entry ->
                val staggerModifier = Modifier.staggeredFirstLoadEntry(
                    itemKey = entry.stableKey,
                    index = index,
                    tracker = gridEntryTracker,
                    isListAtTop = gridState.firstVisibleItemIndex == 0
                )
                when (entry) {
                    is LibraryDisplayEntry.Series -> {
                        val series = entry.group
                        val isSeriesSelected = series.episodes.isNotEmpty() &&
                            series.episodes.all { it.video.id in selectedIds }
                        val onOpenCallback = remember(series, isMultiSelectMode, onToggleFolderSelection, onOpenSeries) {
                            {
                                if (isMultiSelectMode) onToggleFolderSelection(series.orderedPlaylist)
                                else onOpenSeries(series)
                            }
                        }
                        val onLongPressCallback = remember(series, onToggleFolderSelection) {
                            { onToggleFolderSelection(series.orderedPlaylist) }
                        }
                        androidx.compose.foundation.layout.Box(modifier = staggerModifier) {
                            SeriesGroupGridCard(
                                series = series,
                                settings = settings,
                                imageLoader = imageLoader,
                                isSelected = isSeriesSelected,
                                onOpenSeries = onOpenCallback,
                                onLongPress = onLongPressCallback
                            )
                        }
                    }
                    is LibraryDisplayEntry.StandaloneVideo -> {
                        val video = entry.video
                        val isSelected = video.id in selectedIds
                        val onPlayCallback = remember(video, videos, isMultiSelectMode, onToggleVideoSelection, onPlayVideo) {
                            {
                                if (isMultiSelectMode) onToggleVideoSelection(video)
                                else onPlayVideo(video, videos)
                            }
                        }
                        val onLongPressCallback = remember(video, onToggleVideoSelection) {
                            { onToggleVideoSelection(video) }
                        }
                        val onMenuCallback = remember(video, isMultiSelectMode, onToggleVideoSelection, onOpenVideoMenu) {
                            {
                                if (isMultiSelectMode) onToggleVideoSelection(video)
                                else onOpenVideoMenu(video)
                            }
                        }
                        androidx.compose.foundation.layout.Box(modifier = staggerModifier) {
                            DirectoryVideoGridCard(
                                video = video,
                                settings = settings,
                                imageLoader = imageLoader,
                                playbackProgress = playbackProgress,
                                isSelected = isSelected,
                                onPlay = onPlayCallback,
                                onLongPress = onLongPressCallback,
                                onOpenMenu = onMenuCallback
                            )
                        }
                    }
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = scrollLayout.contentPadding,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = modifier
                .fillMaxSize()
                .recordFrostedBackdrop(
                    effectiveBackdropState,
                    listState,
                    effectiveContentLayer
                )
                .testTag("videos_list")
        ) {
            if (continueWatchingItems.isNotEmpty() && !isFilterActive) {
                item(
                    key = "continue_watching_strip",
                    contentType = "continue_watching_strip"
                ) {
                    ContinueWatchingStrip(
                        items = continueWatchingItems,
                        settings = settings,
                        imageLoader = imageLoader,
                        onResumeVideo = onResumeContinueWatching,
                        onDismissItem = onDismissContinueWatching,
                        inGridContainer = false
                    )
                }
            }
            if (videos.isNotEmpty()) {
                item(
                    key = "group_series_toggle_row",
                    contentType = "group_series_toggle"
                ) {
                    GroupSeriesToggleChipRow(
                        groupSeriesEnabled = settings.groupSeriesEnabled,
                        detectedSeriesCount = groupedLibraryResult.detectedSeriesCount,
                        onToggleGroupSeries = onToggleGroupSeries,
                        inGridContainer = false
                    )
                }
            }
            if (videos.isEmpty() && isFilterActive) {
                item(
                    key = "empty_filter_library_list",
                    contentType = "empty_notice"
                ) {
                    AllVideosFilteredEmptyNotice()
                }
            }
            itemsIndexed(
                items = entries,
                key = { _, entry -> entry.stableKey },
                contentType = { _, entry ->
                    when (entry) {
                        is LibraryDisplayEntry.Series -> "series_item"
                        is LibraryDisplayEntry.StandaloneVideo -> "video_item"
                    }
                }
            ) { index, entry ->
                val staggerModifier = Modifier.staggeredFirstLoadEntry(
                    itemKey = entry.stableKey,
                    index = index,
                    tracker = listEntryTracker,
                    isListAtTop = listState.firstVisibleItemIndex == 0
                )
                when (entry) {
                    is LibraryDisplayEntry.Series -> {
                        val series = entry.group
                        val isSeriesSelected = series.episodes.isNotEmpty() &&
                            series.episodes.all { it.video.id in selectedIds }
                        val onOpenCallback = remember(series, isMultiSelectMode, onToggleFolderSelection, onOpenSeries) {
                            {
                                if (isMultiSelectMode) onToggleFolderSelection(series.orderedPlaylist)
                                else onOpenSeries(series)
                            }
                        }
                        val onLongPressCallback = remember(series, onToggleFolderSelection) {
                            { onToggleFolderSelection(series.orderedPlaylist) }
                        }
                        SeriesGroupCard(
                            series = series,
                            settings = settings,
                            imageLoader = imageLoader,
                            isSelected = isSeriesSelected,
                            onOpenSeries = onOpenCallback,
                            onLongPress = onLongPressCallback,
                            modifier = staggerModifier
                        )
                    }
                    is LibraryDisplayEntry.StandaloneVideo -> {
                        val video = entry.video
                        val isSelected = video.id in selectedIds
                        val onPlayCallback = remember(video, videos, isMultiSelectMode, onToggleVideoSelection, onPlayVideo) {
                            {
                                if (isMultiSelectMode) onToggleVideoSelection(video)
                                else onPlayVideo(video, videos)
                            }
                        }
                        val onLongPressCallback = remember(video, onToggleVideoSelection) {
                            { onToggleVideoSelection(video) }
                        }
                        val onActionSheetCallback = remember(video, isMultiSelectMode, onToggleVideoSelection, onOpenVideoMenu) {
                            {
                                if (isMultiSelectMode) onToggleVideoSelection(video)
                                else onOpenVideoMenu(video)
                            }
                        }
                        VideoItemCard(
                            video = video,
                            settings = settings,
                            imageLoader = imageLoader,
                            playbackProgress = playbackProgress,
                            isSelected = isSelected,
                            onPlay = onPlayCallback,
                            onLongPress = onLongPressCallback,
                            onOpenActionSheet = onActionSheetCallback,
                            modifier = staggerModifier
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AllVideosFilteredEmptyNotice() {
    val palette = LocalExtendedPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp)
            .testTag("filtered_empty_notice")
    ) {
        Icon(
            imageVector = Icons.Filled.SearchOff,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "No matching videos",
            color = palette.primaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Try clearing the search text or switching quick filters.",
            color = palette.secondaryText,
            fontSize = 13.sp
        )
    }
}
