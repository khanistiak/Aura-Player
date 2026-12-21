package com.istiak.auraplayer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette
import java.util.Locale

@Composable
fun GroupSeriesToggleChipRow(
    groupSeriesEnabled: Boolean,
    detectedSeriesCount: Int,
    onToggleGroupSeries: (Boolean) -> Unit,
    inGridContainer: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primaryAccent = MaterialTheme.colorScheme.primary
    val horizontalPad = if (inGridContainer) 0.dp else 16.dp

    val chipBg = when {
        groupSeriesEnabled && isDark -> primaryAccent.copy(alpha = 0.24f)
        groupSeriesEnabled -> primaryAccent.copy(alpha = 0.14f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color.White.copy(alpha = 0.72f)
    }
    val chipBorder = when {
        groupSeriesEnabled -> primaryAccent.copy(alpha = 0.58f)
        isDark -> Color.White.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.85f)
    }
    val contentTint = if (groupSeriesEnabled) primaryAccent else palette.secondaryText

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .clip(CircleShape)
                .background(chipBg)
                .border(width = 1.dp, color = chipBorder, shape = CircleShape)
                .clickable { onToggleGroupSeries(!groupSeriesEnabled) }
                .padding(horizontal = 13.dp, vertical = 7.dp)
                .testTag("group_series_toggle_chip")
        ) {
            Icon(
                imageVector = if (groupSeriesEnabled) Icons.Filled.Check else Icons.Filled.AutoAwesomeMotion,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Group Series",
                color = contentTint,
                fontSize = 12.5.sp,
                fontWeight = if (groupSeriesEnabled) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
            if (detectedSeriesCount > 0) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (groupSeriesEnabled) primaryAccent.copy(alpha = 0.18f)
                            else palette.neutralChipBg
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = detectedSeriesCount.toString(),
                        color = contentTint,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SeriesGroupCard(
    series: SeriesGroup,
    settings: AppSettingsState,
    imageLoader: ImageLoader,
    isSelected: Boolean = false,
    onOpenSeries: () -> Unit,
    onLongPress: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primaryAccent = MaterialTheme.colorScheme.primary
    val cardShape = RoundedCornerShape(16.dp)

    val cardBg = when {
        isSelected && isDark -> palette.periwinkleBadgeBg.copy(alpha = 0.65f)
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.70f)
    }
    val glassBorder = when {
        isSelected -> primaryAccent.copy(alpha = 0.72f)
        isDark -> Color.White.copy(alpha = 0.20f)
        else -> Color.White.copy(alpha = 0.85f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .tvFocusHighlight(shape = cardShape, scaleOnFocus = 1.03f)
            .shadow(
                elevation = if (isDark) 4.dp else 6.dp,
                shape = cardShape,
                clip = false,
                spotColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.10f),
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.20f else 0.06f)
            )
            .clip(cardShape)
            .background(cardBg)
            .border(width = 1.dp, color = glassBorder, shape = cardShape)
            .combinedClickable(
                onClick = onOpenSeries,
                onLongClick = {
                    triggerLongPressHaptic(context, hapticFeedback)
                    onLongPress()
                }
            )
            .padding(12.dp)
            .testTag("series_card_${series.seriesKey}")
    ) {
        if (DisplayField.THUMBNAILS in settings.enabledFields) {
            Box(
                modifier = Modifier.size(width = 128.dp, height = 78.dp)
            ) {
                // Subtle stacked-card deck layer behind the primary poster
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.88f)
                        .height(66.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.10f)
                            else primaryAccent.copy(alpha = 0.12f)
                        )
                )

                val thumbShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(width = 128.dp, height = 72.dp)
                        .clip(thumbShape)
                        .background(if (isDark) Color(0xFF141824) else palette.neutralChipBg)
                        .border(
                            width = 0.9.dp,
                            color = Color.White.copy(alpha = if (isDark) 0.24f else 0.65f),
                            shape = thumbShape
                        )
                ) {
                    SeriesPosterImage(
                        video = series.coverVideo,
                        showThumbnails = settings.showVideoThumbnails,
                        imageLoader = imageLoader,
                        contentDescription = series.title
                    )

                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.45f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.62f)
                                )
                            )
                    )

                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(primaryAccent.copy(alpha = 0.30f))
                        )
                        SelectionCheckmarkBadge(
                            size = 30.dp,
                            iconSize = 18.dp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    ThumbnailProgressBarOverlay(
                        progressFraction = series.overallProgressFraction,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .testTag("series_progress_bar_${series.seriesKey}")
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SeriesLiquidPillBadge(text = "Series", isAccent = true)
                SeriesLiquidPillBadge(text = "Auto-grouped", isAccent = false)
            }

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = series.title,
                color = palette.primaryText,
                fontSize = 15.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("series_title_${series.seriesKey}")
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = series.subtitleLabel,
                color = palette.secondaryText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SeriesWatchedProgressChip(
                    watchedCount = series.watchedCount,
                    totalEpisodes = series.totalEpisodes,
                    label = series.watchedSummaryLabel
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SeriesGroupGridCard(
    series: SeriesGroup,
    settings: AppSettingsState,
    imageLoader: ImageLoader,
    isSelected: Boolean = false,
    onOpenSeries: () -> Unit,
    onLongPress: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primaryAccent = MaterialTheme.colorScheme.primary
    val cardShape = RoundedCornerShape(16.dp)

    val cardBg = when {
        isSelected && isDark -> palette.periwinkleBadgeBg.copy(alpha = 0.65f)
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.70f)
    }
    val glassBorder = when {
        isSelected -> primaryAccent.copy(alpha = 0.72f)
        isDark -> Color.White.copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.85f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .tvFocusHighlight(shape = cardShape, scaleOnFocus = 1.04f)
            .shadow(
                elevation = if (isDark) 4.dp else 6.dp,
                shape = cardShape,
                clip = false,
                spotColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.10f)
            )
            .clip(cardShape)
            .background(cardBg)
            .border(width = 1.dp, color = glassBorder, shape = cardShape)
            .combinedClickable(
                onClick = onOpenSeries,
                onLongClick = {
                    triggerLongPressHaptic(context, hapticFeedback)
                    onLongPress()
                }
            )
            .padding(8.dp)
            .testTag("series_grid_card_${series.seriesKey}")
    ) {
        if (DisplayField.THUMBNAILS in settings.enabledFields) {
            val thumbShape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(102.dp)
                    .clip(thumbShape)
                    .background(if (isDark) Color(0xFF141824) else palette.neutralChipBg)
            ) {
                SeriesPosterImage(
                    video = series.coverVideo,
                    showThumbnails = settings.showVideoThumbnails,
                    imageLoader = imageLoader,
                    contentDescription = series.title
                )

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.45f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.62f)
                            )
                        )
                )

                SeriesLiquidPillBadge(
                    text = "Series",
                    isAccent = true,
                    onOverlay = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                )

                SeriesWatchedProgressChip(
                    watchedCount = series.watchedCount,
                    totalEpisodes = series.totalEpisodes,
                    label = series.watchedSummaryLabel,
                    onOverlay = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )

                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(primaryAccent.copy(alpha = 0.30f))
                    )
                    SelectionCheckmarkBadge(
                        size = 32.dp,
                        iconSize = 19.dp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                ThumbnailProgressBarOverlay(
                    progressFraction = series.overallProgressFraction,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .testTag("series_grid_progress_bar_${series.seriesKey}")
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
        }

        Text(
            text = series.title,
            color = palette.primaryText,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("series_grid_title_${series.seriesKey}")
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = series.subtitleLabel,
            color = palette.secondaryText,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesEpisodesSheet(
    series: SeriesGroup,
    settings: AppSettingsState,
    playbackProgress: PlaybackProgressSnapshot,
    imageLoader: ImageLoader,
    onDismiss: () -> Unit,
    onResumeEpisode: (video: VideoItem, playlist: List<VideoItem>, forceResume: Boolean) -> Unit,
    onOpenVideoMenu: (VideoItem) -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primaryAccent = MaterialTheme.colorScheme.primary
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val seasons = remember(series.episodes) {
        series.episodes.map { it.seasonNumber }.distinct().sorted()
    }
    var selectedSeason by remember(series.seriesKey) { mutableStateOf<Int?>(null) }
    val visibleEpisodes = remember(series.episodes, selectedSeason) {
        val season = selectedSeason
        if (season == null) series.episodes
        else series.episodes.filter { it.seasonNumber == season }
    }

    val resumeTarget = series.resumeEpisode
    val resumeButtonLabel = if (series.hasInProgressEpisode || series.watchedCount > 0) {
        "Resume ${resumeTarget.episodeCode}"
    } else {
        "Play ${resumeTarget.episodeCode}"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = palette.sheetBackground,
        contentColor = palette.primaryText,
        modifier = Modifier.testTag("series_episodes_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SeriesLiquidPillBadge(text = "Series", isAccent = true)
                    SeriesLiquidPillBadge(text = "Auto-grouped", isAccent = false)
                    Spacer(modifier = Modifier.weight(1f))
                    SeriesWatchedProgressChip(
                        watchedCount = series.watchedCount,
                        totalEpisodes = series.totalEpisodes,
                        label = series.watchedSummaryLabel
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = series.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("series_sheet_title")
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = series.subtitleLabel,
                    color = palette.secondaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.14f)
                            else primaryAccent.copy(alpha = 0.14f)
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(series.overallProgressFraction)
                            .clip(CircleShape)
                            .background(primaryAccent)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        onResumeEpisode(resumeTarget.video, series.orderedPlaylist, true)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryAccent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("series_resume_primary_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = resumeButtonLabel,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (seasons.size > 1) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        SeasonFilterPill(
                            label = "All Seasons",
                            selected = selectedSeason == null,
                            onClick = { selectedSeason = null }
                        )
                        seasons.forEach { seasonNum ->
                            SeasonFilterPill(
                                label = String.format(Locale.US, "Season %02d", seasonNum),
                                selected = selectedSeason == seasonNum,
                                onClick = { selectedSeason = seasonNum }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = palette.neutralChipBg)

            LazyColumn(
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag("series_episodes_list")
            ) {
                items(
                    items = visibleEpisodes,
                    key = { it.video.id },
                    contentType = { "series_episode_row" }
                ) { episode ->
                    val freshWatchState = remember(
                        episode.video,
                        playbackProgress,
                        settings.playbackPositionsMs,
                        settings.markedSeenVideoIds
                    ) {
                        computeVideoWatchState(episode.video, playbackProgress, settings)
                    }
                    SeriesEpisodeRow(
                        episode = episode,
                        watchState = freshWatchState,
                        settings = settings,
                        imageLoader = imageLoader,
                        isNextUp = episode.video.id == resumeTarget.video.id,
                        onPlay = {
                            onResumeEpisode(
                                episode.video,
                                series.orderedPlaylist,
                                freshWatchState.savedPositionMs > 5_000L
                            )
                        },
                        onOpenMenu = { onOpenVideoMenu(episode.video) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesEpisodeRow(
    episode: SeriesEpisode,
    watchState: VideoWatchState,
    settings: AppSettingsState,
    imageLoader: ImageLoader,
    isNextUp: Boolean,
    onPlay: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val primaryAccent = MaterialTheme.colorScheme.primary
    val video = episode.video
    val showProgressOverlay = watchState.status == VideoWatchStatus.IN_PROGRESS
    val isUnwatchedNew = watchState.status == VideoWatchStatus.UNWATCHED &&
        watchState.savedPositionMs == 0L &&
        video.isConsideredNew(
            watchedVideoIds = settings.watchedVideoIds,
            seenBaselineEpochSec = settings.seenBaselineEpochSec,
            showNewLabel = settings.showNewVideoLabel,
            newLabelDaysThreshold = settings.newVideoLabelDaysThreshold
        )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(shape = RoundedCornerShape(12.dp), scaleOnFocus = 1.02f)
            .clickable(onClick = onPlay)
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .testTag("series_episode_row_${video.id}")
    ) {
        val thumbShape = RoundedCornerShape(10.dp)
        Box(
            modifier = Modifier
                .size(width = 116.dp, height = 68.dp)
                .clip(thumbShape)
                .background(if (palette.isDark) Color(0xFF141824) else palette.neutralChipBg)
                .then(
                    if (isNextUp) {
                        Modifier.border(
                            width = 1.25.dp,
                            color = primaryAccent.copy(alpha = 0.72f),
                            shape = thumbShape
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            SeriesPosterImage(
                video = video,
                showThumbnails = settings.showVideoThumbnails,
                imageLoader = imageLoader,
                contentDescription = video.displayName
            )

            if (isUnwatchedNew) {
                CoralNewBadge(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                )
            }

            ThumbnailTopRightWatchBadge(
                videoId = video.id,
                watchState = watchState,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            )

            if (DisplayField.DURATION in settings.enabledFields && settings.displayLengthOverThumbnail) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 5.dp, end = 5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.76f))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = video.formattedDuration,
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (showProgressOverlay) {
                ThumbnailProgressBarOverlay(
                    progressFraction = watchState.safeRatio,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .testTag("series_episode_progress_${video.id}")
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isNextUp) primaryAccent.copy(alpha = 0.16f)
                            else palette.neutralChipBg
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = episode.episodeCode,
                        color = if (isNextUp) primaryAccent else palette.secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    text = video.verticalPixelsLabel,
                    color = palette.secondaryText,
                    fontSize = 11.sp,
                    maxLines = 1
                )
                Text(
                    text = "• ${video.formattedSize}",
                    color = palette.secondaryText,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (settings.showFullNames) video.displayName else video.title,
                color = if (isNextUp) primaryAccent else palette.primaryText,
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                fontWeight = if (isNextUp) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onOpenMenu,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Episode options",
                tint = palette.secondaryText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SeriesPosterImage(
    video: VideoItem,
    showThumbnails: Boolean,
    imageLoader: ImageLoader,
    contentDescription: String
) {
    val context = LocalContext.current
    val primaryAccent = MaterialTheme.colorScheme.primary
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
        val imageRequest = remember(context, thumbnailKey) {
            ImageRequest.Builder(context)
                .data(thumbnailKey)
                .size(400, 225)
                .memoryCacheKey(thumbnailKey.stableDiskKey)
                .diskCacheKey(thumbnailKey.stableDiskKey)
                .crossfade(200)
                .build()
        }
        AsyncImage(
            model = imageRequest,
            imageLoader = imageLoader,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = Icons.Filled.Movie,
                contentDescription = contentDescription,
                tint = primaryAccent,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun SeriesLiquidPillBadge(
    text: String,
    isAccent: Boolean,
    onOverlay: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primaryAccent = MaterialTheme.colorScheme.primary
    val bgColor = when {
        onOverlay && isAccent -> primaryAccent.copy(alpha = 0.78f)
        onOverlay -> Color.Black.copy(alpha = 0.50f)
        isAccent -> primaryAccent.copy(alpha = if (isDark) 0.24f else 0.14f)
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = 0.76f)
    }
    val borderColor = when {
        onOverlay -> Color.White.copy(alpha = 0.34f)
        isAccent -> primaryAccent.copy(alpha = 0.38f)
        isDark -> Color.White.copy(alpha = 0.18f)
        else -> palette.outlineBorder
    }
    val textColor = when {
        onOverlay -> Color.White
        isAccent -> primaryAccent
        else -> palette.secondaryText
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 0.8.dp, color = borderColor, shape = CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SeriesWatchedProgressChip(
    watchedCount: Int,
    totalEpisodes: Int,
    label: String,
    onOverlay: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val allWatched = totalEpisodes > 0 && watchedCount >= totalEpisodes
    val emerald = Color(0xFF059669)
    val bgColor = when {
        onOverlay && allWatched -> emerald.copy(alpha = 0.82f)
        onOverlay -> Color.Black.copy(alpha = 0.52f)
        allWatched -> emerald.copy(alpha = if (isDark) 0.24f else 0.14f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color.White.copy(alpha = 0.72f)
    }
    val borderColor = when {
        onOverlay -> Color.White.copy(alpha = 0.30f)
        allWatched -> emerald.copy(alpha = 0.45f)
        isDark -> Color.White.copy(alpha = 0.16f)
        else -> palette.outlineBorder
    }
    val textColor = when {
        onOverlay -> Color.White
        allWatched -> if (isDark) Color(0xFF34D399) else emerald
        else -> palette.secondaryText
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 0.8.dp, color = borderColor, shape = CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SeasonFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primaryAccent = MaterialTheme.colorScheme.primary
    val bgColor = when {
        selected -> primaryAccent.copy(alpha = if (isDark) 0.26f else 0.14f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> palette.neutralChipBg
    }
    val borderColor = if (selected) primaryAccent.copy(alpha = 0.55f) else Color.Transparent
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) primaryAccent else palette.secondaryText,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}
