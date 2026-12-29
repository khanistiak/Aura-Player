package com.istiak.auraplayer.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import kotlin.math.cos
import kotlin.math.sin

/**
 * Minimal, GPU-friendly Liquid Glass animated buffering ring drawn on Compose `Canvas`.
 * Renders a smooth rotating `#2563EB` → `#4DA3FF` gradient arc with a subtle breathing
 * outer halo pulse and crisp rounded leading specular highlight.
 */
@Composable
fun AuraLiquidBufferingRing(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    strokeWidth: Dp = 3.dp,
    showHalo: Boolean = true,
    primaryColor: Color = Color(0xFF2563EB),
    secondaryColor: Color = Color(0xFF4DA3FF),
    trackColor: Color = Color.White.copy(alpha = 0.16f)
) {
    val transition = rememberInfiniteTransition(label = "aura_buffering_ring")
    val rotationDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_buffering_rotation"
    )
    val haloPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_buffering_halo_pulse"
    )

    Canvas(modifier = modifier.size(size)) {
        val diameter = this.size.minDimension
        val strokePx = strokeWidth.toPx().coerceAtLeast(1.5f)
        val radius = ((diameter - strokePx) / 2f).coerceAtLeast(1f)
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        // 1. Subtle breathing outer Liquid Glass halo pulse
        if (showHalo) {
            val haloRadius = radius * (1.12f + 0.24f * haloPulse)
            val haloAlpha = 0.18f + 0.18f * haloPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryColor.copy(alpha = haloAlpha),
                        primaryColor.copy(alpha = haloAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = center
            )
        }

        // 2. Subtle frosted base track
        drawCircle(
            color = trackColor,
            radius = radius,
            center = center,
            style = Stroke(width = strokePx)
        )

        // 3. Smooth rotating sweep-gradient arc (#2563EB -> #4DA3FF)
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        val sweepAngle = 250f
        rotate(degrees = rotationDeg, pivot = center) {
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to primaryColor.copy(alpha = 0.0f),
                    0.22f to primaryColor.copy(alpha = 0.65f),
                    0.55f to secondaryColor,
                    0.72f to Color.White.copy(alpha = 0.92f),
                    1.0f to primaryColor.copy(alpha = 0.0f),
                    center = center
                ),
                startAngle = 0f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Crisp luminous dot at the leading edge of the arc
            val tipRad = Math.toRadians(sweepAngle.toDouble())
            val tipOffset = Offset(
                x = center.x + (radius * cos(tipRad)).toFloat(),
                y = center.y + (radius * sin(tipRad)).toFloat()
            )
            drawCircle(
                color = secondaryColor.copy(alpha = 0.42f),
                radius = strokePx * 1.15f,
                center = tipOffset
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.95f),
                radius = strokePx * 0.46f,
                center = tipOffset
            )
        }
    }
}

/**
 * Applies a lightweight Liquid Glass blurred dim backdrop behind the enclosing Compose
 * `Dialog` or `ModalBottomSheet` window on Android 12+ (API 31+) via compositor blur-behind
 * (`FLAG_BLUR_BEHIND` / `blurBehindRadius`), with a clean translucent dim fallback on older APIs.
 */
@Composable
fun LiquidGlassDialogBlurBehind(
    blurRadius: Dp = 20.dp,
    dimAmount: Float = 0.34f
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val blurPx = with(density) { blurRadius.roundToPx().coerceAtLeast(0) }
    val clampedDim = dimAmount.coerceIn(0f, 1f)

    SideEffect {
        val window = findDialogWindow(view) ?: return@SideEffect
        runCatching {
            val lp = window.attributes
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            lp.dimAmount = clampedDim
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                lp.blurBehindRadius = blurPx
            }
            window.attributes = lp
        }
    }
}

private fun findDialogWindow(view: android.view.View): android.view.Window? {
    var parent = view.parent
    while (parent != null) {
        if (parent is DialogWindowProvider) {
            return parent.window
        }
        parent = parent.parent
    }
    return null
}
