package com.tahadeab.noorplayer.playback.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

@OptIn(UnstableApi::class)
class AudioDelayProcessorTest {

    private val format = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)
    private val bytesPerMs = 48 * 4 // 48 frames/ms * 4 bytes per stereo frame

    private fun pattern(size: Int, seed: Int): ByteArray =
        ByteArray(size) { i -> ((i * 7 + seed) % 120).toByte() }

    private fun drain(processor: AudioDelayProcessor): ByteArray {
        val out = processor.output
        val bytes = ByteArray(out.remaining())
        out.get(bytes)
        return bytes
    }

    @Test
    fun zeroDelayPassesInputThroughUnchanged() {
        val processor = AudioDelayProcessor()
        processor.setDelayMs(0)
        processor.configure(format)
        processor.flush()
        val input = pattern(1024, 1)
        processor.queueInput(ByteBuffer.wrap(input))
        assertArrayEquals(input, drain(processor))
    }

    @Test
    fun positiveDelayPrimesWithSilenceThenDelaysAudio() {
        val processor = AudioDelayProcessor()
        processor.setDelayMs(10)
        processor.configure(format)
        processor.flush()
        val delayBytes = 10 * bytesPerMs
        val first = pattern(delayBytes, 2)
        processor.queueInput(ByteBuffer.wrap(first))
        val primed = drain(processor)
        assertEquals(delayBytes, primed.size)
        assertTrue(primed.all { it == 0.toByte() })

        // Output lags input by exactly one chunk: the second chunk emits the first one.
        val second = pattern(delayBytes, 9)
        processor.queueInput(ByteBuffer.wrap(second))
        assertArrayEquals(first, drain(processor))

        processor.queueInput(ByteBuffer.wrap(first))
        assertArrayEquals(second, drain(processor))
    }

    @Test
    fun negativeDelayAdvancesAudioByDroppingLeadingBytes() {
        val processor = AudioDelayProcessor()
        processor.setDelayMs(-10)
        processor.configure(format)
        processor.flush()
        val drop = 10 * bytesPerMs
        val input = pattern(drop + 500, 3)
        processor.queueInput(ByteBuffer.wrap(input))
        val out = drain(processor)
        assertEquals(input.size, out.size)
        assertArrayEquals(input.copyOfRange(drop, input.size), out.copyOfRange(0, 500))
        assertTrue(out.copyOfRange(500, out.size).all { it == 0.toByte() })

        val next = pattern(700, 4)
        processor.queueInput(ByteBuffer.wrap(next))
        assertArrayEquals(next, drain(processor))
    }

    @Test
    fun delayIsClampedToSupportedRange() {
        val processor = AudioDelayProcessor()
        processor.setDelayMs(99_999)
        assertEquals(AudioDelayProcessor.MAX_DELAY_MS, processor.currentDelayMs())
        processor.setDelayMs(-99_999)
        assertEquals(-AudioDelayProcessor.MAX_DELAY_MS, processor.currentDelayMs())
        assertEquals(50, AudioDelayProcessor.DELAY_STEP_MS)
    }

    @Test
    fun unsupportedEncodingIsBypassed() {
        val processor = AudioDelayProcessor()
        val floatFormat = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(floatFormat))
    }
}
