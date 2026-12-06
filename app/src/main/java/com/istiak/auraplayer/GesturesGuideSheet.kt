package com.istiak.auraplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette

private data class GestureGuideItem(
    val title: String,
    val description: String,
    val icon: ImageVector
)

private data class GestureGuideCategory(
    val title: String,
    val items: List<GestureGuideItem>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GesturesGuideSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    val categories = remember {
        listOf(
            GestureGuideCategory(
                title = "Touch & Swipe Gestures",
                items = listOf(
                    GestureGuideItem(
                        title = "Left Edge Vertical Swipe",
                        description = "Adjust screen brightness smoothly (0%–100%)",
                        icon = Icons.Filled.Brightness6
                    ),
                    GestureGuideItem(
                        title = "Right Edge Vertical Swipe",
                        description = "Adjust volume & audio boost (0%–200%)",
                        icon = Icons.AutoMirrored.Filled.VolumeUp
                    ),
                    GestureGuideItem(
                        title = "Horizontal Swipe",
                        description = "Fine-scrub seek backward or forward with frame preview",
                        icon = Icons.Filled.Swipe
                    ),
                    GestureGuideItem(
                        title = "Pinch In / Out",
                        description = "Zoom & pan video frame or resize subtitles",
                        icon = Icons.Filled.Pinch
                    ),
                    GestureGuideItem(
                        title = "Double-Tap Left / Center / Right",
                        description = "Quick seek backward, play/pause, or seek forward",
                        icon = Icons.Filled.TouchApp
                    ),
                    GestureGuideItem(
                        title = "Press & Hold",
                        description = "Temporarily boost playback speed (2.0x)",
                        icon = Icons.Filled.FastForward
                    ),
                    GestureGuideItem(
                        title = "Two-Finger Vertical Swipe",
                        description = "Step playback speed in 0.25x increments",
                        icon = Icons.Filled.Speed
                    ),
                    GestureGuideItem(
                        title = "Center Swipe Up",
                        description = "Open folder playlist & episode queue",
                        icon = Icons.Filled.PlaylistPlay
                    )
                )
            ),
            GestureGuideCategory(
                title = "Subtitle & Power Tools",
                items = listOf(
                    GestureGuideItem(
                        title = "Horizontal Subtitle Swipe",
                        description = "Jump directly to previous or next subtitle cue",
                        icon = Icons.Filled.Subtitles
                    ),
                    GestureGuideItem(
                        title = "Vertical Subtitle Drag",
                        description = "Reposition subtitles anywhere on screen",
                        icon = Icons.Filled.DragIndicator
                    ),
                    GestureGuideItem(
                        title = "A–B Loop & Frame Step (<| / |>)",
                        description = "Loop any segment or step frame-by-frame from the HUD ribbon",
                        icon = Icons.Filled.Repeat
                    ),
                    GestureGuideItem(
                        title = "Live Subtitle Sync (±500ms)",
                        description = "Adjust subtitle timing on-screen while watching",
                        icon = Icons.Filled.Timer
                    )
                )
            )
        )
    }

    val sheetBorderBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                primary.copy(alpha = 0.14f),
                Color.Transparent
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.90f),
                primary.copy(alpha = 0.18f),
                Color.Transparent
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = onSurface,
        dragHandle = null,
        modifier = Modifier.testTag("gestures_guide_sheet")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .border(width = 1.dp, brush = sheetBorderBrush, shape = sheetShape)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                // Sleek top drag indicator pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(onSurfaceVariant.copy(alpha = 0.35f))
                    )
                }

                // Header Row: Title + "Got it" capsule pill button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
                ) {
                    Text(
                        text = "Gestures & Shortcuts",
                        style = MaterialTheme.typography.titleLarge,
                        color = onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(primary)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                            .testTag("gestures_guide_got_it_button")
                    ) {
                        Text(
                            text = "Got it",
                            color = onPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Scrollable Liquid Glass Category Cards (adaptive for landscape & portrait)
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                ) {
                    categories.forEach { category ->
                        item(key = category.title) {
                            GesturesGuideCategorySection(category = category)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GesturesGuideCategorySection(
    category: GestureGuideCategory
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val cardShape = RoundedCornerShape(16.dp)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = category.title,
            style = MaterialTheme.typography.labelLarge,
            color = primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(primary.copy(alpha = 0.06f))
                .border(
                    width = 1.dp,
                    color = primary.copy(alpha = 0.18f),
                    shape = cardShape
                )
        ) {
            category.items.forEachIndexed { index, item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (index < category.items.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = dividerColor,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
            }
        }
    }
}
