package app.subboost.tv

import android.app.Application
import app.subboost.tv.audio.AudioSessionTracker
import app.subboost.tv.audio.SubwooferDspEngine
import app.subboost.tv.audio.SubwooferSettings
import app.subboost.tv.audio.SubwooferToneGenerator
import app.subboost.tv.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SubBoostApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var settingsRepository: SettingsRepository
        private set

    val dspEngine: SubwooferDspEngine by lazy { SubwooferDspEngine() }

    val sessionTracker: AudioSessionTracker by lazy {
        AudioSessionTracker(
            context = this,
            dspEngine = dspEngine,
            scope = appScope
        )
    }

    val toneGenerator: SubwooferToneGenerator by lazy {
        SubwooferToneGenerator(
            dspEngine = dspEngine,
            scope = appScope
        )
    }

    private val _currentSettings = MutableStateFlow(SubwooferSettings())
    val currentSettings: StateFlow<SubwooferSettings> = _currentSettings.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        appScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                applySettings(settings)
            }
        }
    }

    fun applySettings(settings: SubwooferSettings) {
        val clean = settings.sanitized()
        _currentSettings.value = clean
        dspEngine.updateSettings(clean)
    }
}
