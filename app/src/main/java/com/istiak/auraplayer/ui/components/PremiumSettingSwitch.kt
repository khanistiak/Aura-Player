package com.istiak.auraplayer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * True 3D Tactile Spring Toggle Switch (`PremiumSettingSwitch`):
 * - Dimensions: `50.dp` width × `28.dp` height capsule track (`CircleShape`), `3.dp` inner padding,
 *   and a `22.dp` height raised 3D circular/capsule thumb.
 * - Recessed 3D Track Depth:
 *   - OFF: cool recessed surface (`Color(0xFFDCE3F0)` in Light Mode, `Color(0xFF1E2333)` in Dark Mode)
 *     with top inner shadow (`Color.Black.copy(alpha = 0.14f)`) and bottom inner rim highlight
 *     (`Color.White.copy(alpha = 0.55f)` Light / `0.08f` Dark).
 *   - ON: rich theme primary 3D gradient (`Brush.verticalGradient(listOf(primary.copy(alpha = 0.88f), primary))`)
 *     with a subtle top inner specular rim (`Color.White.copy(alpha = 0.28f)`).
 * - 3D Raised Glossy Thumb: top-to-bottom 3D surface gradient (`Color.White` -> `Color(0xFFF1F5F9)`),
 *   crisp `0.8.dp` top specular highlight rim (`Color.White`), and clean `3.dp` downward elevation shadow.
 * - Tactile Squish-Spring & Transient Glow Pulse:
 *   - `spring(dampingRatio = 0.62f, stiffness = 380f)` with `safeProgress = progress.coerceIn(0f, 1f)`.
 *   - Horizontal thumb elongation mid-slide (`width = (22f + 4f * motionVelocity).dp`).
 *   - Transient `420ms` glow pulse (`0f -> 1f -> 0f`) when toggled ON plus a subtle `2.5.dp` ambient glow.
 */
@Composable
fun PremiumSettingSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val motionStyle = LocalToggleMotionStyle.current
    if (motionStyle != ToggleMotionStyle.STANDARD) {
        AuraMorphToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            style = motionStyle,
            enabled = enabled,
            modifier = modifier
        )
        return
    }

    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primary = MaterialTheme.colorScheme.primary

    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 380f),
        label = "premium_setting_switch_progress"
    )
    // Strictly clamp to [0f, 1f] so spring overshoot can NEVER throw IllegalArgumentException (alpha must be in [0..1])
    val safeProgress = progress.coerceIn(0f, 1f)
    val safeEnabledAlpha = if (enabled) 1f else 0.5f

    // Tactile thumb stretch/squish during motion: peaks at mid-slide (safeProgress = 0.5f) and settles to 0f at 0f/1f
    val motionVelocity = (1f - abs(safeProgress * 2f - 1f)).coerceIn(0f, 1f)
    val thumbWidthValue = 22f + 4f * motionVelocity
    val thumbWidthDp = thumbWidthValue.dp

    // Transient toggle glow pulse (0f -> 1f -> 0f over 420ms) when checked transitions from false to true
    val glowPulse = remember { Animatable(0f) }
    var previousChecked by remember { mutableStateOf(checked) }
    LaunchedEffect(checked) {
        if (checked && !previousChecked) {
            glowPulse.snapTo(0f)
            glowPulse.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
            )
            glowPulse.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 270, easing = FastOutSlowInEasing)
            )
        } else if (!checked) {
            glowPulse.snapTo(0f)
        }
        previousChecked = checked
    }
    val safePulse = glowPulse.value.coerceIn(0f, 1f)

    // Recessed OFF surface vs. Rich 3D ON vertical gradient
    val offTrackColor = if (isDark) Color(0xFF1E2333) else Color(0xFFDCE3F0)
    val onTopColor = primary.copy(alpha = 0.88f)
    val onBottomColor = primary

    val trackTopColor = lerp(offTrackColor, onTopColor, safeProgress)
    val trackBottomColor = lerp(offTrackColor, onBottomColor, safeProgress)
    val trackBrush = remember(trackTopColor, trackBottomColor) {
        Brush.verticalGradient(listOf(trackTopColor, trackBottomColor))
    }

    val thumbBrush = remember {
        Brush.verticalGradient(listOf(Color.White, Color(0xFFF1F5F9)))
    }

    val ambientElevation = (2.5f * safeProgress + 3.5f * safePulse).coerceIn(0f, 8f).dp
    val ambientShadowAlpha = (0.22f * safeProgress + 0.38f * safePulse).coerceIn(0f, 1f)
    val spotShadowAlpha = (0.28f * safeProgress + 0.42f * safePulse).coerceIn(0f, 1f)

    val offProportion = (1f - safeProgress).coerceIn(0f, 1f)
    val topInnerShadowAlpha = (0.14f * offProportion).coerceIn(0f, 1f)
    val bottomInnerRimAlpha = ((if (isDark) 0.08f else 0.55f) * offProportion).coerceIn(0f, 1f)
    val onTopSpecularAlpha = (0.28f * safeProgress).coerceIn(0f, 1f)

    val toggleModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange
        )
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .size(width = 50.dp, height = 28.dp)
            .alpha(safeEnabledAlpha)
            .drawBehind {
                // Transient toggle glow pulse halo + very soft subtle ambient halo when ON
                val haloStrength = (0.10f * safeProgress + 0.28f * safePulse).coerceIn(0f, 1f)
                if (haloStrength > 0.01f && enabled) {
                    val spreadPx = (2.dp.toPx() * safeProgress) + (5.dp.toPx() * safePulse)
                    val haloSize = Size(
                        width = size.width + spreadPx * 2f,
                        height = size.height + spreadPx * 2f
                    )
                    val corner = CornerRadius(haloSize.height / 2f, haloSize.height / 2f)
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = haloStrength),
                                primary.copy(alpha = (haloStrength * 0.4f).coerceIn(0f, 1f)),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = (haloSize.width / 1.4f).coerceAtLeast(1f)
                        ),
                        topLeft = Offset(-spreadPx, -spreadPx),
                        size = haloSize,
                        cornerRadius = corner
                    )
                }
            }
            .shadow(
                elevation = if (enabled) ambientElevation else 0.dp,
                shape = CircleShape,
                ambientColor = primary.copy(alpha = ambientShadowAlpha),
                spotColor = primary.copy(alpha = spotShadowAlpha)
            )
            .clip(CircleShape)
            .background(brush = trackBrush, shape = CircleShape)
            .drawWithContent {
                drawContent()

                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                val strokePx = 1.dp.toPx()
                val halfStroke = strokePx / 2f
                val insetSize = Size(
                    width = (size.width - strokePx).coerceAtLeast(1f),
                    height = (size.height - strokePx).coerceAtLeast(1f)
                )

                // Recessed 3D inner-bevel lighting when OFF
                if (offProportion > 0.01f) {
                    // Top inner shadow band so the track looks physically inset
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = topInnerShadowAlpha),
                            0.38f to Color.Transparent
                        ),
                        size = size,
                        cornerRadius = corner
                    )
                    // Bottom inner rim highlight
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1.0f to Color.White.copy(alpha = bottomInnerRimAlpha)
                        ),
                        topLeft = Offset(halfStroke, halfStroke),
                        size = insetSize,
                        cornerRadius = corner,
                        style = Stroke(width = strokePx)
                    )
                }

                // Rich 3D top inner specular rim when ON
                if (safeProgress > 0.01f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = onTopSpecularAlpha),
                            0.55f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = (0.12f * safeProgress).coerceIn(0f, 1f))
                        ),
                        topLeft = Offset(halfStroke, halfStroke),
                        size = insetSize,
                        cornerRadius = corner,
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .then(toggleModifier)
            .padding(horizontal = 3.dp)
    ) {
        // 3D Raised Glossy Thumb with tactile horizontal squish/stretch during motion
        Box(
            modifier = Modifier
                .offset {
                    // Usable inner width = 50.dp - 6.dp = 44.dp; subtract dynamic thumb width so thumb never overflows
                    val maxTravelDp = (44f - thumbWidthValue).coerceAtLeast(0f).dp
                    val travelPx = (maxTravelDp.toPx() * safeProgress).roundToInt()
                    IntOffset(x = travelPx, y = 0)
                }
                .size(width = thumbWidthDp, height = 22.dp)
                .shadow(
                    elevation = 3.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.24f),
                    spotColor = Color.Black.copy(alpha = 0.34f)
                )
                .clip(CircleShape)
                .background(brush = thumbBrush, shape = CircleShape)
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White,
                            Color(0xFFE2E8F0).copy(alpha = 0.75f)
                        )
                    ),
                    shape = CircleShape
                )
        )
    }
}

/**
 * Unified Theme-Colored Icon Badge (`38.dp` rounded-square badge with `RoundedCornerShape(11.dp)`):
 * Uses `MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)` for the badge background and
 * `MaterialTheme.colorScheme.primary` for the icon tint across all Settings screens.
 */
@Composable
fun PremiumPastelIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = primary,
            modifier = Modifier.size(20.dp)
        )
    }
}


