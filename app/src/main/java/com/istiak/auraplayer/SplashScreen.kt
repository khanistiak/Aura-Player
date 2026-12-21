package com.istiak.auraplayer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Renders the unified Aura Player splash lockup (frosted blue "A" ribbon logo, royal-blue
 * ambient glow/shadow, "Aura Player" title, and "LIQUID GLASS MEDIA ENGINE" subtitle) at
 * `alpha = 1f` on the very first frame together—matching Android 12+ `windowSplashScreenAnimatedIcon`
 * (`@drawable/splash_logo_with_text`) pixel-for-pixel with zero staggered delay or fade-in lag.
 * Dismisses as soon as initial media loading finishes (capped at 1.2s so startup never stalls).
 */
@Composable
fun SplashScreen(
    isReadyToDismiss: Boolean = true,
    onSplashFinished: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val backgroundColor = if (isDark) Color(0xFF0B101E) else Color(0xFFF2F6FD)
    val latestReady by rememberUpdatedState(isReadyToDismiss)

    LaunchedEffect(Unit) {
        withTimeoutOrNull(1200L) {
            snapshotFlow { latestReady }.first { it }
        }
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.splash_logo_with_text),
            contentDescription = "Aura Player — Liquid Glass Media Engine",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(288.dp)
                .testTag("splash_logo_emblem")
        )
    }
}
