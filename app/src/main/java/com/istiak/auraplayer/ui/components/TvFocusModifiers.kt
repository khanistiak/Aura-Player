package com.istiak.auraplayer.ui.components

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val DefaultTvFocusColor = Color(0xFF2563EB)

/**
 * Returns `true` when the device declares Android TV / Leanback support.
 */
fun isTelevisionDevice(context: Context): Boolean {
    return context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
}

/**
 * Returns `true` strictly when running in Android TV UI mode
 * (`UiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION`).
 */
fun isAndroidTvMode(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

/**
 * Applies a subtle TV-only focus border, glow, and scale when navigating with a D-Pad remote or
 * hardware keyboard (`InputMode.Keyboard` / `!view.isInTouchMode`).
 *
 * Strictly inert in touch mode so phones/tablets never display focus borders or scaling on tap.
 *
 * **Modifier ordering:** Place this modifier *before* `.clip(...)` and `.clickable(...)` /
 * `.combinedClickable(...)` / `.focusable()` so [onFocusChanged] observes the interactive child's
 * focus state and the focus ring wraps cleanly around the clipped shape.
 */
fun Modifier.tvFocusHighlight(
    shape: Shape,
    scaleOnFocus: Float = 1.04f,
    borderWidth: Dp = 2.5.dp,
    borderColor: Color = DefaultTvFocusColor,
    glowElevation: Dp = 8.dp,
    addFocusable: Boolean = false,
    onFocusStateChanged: ((Boolean) -> Unit)? = null
): Modifier = composed {
    val inputModeManager = LocalInputModeManager.current
    val view = LocalView.current
    var isFocused by remember { mutableStateOf(false) }

    val isNonTouchMode = inputModeManager.inputMode == InputMode.Keyboard || !view.isInTouchMode
    val showFocus = isFocused && isNonTouchMode

    val animatedScale by animateFloatAsState(
        targetValue = if (showFocus) scaleOnFocus else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "tv_focus_scale"
    )
    val animatedGlow by animateDpAsState(
        targetValue = if (showFocus) glowElevation else 0.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "tv_focus_glow"
    )

    this
        .graphicsLayer {
            if (isNonTouchMode) {
                scaleX = animatedScale
                scaleY = animatedScale
            }
        }
        .then(
            if (showFocus && animatedGlow > 0.dp) {
                Modifier.shadow(
                    elevation = animatedGlow,
                    shape = shape,
                    ambientColor = borderColor.copy(alpha = 0.55f),
                    spotColor = borderColor.copy(alpha = 0.65f)
                )
            } else {
                Modifier
            }
        )
        .then(
            if (showFocus) {
                Modifier.border(
                    width = borderWidth,
                    color = borderColor,
                    shape = shape
                )
            } else {
                Modifier
            }
        )
        .onFocusChanged { focusState ->
            val focusedNow = focusState.isFocused
            if (isFocused != focusedNow) {
                isFocused = focusedNow
                onFocusStateChanged?.invoke(focusedNow)
            }
        }
        .then(
            if (addFocusable && isNonTouchMode) {
                Modifier.focusable()
            } else {
                Modifier
            }
        )
}

/**
 * Composable helper returning `true` when the user is currently navigating in non-touch
 * (D-Pad / hardware keyboard) mode.
 */
@Composable
fun rememberIsNonTouchNavigationMode(): Boolean {
    val inputModeManager = LocalInputModeManager.current
    val view = LocalView.current
    return inputModeManager.inputMode == InputMode.Keyboard || !view.isInTouchMode
}

/**
 * Safely switches Compose into [InputMode.Keyboard] when a hardware D-Pad key event is consumed
 * before reaching Compose's focus system, ensuring TV focus highlights display immediately.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun InputModeManager.requestKeyboardModeSafely() {
    if (inputMode != InputMode.Keyboard) {
        runCatching { requestInputMode(InputMode.Keyboard) }
    }
}
