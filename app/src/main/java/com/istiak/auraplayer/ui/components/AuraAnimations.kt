package com.istiak.auraplayer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Shared Liquid Glass motion constants for crisp 60/120fps transitions across Aura Player.
 */
object AuraMotion {
    const val CARD_OPEN_DURATION_MS = 220
    const val CARD_CLOSE_DURATION_MS = 180
    const val TAB_CROSSFADE_DURATION_MS = 180
    const val THUMBNAIL_CROSSFADE_MS = 200
    const val STAGGER_STEP_MS = 25
    const val STAGGER_ITEM_DURATION_MS = 220
    const val STAGGER_MAX_ITEMS = 8
    val TabSpring = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
    val PressSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )
}

/**
 * Tactile press-scale modifier (`0.96f` on press, springing back to `1f` on release).
 * Automatically disables itself in non-touch (Android TV D-Pad / keyboard) mode so
 * [tvFocusHighlight]'s `1.04x` focus scale remains completely intact.
 */
fun Modifier.pressBounce(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier = composed {
    val isNonTouch = rememberIsNonTouchNavigationMode()
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetScale = if (enabled && !isNonTouch && isPressed) pressedScale else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = AuraMotion.PressSpring,
        label = "aura_press_bounce"
    )
    this.graphicsLayer {
        if (!isNonTouch) {
            scaleX = scale
            scaleY = scale
        }
    }
}

/**
 * Soft Liquid Glass shimmer sweep placeholder (`#EDF2FC` ↔ `#DCE7FA` in light mode,
 * subtle slate-ice sweep in dark mode) for loading thumbnails and folder metadata.
 * Pure gradient sweep on a lightweight Box with zero blur cost.
 */
@Composable
fun AuraLiquidShimmerPlaceholder(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit = {}
) {
    val baseColor = if (isDark) Color(0xFF1A2235) else Color(0xFFEDF2FC)
    val highlightColor = if (isDark) Color(0xFF283652) else Color(0xFFDCE7FA)

    val shimmerBrush = if (animate) {
        val transition = rememberInfiniteTransition(label = "aura_liquid_shimmer")
        val shift by transition.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aura_shimmer_shift"
        )
        Brush.linearGradient(
            colors = listOf(baseColor, highlightColor, baseColor),
            start = Offset(x = shift * 320f, y = 0f),
            end = Offset(x = (shift + 1f) * 320f, y = 180f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(baseColor, highlightColor)
        )
    }

    Box(
        contentAlignment = contentAlignment,
        modifier = modifier
            .fillMaxSize()
            .background(shimmerBrush)
    ) {
        content()
    }
}

/**
 * Tracks which initial list/grid items have already played their one-shot first-load
 * staggered entrance so scrolling or recomposition never replays the animation.
 */
class StaggeredEntryTracker {
    private val animatedKeys = HashSet<Any>()

    fun consumeAnimationEligibility(key: Any, index: Int, maxItems: Int = AuraMotion.STAGGER_MAX_ITEMS): Boolean {
        if (index !in 0 until maxItems) return false
        return animatedKeys.add(key)
    }
}

@Composable
fun rememberStaggeredEntryTracker(resetKey: Any): StaggeredEntryTracker {
    return remember(resetKey) { StaggeredEntryTracker() }
}

/**
 * Subtle one-shot staggered entrance for the first [maxItems] items on initial load:
 * `alpha: 0f -> 1f`, `translationY: 16.dp -> 0.dp`, `~220ms`, tight `25ms` stagger.
 * Skipped automatically if the list is already scrolled past index 0 or the item was already shown.
 */
fun Modifier.staggeredFirstLoadEntry(
    itemKey: Any,
    index: Int,
    tracker: StaggeredEntryTracker,
    isListAtTop: Boolean,
    maxItems: Int = AuraMotion.STAGGER_MAX_ITEMS,
    staggerStepMs: Int = AuraMotion.STAGGER_STEP_MS,
    durationMs: Int = AuraMotion.STAGGER_ITEM_DURATION_MS,
    offsetDp: Dp = 16.dp
): Modifier = composed {
    val shouldAnimate = remember(tracker, itemKey) {
        isListAtTop && tracker.consumeAnimationEligibility(itemKey, index, maxItems)
    }
    if (!shouldAnimate) {
        return@composed this
    }

    val offsetPx = with(LocalDensity.current) { offsetDp.toPx() }
    val progress = remember(tracker, itemKey) { Animatable(0f) }

    LaunchedEffect(tracker, itemKey) {
        val waitMs = (index * staggerStepMs).toLong()
        if (waitMs > 0L) {
            delay(waitMs)
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
    }

    this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * offsetPx
    }
}
