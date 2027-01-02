package com.tahadeab.noorplayer.ai

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Honest contract for an offline speech-to-text backend. No third-party speech runtime is bundled
 * in this build (keeping the APK small and fully offline); a runtime must ship as a real
 * on-device implementation of this interface. [UnavailableOnDeviceSpeechRecognizer] never
 * fabricates transcript text.
 */
interface OnDeviceSpeechRecognizer {
    val name: String
    fun isAvailable(): Boolean
    suspend fun transcribe(
        pcm: ExtractedPcm,
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): List<TranscriptSegment>
}

/** Honest default when no on-device speech runtime is bundled. */
object UnavailableOnDeviceSpeechRecognizer : OnDeviceSpeechRecognizer {
    override val name: String = "none"
    override fun isAvailable(): Boolean = false
    override suspend fun transcribe(
        pcm: ExtractedPcm,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean
    ): List<TranscriptSegment> = throw UnsupportedOperationException(
        "No on-device speech recognition runtime is bundled in this build."
    )
}

/**
 * Real audio-to-SRT pipeline: decodes local media to 16 kHz mono PCM, asks the configured
 * recognizer for timed segments, then writes SRT/VTT to Documents/NoorTranscripts. When no
 * recognizer is available it fails with an explicit message instead of inventing text.
 */
class TranscriptionPipeline(
    private val extractor: PcmExtractor,
    private val recognizer: OnDeviceSpeechRecognizer = UnavailableOnDeviceSpeechRecognizer
) {
    data class Output(
        val file: File,
        val segments: List<TranscriptSegment>,
        val durationMs: Long
    )

    suspend fun transcribe(
        context: Context,
        uri: Uri,
        baseName: String,
        format: String = "SRT",
        onStage: (TranscriptionStage) -> Unit = {},
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): Result<Output> {
        if (!recognizer.isAvailable()) {
            return Result.failure(IllegalStateException("ON_DEVICE_SPEECH_UNAVAILABLE"))
        }
        return try {
            onStage(TranscriptionStage.EXTRACTING_AUDIO)
            val pcm = extractor.extract(uri, { onProgress(it * 0.35f) }, isCancelled)
            onStage(TranscriptionStage.RECOGNIZING)
            val segments = recognizer.transcribe(pcm, { onProgress(0.35f + it * 0.60f) }, isCancelled)
            if (isCancelled()) throw kotlinx.coroutines.CancellationException("Transcription cancelled")
            onStage(TranscriptionStage.WRITING_SUBTITLE)
            val file = SrtGenerator.save(
                context = context,
                baseName = baseName,
                format = format,
                segments = segments
            )
            onProgress(1f)
            onStage(TranscriptionStage.DONE)
            Result.success(Output(file = file, segments = segments, durationMs = pcm.durationMs))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }
}

enum class TranscriptionStage { EXTRACTING_AUDIO, RECOGNIZING, WRITING_SUBTITLE, DONE }
