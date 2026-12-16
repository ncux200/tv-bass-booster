package app.subboost.tv.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

/**
 * Generates clean 64-bit floating-point sine test tones and logarithmic sub-bass sweeps
 * so users can calibrate crossover cutoff and verify real subwoofer power output.
 *
 * Automatically exposes its AudioTrack session ID so the active DSP engine applies the exact
 * subwoofer boost curve to the test signal too.
 */
class SubwooferToneGenerator(
    private val dspEngine: SubwooferDspEngine,
    private val scope: CoroutineScope
) {

    sealed interface ToneMode {
        data object Idle : ToneMode
        data class FixedHz(val hz: Int) : ToneMode
        data object Sweep25To120 : ToneMode
    }

    private val _toneMode = MutableStateFlow<ToneMode>(ToneMode.Idle)
    val toneMode: StateFlow<ToneMode> = _toneMode.asStateFlow()

    private val _currentSweepHz = MutableStateFlow(25)
    val currentSweepHz: StateFlow<Int> = _currentSweepHz.asStateFlow()

    private var playJob: Job? = null

    fun playFixedFrequency(hz: Int) {
        val current = _toneMode.value
        if (current is ToneMode.FixedHz && current.hz == hz) {
            stop()
            return
        }
        startPlayback(ToneMode.FixedHz(hz))
    }

    fun playSweep() {
        if (_toneMode.value is ToneMode.Sweep25To120) {
            stop()
            return
        }
        startPlayback(ToneMode.Sweep25To120)
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        _toneMode.value = ToneMode.Idle
    }

    private fun startPlayback(mode: ToneMode) {
        playJob?.cancel()
        _toneMode.value = mode

        playJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 48_000
            val minBufferBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(sampleRate / 10 * 4)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(minBufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val sessionId = track.audioSessionId
            dspEngine.attachSession(sessionId, packageName = "SubBoost Calibration Tone")

            val frameCount = 1024
            val pcm = ShortArray(frameCount * 2)
            var phase = 0.0
            var elapsedSamples = 0L
            // Keep raw test amplitude at -12 dBFS (0.25) so +15 dB boost stays well below digital 0 dBFS clip
            val baseAmplitude = 0.25 * Short.MAX_VALUE
            val sweepDurationSec = 8.0
            val minHz = 25.0
            val maxHz = 120.0
            val fadeInSamples = (sampleRate * 0.05).toLong() // 50 ms click-free fade-in

            try {
                track.play()
                while (isActive) {
                    for (frame in 0 until frameCount) {
                        val freqHz = when (mode) {
                            is ToneMode.FixedHz -> mode.hz.toDouble()
                            is ToneMode.Sweep25To120 -> {
                                val t = ((elapsedSamples % (sampleRate * sweepDurationSec).toLong()).toDouble()) /
                                    (sampleRate * sweepDurationSec)
                                minHz * exp(ln(maxHz / minHz) * t)
                            }
                            ToneMode.Idle -> 40.0
                        }

                        if (frame == 0 && mode is ToneMode.Sweep25To120) {
                            _currentSweepHz.value = freqHz.toInt()
                        }

                        val fade = if (elapsedSamples < fadeInSamples) {
                            elapsedSamples.toDouble() / fadeInSamples
                        } else {
                            1.0
                        }

                        val sample = (sin(phase) * baseAmplitude * fade).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                        pcm[frame * 2] = sample
                        pcm[frame * 2 + 1] = sample

                        phase += 2.0 * PI * freqHz / sampleRate
                        if (phase >= 2.0 * PI) {
                            phase -= 2.0 * PI
                        }
                        elapsedSamples++
                    }

                    val written = track.write(pcm, 0, pcm.size)
                    if (written < 0) {
                        delay(10)
                    }
                }
            } finally {
                dspEngine.detachSession(sessionId)
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }
}
