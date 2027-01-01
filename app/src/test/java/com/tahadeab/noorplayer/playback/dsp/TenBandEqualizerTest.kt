package com.tahadeab.noorplayer.playback.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(UnstableApi::class)
class TenBandEqualizerTest {

    @Test
    fun peakingCoefficientsBoostAtCentreFrequency() {
        val coeffs = Biquad.peakingCoefficients(1000.0, 6.0, 48000.0)
        val magnitude = Biquad.magnitudeResponse(coeffs, 1000.0, 48000.0)
        val gainDb = 20.0 * log10(magnitude)
        assertEquals(6.0, gainDb, 0.3)

        val farBelow = Biquad.magnitudeResponse(coeffs, 50.0, 48000.0)
        assertEquals(1.0, farBelow, 0.08)
    }

    @Test
    fun peakingCoefficientsCutNegativeGain() {
        val coeffs = Biquad.peakingCoefficients(125.0, -6.0, 44100.0)
        val gainDb = 20.0 * log10(Biquad.magnitudeResponse(coeffs, 125.0, 44100.0))
        assertEquals(-6.0, gainDb, 0.3)
    }

    @Test
    fun tenBandFrequenciesAreIsoOctaves() {
        assertEquals(10, Biquad.BAND_FREQUENCIES_HZ.size)
        assertEquals(10, Biquad.BAND_COUNT)
        assertEquals(31, Biquad.BAND_FREQUENCIES_HZ.first())
        assertEquals(16000, Biquad.BAND_FREQUENCIES_HZ.last())
    }

    @Test
    fun processorBypassesWhenDisabled() {
        val processor = TenBandEqualizerProcessor()
        processor.update(false, FloatArray(10) { 6f })
        val format = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT)
        assertEquals(format, processor.configure(format))
        processor.flush()
        val input = pcmSamples(shortArrayOf(100, -200, 300, -400))
        val remainingBefore = input.remaining()
        processor.queueInput(input)
        assertEquals(0, input.remaining())
        val output = processor.output
        assertEquals(remainingBefore, output.remaining())
        val out = ShortArray(4)
        output.asShortBuffer().get(out)
        assertTrue(shortArrayOf(100, -200, 300, -400).contentEquals(out))
    }

    @Test
    fun processorAppliesBoostToSineWaveAndClamps() {
        val processor = TenBandEqualizerProcessor()
        val gains = FloatArray(10).also { it[5] = 12f } // 1 kHz boost
        processor.update(true, gains)
        val format = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush()

        val frames = 1024
        val samples = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val value = (sin(2.0 * Math.PI * 1000.0 * i / 48000.0) * 1000.0).toInt().toShort()
            samples[i * 2] = value
            samples[i * 2 + 1] = value
        }
        val input = pcmSamples(samples)
        processor.queueInput(input)
        val output = processor.output
        val outSamples = ShortArray(samples.size)
        output.asShortBuffer().get(outSamples)
        assertFalse(samples.contentEquals(outSamples))
        assertTrue(outSamples.all { it >= Short.MIN_VALUE && it <= Short.MAX_VALUE })
    }

    @Test
    fun processorBypassesUnsupportedEncoding() {
        val processor = TenBandEqualizerProcessor()
        val format = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT)
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(format))
    }

    @Test
    fun preampLinearConvertsDecibelsToGain() {
        assertEquals(1.0, Biquad.preampLinear(0.0).toDouble(), 0.0001)
        assertEquals(1.9953, Biquad.preampLinear(6.0).toDouble(), 0.001)
        assertEquals(0.5012, Biquad.preampLinear(-6.0).toDouble(), 0.001)
        // Clamped to the supported ±24 dB range.
        assertEquals(Biquad.preampLinear(24.0), Biquad.preampLinear(99.0))
    }

    @Test
    fun softClipLimitsSamplesSmoothly() {
        assertEquals(0f, Biquad.softClip(0f), 0.0001f)
        assertEquals(0.7616f, Biquad.softClip(1f), 0.001f)
        assertEquals(-0.7616f, Biquad.softClip(-1f), 0.001f)
        val hot = Biquad.softClip(8f)
        assertTrue(hot > 0.9f && hot < 1f)
        val cold = Biquad.softClip(-8f)
        assertTrue(cold < -0.9f && cold > -1f)
    }

    @Test
    fun processorAppliesPreampWhenBandsAreFlat() {
        val processor = TenBandEqualizerProcessor()
        processor.update(true, FloatArray(10), preampDb = -6f)
        val format = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush()
        val input = pcmSamples(shortArrayOf(1000, 1000, -1000, -1000))
        processor.queueInput(input)
        val out = ShortArray(4)
        processor.output.asShortBuffer().get(out)
        val expected = (Biquad.softClip(1000f * Biquad.preampLinear(-6.0) / 32768f) * 32767f).roundToInt()
        assertEquals(expected.toFloat(), out[0].toFloat(), 4f)
        assertEquals(-out[0].toInt(), out[2].toInt())
        assertTrue(out[0] < 1000)
    }

    @Test
    fun processorBypassesWhenDisabledAndFlat() {
        val processor = TenBandEqualizerProcessor()
        processor.update(false, FloatArray(10), preampDb = 0f)
        val format = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush()
        val input = pcmSamples(shortArrayOf(500, -500))
        processor.queueInput(input)
        val out = ShortArray(2)
        processor.output.asShortBuffer().get(out)
        assertTrue(shortArrayOf(500, -500).contentEquals(out))
    }

    private fun pcmSamples(samples: ShortArray): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { buffer.putShort(it) }
        buffer.flip()
        return buffer
    }
}
