package app.subboost.tv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.subboost.tv.R
import app.subboost.tv.audio.SubwooferSettings
import app.subboost.tv.audio.SubwooferToneGenerator
import app.subboost.tv.ui.components.FrequencyCurveCanvas
import app.subboost.tv.ui.theme.LocalTvMetrics
import app.subboost.tv.ui.theme.SubBoostPalette

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ToneTestScreen(
    settings: SubwooferSettings,
    toneMode: SubwooferToneGenerator.ToneMode,
    currentSweepHz: Int,
    onPlayFixedHz: (Int) -> Unit,
    onPlaySweep: () -> Unit,
    onStopTone: () -> Unit,
    onToggleBypass: () -> Unit
) {
    val metrics = LocalTvMetrics.current
    val testFrequencies = listOf(25, 30, 40, 50, 60, 80, 100)

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(metrics.sectionGap)
    ) {
        Column(
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SubBoostPalette.Surface, RoundedCornerShape(14.dp))
                    .border(1.dp, SubBoostPalette.BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(metrics.cardPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.tone_title),
                    color = SubBoostPalette.TextPrimary,
                    fontSize = metrics.labelSize,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.tone_subtitle),
                    color = SubBoostPalette.TextSecondary,
                    fontSize = 12.sp
                )

                val statusLabel = when (toneMode) {
                    is SubwooferToneGenerator.ToneMode.FixedHz ->
                        stringResource(R.string.tone_playing, "${toneMode.hz} Hz Sine")
                    is SubwooferToneGenerator.ToneMode.Sweep25To120 ->
                        stringResource(R.string.tone_playing, "$currentSweepHz Hz (Sweep 25–120 Hz)")
                    SubwooferToneGenerator.ToneMode.Idle ->
                        stringResource(R.string.tone_idle)
                }

                Text(
                    text = statusLabel,
                    color = if (toneMode == SubwooferToneGenerator.ToneMode.Idle) {
                        SubBoostPalette.TextMuted
                    } else {
                        SubBoostPalette.ActiveEmerald
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Fixed Frequency Buttons (2 rows)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                testFrequencies.take(4).forEach { hz ->
                    ToneButton(
                        label = "$hz Hz",
                        active = toneMode is SubwooferToneGenerator.ToneMode.FixedHz && toneMode.hz == hz,
                        onClick = { onPlayFixedHz(hz) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                testFrequencies.drop(4).forEach { hz ->
                    ToneButton(
                        label = "$hz Hz",
                        active = toneMode is SubwooferToneGenerator.ToneMode.FixedHz && toneMode.hz == hz,
                        onClick = { onPlayFixedHz(hz) },
                        modifier = Modifier.weight(1f)
                    )
                }
                ToneButton(
                    label = stringResource(R.string.tone_sweep),
                    active = toneMode is SubwooferToneGenerator.ToneMode.Sweep25To120,
                    onClick = onPlaySweep,
                    modifier = Modifier.weight(1.4f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToneButton(
                    label = stringResource(R.string.tone_stop),
                    active = false,
                    accent = SubBoostPalette.DangerRed,
                    onClick = onStopTone,
                    modifier = Modifier.weight(1f)
                )
                ToneButton(
                    label = if (settings.enabled) {
                        "DSP: ${stringResource(R.string.status_active)} (+${settings.gainDb} dB)"
                    } else {
                        "DSP: ${stringResource(R.string.status_bypass)}"
                    },
                    active = settings.enabled,
                    accent = SubBoostPalette.CyanAccent,
                    onClick = onToggleBypass,
                    modifier = Modifier.weight(1.5f)
                )
            }

            Text(
                text = stringResource(R.string.tone_safety_note),
                color = SubBoostPalette.WarningAmber,
                fontSize = 11.sp
            )
        }

        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrequencyCurveCanvas(
                settings = settings,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ToneButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = SubBoostPalette.CyanAccent
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (active) accent.copy(alpha = 0.22f) else SubBoostPalette.Surface,
            contentColor = if (active) accent else SubBoostPalette.TextPrimary,
            focusedContainerColor = SubBoostPalette.SurfaceFocused,
            focusedContentColor = Color.White
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    width = if (active) 1.5.dp else 1.dp,
                    color = if (active) accent else SubBoostPalette.BorderSubtle
                )
            ),
            focusedBorder = Border(BorderStroke(2.dp, Color.White))
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
