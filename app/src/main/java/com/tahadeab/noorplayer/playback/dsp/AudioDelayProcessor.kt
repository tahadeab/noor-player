package com.tahadeab.noorplayer.playback.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Lightweight audio/subtitle sync offset processor for Media3.
 *
 * Positive [delayMs] delays audio by inserting a ring-buffered silence lead (audio behind video).
 * Negative [delayMs] advances audio by dropping the corresponding number of leading samples.
 * Works on 16-bit PCM and accounts for channel count, so offsets stay frame-aligned.
 */
@OptIn(UnstableApi::class)
class AudioDelayProcessor : BaseAudioProcessor() {

    @Volatile
    private var delayMs: Int = 0

    private var sampleRateHz: Int = 48000
    private var bytesPerFrame: Int = 4
    private var appliedDelayMs: Int = 0
    private var pending: ByteArray = ByteArray(0)
    private var pendingSize: Int = 0
    private var skipRemainingBytes: Long = 0L
    private var configured: Boolean = false

    fun setDelayMs(ms: Int) {
        delayMs = ms.coerceIn(-MAX_DELAY_MS, MAX_DELAY_MS)
    }

    fun currentDelayMs(): Int = delayMs

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        if (inputAudioFormat.channelCount <= 0) return AudioProcessor.AudioFormat.NOT_SET
        sampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        bytesPerFrame = 2 * inputAudioFormat.channelCount
        configured = true
        resetState()
        return inputAudioFormat
    }

    override fun onFlush() {
        resetState()
    }

    override fun onReset() {
        configured = false
        resetState()
    }

    private fun resetState() {
        appliedDelayMs = delayMs
        pending = ByteArray(0)
        pendingSize = 0
        skipRemainingBytes = if (appliedDelayMs < 0) {
            framesForMs(-appliedDelayMs) * bytesPerFrame
        } else {
            0L
        }
    }

    private fun framesForMs(ms: Int): Long =
        (ms.toLong() * sampleRateHz) / 1000L

    private fun delayBytesForMs(ms: Int): Int {
        val raw = framesForMs(ms) * bytesPerFrame
        return raw.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /** Resets the delay line when the requested offset changes between buffers. */
    private fun syncDelayIfChanged() {
        if (delayMs == appliedDelayMs) return
        appliedDelayMs = delayMs
        pending = ByteArray(0)
        pendingSize = 0
        skipRemainingBytes = if (appliedDelayMs < 0) {
            framesForMs(-appliedDelayMs) * bytesPerFrame
        } else {
            0L
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!configured) return
        val size = inputBuffer.remaining()
        if (size <= 0) return
        syncDelayIfChanged()

        val output = replaceOutputBuffer(size)
        val src = inputBuffer.duplicate()
        val inputBytes = ByteArray(size)
        src.get(inputBytes)
        inputBuffer.position(inputBuffer.limit())

        if (appliedDelayMs < 0) {
            // Advance audio: drop the next skipRemainingBytes of input.
            var drop = minOf(skipRemainingBytes, size.toLong()).toInt()
            skipRemainingBytes -= drop
            var inputOffset = drop
            val remaining = size - drop
            if (remaining < size) {
                // Zero-fill the remainder of this output chunk so output size always equals input.
                output.put(inputBytes, inputOffset, remaining)
                repeat(drop) { output.put(0) }
            } else {
                output.put(inputBytes)
            }
            output.flip()
            return
        }

        val delayBytes = delayBytesForMs(appliedDelayMs)
        if (delayBytes == 0) {
            output.put(inputBytes)
            output.flip()
            return
        }

        // Append input to the pending delay line.
        val newSize = pendingSize + size
        if (pending.size < newSize) {
            val grown = ByteArray(maxOf(newSize, pending.size * 2))
            System.arraycopy(pending, 0, grown, 0, pendingSize)
            pending = grown
        }
        System.arraycopy(inputBytes, 0, pending, pendingSize, size)
        pendingSize = newSize

        // How many real (non-silence) bytes can be emitted: everything above the delay target,
        // but never more than the current chunk.
        val emitReal = (pendingSize - delayBytes).coerceIn(0, size)
        var outOffset = 0
        if (emitReal > 0) {
            output.put(pending, 0, emitReal)
            // Drop emitted bytes from the front of the pending buffer.
            val remainingPending = pendingSize - emitReal
            System.arraycopy(pending, emitReal, pending, 0, remainingPending)
            pendingSize = remainingPending
            outOffset = emitReal
        }
        if (outOffset < size) {
            // Initial latency: zero-fill until the delay line is primed.
            val zeros = size - outOffset
            for (i in 0 until zeros) output.put(0)
        }
        output.flip()
    }

    companion object {
        const val MAX_DELAY_MS = 5000
        const val DELAY_STEP_MS = 50
    }
}
