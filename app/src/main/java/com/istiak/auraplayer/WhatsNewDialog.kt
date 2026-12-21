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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette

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

    val categorizedSections = remember(releaseNotes) {
        WhatsNewRepository.groupNotesByCategory(releaseNotes)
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

                    // Single clean Liquid Glass highlight card with categorized, non-truncated bullets
                    AnimatedContent(
                        targetState = categorizedSections,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(200)) togetherWith
                                fadeOut(animationSpec = tween(140))
                        },
                        label = "whats_new_bullets_transition"
                    ) { sections ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(bulletCardShape)
                                .background(primary.copy(alpha = 0.06f))
                                .border(
                                    width = 1.dp,
                                    color = primary.copy(alpha = 0.16f),
                                    shape = bulletCardShape
                                )
                                .padding(horizontal = 16.dp, vertical = 15.dp)
                        ) {
                            val totalBulletCount = remember(sections) {
                                sections.sumOf { it.items.size }
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 300.dp)
                                    .verticalScroll(rememberScrollState())
                                    .testTag("whats_new_notes_list")
                            ) {
                                sections.forEach { section ->
                                    val categoryAccent = releaseCategoryAccentColor(section.category)
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("whats_new_category_${section.category.name.lowercase()}")
                                    ) {
                                        if (section.category.label.isNotEmpty()) {
                                            Text(
                                                text = section.category.label,
                                                color = categoryAccent,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.4.sp,
                                                maxLines = 1
                                            )
                                        }
                                        section.items.forEach { bullet ->
                                            DynamicChangelogBulletRow(
                                                bullet = bullet,
                                                dotColor = categoryAccent,
                                                baseFontSp = 12f,
                                                totalBulletCount = totalBulletCount,
                                                overrideFontSize = 12.sp,
                                                overrideLineHeight = 16.5.sp
                                            )
                                        }
                                    }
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
                            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.03f)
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

private val CHANGELOG_LEAD_SEPARATOR_REGEX = Regex("""(\s+—\s+|:\s+)""")

/**
 * Shared theme-adaptive category color mapping across [WhatsNewDialog], [LiquidGlassUpdateDialog],
 * and [ChangelogScreen]:
 * - [ReleaseChangeCategory.NEW] -> `MaterialTheme.colorScheme.primary` (or alert red when critical)
 * - [ReleaseChangeCategory.IMPROVED] -> `MaterialTheme.colorScheme.tertiary`
 * - [ReleaseChangeCategory.FIXED] -> High-contrast Emerald Green (`0xFF15803D` light / `0xFF4ADE80` dark)
 */
@Composable
internal fun releaseCategoryAccentColor(
    category: ReleaseChangeCategory,
    isCritical: Boolean = false
): Color {
    val isDark = LocalExtendedPalette.current.isDark
    val colorScheme = MaterialTheme.colorScheme
    return when (category) {
        ReleaseChangeCategory.NEW -> if (isCritical) Color(0xFFEF4444) else colorScheme.primary
        ReleaseChangeCategory.IMPROVED -> colorScheme.tertiary
        ReleaseChangeCategory.FIXED -> if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
        ReleaseChangeCategory.GENERAL -> colorScheme.primary
    }
}

/**
 * Computes an adaptive base bullet font size in `sp` smoothly scaled between `11.sp` and `13.sp`:
 * - Compact widths (`< 260.dp`) or enlarged system font scale (`> 1.15f`) -> scales down toward `11.sp` (`lineHeight = 15.sp`)
 * - Standard widths (`260.dp..320.dp`) -> centers smoothly around `12.sp` (`lineHeight = 16.5.sp`)
 * - Larger screens / tablets (`> 320.dp`) -> scales up to `13.sp` (`lineHeight = 18.sp`)
 */
internal fun computeDynamicBulletBaseFontSp(
    availableWidthDp: Float,
    fontScale: Float
): Float {
    val widthBaseSp = when {
        availableWidthDp < 260f -> 11.0f
        availableWidthDp <= 320f -> {
            val t = ((availableWidthDp - 260f) / 60f).coerceIn(0f, 1f)
            11.75f + t * 0.5f
        }
        else -> {
            val t = ((availableWidthDp - 320f) / 60f).coerceIn(0f, 1f)
            12.5f + t * 0.5f
        }
    }
    val adjusted = if (fontScale > 1.15f) {
        val excess = ((fontScale - 1.15f) / 0.35f).coerceIn(0f, 1f)
        val pullFactor = excess.coerceAtLeast(0.6f)
        widthBaseSp - (widthBaseSp - 11.0f) * pullFactor
    } else {
        widthBaseSp
    }
    return adjusted.coerceIn(11.0f, 13.0f)
}

/**
 * Dynamically refines a bullet's `(fontSize, lineHeight)` pair based on total visible bullet count
 * and individual bullet character length, safely clamped to `>= 10.5.sp`.
 */
internal fun computeAdaptiveBulletTypography(
    baseFontSp: Float,
    totalBulletCount: Int,
    bulletLength: Int
): Pair<TextUnit, TextUnit> {
    var adjustedSp = baseFontSp
    if (totalBulletCount > 5) {
        adjustedSp -= 0.5f
    }
    if (bulletLength > 85) {
        adjustedSp -= if (bulletLength > 120) 1.0f else 0.5f
    }
    val clampedSp = adjustedSp.coerceAtLeast(10.5f)
    // Exact smooth mapping: 11.sp -> 15.sp, 12.sp -> 16.5.sp, 13.sp -> 18.sp
    val lineHeightSp = (1.5f * clampedSp - 1.5f).coerceAtLeast(14.25f)
    return clampedSp.sp to lineHeightSp.sp
}

/**
 * Formats a changelog bullet with its leading title (before `:` or `—`) in `FontWeight.SemiBold`
 * (`onSurface`) and the trailing description in `FontWeight.Normal` (`onSurfaceVariant`).
 */
internal fun buildStyledChangelogBulletText(
    bullet: String,
    titleColor: Color,
    descriptionColor: Color
): AnnotatedString {
    val match = CHANGELOG_LEAD_SEPARATOR_REGEX.find(bullet)
    return buildAnnotatedString {
        if (match != null && match.range.first in 2..64) {
            val leadTitle = bullet.substring(0, match.range.first)
            val separator = match.value
            val description = bullet.substring(match.range.last + 1)
            withStyle(
                SpanStyle(
                    color = titleColor,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append(leadTitle)
            }
            withStyle(
                SpanStyle(
                    color = descriptionColor,
                    fontWeight = FontWeight.Normal
                )
            ) {
                append(separator)
                append(description)
            }
        } else {
            withStyle(
                SpanStyle(
                    color = titleColor,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append(bullet)
            }
        }
    }
}

@Composable
internal fun DynamicChangelogBulletRow(
    bullet: String,
    dotColor: Color,
    baseFontSp: Float,
    totalBulletCount: Int,
    modifier: Modifier = Modifier,
    overrideFontSize: TextUnit? = null,
    overrideLineHeight: TextUnit? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val (computedFontSize, computedLineHeight) = remember(baseFontSp, totalBulletCount, bullet.length) {
        computeAdaptiveBulletTypography(
            baseFontSp = baseFontSp,
            totalBulletCount = totalBulletCount,
            bulletLength = bullet.length
        )
    }
    val resolvedFontSize = overrideFontSize ?: computedFontSize
    val resolvedLineHeight = overrideLineHeight ?: computedLineHeight

    val styledText = remember(bullet, colorScheme.onSurface, colorScheme.onSurfaceVariant) {
        buildStyledChangelogBulletText(
            bullet = bullet,
            titleColor = colorScheme.onSurface,
            descriptionColor = colorScheme.onSurfaceVariant
        )
    }
    val dotTopOffset = ((resolvedLineHeight.value - 5f) / 2f).coerceAtLeast(4f).dp

    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .padding(top = dotTopOffset)
                .size(5.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = styledText,
            fontSize = resolvedFontSize,
            lineHeight = resolvedLineHeight,
            maxLines = Int.MAX_VALUE,
            modifier = Modifier.weight(1f)
        )
    }
}
