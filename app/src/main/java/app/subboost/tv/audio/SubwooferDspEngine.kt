package app.subboost.tv.audio

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Core DSP orchestrator attaching pure linear subwoofer Pre-EQ to active Android audio sessions.
 *
 * Architectural guarantee:
 * - MBC (Multi-Band Compressor): DISABLED
 * - Limiter: DISABLED
 * - Post-EQ: DISABLED
 * - LoudnessEnhancer / Dynamic Boost: NEVER USED
 */
class SubwooferDspEngine {

    enum class EngineBackend {
        DYNAMICS_PROCESSING_PRE_EQ,
        LEGACY_LINEAR_EQUALIZER,
        UNAVAILABLE
    }

    data class SessionAttachState(
        val sessionId: Int,
        val packageName: String?,
        val backend: EngineBackend,
        val active: Boolean,
        val errorMessage: String? = null
    )

    private sealed interface EffectHandle {
        fun apply(settings: SubwooferSettings)
        fun release()
        val backend: EngineBackend
    }

    private data object UnavailableHandle : EffectHandle {
        override val backend = EngineBackend.UNAVAILABLE
        override fun apply(settings: SubwooferSettings) = Unit
        override fun release() = Unit
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private class DynamicsProcessingHandle(
        private val dp: DynamicsProcessing
    ) : EffectHandle {
        override val backend = EngineBackend.DYNAMICS_PROCESSING_PRE_EQ

        override fun apply(settings: SubwooferSettings) {
            val clean = settings.sanitized()
            val bands = SubwooferCurveCalculator.computeBands(clean)
            val preEq = DynamicsProcessing.Eq(true, true, SubwooferCurveCalculator.BAND_COUNT)
            for (i in bands.indices) {
                val spec = bands[i]
                preEq.setBand(
                    i,
                    DynamicsProcessing.EqBand(spec.enabled, spec.cutoffHz, spec.gainDb)
                )
            }
            dp.setPreEqAllChannelsTo(preEq)
            dp.setInputGainAllChannelsTo(if (clean.enabled) clean.headroomTrimDb else 0.0f)
            dp.enabled = clean.enabled
        }

        override fun release() {
            runCatching { dp.enabled = false }
            runCatching { dp.release() }
        }
    }

    private class LegacyEqualizerHandle(
        private val eq: Equalizer
    ) : EffectHandle {
        override val backend = EngineBackend.LEGACY_LINEAR_EQUALIZER

        override fun apply(settings: SubwooferSettings) {
            val clean = settings.sanitized()
            val bandCount = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            for (band in 0 until bandCount) {
                val centerFreqHz = eq.getCenterFreq(band.toShort()) / 1000f
                val targetGainDb = if (clean.enabled) {
                    SubwooferCurveCalculator.gainAtFrequency(centerFreqHz, clean)
                } else {
                    0.0f
                }
                val millibels = (targetGainDb * 100f).roundToInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(band.toShort(), millibels)
            }
            eq.enabled = clean.enabled
        }

        override fun release() {
            runCatching { eq.enabled = false }
            runCatching { eq.release() }
        }
    }

    private val lock = Any()
    private val activeEffects = ConcurrentHashMap<Int, Pair<EffectHandle, SessionAttachState>>()
    private var currentSettings: SubwooferSettings = SubwooferSettings()

    fun updateSettings(newSettings: SubwooferSettings) {
        val clean = newSettings.sanitized()
        synchronized(lock) {
            currentSettings = clean

            if (clean.useGlobalMix && clean.enabled) {
                if (!activeEffects.containsKey(GLOBAL_SESSION_ID)) {
                    attachLocked(GLOBAL_SESSION_ID, packageName = "Global Output Mix", settings = clean)
                }
            } else {
                detachLocked(GLOBAL_SESSION_ID)
            }

            val iterator = activeEffects.entries.iterator()
            while (iterator.hasNext()) {
                val (sessionId, entry) = iterator.next()
                val (handle, state) = entry
                try {
                    handle.apply(clean)
                    activeEffects[sessionId] = handle to state.copy(active = clean.enabled, errorMessage = null)
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed updating session $sessionId, recreating handle", t)
                    handle.release()
                    iterator.remove()
                    attachLocked(sessionId, state.packageName, clean)
                }
            }
        }
    }

    fun attachSession(sessionId: Int, packageName: String? = null) {
        if (sessionId < 0) return
        synchronized(lock) {
            if (sessionId == GLOBAL_SESSION_ID && (!currentSettings.useGlobalMix || !currentSettings.enabled)) {
                return
            }
            val existing = activeEffects[sessionId]
            if (existing != null && existing.second.errorMessage == null) {
                if (packageName != null && existing.second.packageName == null) {
                    activeEffects[sessionId] = existing.first to existing.second.copy(packageName = packageName)
                }
                return
            }
            attachLocked(sessionId, packageName, currentSettings)
        }
    }

    fun detachSession(sessionId: Int) {
        synchronized(lock) {
            detachLocked(sessionId)
        }
    }

    fun reattachAll() {
        synchronized(lock) {
            val sessionsToRestore = activeEffects.entries
                .map { it.key to it.value.second.packageName }
                .toMutableList()
            if (currentSettings.useGlobalMix && currentSettings.enabled && sessionsToRestore.none { it.first == GLOBAL_SESSION_ID }) {
                sessionsToRestore.add(0, GLOBAL_SESSION_ID to "Global Output Mix")
            }

            activeEffects.values.forEach { it.first.release() }
            activeEffects.clear()

            sessionsToRestore.forEach { (id, pkg) ->
                attachLocked(id, pkg, currentSettings)
            }
        }
    }

    fun snapshotStates(): List<SessionAttachState> = synchronized(lock) {
        activeEffects.values.map { it.second }.sortedBy { it.sessionId }
    }

    fun releaseAll() {
        synchronized(lock) {
            activeEffects.values.forEach { it.first.release() }
            activeEffects.clear()
        }
    }

    private fun detachLocked(sessionId: Int) {
        activeEffects.remove(sessionId)?.first?.release()
    }

    private fun attachLocked(sessionId: Int, packageName: String?, settings: SubwooferSettings) {
        var lastError: String? = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dpResult = runCatching { createDynamicsProcessing(sessionId) }
            val dp = dpResult.getOrNull()
            if (dp != null) {
                val handle = DynamicsProcessingHandle(dp)
                return try {
                    handle.apply(settings)
                    activeEffects[sessionId] = handle to SessionAttachState(
                        sessionId = sessionId,
                        packageName = packageName,
                        backend = handle.backend,
                        active = settings.enabled
                    )
                    Unit
                } catch (t: Throwable) {
                    Log.w(TAG, "DynamicsProcessing apply failed for session $sessionId", t)
                    handle.release()
                    lastError = t.message ?: t.javaClass.simpleName
                    tryLegacyFallback(sessionId, packageName, settings, lastError)
                }
            } else {
                lastError = dpResult.exceptionOrNull()?.let { it.message ?: it.javaClass.simpleName }
            }
        }

        tryLegacyFallback(sessionId, packageName, settings, lastError)
    }

    private fun tryLegacyFallback(
        sessionId: Int,
        packageName: String?,
        settings: SubwooferSettings,
        previousError: String?
    ) {
        val eqResult = runCatching { Equalizer(EFFECT_PRIORITY, sessionId) }
        val eq = eqResult.getOrNull()
        if (eq != null) {
            val handle = LegacyEqualizerHandle(eq)
            try {
                handle.apply(settings)
                activeEffects[sessionId] = handle to SessionAttachState(
                    sessionId = sessionId,
                    packageName = packageName,
                    backend = handle.backend,
                    active = settings.enabled
                )
                return
            } catch (t: Throwable) {
                handle.release()
                val err = t.message ?: t.javaClass.simpleName
                recordUnavailable(sessionId, packageName, previousError ?: err)
            }
        } else {
            val err = eqResult.exceptionOrNull()?.let { it.message ?: it.javaClass.simpleName }
            recordUnavailable(sessionId, packageName, previousError ?: err ?: "AudioEffect unsupported")
        }
    }

    private fun recordUnavailable(sessionId: Int, packageName: String?, error: String) {
        Log.w(TAG, "AudioEffect unavailable on session $sessionId ($packageName): $error")
        activeEffects[sessionId] = UnavailableHandle to SessionAttachState(
            sessionId = sessionId,
            packageName = packageName,
            backend = EngineBackend.UNAVAILABLE,
            active = false,
            errorMessage = error
        )
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamicsProcessing(sessionId: Int): DynamicsProcessing {
        // Attempt preferred high-frequency-resolution linear Pre-EQ (MBC & Limiter explicitly OFF)
        val primaryConfig = buildPureLinearConfig(
            variant = DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            channelCount = 1
        )
        return try {
            DynamicsProcessing(EFFECT_PRIORITY, sessionId, primaryConfig)
        } catch (primaryErr: Throwable) {
            // Some OEM TV HALs require matching exact stream channelCount instead of 1-channel replication
            val probe = DynamicsProcessing(EFFECT_PRIORITY, sessionId, null)
            val detectedChannels = probe.channelCount.coerceAtLeast(1)
            probe.release()

            val matchedConfig = buildPureLinearConfig(
                variant = DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                channelCount = detectedChannels
            )
            try {
                DynamicsProcessing(EFFECT_PRIORITY, sessionId, matchedConfig)
            } catch (secondaryErr: Throwable) {
                throw primaryErr
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun buildPureLinearConfig(variant: Int, channelCount: Int): DynamicsProcessing.Config {
        return DynamicsProcessing.Config.Builder(
            variant,
            channelCount,
            true,
            SubwooferCurveCalculator.BAND_COUNT,
            false, // MBC explicitly disabled — zero dynamic compression
            0,
            false, // Post-EQ disabled
            0,
            false  // Limiter explicitly disabled — pure linear amplification
        ).build()
    }

    companion object {
        private const val TAG = "SubwooferDspEngine"
        private const val EFFECT_PRIORITY = 100
        const val GLOBAL_SESSION_ID = 0
    }
}
