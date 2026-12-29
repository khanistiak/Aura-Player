package com.istiak.auraplayer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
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
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette

/**
 * Smart "Continue Watching" Liquid Glass carousel strip shown at the top of the Home screen
 * for the 1–5 most recently watched partially played videos.
 * Renders nothing when [items] is empty.
 */
@Composable
fun ContinueWatchingStrip(
    items: List<ContinueWatchingItem>,
    settings: AppSettingsState,
    imageLoader: ImageLoader,
    onResumeVideo: (ContinueWatchingItem) -> Unit,
    onDismissItem: (ContinueWatchingItem) -> Unit,
    inGridContainer: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val headerHorizontalPadding = if (inGridContainer) 2.dp else 18.dp
    val rowContentPadding = if (inGridContainer) PaddingValues(horizontal = 0.dp) else PaddingValues(horizontal = 16.dp)

    var focusedVideoId by rememberSaveable { mutableStateOf<Long?>(null) }
    val activeVideo = remember(items, focusedVideoId) {
        focusedVideoId?.let { id -> items.firstOrNull { it.video.id == id }?.video }
            ?: items.firstOrNull()?.video
    }
    val rawAmbientColor = rememberAmbientAccentColor(
        video = activeVideo,
        imageLoader = imageLoader,
        enabled = settings.showVideoThumbnails,
        fallbackColor = palette.sectionHeaderBlue
    )
    val animatedAmbientColor by animateColorAsState(
        targetValue = rawAmbientColor,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "continue_watching_ambient_glow"
    )
    val glowAlpha = if (isDark) 0.22f else 0.14f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val glowRadius = size.width * 0.72f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animatedAmbientColor.copy(alpha = glowAlpha),
                            animatedAmbientColor.copy(alpha = glowAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.32f, size.height * 0.60f),
                        radius = glowRadius.coerceAtLeast(1f)
                    ),
                    radius = glowRadius.coerceAtLeast(1f),
                    center = Offset(size.width * 0.32f, size.height * 0.60f)
                )
            }
            .padding(top = 2.dp, bottom = 6.dp)
            .testTag("continue_watching_section")
    ) {
        Text(
            text = "Continue Watching",
            color = palette.sectionHeaderBlue,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(horizontal = headerHorizontalPadding, vertical = 4.dp)
                .testTag("continue_watching_header")
        )

        LazyRow(
            contentPadding = rowContentPadding,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("continue_watching_carousel")
        ) {
            items(
                items = items,
                key = { it.video.id },
                contentType = { "continue_watching_card" }
            ) { item ->
                ContinueWatchingCard(
                    item = item,
                    showThumbnails = settings.showVideoThumbnails,
                    showFullNames = settings.showFullNames,
                    imageLoader = imageLoader,
                    ambientGlowColor = animatedAmbientColor,
                    onClick = { onResumeVideo(item) },
                    onDismiss = { onDismissItem(item) },
                    onFocused = { focusedVideoId = item.video.id }
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: ContinueWatchingItem,
    showThumbnails: Boolean,
    showFullNames: Boolean,
    imageLoader: ImageLoader,
    ambientGlowColor: Color,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    onFocused: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val video = item.video
    val cardShape = RoundedCornerShape(14.dp)
    val glassBorderColor = Color.White.copy(alpha = if (isDark) 0.28f else 0.65f)
    val cardInteractionSource = remember { MutableInteractionSource() }
    val dismissInteractionSource = remember { MutableInteractionSource() }

    val displayTitle = remember(video.displayName, video.title, showFullNames) {
        if (showFullNames) {
            video.displayName.ifBlank { video.title }
        } else {
            video.displayName.substringBeforeLast('.').ifBlank { video.title }
        }
    }
    val remainingText = remember(item.remainingMs) {
        "-${formatDurationMillis(item.remainingMs)}"
    }
    val safeProgress = item.progressRatio.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .width(164.dp)
            .height(94.dp)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .tvFocusHighlight(shape = cardShape, scaleOnFocus = 1.04f)
            .pressBounce(interactionSource = cardInteractionSource, pressedScale = 0.96f)
            .shadow(
                elevation = if (isDark) 6.dp else 8.dp,
                shape = cardShape,
                clip = false,
                spotColor = ambientGlowColor.copy(alpha = if (isDark) 0.42f else 0.22f),
                ambientColor = ambientGlowColor.copy(alpha = if (isDark) 0.30f else 0.14f)
            )
            .clip(cardShape)
            .background(if (isDark) Color(0xFF141824) else Color(0xFF1E2433))
            .clickable(
                interactionSource = cardInteractionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.24f)),
                role = Role.Button,
                onClick = onClick
            )
            .border(width = 1.dp, color = glassBorderColor, shape = cardShape)
            .testTag("continue_watching_card_${video.id}")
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
            val imageRequest = remember(context, thumbnailKey, thumbnailRefreshGen) {
                ImageRequest.Builder(context)
                    .data(thumbnailKey)
                    .size(400, 225)
                    .memoryCacheKey("${thumbnailKey.stableDiskKey}_r$thumbnailRefreshGen")
                    .diskCacheKey(thumbnailKey.stableDiskKey)
                    .crossfade(200)
                    .build()
            }
            var isThumbLoading by remember(thumbnailKey, thumbnailRefreshGen) { mutableStateOf(true) }
            AuraLiquidShimmerPlaceholder(
                isDark = isDark,
                animate = isThumbLoading
            ) {
                Icon(
                    imageVector = Icons.Filled.Movie,
                    contentDescription = null,
                    tint = if (isDark) Color.White.copy(alpha = 0.28f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    modifier = Modifier.size(26.dp)
                )
            }
            AsyncImage(
                model = imageRequest,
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
                    imageVector = Icons.Filled.Movie,
                    contentDescription = displayTitle,
                    tint = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Subtle bottom dark gradient scrim for title & progress legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.14f),
                        0.42f to Color.Transparent,
                        0.68f to Color.Black.copy(alpha = 0.48f),
                        1.0f to Color.Black.copy(alpha = 0.84f)
                    )
                )
        )

        // Centered translucent frosted play pill
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-4).dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    Color.White.copy(alpha = if (isDark) 0.22f else 0.30f)
                )
                .border(
                    width = 0.8.dp,
                    color = Color.White.copy(alpha = 0.45f),
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }

        // Top-left dismiss button with full 48dp accessible hit area and compact 20.dp visual pill
        Box(
            contentAlignment = Alignment.TopStart,
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(48.dp)
                .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                .clickable(
                    interactionSource = dismissInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Remove from Continue Watching",
                    onClick = onDismiss
                )
                .padding(6.dp)
                .testTag("continue_watching_dismiss_${video.id}")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove $displayTitle from Continue Watching",
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        // Top-right translucent remaining time capsule
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .border(
                    width = 0.8.dp,
                    color = Color.White.copy(alpha = 0.25f),
                    shape = CircleShape
                )
                .padding(horizontal = 6.dp, vertical = 1.5.dp)
        ) {
            Text(
                text = remainingText,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }

        // Bottom 1-line title + slim 2.5.dp rounded primary-tinted progress bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = displayTitle,
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.26f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(safeProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}
