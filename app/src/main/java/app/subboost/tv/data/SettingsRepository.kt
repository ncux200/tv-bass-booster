package app.subboost.tv.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.subboost.tv.audio.SlopeMode
import app.subboost.tv.audio.SubwooferSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.subwooferDataStore: DataStore<Preferences> by preferencesDataStore(name = "subboost_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("enabled")
        val GAIN_DB = floatPreferencesKey("gain_db")
        val CROSSOVER_HZ = intPreferencesKey("crossover_hz")
        val SLOPE_MODE = stringPreferencesKey("slope_mode")
        val SUBSONIC_HZ = intPreferencesKey("subsonic_hz")
        val HEADROOM_TRIM_DB = floatPreferencesKey("headroom_trim_db")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val USE_GLOBAL_MIX = booleanPreferencesKey("use_global_mix")
    }

    val settingsFlow: Flow<SubwooferSettings> = context.subwooferDataStore.data.map { prefs ->
        val slope = runCatching {
            SlopeMode.valueOf(prefs[Keys.SLOPE_MODE] ?: SlopeMode.BALANCED.name)
        }.getOrDefault(SlopeMode.BALANCED)

        SubwooferSettings(
            enabled = prefs[Keys.ENABLED] ?: true,
            gainDb = prefs[Keys.GAIN_DB] ?: SubwooferSettings.DEFAULT_GAIN_DB,
            crossoverHz = prefs[Keys.CROSSOVER_HZ] ?: SubwooferSettings.DEFAULT_CROSSOVER_HZ,
            slopeMode = slope,
            subsonicHz = prefs[Keys.SUBSONIC_HZ] ?: 0,
            headroomTrimDb = prefs[Keys.HEADROOM_TRIM_DB] ?: 0.0f,
            autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: true,
            useGlobalMix = prefs[Keys.USE_GLOBAL_MIX] ?: true
        ).sanitized()
    }

    suspend fun getSnapshot(): SubwooferSettings = settingsFlow.first()

    suspend fun save(settings: SubwooferSettings) {
        val clean = settings.sanitized()
        context.subwooferDataStore.edit { prefs ->
            prefs[Keys.ENABLED] = clean.enabled
            prefs[Keys.GAIN_DB] = clean.gainDb
            prefs[Keys.CROSSOVER_HZ] = clean.crossoverHz
            prefs[Keys.SLOPE_MODE] = clean.slopeMode.name
            prefs[Keys.SUBSONIC_HZ] = clean.subsonicHz
            prefs[Keys.HEADROOM_TRIM_DB] = clean.headroomTrimDb
            prefs[Keys.AUTO_START_ON_BOOT] = clean.autoStartOnBoot
            prefs[Keys.USE_GLOBAL_MIX] = clean.useGlobalMix
        }
    }
}
