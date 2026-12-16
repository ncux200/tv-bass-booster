package app.subboost.tv

import app.subboost.tv.audio.SlopeMode
import app.subboost.tv.audio.SubwooferPreset
import app.subboost.tv.audio.SubwooferSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SubwooferSettingsTest {

    @Test
    fun `sanitized clamps out of bounds and NaN inputs safely`() {
        val dirty = SubwooferSettings(
            enabled = true,
            gainDb = Float.NaN,
            crossoverHz = 999,
            slopeMode = SlopeMode.TIGHT,
            subsonicHz = 42,
            headroomTrimDb = -99f
        )

        val clean = dirty.sanitized()
        assertThat(clean.gainDb).isEqualTo(SubwooferSettings.DEFAULT_GAIN_DB)
        assertThat(clean.crossoverHz).isEqualTo(SubwooferSettings.MAX_CROSSOVER_HZ)
        assertThat(clean.subsonicHz).isEqualTo(0)
        assertThat(clean.headroomTrimDb).isEqualTo(SubwooferSettings.MIN_HEADROOM_DB)
    }

    @Test
    fun `reference preset cleanly sets bypass without losing user flags`() {
        val initial = SubwooferSettings(
            enabled = true,
            gainDb = 9.0f,
            autoStartOnBoot = false,
            useGlobalMix = true
        )
        val bypassed = initial.applyPreset(SubwooferPreset.REFERENCE)

        assertThat(bypassed.enabled).isFalse()
        assertThat(bypassed.gainDb).isEqualTo(0.0f)
        assertThat(bypassed.autoStartOnBoot).isFalse()
    }
}
