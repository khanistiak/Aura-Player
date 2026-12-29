package com.istiak.auraplayer

import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

private val TvDetailBg = Color(0xFF0A1020)
private val TvDetailBlue = Color(0xFF2563EB)
private val TvDetailSky = Color(0xFF60A5FA)
private val TvDetailGold = Color(0xFFF59E0B)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MovieDetailTvLayout(
    video: VideoItem,
    record: MovieMetadataRecord?,
    metadataState: MovieMetadataLoadState,
    displayTitle: String,
    displayYear: Int?,
    displayRuntime: String,
    endsAtText: String?,
    codecBadge: String,
    localThumbRequest: ImageRequest,
    imageLoader: ImageLoader,
    selectedAudioLabel: String,
    selectedSubtitleLabel: String,
    isResumable: Boolean,
    savedPositionMs: Long,
    isFavorite: Boolean,
    isWatched: Boolean,
    queuePositionText: String? = null,
    currentPageNumber: Int = 1,
    totalPages: Int = 1,
    pageOffsetProvider: () -> Float = { 0f },
    isReducedMotion: Boolean = false,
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
    val tvPosterWidthPx = remember(density) { with(density) { 206.dp.roundToPx() } }
    val tvPosterHeightPx = remember(density) { with(density) { 308.dp.roundToPx() } }
    val backdropUrl = record?.backdropUrl
    val posterUrl = record?.posterUrl
    val backdropRequest = remember(context, video.id, backdropUrl, record?.tmdbId) {
        backdropUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey("movie_backdrop_${record?.tmdbId ?: video.id}_$url")
                .size(1280, 720)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val posterRequest = remember(context, video.id, posterUrl, record?.tmdbId, tvPosterWidthPx, tvPosterHeightPx) {
        posterUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey("movie_poster_${record?.tmdbId ?: video.id}_$url")
                .size(tvPosterWidthPx, tvPosterHeightPx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    val playFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120L)
        runCatching { playFocusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvDetailBg)
            .testTag("movie_detail_tv_screen")
    ) {
        val backdropModifier = Modifier
            .fillMaxSize()
            .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(18.dp) else Modifier)
        if (backdropRequest != null) {
            AsyncImage(
                model = backdropRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.42f,
                modifier = backdropModifier
            )
        } else {
            AsyncImage(
                model = localThumbRequest,
                imageLoader = imageLoader,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.30f,
                modifier = backdropModifier
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            TvDetailBg.copy(alpha = 0.88f),
                            TvDetailBg.copy(alpha = 0.72f),
                            TvDetailBg.copy(alpha = 0.84f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(TvDetailBg.copy(alpha = 0.45f), Color.Transparent, TvDetailBg.copy(alpha = 0.92f))
                    )
                )
        )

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
                .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 72.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(14.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(TvDetailBlue.copy(alpha = 0.30f))
                        .border(1.dp, TvDetailSky.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "DETAIL VIEW",
                        color = TvDetailSky,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = TvDetailSky, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = video.folderName.ifBlank { "Movies" },
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (queuePositionText != null) {
                    Spacer(modifier = Modifier.weight(1f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .testTag("movie_detail_tv_pager_indicator")
                    ) {
                        IconButton(
                            onClick = onPreviousMovie,
                            enabled = canGoPrevious,
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f)
                                .alpha(if (canGoPrevious) 1f else 0.30f)
                                .testTag("movie_detail_tv_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous movie",
                                tint = Color.White
                            )
                        }
                        AnimatedContent(
                            targetState = currentPageNumber.coerceIn(1, totalPages.coerceAtLeast(1)) to totalPages.coerceAtLeast(1),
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
                            label = "tv_movie_detail_counter"
                        ) { (pageNum, pageTotal) ->
                            val safeNum = pageNum.coerceIn(1, pageTotal.coerceAtLeast(1))
                            Text(
                                text = "$safeNum / $pageTotal",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        IconButton(
                            onClick = onNextMovie,
                            enabled = canGoNext,
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f)
                                .alpha(if (canGoNext) 1f else 0.30f)
                                .testTag("movie_detail_tv_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next movie",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(206.dp)
                        .height(308.dp)
                        .shadow(20.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF152038))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White.copy(alpha = 0.35f), modifier = Modifier.size(48.dp))
                    if (posterRequest != null) {
                        AsyncImage(model = posterRequest, contentDescription = displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        AsyncImage(model = localThumbRequest, imageLoader = imageLoader, contentDescription = displayTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }

                Spacer(modifier = Modifier.width(34.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayTitle,
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = onEditMetadata,
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f)
                        ) {
                            Icon(
                                imageVector = if (metadataState is MovieMetadataLoadState.Fallback) Icons.Rounded.Refresh else Icons.Rounded.Edit,
                                contentDescription = "Edit metadata",
                                tint = TvDetailSky,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (record != null && record.rating > 0.0) {
                            TvDetailBadge(String.format(Locale.US, "%.1f", record.rating), Icons.Rounded.Star, TvDetailGold)
                        }
                        if (displayYear != null) TvDetailBadge("$displayYear")
                        if (displayRuntime.isNotBlank()) TvDetailBadge(displayRuntime)
                        if (!record?.certification.isNullOrBlank()) TvDetailBadge(record?.certification.orEmpty())
                        if (!endsAtText.isNullOrBlank()) TvDetailBadge(endsAtText, Icons.Rounded.Schedule, TvDetailSky)
                        TvDetailBadge(codecBadge, isAccent = true)
                    }

                    if (!record?.genres.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = record?.genres?.take(4)?.joinToString(" • ").orEmpty(),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TrackSelectorPill(Icons.Rounded.Movie, "Video", codecBadge, onMoreClick, "tv_movie_video_pill", Modifier.weight(1f), forceDarkSurface = true)
                        TrackSelectorPill(Icons.Rounded.Audiotrack, "Audio", selectedAudioLabel, onAudioClick, "tv_movie_audio_pill", Modifier.weight(1f), forceDarkSurface = true)
                        TrackSelectorPill(Icons.Rounded.Subtitles, "Subtitles", selectedSubtitleLabel, onSubtitleClick, "tv_movie_subtitle_pill", Modifier.weight(1f), forceDarkSurface = true)
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onPlayClick,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TvDetailBlue, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .focusRequester(playFocusRequester)
                                .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.05f)
                                .testTag("tv_movie_detail_play_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isResumable) "Resume ${formatDurationMillis(savedPositionMs)}" else "Play",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        DetailCircleAction(
                            icon = if (isWatched) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Mark watched",
                            tint = if (isWatched) TvDetailSky else Color.White,
                            testTag = "tv_movie_detail_watched_button",
                            forceDarkSurface = true,
                            onClick = onToggleWatched
                        )
                        DetailCircleAction(
                            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Color(0xFFEF4444) else Color.White,
                            testTag = "tv_movie_detail_favorite_button",
                            forceDarkSurface = true,
                            onClick = onToggleFavorite
                        )
                        DetailCircleAction(
                            icon = Icons.Rounded.MoreHoriz,
                            contentDescription = "More options",
                            tint = Color.White,
                            testTag = "tv_movie_detail_more_button",
                            forceDarkSurface = true,
                            onClick = onMoreClick
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (metadataState is MovieMetadataLoadState.Fallback) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight(shape = RoundedCornerShape(12.dp), scaleOnFocus = 1.02f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TvDetailBlue.copy(alpha = 0.18f))
                                .border(1.dp, TvDetailSky.copy(alpha = 0.34f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onEditMetadata)
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                .testTag("tv_movie_detail_fallback_card")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = TvDetailSky,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Local info · ${metadataState.reason}",
                                color = Color.White.copy(alpha = 0.90f),
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Match",
                                color = TvDetailSky,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    val synopsisText = when {
                        !record?.overview.isNullOrBlank() -> record?.overview.orEmpty()
                        metadataState is MovieMetadataLoadState.Fallback ->
                            "Local video • ${video.formattedSize} • ${video.formattedResolution} • ${video.videoCodec}"
                        else -> "Local video • ${video.formattedSize} • ${video.formattedResolution} • ${video.videoCodec}"
                    }
                    Text(
                        text = synopsisText,
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!record?.director.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Director: ${record?.director}",
                            color = TvDetailSky,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!record?.cast.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(26.dp))
                Text(
                    text = "CAST & CREW",
                    color = TvDetailSky,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(record?.cast.orEmpty(), key = { "${it.id}_${it.name}" }) { member ->
                        CastMemberCard(member = member, isDark = true, widthDp = 96)
                    }
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
                .clip(CircleShape)
                .background(Color(0xCC0E1629))
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                .padding(horizontal = 22.dp, vertical = 8.dp)
                .testTag("tv_movie_detail_hint_bar")
        ) {
            Text(
                text = "[◄►▲▼] Navigate  •  [OK] Play / Select  •  [BACK] Return  •  Aura Player v${BuildConfig.VERSION_NAME}",
                color = Color.White.copy(alpha = 0.80f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TvDetailBadge(
    text: String,
    icon: ImageVector? = null,
    iconTint: Color = TvDetailSky,
    isAccent: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isAccent) TvDetailBlue.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.11f))
            .border(1.dp, if (isAccent) TvDetailSky.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            color = if (isAccent) TvDetailSky else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
