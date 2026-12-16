package app.subboost.tv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import app.subboost.tv.R
import app.subboost.tv.audio.SlopeMode
import app.subboost.tv.audio.SubwooferPreset
import app.subboost.tv.audio.SubwooferSettings
import app.subboost.tv.ui.components.FrequencyCurveCanvas
import app.subboost.tv.ui.components.PresetChipCard
import app.subboost.tv.ui.components.RemoteStepperControl
import app.subboost.tv.ui.theme.LocalTvMetrics
import app.subboost.tv.ui.theme.SubBoostPalette
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AmplifierScreen(
    settings: SubwooferSettings,
    initialFocusRequester: FocusRequester,
    onToggleEnabled: () -> Unit,
    onStepGain: (Float) -> Unit,
    onStepCrossover: (Int) -> Unit,
    onCycleSlope: () -> Unit,
    onCycleSubsonic: () -> Unit,
    onStepHeadroom: (Float) -> Unit,
    onApplyPreset: (SubwooferPreset) -> Unit
) {
    val metrics = LocalTvMetrics.current

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(metrics.sectionGap)
    ) {
        // Left Column: Primary Remote Controls
        Column(
            modifier = Modifier
                .weight(0.54f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(if (metrics.isCompact) 8.dp else 11.dp)
        ) {
            // Master Power Toggle
            Surface(
                onClick = onToggleEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(initialFocusRequester),
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (settings.enabled) Color(0xFF0A2735) else SubBoostPalette.Surface,
                    contentColor = SubBoostPalette.TextPrimary,
                    focusedContainerColor = if (settings.enabled) Color(0xFF10374A) else SubBoostPalette.SurfaceFocused,
                    focusedContentColor = Color.White
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(
                        BorderStroke(
                            width = 1.5.dp,
                            color = if (settings.enabled) SubBoostPalette.CyanAccent else SubBoostPalette.BorderSubtle
                        )
                    ),
                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = metrics.cardPadding, vertical = if (metrics.isCompact) 10.dp else 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.control_master_power),
                            color = SubBoostPalette.TextPrimary,
                            fontSize = metrics.labelSize,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.control_master_power_desc),
                            color = SubBoostPalette.TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (settings.enabled) R.string.status_active else R.string.status_bypass
                            ),
                            color = if (settings.enabled) SubBoostPalette.ActiveEmerald else SubBoostPalette.TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Switch(
                            checked = settings.enabled,
                            onCheckedChange = null
                        )
                    }
                }
            }

            // Subwoofer Gain Stepper (+0.0 .. +15.0 dB)
            RemoteStepperControl(
                title = stringResource(R.string.control_sub_gain),
                subtitle = stringResource(R.string.control_sub_gain_hint),
                valueText = String.format(Locale.US, "+%.1f dB", settings.gainDb),
                accentColor = if (settings.enabled) SubBoostPalette.CyanAccent else SubBoostPalette.TextMuted,
                canDecrement = settings.gainDb > SubwooferSettings.MIN_GAIN_DB,
                canIncrement = settings.gainDb < SubwooferSettings.MAX_GAIN_DB,
                onDecrement = { onStepGain(-0.5f) },
                onIncrement = { onStepGain(+0.5f) }
            )

            // Crossover Frequency Stepper (50 .. 150 Hz)
            RemoteStepperControl(
                title = stringResource(R.string.control_crossover),
                subtitle = stringResource(R.string.control_crossover_hint),
                valueText = "${settings.crossoverHz} Hz",
                accentColor = SubBoostPalette.SkyAccent,
                canDecrement = settings.crossoverHz > SubwooferSettings.MIN_CROSSOVER_HZ,
                canIncrement = settings.crossoverHz < SubwooferSettings.MAX_CROSSOVER_HZ,
                onDecrement = { onStepCrossover(-5) },
                onIncrement = { onStepCrossover(+5) }
            )

            // Slope & Subsonic Quick Toggles Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CycleSettingCard(
                    title = stringResource(R.string.control_slope),
                    value = when (settings.slopeMode) {
                        SlopeMode.SMOOTH -> stringResource(R.string.slope_smooth)
                        SlopeMode.BALANCED -> stringResource(R.string.slope_balanced)
                        SlopeMode.TIGHT -> stringResource(R.string.slope_tight)
                    },
                    onClick = onCycleSlope,
                    modifier = Modifier.weight(1f)
                )

                CycleSettingCard(
                    title = stringResource(R.string.control_subsonic),
                    value = if (settings.subsonicHz == 0) {
                        stringResource(R.string.subsonic_off)
                    } else {
                        "${settings.subsonicHz} Hz HPF"
                    },
                    onClick = onCycleSubsonic,
                    modifier = Modifier.weight(1f)
                )
            }

            // Static Linear Headroom Trim
            RemoteStepperControl(
                title = stringResource(R.string.control_headroom),
                subtitle = stringResource(R.string.control_headroom_hint),
                valueText = String.format(Locale.US, "%.1f dB", settings.headroomTrimDb),
                accentColor = if (settings.headroomTrimDb < 0f) SubBoostPalette.WarningAmber else SubBoostPalette.TextSecondary,
                canDecrement = settings.headroomTrimDb > SubwooferSettings.MIN_HEADROOM_DB,
                canIncrement = settings.headroomTrimDb < 0.0f,
                onDecrement = { onStepHeadroom(-0.5f) },
                onIncrement = { onStepHeadroom(+0.5f) }
            )
        }

        // Right Column: Live Frequency Analyzer + System Profiles
        Column(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(if (metrics.isCompact) 10.dp else 14.dp)
        ) {
            FrequencyCurveCanvas(
                settings = settings,
                modifier = Modifier.fillMaxWidth()
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubBoostPalette.Surface.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .border(1.dp, SubBoostPalette.BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(metrics.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.presets_title),
                    color = SubBoostPalette.TextPrimary,
                    fontSize = metrics.labelSize,
                    fontWeight = FontWeight.SemiBold
                )

                val presetItems = listOf(
                    SubwooferPreset.CINEMA to stringResource(R.string.preset_cinema),
                    SubwooferPreset.SOUNDBAR to stringResource(R.string.preset_soundbar),
                    SubwooferPreset.AUX_2_1 to stringResource(R.string.preset_aux),
                    SubwooferPreset.NIGHT_WARM to stringResource(R.string.preset_night),
                    SubwooferPreset.MAX_POWER to stringResource(R.string.preset_max),
                    SubwooferPreset.REFERENCE to stringResource(R.string.preset_reference)
                )

                for (rowIdx in 0..2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (colIdx in 0..1) {
                            val (preset, label) = presetItems[rowIdx * 2 + colIdx]
                            val isSelected = isPresetActive(settings, preset)
                            val specLine = if (preset == SubwooferPreset.REFERENCE) {
                                "0.0 dB • Bypass"
                            } else {
                                String.format(Locale.US, "+%.1f dB • %d Hz", preset.gainDb, preset.crossoverHz)
                            }
                            PresetChipCard(
                                title = label,
                                specs = specLine,
                                selected = isSelected,
                                onClick = { onApplyPreset(preset) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CycleSettingCard(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = SubBoostPalette.Surface,
            contentColor = SubBoostPalette.TextPrimary,
            focusedContainerColor = SubBoostPalette.SurfaceFocused,
            focusedContentColor = Color.White
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, SubBoostPalette.BorderSubtle)),
            focusedBorder = Border(BorderStroke(2.dp, SubBoostPalette.CyanAccent))
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = SubBoostPalette.TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = value,
                color = SubBoostPalette.CyanAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

private fun isPresetActive(settings: SubwooferSettings, preset: SubwooferPreset): Boolean {
    if (preset == SubwooferPreset.REFERENCE) {
        return !settings.enabled
    }
    return settings.enabled &&
        settings.gainDb == preset.gainDb &&
        settings.crossoverHz == preset.crossoverHz &&
        settings.slopeMode == preset.slopeMode &&
        settings.subsonicHz == preset.subsonicHz &&
        settings.headroomTrimDb == preset.headroomTrimDb
}
