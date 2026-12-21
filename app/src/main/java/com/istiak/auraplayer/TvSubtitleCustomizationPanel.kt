package com.istiak.auraplayer

import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val TvSubBgIceWhite = Color(0xFFF2F6FD)
private val TvSubAuraBlue = Color(0xFF2563EB)
private val TvSubTextPrimary = Color(0xFF0F172A)
private val TvSubTextSecondary = Color(0xFF475569)
private val TvSubTextMuted = Color(0xFF64748B)
private val TvSubGlassCardBg = Color.White.copy(alpha = 0.88f)
private val TvSubGlassBorder = Color.White.copy(alpha = 0.96f)
private val TvSubChipBg = Color(0xFFEFF4FC)
private val TvSubSuccessGreen = Color(0xFF059669)
private val TvSubAmber = Color(0xFFD97706)
private val TvSubDangerRed = Color(0xFFDC2626)

private enum class TvPreviewScene(val label: String) {
    CINEMA_DARK("Dark Scene"),
    DAYLIGHT_SKY("Bright Scene"),
    WARM_SUNSET("Warm Scene")
}

private data class TvSubtitlePreset(
    val id: String,
    val title: String,
    val description: String,
    val applyTo: (SubtitleStyleConfig) -> SubtitleStyleConfig,
    val matches: (SubtitleStyleConfig) -> Boolean
)

private val TvSubtitlePresets = listOf(
    TvSubtitlePreset(
        id = "standard_10ft",
        title = "Standard 10ft",
        description = "28sp • 110% • Crisp outline",
        applyTo = { base ->
            base.copy(
                fontSizeSp = 28,
                scalePercent = 110,
                isBold = true,
                textColorArgb = AndroidColor.WHITE,
                backgroundEnabled = false,
                textBackgroundEnabled = false,
                borderEnabled = true,
                borderColorArgb = AndroidColor.BLACK,
                borderStrengthPercent = 90,
                dropShadowEnabled = true,
                bottomMargin = 14
            )
        },
        matches = { c ->
            c.fontSizeSp == 28 && c.scalePercent == 110 && c.isBold &&
                c.textColorArgb == AndroidColor.WHITE && !c.backgroundEnabled &&
                c.borderEnabled && c.borderStrengthPercent == 90
        }
    ),
    TvSubtitlePreset(
        id = "large_12ft",
        title = "Large 12ft+",
        description = "32sp • 125% • Soft dark box",
        applyTo = { base ->
            base.copy(
                fontSizeSp = 32,
                scalePercent = 125,
                isBold = true,
                textColorArgb = AndroidColor.WHITE,
                backgroundEnabled = true,
                backgroundColorArgb = AndroidColor.argb(166, 15, 23, 42),
                textBackgroundEnabled = false,
                borderEnabled = true,
                borderColorArgb = AndroidColor.BLACK,
                borderStrengthPercent = 85,
                dropShadowEnabled = true,
                bottomMargin = 16
            )
        },
        matches = { c ->
            c.fontSizeSp == 32 && c.scalePercent == 125 && c.isBold &&
                c.textColorArgb == AndroidColor.WHITE && c.backgroundEnabled &&
                AndroidColor.alpha(c.backgroundColorArgb) in 155..178
        }
    ),
    TvSubtitlePreset(
        id = "high_contrast",
        title = "High Contrast",
        description = "30sp • Yellow • Solid box",
        applyTo = { base ->
            val yellow = AndroidColor.parseColor("#FACC15")
            base.copy(
                fontSizeSp = 30,
                scalePercent = 120,
                isBold = true,
                textColorArgb = yellow,
                backgroundEnabled = true,
                backgroundColorArgb = AndroidColor.argb(220, 0, 0, 0),
                textBackgroundEnabled = false,
                borderEnabled = true,
                borderColorArgb = AndroidColor.BLACK,
                borderStrengthPercent = 100,
                dropShadowEnabled = true,
                bottomMargin = 16
            )
        },
        matches = { c ->
            val yellow = AndroidColor.parseColor("#FACC15")
            c.fontSizeSp == 30 && c.scalePercent == 120 && c.textColorArgb == yellow &&
                c.backgroundEnabled && AndroidColor.alpha(c.backgroundColorArgb) >= 210
        }
    ),
    TvSubtitlePreset(
        id = "cinema_clean",
        title = "Cinema Clean",
        description = "26sp • 100% • Natural look",
        applyTo = { base ->
            base.copy(
                fontSizeSp = 26,
                scalePercent = 100,
                isBold = false,
                textColorArgb = AndroidColor.WHITE,
                backgroundEnabled = false,
                textBackgroundEnabled = false,
                borderEnabled = true,
                borderColorArgb = AndroidColor.BLACK,
                borderStrengthPercent = 80,
                dropShadowEnabled = true,
                bottomMargin = 10
            )
        },
        matches = { c ->
            c.fontSizeSp == 26 && c.scalePercent == 100 && !c.isBold &&
                c.textColorArgb == AndroidColor.WHITE && !c.backgroundEnabled &&
                c.borderEnabled && c.borderStrengthPercent == 80
        }
    )
)

private data class ContrastBadgeInfo(
    val label: String,
    val color: Color,
    val ratioText: String
)

private data class TvBoxOpacityOption(
    val label: String,
    val alpha: Int
)

private val TvBoxOpacityOptions = listOf(
    TvBoxOpacityOption("Soft", 140),
    TvBoxOpacityOption("Medium", 180),
    TvBoxOpacityOption("Solid", 224)
)

/**
 * Dedicated Android TV Subtitle Scaling & Contrast Customization Panel.
 * Tailored for 10-foot living room viewing with live dark/bright preview, quick presets,
 * WCAG-style contrast indicator, and instant persistence via `SubtitlePreferences`.
 */
@Composable
fun TvSubtitleCustomizationPanel(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val subtitlePreferences = remember(context) { SubtitlePreferences(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(SubtitleStyleConfig.Default) }
    var previewScene by remember { mutableStateOf(TvPreviewScene.CINEMA_DARK) }
    val firstPresetFocusRequester = remember { FocusRequester() }

    LaunchedEffect(subtitlePreferences) {
        config = subtitlePreferences.styleConfigFlow.first()
        delay(100L)
        runCatching { firstPresetFocusRequester.requestFocus() }
    }

    fun updateConfig(transform: (SubtitleStyleConfig) -> SubtitleStyleConfig) {
        val next = transform(config)
        config = next
        scope.launch {
            subtitlePreferences.saveStyleConfig(next)
        }
    }

    fun resetDefaults() {
        config = SubtitleStyleConfig.Default
        scope.launch {
            subtitlePreferences.resetToDefault()
        }
    }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TvSubBgIceWhite)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFDBEAFE).copy(alpha = 0.65f),
                        Color.Transparent
                    ),
                    radius = 950f
                )
            )
            .padding(start = 40.dp, end = 40.dp, top = 20.dp, bottom = 68.dp)
            .testTag("tv_subtitle_panel")
    ) {
        // Header Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .tvFocusHighlight(
                            shape = CircleShape,
                            scaleOnFocus = 1.05f,
                            borderWidth = 2.dp,
                            borderColor = TvSubAuraBlue,
                            glowElevation = 8.dp
                        )
                        .shadow(4.dp, CircleShape, ambientColor = TvSubAuraBlue.copy(alpha = 0.1f))
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.9f))
                        .border(1.dp, TvSubGlassBorder, CircleShape)
                        .clickable(role = Role.Button, onClick = onBack)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .testTag("tv_subtitles_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to TV home",
                        tint = TvSubTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Back",
                        color = TvSubTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Subtitles,
                            contentDescription = null,
                            tint = TvSubAuraBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "TV Subtitles & Contrast",
                            color = TvSubTextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        )
                    }
                    Text(
                        text = "Optimized for 10-foot viewing distances • Saves automatically",
                        color = TvSubTextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 48.dp)
                    .tvFocusHighlight(
                        shape = CircleShape,
                        scaleOnFocus = 1.05f,
                        borderWidth = 2.dp,
                        borderColor = TvSubAuraBlue,
                        glowElevation = 8.dp
                    )
                    .shadow(4.dp, CircleShape, ambientColor = TvSubAuraBlue.copy(alpha = 0.08f))
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f))
                    .border(1.dp, TvSubGlassBorder, CircleShape)
                    .clickable(role = Role.Button, onClick = { resetDefaults() })
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("tv_subtitles_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Reset subtitle settings to default",
                    tint = TvSubAuraBlue,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "Reset Default",
                    color = TvSubTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Main Two-Column Widescreen Body
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            // Left Column: Live 10-Foot Preview Stage + Readout Strip + Quick Presets
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1.06f)
                    .fillMaxHeight()
            ) {
                TvSubtitlePreviewStage(
                    config = config,
                    scene = previewScene,
                    onSelectScene = { previewScene = it },
                    modifier = Modifier.fillMaxWidth()
                )

                TvSubtitleMetricsRow(
                    config = config,
                    scene = previewScene,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "10-Foot Viewing Presets",
                        color = TvSubTextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val presetRows = remember { TvSubtitlePresets.chunked(2) }
                    presetRows.forEachIndexed { rowIndex, rowItems ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowItems.forEachIndexed { colIndex, preset ->
                                val isSelected = preset.matches(config)
                                val focusModifier = if (rowIndex == 0 && colIndex == 0) {
                                    Modifier.focusRequester(firstPresetFocusRequester)
                                } else {
                                    Modifier
                                }
                                TvSubtitlePresetCard(
                                    preset = preset,
                                    isSelected = isSelected,
                                    onClick = { updateConfig(preset.applyTo) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(focusModifier)
                                )
                            }
                        }
                    }
                }
            }

            // Right Column: Scrollable D-Pad Controls
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("tv_subtitles_controls_list")
            ) {
                // Card 1: Scaling & Typography
                item(key = "scaling_card") {
                    TvGlassSectionCard(
                        title = "Scaling & Typography",
                        icon = Icons.Rounded.TextFields
                    ) {
                        TvStepperControlRow(
                            label = "Font Size",
                            valueText = "${config.fontSizeSp} sp",
                            canDecrease = config.fontSizeSp > 12,
                            canIncrease = config.fontSizeSp < 48,
                            onDecrease = {
                                updateConfig { it.copy(fontSizeSp = (it.fontSizeSp - 2).coerceIn(12, 48)) }
                            },
                            onIncrease = {
                                updateConfig { it.copy(fontSizeSp = (it.fontSizeSp + 2).coerceIn(12, 48)) }
                            },
                            testTagPrefix = "tv_sub_font_size"
                        )

                        TvStepperControlRow(
                            label = "Viewing Scale",
                            valueText = "${config.scalePercent}%",
                            canDecrease = config.scalePercent > 50,
                            canIncrease = config.scalePercent < 200,
                            onDecrease = {
                                updateConfig { it.copy(scalePercent = (it.scalePercent - 10).coerceIn(50, 200)) }
                            },
                            onIncrease = {
                                updateConfig { it.copy(scalePercent = (it.scalePercent + 10).coerceIn(50, 200)) }
                            },
                            testTagPrefix = "tv_sub_scale"
                        )

                        TvStepperControlRow(
                            label = "Bottom Elevation",
                            valueText = "${config.bottomMargin}",
                            canDecrease = config.bottomMargin > 0,
                            canIncrease = config.bottomMargin < 150,
                            onDecrease = {
                                updateConfig { it.copy(bottomMargin = (it.bottomMargin - 6).coerceIn(0, 150)) }
                            },
                            onIncrease = {
                                updateConfig { it.copy(bottomMargin = (it.bottomMargin + 6).coerceIn(0, 150)) }
                            },
                            testTagPrefix = "tv_sub_margin"
                        )

                        // Bold & Alignment row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Text Weight",
                                color = TvSubTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            TvTogglePill(
                                label = if (config.isBold) "Bold On" else "Regular",
                                checked = config.isBold,
                                icon = Icons.Rounded.FormatBold,
                                onToggle = { updateConfig { it.copy(isBold = !it.isBold) } },
                                testTag = "tv_sub_bold_toggle"
                            )
                        }

                        // Font Family selector
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Font Family",
                                color = TvSubTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SubtitleFontFamilyOption.entries.forEach { family ->
                                    val selected = config.fontFamily == family
                                    val shortLabel = when (family) {
                                        SubtitleFontFamilyOption.DEFAULT -> "Default"
                                        SubtitleFontFamilyOption.SANS_SERIF -> "Sans"
                                        SubtitleFontFamilyOption.SERIF -> "Serif"
                                        SubtitleFontFamilyOption.MONOSPACE -> "Mono"
                                    }
                                    TvSelectableChip(
                                        label = shortLabel,
                                        selected = selected,
                                        onClick = { updateConfig { it.copy(fontFamily = family) } },
                                        modifier = Modifier.weight(1f),
                                        testTag = "tv_sub_font_${family.storedKey}"
                                    )
                                }
                            }
                        }

                        // Alignment selector
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Alignment",
                                color = TvSubTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val orderedAlignments = listOf(
                                    SubtitleAlignment.LEFT to Icons.AutoMirrored.Rounded.FormatAlignLeft,
                                    SubtitleAlignment.CENTER to Icons.Rounded.FormatAlignCenter,
                                    SubtitleAlignment.RIGHT to Icons.AutoMirrored.Rounded.FormatAlignRight
                                )
                                orderedAlignments.forEach { (align, icon) ->
                                    TvSelectableChip(
                                        label = align.label,
                                        icon = icon,
                                        selected = config.alignment == align,
                                        onClick = { updateConfig { it.copy(alignment = align) } },
                                        modifier = Modifier.weight(1f),
                                        testTag = "tv_sub_align_${align.storedKey}"
                                    )
                                }
                            }
                        }
                    }
                }

                // Card 2: Contrast & Legibility
                item(key = "contrast_card") {
                    TvGlassSectionCard(
                        title = "Contrast & Legibility",
                        icon = Icons.Rounded.Contrast
                    ) {
                        // Text Color swatches
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Text Color",
                                color = TvSubTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SubtitleStyleConfig.PresetTextColors.forEachIndexed { idx, argb ->
                                    TvColorSwatchButton(
                                        color = Color(argb),
                                        selected = config.textColorArgb == argb,
                                        contentDescription = "Subtitle text color ${idx + 1}",
                                        onClick = { updateConfig { it.copy(textColorArgb = argb) } },
                                        testTag = "tv_sub_text_color_$idx"
                                    )
                                }
                            }
                        }

                        // Background Contrast Box toggle & opacity/colors
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Background Contrast Box",
                                    color = TvSubTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Adds a backing scrim behind dialogue",
                                    color = TvSubTextMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                            TvTogglePill(
                                label = if (config.backgroundEnabled) "Box On" else "Off",
                                checked = config.backgroundEnabled,
                                onToggle = {
                                    updateConfig {
                                        it.copy(
                                            backgroundEnabled = !it.backgroundEnabled,
                                            textBackgroundEnabled = false
                                        )
                                    }
                                },
                                testTag = "tv_sub_box_toggle"
                            )
                        }

                        if (config.backgroundEnabled) {
                            val currentAlpha = AndroidColor.alpha(config.backgroundColorArgb)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TvBoxOpacityOptions.forEach { option ->
                                    val isClosest = TvBoxOpacityOptions.minByOrNull {
                                        kotlin.math.abs(it.alpha - currentAlpha)
                                    } == option
                                    TvSelectableChip(
                                        label = "${option.label} ${(option.alpha / 255f * 100).roundToInt()}%",
                                        selected = isClosest,
                                        onClick = {
                                            updateConfig { current ->
                                                val r = AndroidColor.red(current.backgroundColorArgb)
                                                val g = AndroidColor.green(current.backgroundColorArgb)
                                                val b = AndroidColor.blue(current.backgroundColorArgb)
                                                current.copy(
                                                    backgroundColorArgb = AndroidColor.argb(option.alpha, r, g, b)
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        testTag = "tv_sub_box_opacity_${option.label.lowercase()}"
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SubtitleStyleConfig.PresetBackgroundColors.forEachIndexed { idx, argb ->
                                    val r = AndroidColor.red(argb)
                                    val g = AndroidColor.green(argb)
                                    val b = AndroidColor.blue(argb)
                                    val curR = AndroidColor.red(config.backgroundColorArgb)
                                    val curG = AndroidColor.green(config.backgroundColorArgb)
                                    val curB = AndroidColor.blue(config.backgroundColorArgb)
                                    val isSelected = r == curR && g == curG && b == curB
                                    TvColorSwatchButton(
                                        color = Color(AndroidColor.argb(255, r, g, b)),
                                        selected = isSelected,
                                        contentDescription = "Subtitle box tint ${idx + 1}",
                                        onClick = {
                                            updateConfig { current ->
                                                val keepAlpha = AndroidColor.alpha(current.backgroundColorArgb)
                                                    .coerceIn(120, 240)
                                                current.copy(
                                                    backgroundColorArgb = AndroidColor.argb(keepAlpha, r, g, b)
                                                )
                                            }
                                        },
                                        testTag = "tv_sub_box_color_$idx"
                                    )
                                }
                            }
                        }

                        // Edge Outline toggle + strength + colors
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Edge Outline",
                                color = TvSubTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            TvTogglePill(
                                label = if (config.borderEnabled) "Outline On" else "Off",
                                checked = config.borderEnabled,
                                onToggle = { updateConfig { it.copy(borderEnabled = !it.borderEnabled) } },
                                testTag = "tv_sub_border_toggle"
                            )
                        }

                        if (config.borderEnabled) {
                            TvStepperControlRow(
                                label = "Outline Strength",
                                valueText = "${config.borderStrengthPercent}%",
                                canDecrease = config.borderStrengthPercent > 0,
                                canIncrease = config.borderStrengthPercent < 100,
                                onDecrease = {
                                    updateConfig {
                                        it.copy(borderStrengthPercent = (it.borderStrengthPercent - 10).coerceIn(0, 100))
                                    }
                                },
                                onIncrease = {
                                    updateConfig {
                                        it.copy(borderStrengthPercent = (it.borderStrengthPercent + 10).coerceIn(0, 100))
                                    }
                                },
                                testTagPrefix = "tv_sub_border_strength"
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SubtitleStyleConfig.PresetBorderColors.forEachIndexed { idx, argb ->
                                    TvColorSwatchButton(
                                        color = Color(argb),
                                        selected = config.borderColorArgb == argb,
                                        contentDescription = "Subtitle outline color ${idx + 1}",
                                        onClick = { updateConfig { it.copy(borderColorArgb = argb) } },
                                        testTag = "tv_sub_border_color_$idx"
                                    )
                                }
                            }
                        }

                        // Drop Shadow toggle
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Drop Shadow",
                                    color = TvSubTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Soft halo beneath characters for bright scenes",
                                    color = TvSubTextMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                            TvTogglePill(
                                label = if (config.dropShadowEnabled) "Shadow On" else "Off",
                                checked = config.dropShadowEnabled,
                                onToggle = {
                                    updateConfig { it.copy(dropShadowEnabled = !it.dropShadowEnabled) }
                                },
                                testTag = "tv_sub_shadow_toggle"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSubtitlePreviewStage(
    config: SubtitleStyleConfig,
    scene: TvPreviewScene,
    onSelectScene: (TvPreviewScene) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val stageShape = RoundedCornerShape(22.dp)

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        // Scene selector pills above preview
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Live 10-Foot Preview",
                color = TvSubTextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TvPreviewScene.entries.forEach { option ->
                    val selected = scene == option
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 34.dp)
                            .tvFocusHighlight(
                                shape = CircleShape,
                                scaleOnFocus = 1.06f,
                                borderWidth = 2.dp,
                                borderColor = TvSubAuraBlue,
                                glowElevation = 4.dp
                            )
                            .clip(CircleShape)
                            .background(
                                if (selected) TvSubAuraBlue else Color.White.copy(alpha = 0.85f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) TvSubAuraBlue else Color(0xFFCBD5E1),
                                shape = CircleShape
                            )
                            .clickable(role = Role.Tab) { onSelectScene(option) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("tv_sub_scene_${option.name.lowercase()}")
                    ) {
                        Text(
                            text = option.label,
                            color = if (selected) Color.White else TvSubTextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 16:9 TV Frame Preview
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .shadow(
                    elevation = 12.dp,
                    shape = stageShape,
                    ambientColor = TvSubAuraBlue.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.22f)
                )
                .clip(stageShape)
                .border(1.5.dp, TvSubGlassBorder, stageShape)
                .testTag("tv_subtitle_preview_stage")
        ) {
            val previewWidth = maxWidth
            val previewHeight = maxHeight
            // Scale preview text proportionally to the 16:9 stage width relative to a 1080p TV frame (~960dp)
            val frameScaleFactor = (previewWidth.value / 760f).coerceIn(0.45f, 0.92f)
            val previewFontSize = (config.effectiveTextSizeSp * frameScaleFactor).coerceIn(10f, 44f).sp
            val previewBottomPadding = (previewHeight * (config.bottomMarginFraction * 0.72f))
                .coerceAtLeast(10.dp)

            val boxAlignment = when (config.alignment) {
                SubtitleAlignment.CENTER -> Alignment.BottomCenter
                SubtitleAlignment.LEFT -> Alignment.BottomStart
                SubtitleAlignment.RIGHT -> Alignment.BottomEnd
            }

            // Abstract Cinematic Backdrop Canvas matching selected scene
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gradientColors = when (scene) {
                    TvPreviewScene.CINEMA_DARK -> listOf(
                        Color(0xFF0B1120),
                        Color(0xFF1E293B),
                        Color(0xFF0F172A)
                    )
                    TvPreviewScene.DAYLIGHT_SKY -> listOf(
                        Color(0xFF60A5FA),
                        Color(0xFFBAE6FD),
                        Color(0xFFE2E8F0)
                    )
                    TvPreviewScene.WARM_SUNSET -> listOf(
                        Color(0xFF7C2D12),
                        Color(0xFFEA580C),
                        Color(0xFFFDE68A)
                    )
                }
                drawRect(
                    brush = Brush.verticalGradient(colors = gradientColors)
                )

                val glowColor = when (scene) {
                    TvPreviewScene.CINEMA_DARK -> Color(0xFF3B82F6).copy(alpha = 0.22f)
                    TvPreviewScene.DAYLIGHT_SKY -> Color.White.copy(alpha = 0.55f)
                    TvPreviewScene.WARM_SUNSET -> Color(0xFFFEF08A).copy(alpha = 0.45f)
                }
                drawCircle(
                    color = glowColor,
                    radius = size.minDimension * 0.52f,
                    center = Offset(size.width * 0.72f, size.height * 0.34f)
                )
                drawCircle(
                    color = glowColor.copy(alpha = glowColor.alpha * 0.6f),
                    radius = size.minDimension * 0.34f,
                    center = Offset(size.width * 0.24f, size.height * 0.62f)
                )

                // Subtle cinema bottom horizon darkening for realistic contrast perception
                if (scene == TvPreviewScene.CINEMA_DARK) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                            startY = size.height * 0.45f,
                            endY = size.height
                        )
                    )
                }
            }

            // Distance reference badge in top-left corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "16:9 TV • 10 ft view",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Live Dual-Pass Subtitle Sample (matches SubtitleOverlay.kt)
            val sampleText = "Across the quiet valley,\nwe finally reached the horizon."
            val fontWeight = if (config.isBold) FontWeight.Bold else FontWeight.Medium
            val fontFamily = config.fontFamily.toComposeFontFamily()
            val textAlign = config.alignment.toTextAlign()
            val textColor = Color(config.textColorArgb)
            val borderColor = Color(config.borderColorArgb)
            val borderAlpha = (config.borderStrengthPercent.coerceIn(0, 100) / 100f)
            val strokeWidthPx = with(density) {
                val baseDp = 2.0.dp * frameScaleFactor
                (baseDp.toPx() * (0.4f + 0.8f * borderAlpha)).coerceIn(0.8f, 7f)
            }
            val textShadow = if (config.dropShadowEnabled) {
                Shadow(
                    color = Color.Black.copy(alpha = 0.92f),
                    offset = Offset(0f, 2.5f),
                    blurRadius = 5f
                )
            } else {
                null
            }
            val bgColor = if (config.backgroundEnabled) {
                Color(config.backgroundColorArgb)
            } else {
                Color.Transparent
            }

            Box(
                contentAlignment = boxAlignment,
                modifier = Modifier
                    .align(boxAlignment)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 0.dp)
                    .padding(bottom = previewBottomPadding)
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = previewWidth * 0.9f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(bgColor)
                        .padding(
                            horizontal = if (config.backgroundEnabled) 12.dp else 4.dp,
                            vertical = if (config.backgroundEnabled) 5.dp else 2.dp
                        )
                ) {
                    if (config.borderEnabled && borderAlpha > 0.02f) {
                        Text(
                            text = sampleText,
                            color = borderColor.copy(alpha = borderAlpha),
                            fontSize = previewFontSize,
                            fontWeight = fontWeight,
                            fontFamily = fontFamily,
                            textAlign = textAlign,
                            lineHeight = 1.24.em,
                            style = TextStyle(
                                drawStyle = Stroke(
                                    width = strokeWidthPx,
                                    join = StrokeJoin.Round
                                )
                            )
                        )
                    }
                    Text(
                        text = sampleText,
                        color = textColor,
                        fontSize = previewFontSize,
                        fontWeight = fontWeight,
                        fontFamily = fontFamily,
                        textAlign = textAlign,
                        lineHeight = 1.24.em,
                        style = TextStyle(shadow = textShadow)
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSubtitleMetricsRow(
    config: SubtitleStyleConfig,
    scene: TvPreviewScene,
    modifier: Modifier = Modifier
) {
    val contrastInfo = remember(config, scene) {
        computeTvSubtitleContrastBadge(config, scene)
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        TvMetricBadge(
            label = "Effective",
            value = "${config.effectiveTextSizeSp.roundToInt()} sp",
            accentColor = TvSubAuraBlue,
            modifier = Modifier.weight(1f)
        )
        TvMetricBadge(
            label = "Scale",
            value = "${config.scalePercent}%",
            accentColor = TvSubAuraBlue,
            modifier = Modifier.weight(1f)
        )
        TvMetricBadge(
            label = "Contrast",
            value = contrastInfo.label,
            subValue = contrastInfo.ratioText,
            accentColor = contrastInfo.color,
            modifier = Modifier.weight(1.35f)
        )
    }
}

@Composable
private fun TvMetricBadge(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    subValue: String? = null
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(TvSubGlassCardBg)
            .border(1.dp, TvSubGlassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Text(
            text = label.uppercase(),
            color = TvSubTextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
            maxLines = 1
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                color = accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subValue.isNullOrBlank()) {
                Text(
                    text = subValue,
                    color = TvSubTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TvSubtitlePresetCard(
    preset: TvSubtitlePreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 56.dp)
            .tvFocusHighlight(
                shape = cardShape,
                scaleOnFocus = 1.04f,
                borderWidth = 2.5.dp,
                borderColor = TvSubAuraBlue,
                glowElevation = 8.dp
            )
            .shadow(
                elevation = if (isSelected) 6.dp else 3.dp,
                shape = cardShape,
                ambientColor = TvSubAuraBlue.copy(alpha = 0.1f)
            )
            .clip(cardShape)
            .background(if (isSelected) TvSubAuraBlue else TvSubGlassCardBg)
            .border(
                width = 1.dp,
                color = if (isSelected) TvSubAuraBlue else TvSubGlassBorder,
                shape = cardShape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("tv_sub_preset_${preset.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = preset.title,
                color = if (isSelected) Color.White else TvSubTextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.description,
                color = if (isSelected) Color.White.copy(alpha = 0.86f) else TvSubTextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isSelected) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Active preset",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun TvGlassSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val cardShape = RoundedCornerShape(22.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = cardShape,
                ambientColor = TvSubAuraBlue.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(cardShape)
            .background(TvSubGlassCardBg)
            .border(1.dp, TvSubGlassBorder, cardShape)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TvSubAuraBlue,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                color = TvSubTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        content()
    }
}

@Composable
private fun TvStepperControlRow(
    label: String,
    valueText: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    testTagPrefix: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            color = TvSubTextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TvStepperIconButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "Decrease $label",
                enabled = canDecrease,
                onClick = onDecrease,
                testTag = "${testTagPrefix}_dec"
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .widthIn(min = 70.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TvSubChipBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = valueText,
                    color = TvSubTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            TvStepperIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Increase $label",
                enabled = canIncrease,
                onClick = onIncrease,
                testTag = "${testTagPrefix}_inc"
            )
        }
    }
}

@Composable
private fun TvStepperIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .tvFocusHighlight(
                shape = CircleShape,
                scaleOnFocus = 1.08f,
                borderWidth = 2.dp,
                borderColor = TvSubAuraBlue,
                glowElevation = 6.dp
            )
            .clip(CircleShape)
            .background(if (enabled) Color.White else Color(0xFFE2E8F0).copy(alpha = 0.6f))
            .border(
                width = 1.dp,
                color = if (enabled) Color(0xFFCBD5E1) else Color.Transparent,
                shape = CircleShape
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) TvSubTextPrimary else TvSubTextMuted.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun TvTogglePill(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    icon: ImageVector? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .tvFocusHighlight(
                shape = CircleShape,
                scaleOnFocus = 1.05f,
                borderWidth = 2.dp,
                borderColor = TvSubAuraBlue,
                glowElevation = 6.dp
            )
            .clip(CircleShape)
            .background(if (checked) TvSubAuraBlue else TvSubChipBg)
            .border(
                width = 1.dp,
                color = if (checked) TvSubAuraBlue else Color(0xFFCBD5E1),
                shape = CircleShape
            )
            .clickable(role = Role.Switch, onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) Color.White else TvSubTextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            color = if (checked) Color.White else TvSubTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun TvSelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    testTag: String = ""
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .tvFocusHighlight(
                shape = RoundedCornerShape(14.dp),
                scaleOnFocus = 1.04f,
                borderWidth = 2.dp,
                borderColor = TvSubAuraBlue,
                glowElevation = 5.dp
            )
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) TvSubAuraBlue else TvSubChipBg)
            .border(
                width = 1.dp,
                color = if (selected) TvSubAuraBlue else Color(0xFFCBD5E1),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else TvSubTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = if (selected) Color.White else TvSubTextPrimary,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TvColorSwatchButton(
    color: Color,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    val isLightColor = color.luminance() > 0.6f
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .tvFocusHighlight(
                shape = CircleShape,
                scaleOnFocus = 1.12f,
                borderWidth = 2.5.dp,
                borderColor = TvSubAuraBlue,
                glowElevation = 6.dp
            )
            .clip(CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 2.5.dp else 1.5.dp,
                    color = if (selected) TvSubAuraBlue else Color(0xFF94A3B8).copy(alpha = 0.7f),
                    shape = CircleShape
                )
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = contentDescription,
                    tint = if (isLightColor) TvSubTextPrimary else Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

private fun computeTvSubtitleContrastBadge(
    config: SubtitleStyleConfig,
    scene: TvPreviewScene
): ContrastBadgeInfo {
    val textColor = Color(config.textColorArgb)
    val sceneBase = when (scene) {
        TvPreviewScene.CINEMA_DARK -> Color(0xFF0F172A)
        TvPreviewScene.DAYLIGHT_SKY -> Color(0xFFBAE6FD)
        TvPreviewScene.WARM_SUNSET -> Color(0xFFEA580C)
    }

    val effectiveBg = if (config.backgroundEnabled) {
        val bg = Color(config.backgroundColorArgb)
        val a = bg.alpha
        Color(
            red = bg.red * a + sceneBase.red * (1f - a),
            green = bg.green * a + sceneBase.green * (1f - a),
            blue = bg.blue * a + sceneBase.blue * (1f - a),
            alpha = 1f
        )
    } else {
        sceneBase
    }

    val baseRatio = wcagContrastRatio(textColor, effectiveBg)
    // Edge outline and drop shadow dramatically improve legibility over bright/busy footage
    val outlineBonus = if (config.borderEnabled && config.borderStrengthPercent >= 40) {
        val outlineRatio = wcagContrastRatio(textColor, Color(config.borderColorArgb))
        if (outlineRatio >= 4.5f) {
            (config.borderStrengthPercent / 100f) * 0.45f
        } else 0f
    } else 0f
    val shadowBonus = if (config.dropShadowEnabled) 0.12f else 0f
    val effectiveRatio = (baseRatio * (1f + outlineBonus + shadowBonus)).coerceAtMost(21f)
    val ratioStr = String.format(java.util.Locale.US, "%.1f:1", baseRatio)

    return when {
        effectiveRatio >= 7.0f -> ContrastBadgeInfo("AAA High", TvSubSuccessGreen, ratioStr)
        effectiveRatio >= 4.5f -> ContrastBadgeInfo("AA Clear", TvSubAuraBlue, ratioStr)
        effectiveRatio >= 3.0f -> ContrastBadgeInfo("Fair", TvSubAmber, ratioStr)
        else -> ContrastBadgeInfo("Low", TvSubDangerRed, ratioStr)
    }
}

private fun wcagContrastRatio(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return ((lighter + 0.05f) / (darker + 0.05f)).coerceIn(1f, 21f)
}
