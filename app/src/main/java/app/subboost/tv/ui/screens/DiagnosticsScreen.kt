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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import app.subboost.tv.BuildConfig
import app.subboost.tv.R
import app.subboost.tv.audio.AudioSessionTracker
import app.subboost.tv.audio.SubwooferDspEngine
import app.subboost.tv.audio.SubwooferSettings
import app.subboost.tv.ui.theme.LocalTvMetrics
import app.subboost.tv.ui.theme.SubBoostPalette

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    settings: SubwooferSettings,
    diagnostics: AudioSessionTracker.DiagnosticsSnapshot,
    onToggleAutoStart: () -> Unit,
    onToggleGlobalMix: () -> Unit,
    onRefreshSessions: () -> Unit
) {
    val metrics = LocalTvMetrics.current
    val globalState = diagnostics.attachStates.firstOrNull { it.sessionId == SubwooferDspEngine.GLOBAL_SESSION_ID }
    val perAppCount = diagnostics.attachStates.count {
        it.sessionId != SubwooferDspEngine.GLOBAL_SESSION_ID && it.active
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(metrics.sectionGap)
    ) {
        // Left Column: Engine Status, Toggles, Refresh
        Column(
            modifier = Modifier
                .weight(0.50f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PanelCard(title = stringResource(R.string.diag_engine_title)) {
                StatusLine(
                    label = stringResource(R.string.diag_global_mix),
                    value = when {
                        !settings.useGlobalMix -> "Disabled"
                        globalState?.active == true -> "ACTIVE (${backendLabel(globalState.backend)})"
                        globalState?.errorMessage != null -> "Blocked: ${globalState.errorMessage}"
                        else -> "Standby"
                    },
                    valueColor = when {
                        globalState?.active == true -> SubBoostPalette.ActiveEmerald
                        globalState?.errorMessage != null -> SubBoostPalette.WarningAmber
                        else -> SubBoostPalette.TextSecondary
                    }
                )
                StatusLine(
                    label = stringResource(R.string.diag_per_app),
                    value = "$perAppCount attached",
                    valueColor = if (perAppCount > 0) SubBoostPalette.CyanAccent else SubBoostPalette.TextSecondary
                )
                StatusLine(
                    label = stringResource(R.string.diag_deep_hook),
                    value = stringResource(
                        if (diagnostics.dumpPermissionGranted) R.string.diag_granted else R.string.diag_not_granted
                    ),
                    valueColor = if (diagnostics.dumpPermissionGranted) {
                        SubBoostPalette.ActiveEmerald
                    } else {
                        SubBoostPalette.TextSecondary
                    }
                )
            }

            ToggleRowCard(
                title = stringResource(R.string.control_autostart),
                checked = settings.autoStartOnBoot,
                onClick = onToggleAutoStart
            )

            ToggleRowCard(
                title = stringResource(R.string.diag_global_mix),
                checked = settings.useGlobalMix,
                onClick = onToggleGlobalMix
            )

            Surface(
                onClick = onRefreshSessions,
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = SubBoostPalette.SurfaceElevated,
                    contentColor = SubBoostPalette.CyanAccent,
                    focusedContainerColor = SubBoostPalette.CyanAccent,
                    focusedContentColor = Color(0xFF04131A)
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(BorderStroke(1.dp, SubBoostPalette.CyanAccent)),
                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.diag_reattach),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }

            // Connected Outputs
            PanelCard(title = stringResource(R.string.diag_outputs_title)) {
                val outputs = diagnostics.audioPathReport.outputs
                if (outputs.isEmpty()) {
                    Text(
                        text = "Standard TV Output",
                        color = SubBoostPalette.TextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    outputs.forEach { dev ->
                        val chTag = if (dev.supportsSurroundChannels) "Multi-ch" else "2.0"
                        Text(
                            text = "• ${dev.typeLabel} — ${dev.productName} ($chTag)",
                            color = SubBoostPalette.TextPrimary,
                            fontSize = 12.sp
                        )
                    }
                }
                diagnostics.audioPathReport.hardwareSampleRateHz?.let { sr ->
                    Text(
                        text = "HAL Mixer Rate: $sr Hz",
                        color = SubBoostPalette.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Right Column: Active Background Streams + HDMI ARC & ADB Setup Guidance
        Column(
            modifier = Modifier
                .weight(0.50f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PanelCard(title = stringResource(R.string.diag_sessions_title)) {
                if (diagnostics.activeStreams.isEmpty()) {
                    Text(
                        text = stringResource(R.string.diag_no_sessions),
                        color = SubBoostPalette.TextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    diagnostics.activeStreams.forEach { stream ->
                        val stateBadge = if (stream.isPlaying) "PLAYING" else "IDLE"
                        Text(
                            text = "• ${stream.packageName} [${stream.usageLabel}] — $stateBadge",
                            color = if (stream.isPlaying) SubBoostPalette.ActiveEmerald else SubBoostPalette.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            PanelCard(
                title = stringResource(R.string.diag_arc_title),
                borderColor = SubBoostPalette.WarningAmber.copy(alpha = 0.6f)
            ) {
                Text(
                    text = stringResource(R.string.diag_arc_desc),
                    color = SubBoostPalette.TextSecondary,
                    fontSize = 12.sp
                )
            }

            if (!diagnostics.dumpPermissionGranted) {
                PanelCard(title = stringResource(R.string.diag_adb_title)) {
                    Text(
                        text = stringResource(R.string.diag_adb_desc),
                        color = SubBoostPalette.TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "adb shell pm grant ${BuildConfig.APPLICATION_ID} android.permission.DUMP",
                        color = SubBoostPalette.CyanAccent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF06090F), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelCard(
    title: String,
    borderColor: Color = SubBoostPalette.BorderSubtle,
    content: @Composable () -> Unit
) {
    val metrics = LocalTvMetrics.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SubBoostPalette.Surface, RoundedCornerShape(14.dp))
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(metrics.cardPadding),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            color = SubBoostPalette.TextPrimary,
            fontSize = metrics.labelSize,
            fontWeight = FontWeight.SemiBold
        )
        content()
    }
}

@Composable
private fun StatusLine(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = SubBoostPalette.TextSecondary, fontSize = 12.sp)
        Text(text = value, color = valueColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ToggleRowCard(
    title: String,
    checked: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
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
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

private fun backendLabel(backend: SubwooferDspEngine.EngineBackend): String = when (backend) {
    SubwooferDspEngine.EngineBackend.DYNAMICS_PROCESSING_PRE_EQ -> "DynamicsProcessing Pre-EQ"
    SubwooferDspEngine.EngineBackend.LEGACY_LINEAR_EQUALIZER -> "Linear Equalizer"
    SubwooferDspEngine.EngineBackend.UNAVAILABLE -> "Unavailable"
}
