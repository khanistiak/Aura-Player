package com.istiak.auraplayer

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
    val headerHorizontalPadding = if (inGridContainer) 2.dp else 18.dp
    val rowContentPadding = if (inGridContainer) PaddingValues(horizontal = 0.dp) else PaddingValues(horizontal = 16.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp)
            .testTag("continue_watching_section")
    ) {
        Text(
            text = "Continue Watching",
            color = palette.sectionHeaderBlue,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(horizontal = headerHorizontalPadding, vertical = 6.dp)
                .testTag("continue_watching_header")
        )

        LazyRow(
            contentPadding = rowContentPadding,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                    onClick = { onResumeVideo(item) },
                    onDismiss = { onDismissItem(item) }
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
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val video = item.video
    val cardShape = RoundedCornerShape(16.dp)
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
            .width(188.dp)
            .height(114.dp)
            .shadow(
                elevation = if (isDark) 8.dp else 10.dp,
                shape = cardShape,
                clip = false,
                spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f),
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.12f)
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
                video.uri,
                video.filePath,
                video.vaultFilePath,
                video.durationMs,
                video.dateModifiedSec,
                video.isVaultItem,
                video.width,
                video.height,
                video.rotationDegrees
            ) {
                VideoThumbnailKey(
                    uri = video.uri,
                    filePath = video.filePath ?: video.vaultFilePath,
                    durationMs = video.durationMs,
                    dateModifiedSec = video.dateModifiedSec,
                    isVaultItem = video.isVaultItem,
                    width = video.width,
                    height = video.height,
                    orientationDegrees = video.rotationDegrees
                )
            }
            val imageRequest = remember(context, thumbnailKey) {
                ImageRequest.Builder(context)
                    .data(thumbnailKey)
                    .size(376, 228)
                    .memoryCacheKey(thumbnailKey.stableDiskKey)
                    .diskCacheKey(thumbnailKey.stableDiskKey)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                imageLoader = imageLoader,
                contentDescription = displayTitle,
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
                    contentDescription = displayTitle,
                    tint = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(28.dp)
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
                .offset(y = (-6).dp)
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    Color.White.copy(alpha = if (isDark) 0.22f else 0.30f)
                )
                .border(
                    width = 0.9.dp,
                    color = Color.White.copy(alpha = 0.45f),
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }

        // Top-left dismiss button with full 48dp accessible hit area and compact visual pill
        Box(
            contentAlignment = Alignment.TopStart,
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(48.dp)
                .clickable(
                    interactionSource = dismissInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Remove from Continue Watching",
                    onClick = onDismiss
                )
                .padding(7.dp)
                .testTag("continue_watching_dismiss_${video.id}")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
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
                .padding(7.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .border(
                    width = 0.8.dp,
                    color = Color.White.copy(alpha = 0.25f),
                    shape = CircleShape
                )
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = remainingText,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }

        // Bottom 1-line title + slim 3.dp rounded primary-tinted progress bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                text = displayTitle,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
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
