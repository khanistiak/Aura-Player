package com.istiak.auraplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.istiak.auraplayer.ui.components.LiquidGlassDialogBlurBehind
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette

private val AnalyticsRoyalBlue = Color(0xFF2563EB)
private val AnalyticsDangerRed = Color(0xFFDC2626)

@Composable
internal fun ClearCacheConfirmDialog(
    cacheBytes: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val shape = RoundedCornerShape(24.dp)
    val bg = if (isDark) palette.sheetBackground.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.95f)
    val borderBrush = Brush.verticalGradient(
        if (isDark) listOf(Color.White.copy(alpha = 0.22f), AnalyticsRoyalBlue.copy(alpha = 0.24f))
        else listOf(Color.White.copy(alpha = 0.96f), palette.outlineBorder.copy(alpha = 0.85f))
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassDialogBlurBehind(blurRadius = 22.dp, dimAmount = 0.36f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = shape,
                    ambientColor = AnalyticsRoyalBlue.copy(alpha = if (isDark) 0.32f else 0.14f),
                    spotColor = AnalyticsRoyalBlue.copy(alpha = if (isDark) 0.32f else 0.14f)
                )
                .clip(shape)
                .background(bg)
                .border(1.dp, borderBrush, shape)
                .padding(20.dp)
                .testTag("storage_clear_cache_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(AnalyticsRoyalBlue.copy(alpha = 0.14f))
                        .border(1.dp, AnalyticsRoyalBlue.copy(alpha = 0.24f), RoundedCornerShape(13.dp))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        tint = AnalyticsRoyalBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Clear Thumbnail Cache?",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Frees ${formatStorageBytes(cacheBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AnalyticsRoyalBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Cached preview frames and image caches will be removed and regenerated automatically as you browse. Your videos and Private Vault files are never touched.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.03f)
                        .testTag("storage_clear_cache_cancel")
                ) {
                    Text("Cancel", color = palette.primaryText, fontWeight = FontWeight.Medium)
                }
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AnalyticsRoyalBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.03f)
                        .testTag("storage_clear_cache_confirm")
                ) {
                    Text("Clear Cache", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun ReviewDuplicatesDialog(
    groups: List<DuplicateVideoGroup>,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onRequestDelete: (List<VideoItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val shape = RoundedCornerShape(24.dp)
    val bg = if (isDark) palette.sheetBackground.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.96f)
    val borderBrush = Brush.verticalGradient(
        if (isDark) listOf(Color.White.copy(alpha = 0.22f), AnalyticsRoyalBlue.copy(alpha = 0.24f))
        else listOf(Color.White.copy(alpha = 0.96f), palette.outlineBorder.copy(alpha = 0.85f))
    )
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else palette.outlineBorder.copy(alpha = 0.65f)
    val totalReclaimable = groups.sumOf { it.reclaimableBytes }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassDialogBlurBehind(blurRadius = 22.dp, dimAmount = 0.36f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 28.dp)
                .widthIn(max = 500.dp)
                .heightIn(max = 560.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = shape,
                    ambientColor = AnalyticsRoyalBlue.copy(alpha = if (isDark) 0.34f else 0.14f),
                    spotColor = AnalyticsRoyalBlue.copy(alpha = if (isDark) 0.34f else 0.14f)
                )
                .clip(shape)
                .background(bg)
                .border(1.dp, borderBrush, shape)
                .testTag("storage_duplicates_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Review Duplicates",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (groups.isEmpty()) {
                            "No duplicate videos detected"
                        } else {
                            "${groups.size} group${if (groups.size == 1) "" else "s"} · ${formatStorageBytes(totalReclaimable)} reclaimable"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (groups.isEmpty()) palette.secondaryText else AnalyticsRoyalBlue,
                        fontWeight = FontWeight.Medium
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.06f)
                        .testTag("storage_duplicates_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.secondaryText
                    )
                }
            }

            HorizontalDivider(color = dividerColor, thickness = 1.dp)

            if (groups.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp, horizontal = 24.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(AnalyticsRoyalBlue.copy(alpha = 0.12f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileCopy,
                            contentDescription = null,
                            tint = AnalyticsRoyalBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Your library looks clean",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.primaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "No videos with matching file sizes and durations were found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(groups, key = { it.key }) { group ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isDark) Color.White.copy(alpha = 0.05f)
                                    else Color(0xFFF2F6FD)
                                )
                                .border(
                                    1.dp,
                                    if (isDark) Color.White.copy(alpha = 0.09f) else palette.outlineBorder.copy(alpha = 0.65f),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${group.videos.size} copies · ${formatStorageBytes(group.fileSizeBytes)} each",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AnalyticsRoyalBlue,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Save ${formatStorageBytes(group.reclaimableBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryText
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            group.videos.forEachIndexed { idx, vid ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .tvFocusHighlight(shape = RoundedCornerShape(10.dp), scaleOnFocus = 1.02f)
                                        .clickable {
                                            onDismiss()
                                            onPlayVideo(vid, group.videos)
                                        }
                                        .padding(vertical = 4.dp, horizontal = 4.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = vid.displayName.ifBlank { vid.title },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.primaryText,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${vid.relativePath.ifBlank { vid.folderName }}${if (idx == 0) " · Original" else " · Copy"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (idx == 0) palette.secondaryText else AnalyticsRoyalBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onDismiss()
                                            onRequestDelete(listOf(vid))
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.06f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete copy",
                                            tint = AnalyticsDangerRed,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReviewDownloadsDialog(
    downloads: List<VideoItem>,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onRequestDelete: (List<VideoItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val shape = RoundedCornerShape(24.dp)
    val bg = if (isDark) palette.sheetBackground.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.96f)
    val borderBrush = Brush.verticalGradient(
        if (isDark) listOf(Color.White.copy(alpha = 0.22f), AnalyticsRoyalBlue.copy(alpha = 0.24f))
        else listOf(Color.White.copy(alpha = 0.96f), palette.outlineBorder.copy(alpha = 0.85f))
    )
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else palette.outlineBorder.copy(alpha = 0.65f)
    val totalBytes = downloads.sumOf { it.sizeBytes.coerceAtLeast(0L) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassDialogBlurBehind(blurRadius = 22.dp, dimAmount = 0.36f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 28.dp)
                .widthIn(max = 500.dp)
                .heightIn(max = 560.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = shape,
                    ambientColor = AnalyticsRoyalBlue.copy(alpha = if (isDark) 0.34f else 0.14f),
                    spotColor = AnalyticsRoyalBlue.copy(alpha = if (isDark) 0.34f else 0.14f)
                )
                .clip(shape)
                .background(bg)
                .border(1.dp, borderBrush, shape)
                .testTag("storage_downloads_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Review Downloads",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (downloads.isEmpty()) {
                            "No downloaded videos found"
                        } else {
                            "${downloads.size} video${if (downloads.size == 1) "" else "s"} · ${formatStorageBytes(totalBytes)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (downloads.isEmpty()) palette.secondaryText else AnalyticsRoyalBlue,
                        fontWeight = FontWeight.Medium
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.06f)
                        .testTag("storage_downloads_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.secondaryText
                    )
                }
            }

            HorizontalDivider(color = dividerColor, thickness = 1.dp)

            if (downloads.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp, horizontal = 24.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(AnalyticsRoyalBlue.copy(alpha = 0.12f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = AnalyticsRoyalBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No videos in Downloads",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.primaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Videos saved in your Download folder will appear here for quick cleanup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(downloads, key = { it.id }) { vid ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.02f)
                                .clickable {
                                    onDismiss()
                                    onPlayVideo(vid, downloads)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AnalyticsRoyalBlue.copy(alpha = 0.12f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = AnalyticsRoyalBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vid.displayName.ifBlank { vid.title },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primaryText,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatStorageBytes(vid.sizeBytes)} · ${vid.formattedDuration}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText
                                )
                            }
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onRequestDelete(listOf(vid))
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.06f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete video",
                                    tint = AnalyticsDangerRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LargestVideoActionDialog(
    video: VideoItem,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val shape = RoundedCornerShape(24.dp)
    val bg = if (isDark) palette.sheetBackground.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.95f)
    val borderBrush = Brush.verticalGradient(
        if (isDark) listOf(Color.White.copy(alpha = 0.22f), AnalyticsRoyalBlue.copy(alpha = 0.24f))
        else listOf(Color.White.copy(alpha = 0.96f), palette.outlineBorder.copy(alpha = 0.85f))
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassDialogBlurBehind(blurRadius = 22.dp, dimAmount = 0.36f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = shape,
                    ambientColor = AnalyticsRoyalBlue.copy(alpha = if (isDark) 0.32f else 0.14f),
                    spotColor = AnalyticsRoyalBlue.copy(alpha = if (isDark) 0.32f else 0.14f)
                )
                .clip(shape)
                .background(bg)
                .border(1.dp, borderBrush, shape)
                .padding(20.dp)
                .testTag("largest_video_action_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AnalyticsDangerRed.copy(alpha = 0.12f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = AnalyticsDangerRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.displayName.ifBlank { video.title },
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatStorageBytes(video.sizeBytes)} · ${video.folderName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Permanently delete this video from device storage? This action cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryText,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.03f)
                        .testTag("largest_video_action_cancel")
                ) {
                    Text("Cancel", color = palette.primaryText, fontWeight = FontWeight.Medium)
                }
                Button(
                    onClick = onDelete,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AnalyticsDangerRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .tvFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.03f)
                        .testTag("largest_video_action_delete")
                ) {
                    Text("Delete", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

