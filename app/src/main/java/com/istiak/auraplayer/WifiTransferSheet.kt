package com.istiak.auraplayer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.istiak.auraplayer.ui.components.AuraLiquidBufferingRing
import com.istiak.auraplayer.ui.components.LiquidGlassDialogBlurBehind
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette
import kotlinx.coroutines.delay

/**
 * Sleek Liquid Glass ModalBottomSheet ("Aura Share") for local Wi-Fi video transfer.
 * Controlled explicitly via Start Server / Stop Server backed by [AuraShareService].
 * Closing or dismissing this sheet keeps [AuraShareService] running in the background.
 */
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiTransferSheet(
    onDismiss: () -> Unit,
    onPlayReceivedVideo: (VideoItem) -> Unit,
    onServerStopped: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val server = remember(context) { WifiTransferServer.getSharedInstance(context) }
    val state by server.uiState.collectAsState()
    var copiedFeedback by remember { mutableStateOf(false) }
    var pendingForceRestart by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Start foreground service gracefully whether notification permission was granted or denied
        AuraShareService.startService(context, forceRestart = pendingForceRestart)
        pendingForceRestart = false
    }

    val requestStartAuraShare: (Boolean) -> Unit = { forceRestart ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                AuraShareService.startService(context, forceRestart = forceRestart)
            } else {
                pendingForceRestart = forceRestart
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            AuraShareService.startService(context, forceRestart = forceRestart)
        }
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1800L)
            copiedFeedback = false
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val sheetBorderBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.06f),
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
        onDismissRequest = {
            // Closing the sheet intentionally keeps AuraShareService running in the background
            onDismiss()
        },
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = onSurface,
        dragHandle = null,
        modifier = Modifier.testTag("wifi_transfer_sheet")
    ) {
        LiquidGlassDialogBlurBehind(blurRadius = 20.dp, dimAmount = 0.34f)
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
                // Drag indicator pill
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

                // Header Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(primary.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiTethering,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Aura Share",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = onSurface
                            )
                            Text(
                                text = "Two-Way Wi-Fi Transfer • Movies Only",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            // Dismissing keeps AuraShareService alive until explicitly stopped
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                            .clip(CircleShape)
                            .background(onSurface.copy(alpha = if (isDark) 0.08f else 0.06f))
                            .testTag("wifi_transfer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Main Content Area
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 22.dp)
                ) {
                    when (state.status) {
                        WifiTransferServerStatus.STOPPED -> {
                            GlassTransferCard(isDark = isDark) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .testTag("wifi_transfer_stopped_state")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(primary.copy(alpha = 0.14f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WifiTethering,
                                            contentDescription = null,
                                            tint = primary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Text(
                                        text = "Aura Share Server Stopped",
                                        color = onSurface,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Start the local Wi-Fi server to upload videos from a browser or download from your Movies folder — even with the screen off.",
                                        color = onSurfaceVariant,
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.sp
                                    )
                                    Button(
                                        onClick = { requestStartAuraShare(false) },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.03f)
                                            .testTag("wifi_transfer_start_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PowerSettingsNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Start Server",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        WifiTransferServerStatus.STARTING -> {
                            GlassTransferCard(isDark = isDark) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    AuraLiquidBufferingRing(
                                        size = 24.dp,
                                        strokeWidth = 2.5.dp,
                                        showHalo = true,
                                        primaryColor = primary,
                                        secondaryColor = Color(0xFF4DA3FF),
                                        trackColor = primary.copy(alpha = 0.16f)
                                    )
                                    Text(
                                        text = "Starting local transfer server...",
                                        color = onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        WifiTransferServerStatus.NO_WIFI -> {
                            GlassTransferCard(isDark = isDark) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                        .testTag("wifi_transfer_no_wifi_state")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(primary.copy(alpha = 0.14f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WifiOff,
                                            contentDescription = null,
                                            tint = primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Text(
                                        text = "Connect to Wi-Fi or Hotspot first",
                                        color = onSurface,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Join the same local Wi-Fi network or turn on mobile hotspot, then retry.",
                                        color = onSurfaceVariant,
                                        fontSize = 12.5.sp
                                    )
                                    Button(
                                        onClick = { requestStartAuraShare(true) },
                                        shape = RoundedCornerShape(999.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .tvFocusHighlight(shape = RoundedCornerShape(999.dp), scaleOnFocus = 1.04f)
                                            .testTag("wifi_transfer_retry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        WifiTransferServerStatus.ERROR -> {
                            GlassTransferCard(isDark = isDark) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.errorMessage ?: "Unable to start transfer server",
                                        color = onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Button(
                                        onClick = { requestStartAuraShare(true) },
                                        shape = RoundedCornerShape(999.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.tvFocusHighlight(shape = RoundedCornerShape(999.dp), scaleOnFocus = 1.04f)
                                    ) {
                                        Text("Retry", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        WifiTransferServerStatus.ACTIVE -> {
                            GlassTransferCard(isDark = isDark) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // Server Active pill with pulsing dot
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(primary.copy(alpha = 0.14f))
                                            .border(
                                                width = 1.dp,
                                                color = primary.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(999.dp)
                                            )
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                            .testTag("wifi_transfer_active_pill")
                                    ) {
                                        PulsingPrimaryDot(color = primary)
                                        Text(
                                            text = "Server Active — Safe to switch apps or turn off screen",
                                            color = primary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    // Copyable URL Card
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (isDark) Color.Black.copy(alpha = 0.28f)
                                                else Color.White.copy(alpha = 0.72f)
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = onSurfaceVariant.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                    ) {
                                        Text(
                                            text = state.serverUrl,
                                            color = onSurface,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                                .testTag("wifi_transfer_url_text")
                                        )

                                        Button(
                                            onClick = {
                                                val copied = runCatching {
                                                    clipboardManager.setText(AnnotatedString(state.serverUrl))
                                                    true
                                                }.getOrDefault(false) || runCatching {
                                                    val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                                        as? android.content.ClipboardManager
                                                    sysClipboard?.setPrimaryClip(
                                                        android.content.ClipData.newPlainText(
                                                            "Aura Share URL",
                                                            state.serverUrl
                                                        )
                                                    )
                                                    true
                                                }.getOrDefault(false)
                                                if (copied) {
                                                    copiedFeedback = true
                                                }
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .height(36.dp)
                                                .tvFocusHighlight(shape = RoundedCornerShape(999.dp), scaleOnFocus = 1.05f, glowElevation = 0.dp)
                                                .testTag("wifi_transfer_copy_button")
                                        ) {
                                            Icon(
                                                imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (copiedFeedback) "Copied" else "Copy",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Open this address in any browser on the same Wi-Fi to send videos to Aura Player or download from Movies.",
                                        color = onSurfaceVariant,
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.sp
                                    )

                                    // Prominent manual Stop Server button
                                    Button(
                                        onClick = {
                                            AuraShareService.stopService(context)
                                            onServerStopped()
                                        },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.03f)
                                            .testTag("wifi_transfer_stop_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.StopCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Stop Server",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Two-way Movies-only sandbox & background control reassurance pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(primary.copy(alpha = 0.08f))
                            .border(
                                width = 1.dp,
                                color = primary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("wifi_transfer_autostop_notice")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (state.status == WifiTransferServerStatus.ACTIVE) {
                                "Movies folder only • Keeps running in background until you tap Stop"
                            } else {
                                "Send & receive videos in Movies folder only • Private Vault is never exposed"
                            },
                            color = onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Live incoming upload progress pill
                    AnimatedVisibility(visible = !state.activeUploadName.isNullOrBlank()) {
                        GlassTransferCard(isDark = isDark) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                AuraLiquidBufferingRing(
                                    size = 22.dp,
                                    strokeWidth = 2.5.dp,
                                    showHalo = false,
                                    primaryColor = primary,
                                    secondaryColor = Color(0xFF4DA3FF),
                                    trackColor = primary.copy(alpha = 0.16f)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Receiving ${state.activeUploadName.orEmpty()}",
                                        color = onSurface,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${WifiTransferServer.formatTransferSize(state.activeUploadBytes)} transferred",
                                        color = onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    // Received Files Session List
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Received This Session",
                            color = onSurface,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (state.receivedFiles.isNotEmpty()) {
                            Text(
                                text = "${state.receivedFiles.size} file${if (state.receivedFiles.size == 1) "" else "s"}",
                                color = primary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (state.receivedFiles.isEmpty()) {
                        GlassTransferCard(isDark = isDark) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = null,
                                    tint = primary.copy(alpha = 0.85f),
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "No videos received yet. Saved videos appear in Movies / Aura Player.",
                                    color = onSurfaceVariant,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .testTag("wifi_transfer_received_list")
                        ) {
                            items(state.receivedFiles, key = { it.id }) { item ->
                                ReceivedTransferRow(
                                    item = item,
                                    isDark = isDark,
                                    primary = primary,
                                    onSurface = onSurface,
                                    onSurfaceVariant = onSurfaceVariant,
                                    onPlay = {
                                        onPlayReceivedVideo(item.videoItem)
                                    }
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
private fun GlassTransferCard(
    isDark: Boolean,
    content: @Composable () -> Unit
) {
    val bgColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.70f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.90f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        content()
    }
}

@Composable
private fun PulsingPrimaryDot(color: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "wifi_server_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Box(
        modifier = Modifier
            .size(9.dp)
            .scale(pulseScale)
            .alpha(pulseAlpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun ReceivedTransferRow(
    item: ReceivedTransferFile,
    isDark: Boolean,
    primary: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    onPlay: () -> Unit
) {
    val bgColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.72f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.88f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("wifi_transfer_received_item_${item.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(primary.copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.displayName,
                color = onSurface,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = WifiTransferServer.formatTransferSize(item.sizeBytes),
                color = onSurfaceVariant,
                fontSize = 12.sp
            )
        }

        Button(
            onClick = onPlay,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .height(34.dp)
                .tvFocusHighlight(shape = RoundedCornerShape(999.dp), scaleOnFocus = 1.05f, glowElevation = 0.dp)
                .testTag("wifi_transfer_play_button_${item.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Play",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
