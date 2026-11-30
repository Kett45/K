package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.DisplayScalePreset
import com.example.data.DisplayScaleResolver
import com.example.data.ScreenSizeTier
import com.example.data.UiVisibilitySettings
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import kotlin.math.roundToInt

private fun snapPercent(value: Float): Float =
    (value * 20f).roundToInt() / 20f // clean 5% steps

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisplayScaleSettingsCard(
    settings: AppSettings,
    screenWidthDp: Float,
    baseDensity: Density,
    onSelectPreset: (DisplayScalePreset) -> Unit,
    onSetCustomUiScale: (Float, Float) -> Unit,
    onSetCustomFontScale: (Float, Float) -> Unit,
    onResetToAuto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val resolved = remember(screenWidthDp, settings) {
        DisplayScaleResolver.resolve(screenWidthDp, settings)
    }

    var uiScaleDraft by remember { mutableFloatStateOf(resolved.uiScale) }
    var fontScaleDraft by remember { mutableFloatStateOf(resolved.fontScale) }

    LaunchedEffect(resolved.uiScale, resolved.fontScale) {
        uiScaleDraft = resolved.uiScale
        fontScaleDraft = resolved.fontScale
    }

    val tierLabel = when (resolved.screenTier) {
        ScreenSizeTier.NARROW_PHONE -> strings.screenTierNarrow
        ScreenSizeTier.STANDARD_PHONE -> strings.screenTierStandard
        ScreenSizeTier.LARGE_PHONE -> strings.screenTierLarge
        ScreenSizeTier.TABLET -> strings.screenTierTablet
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_display_scale_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.AspectRatio,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.displayScaleSection,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = strings.displayScaleSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Auto-detected screen info pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_screen_detected_badge")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Smartphone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.screenDetectedLabel}: $tierLabel",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${screenWidthDp.roundToInt()}dp • ${strings.autoRecommendedShort}: ${(resolved.autoUiScale * 100).roundToInt()}% / ${(resolved.autoFontScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Live Preview Card rendered at the exact draft UI + Font scale!
            LiveScalePreviewCard(
                baseDensity = baseDensity,
                previewUiScale = uiScaleDraft,
                previewFontScale = fontScaleDraft
            )

            // Quick Presets (wrapping FlowRow so nothing clips even at 155% font scale)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val presets = listOf(
                    Triple(DisplayScalePreset.AUTO, strings.presetAuto, Icons.Filled.AutoAwesome),
                    Triple(DisplayScalePreset.COMPACT, strings.presetCompact, Icons.Filled.Bolt),
                    Triple(DisplayScalePreset.COMFORTABLE, strings.presetComfortable, Icons.Filled.Tune),
                    Triple(DisplayScalePreset.LARGE, strings.presetLarge, Icons.Filled.FormatSize),
                    Triple(DisplayScalePreset.LOW_VISION, strings.presetLowVision, Icons.Filled.Visibility)
                )
                presets.forEach { (preset, label, icon) ->
                    val selected = settings.displayScalePreset == preset
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        onClick = { onSelectPreset(preset) },
                        modifier = Modifier.testTag("settings_preset_${preset.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Slider 1: UI / Space Scale (80%..130%)
            ScaleSliderBlock(
                icon = Icons.Filled.AspectRatio,
                title = strings.uiSpaceScaleLabel,
                hint = strings.uiSpaceScaleHint,
                value = uiScaleDraft,
                min = DisplayScaleResolver.MIN_UI_SCALE,
                max = DisplayScaleResolver.MAX_UI_SCALE,
                onValueChange = { uiScaleDraft = snapPercent(it) },
                onValueChangeFinished = {
                    onSetCustomUiScale(uiScaleDraft, fontScaleDraft)
                },
                onStepDelta = { delta ->
                    val next = DisplayScaleResolver.clampUiScale(snapPercent(uiScaleDraft + delta))
                    uiScaleDraft = next
                    onSetCustomUiScale(next, fontScaleDraft)
                },
                sliderTestTag = "settings_ui_scale_slider",
                minusTestTag = "settings_ui_scale_minus",
                plusTestTag = "settings_ui_scale_plus"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Slider 2: Font Size Scale (80%..155%)
            ScaleSliderBlock(
                icon = Icons.Filled.FormatSize,
                title = strings.fontSizeScaleLabel,
                hint = strings.fontSizeScaleHint,
                value = fontScaleDraft,
                min = DisplayScaleResolver.MIN_FONT_SCALE,
                max = DisplayScaleResolver.MAX_FONT_SCALE,
                onValueChange = { fontScaleDraft = snapPercent(it) },
                onValueChangeFinished = {
                    onSetCustomFontScale(fontScaleDraft, uiScaleDraft)
                },
                onStepDelta = { delta ->
                    val next = DisplayScaleResolver.clampFontScale(snapPercent(fontScaleDraft + delta))
                    fontScaleDraft = next
                    onSetCustomFontScale(next, uiScaleDraft)
                },
                sliderTestTag = "settings_font_scale_slider",
                minusTestTag = "settings_font_scale_minus",
                plusTestTag = "settings_font_scale_plus"
            )

            // Reset to Auto Button
            FilledTonalButton(
                onClick = onResetToAuto,
                enabled = settings.displayScalePreset != DisplayScalePreset.AUTO,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_reset_scale_auto_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.resetToAutoButton,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun LiveScalePreviewCard(
    baseDensity: Density,
    previewUiScale: Float,
    previewFontScale: Float
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current

    val previewDensity = remember(baseDensity, previewUiScale, previewFontScale) {
        Density(
            density = baseDensity.density * DisplayScaleResolver.clampUiScale(previewUiScale),
            fontScale = (baseDensity.fontScale * DisplayScaleResolver.clampFontScale(previewFontScale))
                .coerceIn(0.75f, 1.85f)
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_live_preview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.livePreviewTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${(previewUiScale * 100).roundToInt()}% • ${(previewFontScale * 100).roundToInt()}%",
                    fontFamily = DisplayFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Render miniature sample habit row under the preview density so user sees exact sizing
            CompositionLocalProvider(LocalDensity provides previewDensity) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(adatyColors.emeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MenuBook,
                                contentDescription = null,
                                tint = adatyColors.emeraldAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.livePreviewSampleHabit,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Alarm,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = strings.livePreviewSampleSub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = adatyColors.mixedDayBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = adatyColors.mixedDayFg,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "12",
                                    fontFamily = DisplayFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = adatyColors.mixedDayFg
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(adatyColors.emeraldAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScaleSliderBlock(
    icon: ImageVector,
    title: String,
    hint: String,
    value: Float,
    min: Float,
    max: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onStepDelta: (Float) -> Unit,
    sliderTestTag: String,
    minusTestTag: String,
    plusTestTag: String
) {
    val strings = LocalAppStrings.current
    val pct = (value * 100).roundToInt()

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "$pct%",
                    fontFamily = DisplayFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalIconButton(
                onClick = { onStepDelta(-0.05f) },
                enabled = value > min + 0.001f,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(minusTestTag)
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = strings.decreaseScaleDesc,
                    modifier = Modifier.size(18.dp)
                )
            }

            Slider(
                value = value.coerceIn(min, max),
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                valueRange = min..max,
                modifier = Modifier
                    .weight(1f)
                    .testTag(sliderTestTag)
            )

            FilledTonalIconButton(
                onClick = { onStepDelta(0.05f) },
                enabled = value < max - 0.001f,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(plusTestTag)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = strings.increaseScaleDesc,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun VisibilitySettingsCard(
    visibility: UiVisibilitySettings,
    onUpdateVisibility: ((UiVisibilitySettings) -> UiVisibilitySettings) -> Unit,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_visibility_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (visibility.allVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.visibilitySection,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!visibility.allVisible) {
                    TextButton(
                        onClick = onShowAll,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("settings_visibility_show_all_btn")
                    ) {
                        Text(
                            text = strings.visibilityShowAll,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = strings.visibilitySubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            VisibilityToggleRow(
                icon = Icons.Filled.AccessTime,
                title = strings.visTopTimelineTitle,
                description = strings.visTopTimelineDesc,
                checked = visibility.showTopTimelineBar,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showTopTimelineBar = v) } },
                testTag = "vis_toggle_top_timeline"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            VisibilityToggleRow(
                icon = Icons.Filled.Dashboard,
                title = strings.visDayHeroTitle,
                description = strings.visDayHeroDesc,
                checked = visibility.showDayHeroCard,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showDayHeroCard = v) } },
                testTag = "vis_toggle_day_hero"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            VisibilityToggleRow(
                icon = Icons.Filled.EmojiEmotions,
                title = strings.visMascotTitle,
                description = strings.visMascotDesc,
                checked = visibility.showMascotCard,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showMascotCard = v) } },
                testTag = "vis_toggle_mascot"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            VisibilityToggleRow(
                icon = Icons.Filled.LocalFireDepartment,
                title = strings.visStreaksTitle,
                description = strings.visStreaksDesc,
                checked = visibility.showStreaksAndFreezes,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showStreaksAndFreezes = v) } },
                testTag = "vis_toggle_streaks"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            VisibilityToggleRow(
                icon = Icons.Filled.Flag,
                title = strings.visGoalsTitle,
                description = strings.visGoalsDesc,
                checked = visibility.showGoalsSection,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showGoalsSection = v) } },
                testTag = "vis_toggle_goals"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            VisibilityToggleRow(
                icon = Icons.Filled.EditNote,
                title = strings.visDayNoteTitle,
                description = strings.visDayNoteDesc,
                checked = visibility.showDayNoteCard,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showDayNoteCard = v) } },
                testTag = "vis_toggle_day_note"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            VisibilityToggleRow(
                icon = Icons.Filled.GraphicEq,
                title = strings.visVoiceNotesTitle,
                description = strings.visVoiceNotesDesc,
                checked = visibility.showVoiceNotesSection,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showVoiceNotesSection = v) } },
                testTag = "vis_toggle_voice_notes"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            VisibilityToggleRow(
                icon = Icons.Filled.Mic,
                title = strings.visBottomMicTitle,
                description = strings.visBottomMicDesc,
                checked = visibility.showBottomMicButton,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showBottomMicButton = v) } },
                testTag = "vis_toggle_bottom_mic"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            VisibilityToggleRow(
                icon = Icons.Filled.Insights,
                title = strings.visMonthQuickStripTitle,
                description = strings.visMonthQuickStripDesc,
                checked = visibility.showMonthQuickStrip,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showMonthQuickStrip = v) } },
                testTag = "vis_toggle_month_quick_strip"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            VisibilityToggleRow(
                icon = Icons.Filled.AddCircleOutline,
                title = strings.visFloatingAddTitle,
                description = strings.visFloatingAddDesc,
                checked = visibility.showFloatingAddButton,
                onCheckedChange = { v -> onUpdateVisibility { it.copy(showFloatingAddButton = v) } },
                testTag = "vis_toggle_fab"
            )
        }
    }
}

@Composable
private fun VisibilityToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
