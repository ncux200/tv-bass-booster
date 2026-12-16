package app.subboost.tv.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.subboost.tv.SubBoostApp
import app.subboost.tv.audio.AudioSessionTracker
import app.subboost.tv.audio.SlopeMode
import app.subboost.tv.audio.SubwooferPreset
import app.subboost.tv.audio.SubwooferSettings
import app.subboost.tv.audio.SubwooferToneGenerator
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SubBoostApp

    val settings: StateFlow<SubwooferSettings> = app.currentSettings
    val diagnostics: StateFlow<AudioSessionTracker.DiagnosticsSnapshot> = app.sessionTracker.diagnostics
    val toneMode: StateFlow<SubwooferToneGenerator.ToneMode> = app.toneGenerator.toneMode
    val currentSweepHz: StateFlow<Int> = app.toneGenerator.currentSweepHz

    fun toggleEnabled() {
        update { it.copy(enabled = !it.enabled) }
    }

    fun stepGain(deltaDb: Float) {
        update {
            it.copy(
                enabled = true,
                gainDb = (it.gainDb + deltaDb).coerceIn(
                    SubwooferSettings.MIN_GAIN_DB,
                    SubwooferSettings.MAX_GAIN_DB
                )
            )
        }
    }

    fun stepCrossover(deltaHz: Int) {
        update {
            it.copy(
                crossoverHz = (it.crossoverHz + deltaHz).coerceIn(
                    SubwooferSettings.MIN_CROSSOVER_HZ,
                    SubwooferSettings.MAX_CROSSOVER_HZ
                )
            )
        }
    }

    fun cycleSlope() {
        update {
            val next = when (it.slopeMode) {
                SlopeMode.SMOOTH -> SlopeMode.BALANCED
                SlopeMode.BALANCED -> SlopeMode.TIGHT
                SlopeMode.TIGHT -> SlopeMode.SMOOTH
            }
            it.copy(slopeMode = next)
        }
    }

    fun cycleSubsonic() {
        update {
            val valid = SubwooferSettings.VALID_SUBSONIC_HZ
            val nextIndex = (valid.indexOf(it.subsonicHz) + 1) % valid.size
            it.copy(subsonicHz = valid[nextIndex])
        }
    }

    fun stepHeadroom(deltaDb: Float) {
        update {
            it.copy(
                headroomTrimDb = (it.headroomTrimDb + deltaDb).coerceIn(
                    SubwooferSettings.MIN_HEADROOM_DB,
                    0.0f
                )
            )
        }
    }

    fun applyPreset(preset: SubwooferPreset) {
        update { it.applyPreset(preset) }
    }

    fun toggleAutoStart() {
        update { it.copy(autoStartOnBoot = !it.autoStartOnBoot) }
    }

    fun toggleGlobalMix() {
        update { it.copy(useGlobalMix = !it.useGlobalMix) }
    }

    fun refreshSessions() {
        app.sessionTracker.refreshNow()
    }

    fun playFixedTone(hz: Int) {
        app.toneGenerator.playFixedFrequency(hz)
    }

    fun playSweepTone() {
        app.toneGenerator.playSweep()
    }

    fun stopTone() {
        app.toneGenerator.stop()
    }

    private fun update(transform: (SubwooferSettings) -> SubwooferSettings) {
        val next = transform(settings.value).sanitized()
        app.applySettings(next)
        viewModelScope.launch {
            app.settingsRepository.save(next)
        }
    }

    override fun onCleared() {
        app.toneGenerator.stop()
        super.onCleared()
    }
}
