package com.istiak.auraplayer.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Selectable motion styles for [AuraMorphToggle] and Settings switches.
 */
@Immutable
enum class ToggleMotionStyle(
    val label: String,
    val storedKey: String,
    val description: String
) {
    STANDARD(
        label = "Standard",
        storedKey = "standard",
        description = "Classic 3D tactile spring slide"
    ),
    SQUEEZE(
        label = "Squeeze",
        storedKey = "squeeze",
        description = "Elastic pinch & rebound as the thumb travels"
    ),
    HALF_TURN(
        label = "Half Turn",
        storedKey = "half_turn",
        description = "Thumb flips ~180° with a frosted specular sweep"
    ),
    ROLL_OUT(
        label = "Roll Out",
        storedKey = "roll_out",
        description = "Knob coils and unrolls along the track"
    );

    companion object {
        fun fromStored(value: String?): ToggleMotionStyle {
            return entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) ||
                    it.storedKey.equals(value, ignoreCase = true) ||
                    it.label.equals(value, ignoreCase = true)
            } ?: SQUEEZE
        }

        val morphStyles: List<ToggleMotionStyle> = listOf(SQUEEZE, HALF_TURN, ROLL_OUT)
    }
}

val LocalToggleMotionStyle = compositionLocalOf { ToggleMotionStyle.SQUEEZE }

/**
 * Liquid Glass animated morph toggle featuring three tactile `Canvas` + `Animatable` spring styles:
 * - [ToggleMotionStyle.SQUEEZE]: Track elastically pinches/necks while the thumb stretches and rebounds.
 * - [ToggleMotionStyle.HALF_TURN]: Thumb rotates ~180° mid-travel with a dual-state glass dial glyph.
 * - [ToggleMotionStyle.ROLL_OUT]: Knob rolls and unrolls/coils an active ribbon along the track.
 *
 * When [onCheckedChange] is provided, reserves at least a `48.dp` accessible touch target, emits
 * subtle haptic feedback, and displays a TV/D-Pad focus ring when focused. When `null` (nested
 * inside a full-row `toggleable` container), draws strictly the visual toggle without grabbing focus.
 */
@Composable
fun AuraMorphToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    style: ToggleMotionStyle = ToggleMotionStyle.SQUEEZE,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark
    val primary = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    val isReducedMotion = remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale <= 0f
        }.getOrDefault(false)
    }

    val progress = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked, style, isReducedMotion) {
        val target = if (checked) 1f else 0f
        if (isReducedMotion) {
            progress.snapTo(target)
        } else {
            val spec = when (style) {
                ToggleMotionStyle.SQUEEZE -> spring<Float>(dampingRatio = 0.50f, stiffness = 360f)
                ToggleMotionStyle.HALF_TURN -> spring<Float>(dampingRatio = 0.66f, stiffness = 340f)
                ToggleMotionStyle.ROLL_OUT -> spring<Float>(dampingRatio = 0.58f, stiffness = 300f)
                ToggleMotionStyle.STANDARD -> spring<Float>(dampingRatio = 0.62f, stiffness = 380f)
            }
            progress.animateTo(targetValue = target, animationSpec = spec)
        }
    }

    var isFocused by remember { mutableStateOf(false) }

    val baseOffTrack = if (isDark) Color(0xFF1A2234) else Color(0xFFDDE5F4)
    val baseOffTrackEdge = if (isDark) Color(0xFF121826) else Color(0xFFF2F6FD)
    val onTopColor = lerp(primary, Color.White, if (isDark) 0.10f else 0.14f)
    val onBottomColor = primary
    val rimLightColor = if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.92f)
    val innerShadowColor = if (isDark) Color.Black.copy(alpha = 0.36f) else Color(0xFF1E3A8A).copy(alpha = 0.11f)
    val thumbTopColor = if (isDark) Color.White else Color.White
    val thumbBottomColor = if (isDark) Color(0xFFE6EEF9) else Color(0xFFF2F6FD)
    val thumbStrokeColor = if (isDark) Color.White.copy(alpha = 0.55f) else Color(0xFFCBD5E1).copy(alpha = 0.65f)
    val focusRingColor = primary.copy(alpha = if (isDark) 0.85f else 0.72f)

    val interactiveModifier = if (onCheckedChange != null) {
        Modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = { next ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                }
            )
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(interactiveModifier)
            .alpha(if (enabled) 1f else 0.48f)
    ) {
        Canvas(modifier = Modifier.size(width = 52.dp, height = 30.dp)) {
            val rawT = progress.value
            val t = rawT.coerceIn(0f, 1f)
            val mid = sin(t * PI).toFloat().coerceIn(0f, 1f)
            val trackH = size.height
            val trackW = size.width

            if (isFocused && onCheckedChange != null) {
                val pad = 3.dp.toPx()
                drawRoundRect(
                    color = focusRingColor,
                    topLeft = Offset(-pad, -pad),
                    size = Size(trackW + pad * 2f, trackH + pad * 2f),
                    cornerRadius = CornerRadius((trackH + pad * 2f) / 2f, (trackH + pad * 2f) / 2f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            when (style) {
                ToggleMotionStyle.SQUEEZE -> drawSqueezeToggle(
                    rawT = rawT,
                    t = t,
                    mid = mid,
                    offTop = baseOffTrack,
                    offBottom = baseOffTrackEdge,
                    onTop = onTopColor,
                    onBottom = onBottomColor,
                    rimLight = rimLightColor,
                    innerShadow = innerShadowColor,
                    thumbTop = thumbTopColor,
                    thumbBottom = thumbBottomColor,
                    thumbStroke = thumbStrokeColor,
                    primary = primary,
                    isDark = isDark
                )
                ToggleMotionStyle.HALF_TURN -> drawHalfTurnToggle(
                    rawT = rawT,
                    t = t,
                    mid = mid,
                    offTop = baseOffTrack,
                    offBottom = baseOffTrackEdge,
                    onTop = onTopColor,
                    onBottom = onBottomColor,
                    rimLight = rimLightColor,
                    innerShadow = innerShadowColor,
                    thumbTop = thumbTopColor,
                    thumbBottom = thumbBottomColor,
                    thumbStroke = thumbStrokeColor,
                    primary = primary,
                    isDark = isDark
                )
                ToggleMotionStyle.ROLL_OUT -> drawRollOutToggle(
                    rawT = rawT,
                    t = t,
                    mid = mid,
                    offTop = baseOffTrack,
                    offBottom = baseOffTrackEdge,
                    onTop = onTopColor,
                    onBottom = onBottomColor,
                    rimLight = rimLightColor,
                    innerShadow = innerShadowColor,
                    thumbTop = thumbTopColor,
                    thumbBottom = thumbBottomColor,
                    thumbStroke = thumbStrokeColor,
                    primary = primary,
                    isDark = isDark
                )
                ToggleMotionStyle.STANDARD -> drawSqueezeToggle(
                    rawT = rawT,
                    t = t,
                    mid = 0f,
                    offTop = baseOffTrack,
                    offBottom = baseOffTrackEdge,
                    onTop = onTopColor,
                    onBottom = onBottomColor,
                    rimLight = rimLightColor,
                    innerShadow = innerShadowColor,
                    thumbTop = thumbTopColor,
                    thumbBottom = thumbBottomColor,
                    thumbStroke = thumbStrokeColor,
                    primary = primary,
                    isDark = isDark
                )
            }
        }
    }
}

/**
 * Elastic neck-pinching track + horizontally stretching frosted Liquid Glass thumb.
 */
private fun DrawScope.drawSqueezeToggle(
    rawT: Float,
    t: Float,
    mid: Float,
    offTop: Color,
    offBottom: Color,
    onTop: Color,
    onBottom: Color,
    rimLight: Color,
    innerShadow: Color,
    thumbTop: Color,
    thumbBottom: Color,
    thumbStroke: Color,
    primary: Color,
    isDark: Boolean
) {
    val w = size.width
    val h = size.height
    val cy = h / 2f
    val r = h / 2f

    // Subtle vertical pinch at the track waist peaking mid-transition, plus slight horizontal swell.
    val pinch = h * 0.20f * mid
    val swellX = 2.dp.toPx() * mid
    val left = -swellX * 0.4f
    val right = w + swellX * 0.4f

    val trackPath = Path().apply {
        // Left semicircle arc
        moveTo(left + r, 0f)
        arcTo(
            rect = Rect(left, 0f, left + r * 2f, h),
            startAngleDegrees = 270f,
            sweepAngleDegrees = -180f,
            forceMoveTo = false
        )
        // Bottom edge pinching inward toward the center waist
        cubicTo(
            x1 = left + r + (right - left - r * 2f) * 0.25f,
            y1 = h,
            x2 = w * 0.5f - r * 0.35f,
            y2 = h - pinch,
            x3 = w * 0.5f,
            y3 = h - pinch
        )
        cubicTo(
            x1 = w * 0.5f + r * 0.35f,
            y1 = h - pinch,
            x2 = right - r - (right - left - r * 2f) * 0.25f,
            y2 = h,
            x3 = right - r,
            y3 = h
        )
        // Right semicircle arc
        arcTo(
            rect = Rect(right - r * 2f, 0f, right, h),
            startAngleDegrees = 90f,
            sweepAngleDegrees = -180f,
            forceMoveTo = false
        )
        // Top edge pinching inward toward the center waist
        cubicTo(
            x1 = right - r - (right - left - r * 2f) * 0.25f,
            y1 = 0f,
            x2 = w * 0.5f + r * 0.35f,
            y2 = pinch,
            x3 = w * 0.5f,
            y3 = pinch
        )
        cubicTo(
            x1 = w * 0.5f - r * 0.35f,
            y1 = pinch,
            x2 = left + r + (right - left - r * 2f) * 0.25f,
            y2 = 0f,
            x3 = left + r,
            y3 = 0f
        )
        close()
    }

    // Soft royal-blue ambient halo when ON
    if (t > 0.02f) {
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = (0.24f * t).coerceIn(0f, 1f)),
                    Color.Transparent
                ),
                center = Offset(w / 2f, cy),
                radius = (w * 0.68f).coerceAtLeast(1f)
            ),
            topLeft = Offset(-4.dp.toPx(), -4.dp.toPx()),
            size = Size(w + 8.dp.toPx(), h + 8.dp.toPx()),
            cornerRadius = CornerRadius(h, h)
        )
    }

    val topCol = lerp(offTop, onTop, t)
    val bottomCol = lerp(offBottom, onBottom, t)
    drawPath(
        path = trackPath,
        brush = Brush.verticalGradient(listOf(topCol, bottomCol))
    )

    // Recessed bevel / Liquid Glass specular rim clipped to pinched path
    clipPath(trackPath) {
        drawRect(
            brush = Brush.verticalGradient(
                0f to innerShadow.copy(alpha = (innerShadow.alpha * (1f - 0.6f * t)).coerceIn(0f, 1f)),
                0.42f to Color.Transparent
            ),
            size = size
        )
        if (t > 0.05f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = (0.26f * t).coerceIn(0f, 1f)),
                    0.35f to Color.Transparent
                ),
                size = size
            )
        }
    }

    drawPath(
        path = trackPath,
        brush = Brush.verticalGradient(
            listOf(
                if (t > 0.5f) Color.White.copy(alpha = (0.34f * t).coerceIn(0f, 1f)) else rimLight.copy(alpha = if (isDark) 0.16f else 0.72f),
                if (t > 0.5f) Color.Black.copy(alpha = (0.14f * t).coerceIn(0f, 1f)) else rimLight.copy(alpha = if (isDark) 0.08f else 0.85f)
            )
        ),
        style = Stroke(width = 1.dp.toPx())
    )

    // Thumb elastically stretches horizontally and pinches vertically through the neck
    val pad = 3.2.dp.toPx()
    val baseDiameter = h - pad * 2f
    val stretchX = baseDiameter * (1f + 0.34f * mid)
    val squashY = baseDiameter * (1f - 0.22f * mid)
    val travelSpan = (w - pad * 2f - stretchX).coerceAtLeast(0f)
    val overshootPx = (rawT - t) * 4.dp.toPx()
    val thumbLeft = (pad + travelSpan * t + overshootPx).coerceIn(pad * 0.4f, w - pad * 0.4f - stretchX)
    val thumbTopY = cy - squashY / 2f
    val thumbCorner = CornerRadius(squashY / 2f, squashY / 2f)

    // Downward shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.18f),
        topLeft = Offset(thumbLeft, thumbTopY + 1.8.dp.toPx()),
        size = Size(stretchX, squashY),
        cornerRadius = thumbCorner
    )
    // Glossy thumb body
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(thumbTop, thumbBottom)),
        topLeft = Offset(thumbLeft, thumbTopY),
        size = Size(stretchX, squashY),
        cornerRadius = thumbCorner
    )
    // Crisp specular top rim
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.96f), thumbStroke.copy(alpha = (thumbStroke.alpha * 0.65f).coerceIn(0f, 1f)))
        ),
        topLeft = Offset(thumbLeft + 0.5f, thumbTopY + 0.5f),
        size = Size((stretchX - 1f).coerceAtLeast(1f), (squashY - 1f).coerceAtLeast(1f)),
        cornerRadius = thumbCorner,
        style = Stroke(width = 0.9.dp.toPx())
    )
}

/**
 * Crisp Liquid Glass pill with a thumb that flips ~180° around its center while traveling.
 */
private fun DrawScope.drawHalfTurnToggle(
    rawT: Float,
    t: Float,
    mid: Float,
    offTop: Color,
    offBottom: Color,
    onTop: Color,
    onBottom: Color,
    rimLight: Color,
    innerShadow: Color,
    thumbTop: Color,
    thumbBottom: Color,
    thumbStroke: Color,
    primary: Color,
    isDark: Boolean
) {
    val w = size.width
    val h = size.height
    val cy = h / 2f
    val corner = CornerRadius(h / 2f, h / 2f)

    val topCol = lerp(offTop, onTop, t)
    val bottomCol = lerp(offBottom, onBottom, t)

    // Soft glow halo when ON
    if (t > 0.02f) {
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = (0.22f * t).coerceIn(0f, 1f)),
                    Color.Transparent
                ),
                center = Offset(w / 2f, cy),
                radius = (w * 0.65f).coerceAtLeast(1f)
            ),
            topLeft = Offset(-3.5.dp.toPx(), -3.5.dp.toPx()),
            size = Size(w + 7.dp.toPx(), h + 7.dp.toPx()),
            cornerRadius = CornerRadius(h, h)
        )
    }

    drawRoundRect(
        brush = Brush.verticalGradient(listOf(topCol, bottomCol)),
        size = size,
        cornerRadius = corner
    )

    // Moving glass specular sweep synced to the 180° turn
    val sweepX = w * (0.15f + 0.70f * t)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = (0.14f + 0.16f * mid).coerceIn(0f, 1f)),
                Color.Transparent
            ),
            start = Offset(sweepX - 14.dp.toPx(), 0f),
            end = Offset(sweepX + 14.dp.toPx(), h)
        ),
        size = size,
        cornerRadius = corner
    )

    // Subtle recessed top shadow
    drawRoundRect(
        brush = Brush.verticalGradient(
            0f to innerShadow.copy(alpha = (innerShadow.alpha * (1f - 0.55f * t)).coerceIn(0f, 1f)),
            0.40f to Color.Transparent
        ),
        size = size,
        cornerRadius = corner
    )

    drawRoundRect(
        color = if (t > 0.5f) Color.White.copy(alpha = (0.28f * t).coerceIn(0f, 1f)) else rimLight.copy(alpha = if (isDark) 0.16f else 0.78f),
        topLeft = Offset(0.5f, 0.5f),
        size = Size((w - 1f).coerceAtLeast(1f), (h - 1f).coerceAtLeast(1f)),
        cornerRadius = corner,
        style = Stroke(width = 1.dp.toPx())
    )

    val pad = 3.dp.toPx()
    val baseRadius = (h - pad * 2f) / 2f
    val thumbRadius = baseRadius * (1f + 0.08f * mid)
    val startX = pad + baseRadius
    val endX = w - pad - baseRadius
    val cx = (startX + (endX - startX) * rawT).coerceIn(pad + baseRadius * 0.7f, w - pad - baseRadius * 0.7f)
    val center = Offset(cx, cy)

    // Shadow underneath rotating disc
    drawCircle(
        color = Color.Black.copy(alpha = if (isDark) 0.36f else 0.20f),
        radius = thumbRadius,
        center = Offset(cx, cy + 1.8.dp.toPx())
    )

    val turnDegrees = rawT * 180f
    rotate(degrees = turnDegrees, pivot = center) {
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(thumbTop, thumbBottom),
                start = Offset(cx - thumbRadius, cy - thumbRadius),
                end = Offset(cx + thumbRadius, cy + thumbRadius)
            ),
            radius = thumbRadius,
            center = center
        )
        drawCircle(
            color = thumbStroke,
            radius = (thumbRadius - 0.5f).coerceAtLeast(1f),
            center = center,
            style = Stroke(width = 0.9.dp.toPx())
        )

        // Subtle dual-state indicator bar + dot so the 180° rotation reads immediately
        val barHalf = thumbRadius * 0.42f
        val barColor = lerp(
            if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8),
            primary,
            t
        )
        // Left semicircle arc accent
        drawArc(
            color = barColor.copy(alpha = (0.35f + 0.55f * (1f - t)).coerceIn(0f, 1f)),
            startAngle = 120f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(cx - thumbRadius * 0.66f, cy - thumbRadius * 0.66f),
            size = Size(thumbRadius * 1.32f, thumbRadius * 1.32f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
        // Small dial marker pill that sweeps around 180°
        drawLine(
            color = barColor,
            start = Offset(cx - barHalf * 0.15f, cy - thumbRadius * 0.44f),
            end = Offset(cx - barHalf * 0.15f, cy - thumbRadius * 0.12f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = barColor.copy(alpha = (0.28f + 0.72f * t).coerceIn(0f, 1f)),
            radius = 2.1.dp.toPx(),
            center = Offset(cx + thumbRadius * 0.30f, cy)
        )
    }
}

/**
 * Tactile knob that rolls along the recessed `#F2F6FD` track, visibly unrolling a royal-blue ribbon
 * behind it (ON) and coiling it back inside (OFF).
 */
private fun DrawScope.drawRollOutToggle(
    rawT: Float,
    t: Float,
    mid: Float,
    offTop: Color,
    offBottom: Color,
    onTop: Color,
    onBottom: Color,
    rimLight: Color,
    innerShadow: Color,
    thumbTop: Color,
    thumbBottom: Color,
    thumbStroke: Color,
    primary: Color,
    isDark: Boolean
) {
    val w = size.width
    val h = size.height
    val cy = h / 2f
    val corner = CornerRadius(h / 2f, h / 2f)
    val trackPath = Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, corner))
    }

    val pad = 3.dp.toPx()
    val knobRadius = (h - pad * 2f) / 2f
    val startX = pad + knobRadius
    val endX = w - pad - knobRadius
    val cx = (startX + (endX - startX) * rawT).coerceIn(pad + knobRadius * 0.75f, w - pad - knobRadius * 0.75f)
    val bounceY = -mid * 1.1.dp.toPx()
    val knobCenter = Offset(cx, cy + bounceY)

    // Soft ambient halo as ribbon rolls out
    if (t > 0.02f) {
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = (0.22f * t).coerceIn(0f, 1f)),
                    Color.Transparent
                ),
                center = Offset(cx * 0.65f, cy),
                radius = (w * 0.65f).coerceAtLeast(1f)
            ),
            topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
            size = Size(w + 6.dp.toPx(), h + 6.dp.toPx()),
            cornerRadius = CornerRadius(h, h)
        )
    }

    // Recessed ice-white / dark-slate base track
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(offTop, offBottom)),
        size = size,
        cornerRadius = corner
    )

    // Unrolled royal-blue ribbon extending from the left edge right up to the rolling knob center
    clipPath(trackPath) {
        val ribbonWidth = (cx + knobRadius * 0.2f).coerceIn(0f, w)
        if (ribbonWidth > 1f) {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(onTop, onBottom)),
                topLeft = Offset(0f, 0f),
                size = Size(ribbonWidth, h),
                cornerRadius = corner
            )
            // Subtle specular stripe along the unrolled ribbon
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = (0.25f * t).coerceIn(0f, 1f)),
                    0.35f to Color.Transparent
                ),
                topLeft = Offset(0f, 0f),
                size = Size(ribbonWidth, h)
            )
        }
        // Subtle recessed inner top shadow across entire track
        drawRect(
            brush = Brush.verticalGradient(
                0f to innerShadow.copy(alpha = (innerShadow.alpha * (1f - 0.35f * t)).coerceIn(0f, 1f)),
                0.38f to Color.Transparent
            ),
            size = size
        )
    }

    // Track rim outline
    drawRoundRect(
        color = if (t > 0.5f) Color.White.copy(alpha = (0.28f * t).coerceIn(0f, 1f)) else rimLight.copy(alpha = if (isDark) 0.16f else 0.78f),
        topLeft = Offset(0.5f, 0.5f),
        size = Size((w - 1f).coerceAtLeast(1f), (h - 1f).coerceAtLeast(1f)),
        cornerRadius = corner,
        style = Stroke(width = 1.dp.toPx())
    )

    // Contact shadow beneath rolling knob
    drawCircle(
        color = Color.Black.copy(alpha = if (isDark) 0.36f else 0.20f),
        radius = knobRadius * (1f - 0.06f * mid),
        center = Offset(cx, cy + 1.9.dp.toPx())
    )

    // Knob body
    drawCircle(
        brush = Brush.verticalGradient(listOf(thumbTop, thumbBottom)),
        radius = knobRadius,
        center = knobCenter
    )
    drawCircle(
        color = thumbStroke,
        radius = (knobRadius - 0.5f).coerceAtLeast(1f),
        center = knobCenter,
        style = Stroke(width = 0.9.dp.toPx())
    )

    // Layered spiral coil drawn inside the knob that rotates & uncoils/coils with travel
    val spinRad = rawT * 2.0f * PI.toFloat() * 1.15f
    val coilColor = lerp(
        if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8),
        primary,
        t.coerceIn(0.2f, 1f)
    )
    val spiralPath = Path()
    val steps = 26
    // Tighter coil when OFF (more wraps), slightly relaxed/unrolled when ON
    val maxTheta = (2.6f - 0.85f * t) * 2f * PI.toFloat()
    val maxR = knobRadius * 0.62f
    for (i in 0..steps) {
        val f = i.toFloat() / steps.toFloat()
        val theta = f * maxTheta + spinRad
        val rad = maxR * (0.14f + 0.86f * f)
        val px = knobCenter.x + cos(theta) * rad
        val py = knobCenter.y + sin(theta) * rad
        if (i == 0) spiralPath.moveTo(px, py) else spiralPath.lineTo(px, py)
    }
    drawPath(
        path = spiralPath,
        color = coilColor.copy(alpha = (0.65f + 0.30f * abs(t)).coerceIn(0f, 1f)),
        style = Stroke(
            width = 1.45.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
