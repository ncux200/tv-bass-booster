package app.subboost.tv

import app.subboost.tv.audio.SlopeMode
import app.subboost.tv.audio.SubwooferCurveCalculator
import app.subboost.tv.audio.SubwooferSettings
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SubwooferCurveCalculatorTest {

    @Test
    fun `bands are always strictly monotonic across all crossovers and subsonic combinations`() {
        for (crossover in 50..150 step 5) {
            for (subsonic in SubwooferSettings.VALID_SUBSONIC_HZ) {
                for (slope in SlopeMode.entries) {
                    val settings = SubwooferSettings(
                        enabled = true,
                        gainDb = 9.0f,
                        crossoverHz = crossover,
                        slopeMode = slope,
                        subsonicHz = subsonic
                    )
                    val bands = SubwooferCurveCalculator.computeBands(settings)

                    assertThat(bands).hasSize(SubwooferCurveCalculator.BAND_COUNT)
                    assertThat(bands.last().cutoffHz).isEqualTo(20_000f)
                    assertThat(bands.last().gainDb).isEqualTo(0.0f)

                    for (i in 0 until bands.size - 1) {
                        assertThat(bands[i].cutoffHz).isLessThan(bands[i + 1].cutoffHz)
                    }
                    bands.forEach { band ->
                        assertThat(band.gainDb.isFinite()).isTrue()
                        assertThat(band.cutoffHz.isFinite()).isTrue()
                    }
                }
            }
        }
    }

    @Test
    fun `bypass returns exact zero gain across every band`() {
        val settings = SubwooferSettings(
            enabled = false,
            gainDb = 12.0f,
            crossoverHz = 80,
            subsonicHz = 25
        )
        val bands = SubwooferCurveCalculator.computeBands(settings)

        assertThat(bands).hasSize(SubwooferCurveCalculator.BAND_COUNT)
        bands.forEach { band ->
            assertThat(band.gainDb).isEqualTo(0.0f)
        }
        assertThat(SubwooferCurveCalculator.gainAtFrequency(40f, settings)).isEqualTo(0.0f)
    }

    @Test
    fun `vocals and upper frequencies remain completely transparent at zero dB`() {
        val settings = SubwooferSettings(
            enabled = true,
            gainDb = 12.0f,
            crossoverHz = 80,
            slopeMode = SlopeMode.BALANCED,
            subsonicHz = 0
        )

        val subGain = SubwooferCurveCalculator.gainAtFrequency(35f, settings)
        val crossoverGain = SubwooferCurveCalculator.gainAtFrequency(80f, settings)
        val vocalGain = SubwooferCurveCalculator.gainAtFrequency(300f, settings)
        val trebleGain = SubwooferCurveCalculator.gainAtFrequency(4000f, settings)

        assertThat(subGain).isGreaterThan(11.5f)
        assertThat(crossoverGain).isWithin(0.1f).of(6.0f)
        assertThat(vocalGain).isEqualTo(0.0f)
        assertThat(trebleGain).isEqualTo(0.0f)
    }

    @Test
    fun `subsonic filter attenuates infrasonic frequencies while preserving passband boost`() {
        val settings = SubwooferSettings(
            enabled = true,
            gainDb = 8.0f,
            crossoverHz = 90,
            slopeMode = SlopeMode.BALANCED,
            subsonicHz = 25
        )

        val infrasonic = SubwooferCurveCalculator.gainAtFrequency(15f, settings)
        val passband = SubwooferCurveCalculator.gainAtFrequency(45f, settings)

        assertThat(infrasonic).isLessThan(0.0f)
        assertThat(passband).isGreaterThan(7.0f)
    }
}
