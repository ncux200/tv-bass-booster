package app.subboost.tv.audio

/**
 * Roll-off steepness for the subwoofer low-shelf filter.
 * Higher order isolates deep sub-bass more tightly without affecting male vocals / mid-bass.
 */
enum class SlopeMode(val order: Int) {
    SMOOTH(order = 2),   // 12 dB/oct
    BALANCED(order = 3), // 18 dB/oct
    TIGHT(order = 4)     // 24 dB/oct
}

enum class SubwooferPreset(
    val gainDb: Float,
    val crossoverHz: Int,
    val slopeMode: SlopeMode,
    val subsonicHz: Int,
    val headroomTrimDb: Float
) {
    CINEMA(gainDb = 6.0f, crossoverHz = 80, slopeMode = SlopeMode.TIGHT, subsonicHz = 0, headroomTrimDb = 0.0f),
    SOUNDBAR(gainDb = 7.5f, crossoverHz = 100, slopeMode = SlopeMode.BALANCED, subsonicHz = 25, headroomTrimDb = 0.0f),
    AUX_2_1(gainDb = 6.5f, crossoverHz = 85, slopeMode = SlopeMode.BALANCED, subsonicHz = 20, headroomTrimDb = 0.0f),
    NIGHT_WARM(gainDb = 3.5f, crossoverHz = 70, slopeMode = SlopeMode.SMOOTH, subsonicHz = 25, headroomTrimDb = 0.0f),
    MAX_POWER(gainDb = 11.0f, crossoverHz = 85, slopeMode = SlopeMode.BALANCED, subsonicHz = 20, headroomTrimDb = -3.0f),
    REFERENCE(gainDb = 0.0f, crossoverHz = 80, slopeMode = SlopeMode.BALANCED, subsonicHz = 0, headroomTrimDb = 0.0f)
}

/**
 * Immutable user configuration for the pure linear subwoofer DSP pipeline.
 * Contains NO limiter, NO multi-band compressor, and NO dynamic loudness riding.
 */
data class SubwooferSettings(
    val enabled: Boolean = true,
    val gainDb: Float = 6.0f,
    val crossoverHz: Int = 80,
    val slopeMode: SlopeMode = SlopeMode.BALANCED,
    val subsonicHz: Int = 0,
    val headroomTrimDb: Float = 0.0f,
    val autoStartOnBoot: Boolean = true,
    val useGlobalMix: Boolean = true
) {
    fun sanitized(): SubwooferSettings {
        val safeGain = if (gainDb.isFinite()) gainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) else DEFAULT_GAIN_DB
        val safeCrossover = crossoverHz.coerceIn(MIN_CROSSOVER_HZ, MAX_CROSSOVER_HZ)
        val safeSubsonic = if (subsonicHz in VALID_SUBSONIC_HZ) subsonicHz else 0
        val safeHeadroom = if (headroomTrimDb.isFinite()) headroomTrimDb.coerceIn(MIN_HEADROOM_DB, 0.0f) else 0.0f
        return copy(
            gainDb = (safeGain * 2f).let { kotlin.math.round(it) / 2f },
            crossoverHz = ((safeCrossover + 2) / 5 * 5).coerceIn(MIN_CROSSOVER_HZ, MAX_CROSSOVER_HZ),
            subsonicHz = safeSubsonic,
            headroomTrimDb = (safeHeadroom * 2f).let { kotlin.math.round(it) / 2f }
        )
    }

    fun applyPreset(preset: SubwooferPreset): SubwooferSettings = copy(
        enabled = preset != SubwooferPreset.REFERENCE,
        gainDb = preset.gainDb,
        crossoverHz = preset.crossoverHz,
        slopeMode = preset.slopeMode,
        subsonicHz = preset.subsonicHz,
        headroomTrimDb = preset.headroomTrimDb
    ).sanitized()

    companion object {
        const val MIN_GAIN_DB = 0.0f
        const val MAX_GAIN_DB = 15.0f
        const val DEFAULT_GAIN_DB = 6.0f

        const val MIN_CROSSOVER_HZ = 50
        const val MAX_CROSSOVER_HZ = 150
        const val DEFAULT_CROSSOVER_HZ = 80

        const val MIN_HEADROOM_DB = -12.0f

        val VALID_SUBSONIC_HZ = listOf(0, 20, 25, 30)
    }
}
