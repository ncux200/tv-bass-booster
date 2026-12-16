package app.subboost.tv.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Tab
import androidx.tv.material3.TabDefaults
import androidx.tv.material3.TabRow
import androidx.tv.material3.TabRowDefaults
import androidx.tv.material3.Text
import app.subboost.tv.R
import app.subboost.tv.service.SubwooferService
import app.subboost.tv.ui.screens.AmplifierScreen
import app.subboost.tv.ui.screens.DiagnosticsScreen
import app.subboost.tv.ui.screens.ToneTestScreen
import app.subboost.tv.ui.theme.LocalTvMetrics
import app.subboost.tv.ui.theme.SubBoostPalette
import app.subboost.tv.ui.theme.SubBoostTvTheme
import app.subboost.tv.ui.theme.TvAdaptiveMetrics

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            SubwooferService.startSafely(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestOptionalNotificationPermission()
        SubwooferService.startSafely(this)

        setContent {
            SubBoostTvTheme {
                SubBoostTvAppShell()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        SubwooferService.startSafely(this, SubwooferService.ACTION_REFRESH)
    }

    private fun requestOptionalNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                runCatching {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SubBoostTvAppShell(
    viewModel: MainViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val toneMode by viewModel.toneMode.collectAsStateWithLifecycle()
    val currentSweepHz by viewModel.currentSweepHz.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { primaryFocusRequester.requestFocus() }
    }

    // Pressing BACK on secondary tabs smoothly stops test audio and returns to main amplifier view
    BackHandler(enabled = selectedTab != 0) {
        viewModel.stopTone()
        selectedTab = 0
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0E1A2B),
                        SubBoostPalette.Background
                    )
                )
            )
    ) {
        val metrics = TvAdaptiveMetrics.fromViewport(maxWidth, maxHeight)

        CompositionLocalProvider(LocalTvMetrics provides metrics) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = metrics.horizontalSafePadding,
                        vertical = metrics.verticalSafePadding
                    ),
                verticalArrangement = Arrangement.spacedBy(metrics.sectionGap)
            ) {
                // Top Studio Header & TV Tab Navigation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (settings.enabled) SubBoostPalette.CyanAccent else SubBoostPalette.TextMuted
                                )
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                color = SubBoostPalette.TextPrimary,
                                fontSize = metrics.titleSize,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.dsp_purity_badge),
                                color = SubBoostPalette.CyanAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    val tabs = listOf(
                        stringResource(R.string.tab_amplifier),
                        stringResource(R.string.tab_test_tone),
                        stringResource(R.string.tab_diagnostics)
                    )

                    TabRow(
                        selectedTabIndex = selectedTab,
                        indicator = { tabPositions, doesTabRowHaveFocus ->
                            TabRowDefaults.PillIndicator(
                                currentTabPosition = tabPositions[selectedTab],
                                activeColor = SubBoostPalette.CyanAccent,
                                inactiveColor = Color(0xFF163245),
                                doesTabRowHaveFocus = doesTabRowHaveFocus
                            )
                        },
                        separator = { Spacer(modifier = Modifier.width(8.dp)) }
                    ) {
                        tabs.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTab == index,
                                onFocus = {
                                    if (selectedTab == 1 && index != 1) {
                                        viewModel.stopTone()
                                    }
                                    selectedTab = index
                                },
                                onClick = {
                                    if (selectedTab == 1 && index != 1) {
                                        viewModel.stopTone()
                                    }
                                    selectedTab = index
                                },
                                colors = TabDefaults.pillIndicatorTabColors(
                                    contentColor = SubBoostPalette.TextSecondary,
                                    inactiveContentColor = SubBoostPalette.TextSecondary,
                                    selectedContentColor = SubBoostPalette.CyanAccent,
                                    focusedContentColor = Color(0xFF04131A),
                                    focusedSelectedContentColor = Color(0xFF04131A)
                                )
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // Active Tab Content
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when (selectedTab) {
                        0 -> AmplifierScreen(
                            settings = settings,
                            initialFocusRequester = primaryFocusRequester,
                            onToggleEnabled = viewModel::toggleEnabled,
                            onStepGain = viewModel::stepGain,
                            onStepCrossover = viewModel::stepCrossover,
                            onCycleSlope = viewModel::cycleSlope,
                            onCycleSubsonic = viewModel::cycleSubsonic,
                            onStepHeadroom = viewModel::stepHeadroom,
                            onApplyPreset = viewModel::applyPreset
                        )
                        1 -> ToneTestScreen(
                            settings = settings,
                            toneMode = toneMode,
                            currentSweepHz = currentSweepHz,
                            onPlayFixedHz = viewModel::playFixedTone,
                            onPlaySweep = viewModel::playSweepTone,
                            onStopTone = viewModel::stopTone,
                            onToggleBypass = viewModel::toggleEnabled
                        )
                        else -> DiagnosticsScreen(
                            settings = settings,
                            diagnostics = diagnostics,
                            onToggleAutoStart = viewModel::toggleAutoStart,
                            onToggleGlobalMix = viewModel::toggleGlobalMix,
                            onRefreshSessions = viewModel::refreshSessions
                        )
                    }
                }
            }
        }
    }
}
