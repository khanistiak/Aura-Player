package com.istiak.auraplayer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.istiak.auraplayer.ui.components.ScrollAwareFixedHeader
import com.istiak.auraplayer.ui.components.recordFrostedBackdrop
import com.istiak.auraplayer.ui.components.rememberScrollAwareGlassLayout
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette

/**
 * Full-Screen `"What's New"` Version History & Changelog Screen (`ChangelogScreen.kt`):
 * - Frozen Liquid Glass top bar with back arrow and `"What's New"` title.
 * - Scrollable [LazyColumn] featuring `LATEST RELEASE` (active version card with `primaryContainer`
 *   version badge, `Current` badge, right-aligned release date, bold headline, and 4 clean bullets)
 *   followed by `VERSION HISTORY` past release cards.
 */
@Composable
fun ChangelogScreen(
    repository: WhatsNewRepository,
    currentVersion: String = BuildConfig.VERSION_NAME,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val palette = LocalExtendedPalette.current
    val isDark = palette.isDark

    var versionHistory by remember(currentVersion) {
        mutableStateOf(repository.getInitialVersionHistory(currentVersion))
    }

    LaunchedEffect(currentVersion) {
        repository.markChangelogSeen(currentVersion)
        val refreshed = repository.fetchVersionHistory(currentVersion)
        if (refreshed.isNotEmpty()) {
            versionHistory = refreshed
        }
    }

    val latestRelease = remember(versionHistory) { versionHistory.firstOrNull() }
    val pastReleases = remember(versionHistory) { versionHistory.drop(1) }

    val listState = rememberLazyListState()
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val scrollLayout = rememberScrollAwareGlassLayout(
        listState = listState,
        defaultHeaderHeight = 64.dp,
        extraTopGap = 8.dp,
        bottomPadding = navBottomDp + 28.dp,
        horizontalPadding = 16.dp
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("changelog_screen")
    ) {
        LazyColumn(
            state = listState,
            contentPadding = scrollLayout.contentPadding,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .recordFrostedBackdrop(
                    backdropState = scrollLayout.backdropState,
                    scrollableState = listState,
                    contentLayerOverride = scrollLayout.contentGraphicsLayer
                )
                .testTag("changelog_list")
        ) {
            if (latestRelease != null) {
                item(key = "section_latest_release") {
                    ChangelogSectionHeader(
                        label = "LATEST RELEASE",
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                    )
                }

                item(key = "release_${latestRelease.version}") {
                    ChangelogVersionCard(
                        entry = latestRelease,
                        isDark = isDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .testTag("changelog_current_release_card")
                    )
                }
            }

            if (pastReleases.isNotEmpty()) {
                item(key = "section_version_history") {
                    ChangelogSectionHeader(
                        label = "VERSION HISTORY",
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(top = 10.dp)
                    )
                }

                items(
                    items = pastReleases,
                    key = { entry -> "release_${entry.version}" }
                ) { release ->
                    ChangelogVersionCard(
                        entry = release,
                        isDark = isDark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .testTag("changelog_history_card_${release.version}")
                    )
                }
            }
        }

        // Frozen Liquid Glass Top Header
        ScrollAwareFixedHeader(
            layoutState = scrollLayout,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                        .testTag("changelog_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.brandTitleColor
                    )
                }
                Text(
                    text = "What's New",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.brandTitleColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ChangelogSectionHeader(
    label: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun ChangelogVersionCard(
    entry: VersionReleaseEntry,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val primary = colorScheme.primary
    val cardShape = RoundedCornerShape(20.dp)

    val cardBackground = if (isDark) {
        colorScheme.surfaceContainerLowest.copy(alpha = 0.88f)
    } else {
        colorScheme.surfaceContainerLowest.copy(alpha = 0.94f)
    }

    val borderBrush = if (entry.isCurrent) {
        Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = if (isDark) 0.40f else 0.32f),
                primary.copy(alpha = if (isDark) 0.16f else 0.12f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.90f),
                colorScheme.outlineVariant.copy(alpha = if (isDark) 0.40f else 0.65f)
            )
        )
    }

    val cardTintOverlay = if (entry.isCurrent) {
        Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = if (isDark) 0.08f else 0.05f),
                Color.Transparent
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color.Transparent
            )
        )
    }

    Column(
        modifier = modifier
            .tvFocusHighlight(shape = cardShape, scaleOnFocus = 1.02f, addFocusable = true)
            .shadow(
                elevation = if (entry.isCurrent) 8.dp else 4.dp,
                shape = cardShape,
                ambientColor = primary.copy(alpha = if (entry.isCurrent) 0.18f else 0.07f),
                spotColor = primary.copy(alpha = if (entry.isCurrent) 0.22f else 0.09f)
            )
            .clip(cardShape)
            .background(cardBackground)
            .background(cardTintOverlay)
            .border(
                width = 1.dp,
                brush = borderBrush,
                shape = cardShape
            )
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        // Top row: Version pill badge + optional "Current" pill + right-aligned release date
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colorScheme.primaryContainer)
                    .padding(horizontal = 11.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "v${entry.version}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            if (entry.isCurrent) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(primary.copy(alpha = if (isDark) 0.20f else 0.12f))
                        .border(
                            width = 1.dp,
                            color = primary.copy(alpha = 0.32f),
                            shape = CircleShape
                        )
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                        .testTag("changelog_current_pill")
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(primary)
                    )
                    Text(
                        text = "Current",
                        style = MaterialTheme.typography.labelSmall,
                        color = primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = entry.releaseDate,
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Bold release headline
        Text(
            text = entry.headline,
            style = MaterialTheme.typography.titleMedium,
            color = colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            lineHeight = 22.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Categorized highlights with high-contrast Emerald Green for Fixed & 5.dp dots
        if (entry.categorizedSections.isNotEmpty()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                entry.categorizedSections.forEach { section ->
                    val categoryAccent = releaseCategoryAccentColor(section.category)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (section.category.label.isNotEmpty()) {
                            Text(
                                text = section.category.label,
                                color = categoryAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                maxLines = 1
                            )
                        }
                        section.items.forEach { bullet ->
                            DynamicChangelogBulletRow(
                                bullet = bullet,
                                dotColor = categoryAccent,
                                baseFontSp = 13f,
                                totalBulletCount = entry.highlights.size,
                                overrideFontSize = 13.sp,
                                overrideLineHeight = 18.5.sp
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                entry.highlights.forEach { highlight ->
                    val inferredColor = when {
                        highlight.startsWith("Fixed", ignoreCase = true) ||
                            highlight.contains("Threshold", ignoreCase = true) ||
                            highlight.contains("Fix", ignoreCase = true) ->
                            releaseCategoryAccentColor(ReleaseChangeCategory.FIXED)
                        highlight.startsWith("Improved", ignoreCase = true) ||
                            highlight.startsWith("Polished", ignoreCase = true) ||
                            highlight.startsWith("Faster", ignoreCase = true) ||
                            highlight.startsWith("Smoother", ignoreCase = true) ->
                            releaseCategoryAccentColor(ReleaseChangeCategory.IMPROVED)
                        else -> primary
                    }
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.5.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(inferredColor)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = highlight,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
