package app.subboost.tv.audio

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pure, deterministic, phase-coherent subwoofer frequency contour calculator.
 *
 * Maps user subwoofer parameters (Gain, Crossover Cutoff, Slope, optional Subsonic filter)
 * onto 12 strictly monotonic Pre-EQ bands for Android's DynamicsProcessing engine,
 * keeping mids and highs (> ~2.5x crossover) at exact 0.0 dB with zero dynamic compression or limiting.
 */
object SubwooferCurveCalculator {

    const val BAND_COUNT = 12
    private const val MAX_FREQ_HZ = 20_000f
    private const val MIN_CUTOFF_HZ = 16f
    private const val MIN_BAND_SPACING_HZ = 4f
    private const val SUBSONIC_ATTENUATION_DB = 14.0

    data class EqBandSpec(
        val cutoffHz: Float,
        val gainDb: Float,
        val enabled: Boolean = true
    )

    private val FLAT_DEFAULT_CUTOFFS = floatArrayOf(
        22f, 30f, 40f, 55f, 75f, 95f, 120f, 160f, 220f, 350f, 900f, MAX_FREQ_HZ
    )

    private val NO_SUBSONIC_RATIOS = floatArrayOf(
        0.25f, 0.38f, 0.52f, 0.68f, 0.85f, 1.02f, 1.22f, 1.48f, 1.85f, 2.50f, 5.50f
    )

    /**
     * Generates 12 strictly monotonic [EqBandSpec] entries tailored to the target crossover.
     */
    fun computeBands(rawSettings: SubwooferSettings): List<EqBandSpec> {
        val settings = rawSettings.sanitized()
        if (!settings.enabled || (settings.gainDb <= 0.001f && settings.subsonicHz == 0)) {
            return FLAT_DEFAULT_CUTOFFS.map { cutoff ->
                EqBandSpec(cutoffHz = cutoff, gainDb = 0.0f, enabled = true)
            }
        }

        val cutoffs = computeMonotonicCutoffs(
            crossoverHz = settings.crossoverHz.toFloat(),
            subsonicHz = settings.subsonicHz.toFloat()
        )

        return List(BAND_COUNT) { index ->
            val cutoff = cutoffs[index]
            if (index == BAND_COUNT - 1) {
                // Top anchor band covering upper mids & treble stays strictly bit-transparent (0.0 dB)
                EqBandSpec(cutoffHz = MAX_FREQ_HZ, gainDb = 0.0f, enabled = true)
            } else {
                val centerFreq = if (index == 0) {
                    cutoff * 0.72f
                } else {
                    sqrt(cutoffs[index - 1] * cutoff)
                }
                val gain = gainAtFrequency(centerFreq, settings)
                EqBandSpec(cutoffHz = cutoff, gainDb = gain, enabled = true)
            }
        }
    }

    /**
     * Evaluates the continuous linear subwoofer transfer curve at [freqHz] in decibels.
     */
    fun gainAtFrequency(freqHz: Float, rawSettings: SubwooferSettings): Float {
        val settings = rawSettings.sanitized()
        if (!settings.enabled || freqHz <= 0f || !freqHz.isFinite()) {
            return 0.0f
        }

        val fc = settings.crossoverHz.toDouble()
        val f = freqHz.toDouble()
        val exponent = 2 * settings.slopeMode.order

        // Smooth Butterworth-style low-shelf boost centered beneath crossoverHz
        val lowPassResponse = 1.0 / (1.0 + (f / fc).pow(exponent))
        var totalGain = settings.gainDb.toDouble() * lowPassResponse

        // Optional static subsonic rumble roll-off below subsonicHz (e.g. 20 / 25 / 30 Hz)
        if (settings.subsonicHz > 0) {
            val fs = settings.subsonicHz.toDouble()
            val subCut = 1.0 / (1.0 + (f / fs).pow(6))
            totalGain -= SUBSONIC_ATTENUATION_DB * subCut
        }

        // Snap negligible residual ripple above the crossover region cleanly to 0.0 dB
        if (f >= fc * 2.5 && abs(totalGain) < 0.15) {
            return 0.0f
        }

        return totalGain.toFloat().coerceIn(-15.0f, 15.0f)
    }

    /**
     * Computes 12 strictly ascending cutoff frequencies covering the sub-bass transition densely.
     */
    private fun computeMonotonicCutoffs(crossoverHz: Float, subsonicHz: Float): FloatArray {
        val cutoffs = FloatArray(BAND_COUNT)

        if (subsonicHz <= 0f) {
            for (i in 0 until BAND_COUNT - 1) {
                val raw = crossoverHz * NO_SUBSONIC_RATIOS[i]
                cutoffs[i] = if (i == 0) {
                    max(MIN_CUTOFF_HZ, raw)
                } else {
                    max(cutoffs[i - 1] + MIN_BAND_SPACING_HZ, raw)
                }
            }
        } else {
            // Anchor first 2 bands squarely around the subsonic filter edge, then distribute across crossover
            cutoffs[0] = max(MIN_CUTOFF_HZ, subsonicHz * 0.80f)
            cutoffs[1] = max(cutoffs[0] + MIN_BAND_SPACING_HZ, subsonicHz * 1.08f)

            val middleRatios = floatArrayOf(
                0.48f, 0.64f, 0.80f, 0.96f, 1.14f, 1.38f, 1.72f, 2.35f, 5.20f
            )
            for (j in middleRatios.indices) {
                val idx = j + 2
                val raw = crossoverHz * middleRatios[j]
                cutoffs[idx] = max(cutoffs[idx - 1] + MIN_BAND_SPACING_HZ, raw)
            }
        }

        cutoffs[BAND_COUNT - 1] = MAX_FREQ_HZ
        // Guard against any edge overlap right before MAX_FREQ_HZ
        for (i in BAND_COUNT - 2 downTo 0) {
            if (cutoffs[i] >= cutoffs[i + 1]) {
                cutoffs[i] = cutoffs[i + 1] - MIN_BAND_SPACING_HZ
            }
        }
        return cutoffs
    }
}
