package com.istiak.auraplayer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Liquid Glass `"What's New"` Post-Update Popup (`WhatsNewDialog.kt`):
 * - Theme-adaptive [Dialog] (`RoundedCornerShape(26.dp)`, [MaterialTheme.colorScheme.surfaceContainerHigh],
 *   `1.dp` luminous `primary.copy(alpha = 0.25f)` border).
 * - Displays 4–5 crisp, scannable single-line bullet highlights inside a single tinted Liquid Glass
 *   card (`RoundedCornerShape(16.dp)`, `primary.copy(alpha = 0.06f)` tint) with `6.dp` primary dot
 *   bullets.
 */
@Composable
fun WhatsNewDialog(
    repository: WhatsNewRepository,
    currentVersion: String = BuildConfig.VERSION_NAME,
    onDismiss: () -> Unit
) {
    val cleanVersion = remember(currentVersion) {
        AppUpdateManager.stripLeadingV(currentVersion)
            .ifEmpty { WhatsNewRepository.FALLBACK_VERSION_NAME }
    }
    var releaseNotes by remember(currentVersion) {
        mutableStateOf(repository.getInitialNotes(currentVersion))
    }

    LaunchedEffect(currentVersion) {
        val freshNotes = repository.fetchLatestReleaseNotes(currentVersion)
        if (freshNotes.isNotEmpty() && freshNotes != releaseNotes) {
            releaseNotes = freshNotes
        }
    }

    val popupBullets = remember(releaseNotes) {
        releaseNotes
            .map { it.toConcisePopupBullet() }
            .filter { it.isNotBlank() }
            .take(WhatsNewRepository.MAX_POPUP_HIGHLIGHTS)
    }

    val colorScheme = MaterialTheme.colorScheme
    val primary = colorScheme.primary
    val dialogShape = RoundedCornerShape(26.dp)
    val bulletCardShape = RoundedCornerShape(16.dp)

    val glassSheenBrush = Brush.verticalGradient(
        colors = listOf(
            primary.copy(alpha = 0.08f),
            Color.Transparent,
            primary.copy(alpha = 0.03f)
        )
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Surface(
                shape = dialogShape,
                color = colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .shadow(
                        elevation = 20.dp,
                        shape = dialogShape,
                        ambientColor = primary.copy(alpha = 0.22f),
                        spotColor = primary.copy(alpha = 0.26f)
                    )
                    .clip(dialogShape)
                    .border(
                        width = 1.dp,
                        color = primary.copy(alpha = 0.25f),
                        shape = dialogShape
                    )
                    .testTag("whats_new_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(glassSheenBrush)
                        .padding(horizontal = 22.dp, vertical = 22.dp)
                ) {
                    // Header: Sparkle badge + "What's New" + "v{currentVersion}" pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            primary.copy(alpha = 0.20f),
                                            primary.copy(alpha = 0.09f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    color = primary.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(13.dp)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "What's New",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(primary.copy(alpha = 0.14f))
                                    .border(
                                        width = 1.dp,
                                        color = primary.copy(alpha = 0.30f),
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                                    .testTag("whats_new_version_pill")
                            ) {
                                Text(
                                    text = "v$cleanVersion",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Single clean Liquid Glass highlight card with 4–5 crisp bullet rows
                    AnimatedContent(
                        targetState = popupBullets,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(200)) togetherWith
                                fadeOut(animationSpec = tween(140))
                        },
                        label = "whats_new_bullets_transition"
                    ) { bullets ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .clip(bulletCardShape)
                                .background(primary.copy(alpha = 0.06f))
                                .border(
                                    width = 1.dp,
                                    color = primary.copy(alpha = 0.16f),
                                    shape = bulletCardShape
                                )
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                                .testTag("whats_new_notes_list")
                        ) {
                            bullets.forEach { bullet ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 7.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(primary)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = bullet,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 20.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Full-width primary pill CTA button
                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("whats_new_dismiss_button")
                    ) {
                        Text(
                            text = "Awesome, Got it",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        )
                    }
                }
            }
        }
    }
}
