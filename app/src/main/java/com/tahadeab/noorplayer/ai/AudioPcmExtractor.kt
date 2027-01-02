package com.tahadeab.noorplayer.ai

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import java.nio.ByteBuffer

private fun MediaFormat.intOr(key: String, fallback: Int): Int =
    if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(fallback) else fallback

private fun MediaFormat.longOr(key: String, fallback: Long): Long =
    if (containsKey(key)) runCatching { getLong(key) }.getOrDefault(fallback) else fallback

/** 16 kHz mono 16-bit PCM ready for an on-device speech recognizer. */
data class ExtractedPcm(
    val samples: ShortArray,
    val sampleRate: Int = AudioPcmExtractor.TARGET_SAMPLE_RATE,
    val durationMs: Long = 0L
)

interface PcmExtractor {
    suspend fun extract(
        uri: Uri,
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): ExtractedPcm
}

/**
 * Decodes the audio track of any local media file with MediaExtractor + MediaCodec into 16 kHz
 * mono 16-bit PCM. Runs entirely off the main thread, reports progress and honours cancellation.
 */
class AudioPcmExtractor(private val context: Context) : PcmExtractor {

    override suspend fun extract(
        uri: Uri,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean
    ): ExtractedPcm = withContext(Dispatchers.Default) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var trackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    trackFormat = format
                    break
                }
            }
            if (trackIndex < 0 || trackFormat == null) {
                throw IllegalArgumentException("No audio track found in this file")
            }
            if (isCancelled()) throw CancellationException("Transcription cancelled")
            extractor.selectTrack(trackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalArgumentException("Unknown audio codec")
            var sourceSampleRate = trackFormat.intOr(MediaFormat.KEY_SAMPLE_RATE, 44100)
            var sourceChannels = trackFormat.intOr(MediaFormat.KEY_CHANNEL_COUNT, 2)
            val durationUs = trackFormat.longOr(MediaFormat.KEY_DURATION, 0L)

            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(trackFormat, null, null, 0)
            decoder.start()

            val accumulator = PcmAccumulator()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var lastPtsUs = 0L
            while (!outputDone) {
                ensureActive()
                if (isCancelled()) throw CancellationException("Transcription cancelled")
                if (!inputDone) {
                    val inputIndex = decoder.dequeueInputBuffer(10_000L)
                    if (inputIndex >= 0) {
                        val inputBuffer = decoder.getInputBuffer(inputIndex)
                        if (inputBuffer == null) {
                            decoder.queueInputBuffer(
                                inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(
                                    inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                                decoder.queueInputBuffer(inputIndex, 0, sampleSize, ptsUs, 0)
                                extractor.advance()
                                lastPtsUs = ptsUs
                                if (durationUs > 0L) {
                                    onProgress((ptsUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                }

                val outputIndex = decoder.dequeueOutputBuffer(info, 10_000L)
                when {
                    outputIndex >= 0 -> {
                        if (info.size > 0) {
                            val outBuffer = decoder.getOutputBuffer(outputIndex)
                            if (outBuffer != null) {
                                outBuffer.position(info.offset)
                                outBuffer.limit(info.offset + info.size)
                                outBuffer.order(ByteOrder.LITTLE_ENDIAN)
                                val shorts = ShortArray(info.size / 2)
                                outBuffer.asShortBuffer().get(shorts)
                                accumulator.append(shorts)
                            }
                        }
                        decoder.releaseOutputBuffer(outputIndex, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = decoder.outputFormat
                        sourceSampleRate = outFormat.intOr(MediaFormat.KEY_SAMPLE_RATE, sourceSampleRate)
                        sourceChannels = outFormat.intOr(MediaFormat.KEY_CHANNEL_COUNT, sourceChannels)
                    }
                }
            }
            runCatching { decoder.stop() }
            runCatching { decoder.release() }
            codec = null
            if (isCancelled()) throw CancellationException("Transcription cancelled")
            val mono = downmixAndResample(
                input = accumulator.toArray(),
                sourceSampleRate = sourceSampleRate,
                sourceChannels = sourceChannels,
                targetSampleRate = TARGET_SAMPLE_RATE
            )
            onProgress(1f)
            ExtractedPcm(
                samples = mono,
                sampleRate = TARGET_SAMPLE_RATE,
                durationMs = lastPtsUs / 1000L
            )
        } finally {
            codec?.let { runCatching { it.release() } }
            runCatching { extractor.release() }
        }
    }

    private class PcmAccumulator {
        private var buffer = ShortArray(64 * 1024)
        private var size = 0

        fun append(chunk: ShortArray) {
            if (chunk.isEmpty()) return
            if (size + chunk.size > buffer.size) {
                var newSize = buffer.size * 2
                while (newSize < size + chunk.size) newSize *= 2
                buffer = buffer.copyOf(newSize)
            }
            chunk.copyInto(buffer, size)
            size += chunk.size
        }

        fun toArray(): ShortArray = buffer.copyOf(size)
    }

    companion object {
        const val TARGET_SAMPLE_RATE = 16_000
        const val TARGET_CHANNELS = 1

        /**
         * Converts interleaved 16-bit PCM of any channel count/sample rate to mono 16 kHz with
         * linear interpolation. Pure function so it can be unit tested without a codec.
         */
        fun downmixAndResample(
            input: ShortArray,
            sourceSampleRate: Int,
            sourceChannels: Int,
            targetSampleRate: Int = TARGET_SAMPLE_RATE
        ): ShortArray {
            if (input.isEmpty() || sourceSampleRate <= 0 || sourceChannels <= 0 || targetSampleRate <= 0) {
                return ShortArray(0)
            }
            val frames = input.size / sourceChannels
            if (frames <= 0) return ShortArray(0)
            val outCount = ((frames.toLong() * targetSampleRate) / sourceSampleRate)
                .toInt()
                .coerceAtLeast(1)
            val out = ShortArray(outCount)
            val step = sourceSampleRate.toDouble() / targetSampleRate.toDouble()
            for (i in 0 until outCount) {
                val srcPos = i * step
                val idx0 = srcPos.toInt().coerceIn(0, frames - 1)
                val idx1 = (idx0 + 1).coerceIn(0, frames - 1)
                val frac = srcPos - idx0.toDouble()
                var sum0 = 0.0
                var sum1 = 0.0
                for (c in 0 until sourceChannels) {
                    sum0 += input[idx0 * sourceChannels + c].toDouble()
                    sum1 += input[idx1 * sourceChannels + c].toDouble()
                }
                val avg0 = sum0 / sourceChannels
                val avg1 = sum1 / sourceChannels
                val sample = avg0 + (avg1 - avg0) * frac
                out[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            return out
        }
    }
}
