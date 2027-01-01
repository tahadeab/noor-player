package com.tahadeab.noorplayer.playback.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure Kotlin 10-band peaking equalizer DSP used by the Media3 audio pipeline.
 *
 * Bands follow the standard ISO octave centres used by desktop equalizers
 * (31 Hz .. 16 kHz). Coefficients are computed with the RBJ peaking EQ formulas,
 * applied as a cascade of direct-form-I biquads on 16-bit PCM samples.
 */
object Biquad {

    /** Band centre frequencies in Hz (10 bands). */
    val BAND_FREQUENCIES_HZ = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    const val BAND_COUNT = 10
    const val BAND_QUALITY = 1.41

    /**
     * Returns normalised biquad coefficients `[b0, b1, b2, a1, a2]` for a peaking EQ band.
     */
    fun peakingCoefficients(
        frequencyHz: Double,
        gainDb: Double,
        sampleRateHz: Double,
        q: Double = BAND_QUALITY
    ): FloatArray {
        val fs = sampleRateHz.coerceAtLeast(8000.0)
        val f0 = frequencyHz.coerceIn(10.0, fs * 0.45)
        val a = 10.0.pow(gainDb.coerceIn(-24.0, 24.0) / 40.0)
        val w0 = 2.0 * PI * f0 / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.1))

        val a0 = 1.0 + alpha / a
        val b0 = (1.0 + alpha * a) / a0
        val b1 = (-2.0 * cosW0) / a0
        val b2 = (1.0 - alpha * a) / a0
        val a1 = (-2.0 * cosW0) / a0
        val a2 = (1.0 - alpha / a) / a0
        return floatArrayOf(b0.toFloat(), b1.toFloat(), b2.toFloat(), a1.toFloat(), a2.toFloat())
    }

    /** Magnitude response (linear) of a normalised biquad at [frequencyHz]. */
    fun magnitudeResponse(coeffs: FloatArray, frequencyHz: Double, sampleRateHz: Double): Double {
        val w = 2.0 * PI * frequencyHz / sampleRateHz
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)
        val numReal = coeffs[0] + coeffs[1] * cosW + coeffs[2] * cos2W
        val numImag = -(coeffs[1] * sinW + coeffs[2] * sin2W)
        val denReal = 1.0 + coeffs[3] * cosW + coeffs[4] * cos2W
        val denImag = -(coeffs[3] * sinW + coeffs[4] * sin2W)
        val num = kotlin.math.sqrt(numReal * numReal + numImag * numImag)
        val den = kotlin.math.sqrt(denReal * denReal + denImag * denImag)
        return if (den == 0.0) 0.0 else num / den
    }

    /** Linear preamp gain for a dB value (-12..+12 dB). */
    fun preampLinear(preampDb: Double): Float =
        10.0.pow(preampDb.coerceIn(-24.0, 24.0) / 20.0).toFloat()

    /** Soft-clipping tanh limiter on a normalised sample (-1..1) to prevent harsh digital clipping. */
    fun softClip(sample: Float): Float = tanh(sample.toDouble()).toFloat()
}

/**
 * Media3 [AudioProcessor] applying the 10-band equalizer + preamp + soft limiter to 16-bit PCM
 * mono/stereo audio.
 *
 * The processor is installed once in the player's audio sink; gain/preamp/enable updates are
 * applied lock-free on the next audio buffer so the user can drag sliders without rebuilding the
 * player. Unsupported encodings/formats are bypassed.
 */
@OptIn(UnstableApi::class)
class TenBandEqualizerProcessor : BaseAudioProcessor() {

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var gainsDb: FloatArray = FloatArray(Biquad.BAND_COUNT)

    @Volatile
    private var preampDb: Float = 0f

    private var appliedEnabled: Boolean = true
    private var appliedGains: FloatArray = FloatArray(Biquad.BAND_COUNT)
    private var appliedPreampDb: Float = 0f
    private var sampleRateHz: Int = 48000
    private var channelCount: Int = 2
    private var coefficients: Array<FloatArray> = Array(Biquad.BAND_COUNT) {
        FloatArray(5).also { it[0] = 1f }
    }
    private var filterStates: Array<FloatArray> = Array(Biquad.BAND_COUNT * 2) { FloatArray(4) }

    fun update(enabled: Boolean, gainsDb: FloatArray, preampDb: Float = 0f) {
        val normalized = FloatArray(Biquad.BAND_COUNT) { index ->
            gainsDb.getOrElse(index) { 0f }.coerceIn(-12f, 12f)
        }
        this.enabled = enabled
        this.gainsDb = normalized
        this.preampDb = preampDb.coerceIn(-12f, 12f)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        if (inputAudioFormat.channelCount !in 1..2) return AudioProcessor.AudioFormat.NOT_SET
        sampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount
        rebuildFilters()
        return inputAudioFormat
    }

    override fun onFlush() {
        filterStates = Array(Biquad.BAND_COUNT * channelCount) { FloatArray(4) }
    }

    override fun onReset() {
        appliedEnabled = true
        appliedGains = FloatArray(Biquad.BAND_COUNT)
        appliedPreampDb = 0f
    }

    private fun rebuildFilters() {
        appliedEnabled = enabled
        appliedPreampDb = preampDb
        appliedGains = gainsDb.copyOf()
        if (!appliedEnabled) {
            appliedGains = FloatArray(Biquad.BAND_COUNT)
            appliedPreampDb = 0f
        }
        coefficients = Array(Biquad.BAND_COUNT) { band ->
            val gain = appliedGains[band].toDouble()
            Biquad.peakingCoefficients(
                frequencyHz = Biquad.BAND_FREQUENCIES_HZ[band].toDouble(),
                gainDb = gain,
                sampleRateHz = sampleRateHz.toDouble()
            )
        }
        filterStates = Array(Biquad.BAND_COUNT * channelCount) { FloatArray(4) }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size <= 0) return
        val gainsChanged = enabled != appliedEnabled ||
            preampDb != appliedPreampDb ||
            !gainsDb.contentEquals(appliedGains)
        if (gainsChanged) rebuildFilters()

        val output = replaceOutputBuffer(size)
        val bypass = !appliedEnabled ||
            (appliedPreampDb == 0f && appliedGains.all { it == 0f })
        if (bypass) {
            val dup = inputBuffer.duplicate()
            output.put(dup)
            inputBuffer.position(inputBuffer.limit())
            output.flip()
            return
        }

        val preampLinear = Biquad.preampLinear(appliedPreampDb.toDouble())
        val needsProcessing = !bypass
        val source = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val target = output.order(ByteOrder.LITTLE_ENDIAN)
        val sampleCount = size / 2
        var sampleIndex = 0
        while (sampleIndex < sampleCount) {
            val channel = sampleIndex % channelCount
            var sample = source.short.toFloat()
            if (needsProcessing) {
                // Preamp before the biquad cascade.
                sample *= preampLinear
                for (band in 0 until Biquad.BAND_COUNT) {
                    val c = coefficients[band]
                    val state = filterStates[band * channelCount + channel]
                    val y = c[0] * sample + c[1] * state[0] + c[2] * state[1] -
                        c[3] * state[2] - c[4] * state[3]
                    state[1] = state[0]
                    state[0] = sample
                    state[3] = state[2]
                    state[2] = y
                    sample = y
                }
                // Soft-clipping limiter prevents harsh digital clipping after boost.
                val limited = Biquad.softClip(sample / 32768f) * 32767f
                sample = limited
            }
            target.putShort(sample.roundToInt().coerceIn(-32768, 32767).toShort())
            sampleIndex++
        }
        inputBuffer.position(inputBuffer.limit())
        target.flip()
    }
}
