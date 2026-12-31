package com.tahadeab.noorplayer.ai

import java.io.File
import java.security.MessageDigest

/** Capabilities an optional on-device AI runtime could provide. All are local; nothing is uploaded. */
enum class AiCapability { TRANSLATE_SUBTITLES, SUMMARIZE_TRANSCRIPT, EXPLAIN_SELECTION }

data class LocalModelInfo(
    val id: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val capabilities: Set<AiCapability> = emptySet(),
    val bundled: Boolean = false
)

sealed interface AiAvailability {
    data object Available : AiAvailability
    data class Unavailable(val reason: String) : AiAvailability
}

/**
 * Contract for an on-device AI backend. No implementation ships with the app today: the core
 * player stays fully offline and no model is downloaded automatically. A real implementation must
 * run entirely on-device with a user-imported model and never send content over the network.
 */
interface OnDeviceAiRuntime {
    fun availability(): AiAvailability
    fun loadedModels(): List<LocalModelInfo>
    suspend fun translate(text: String, targetLanguage: String): Result<String>
    suspend fun summarize(text: String): Result<String>
}

/** Honest default when no real on-device runtime is bundled. */
object UnavailableAiRuntime : OnDeviceAiRuntime {
    override fun availability(): AiAvailability =
        AiAvailability.Unavailable("No on-device AI runtime is bundled in this build.")

    override fun loadedModels(): List<LocalModelInfo> = emptyList()

    override suspend fun translate(text: String, targetLanguage: String): Result<String> =
        Result.failure(IllegalStateException("On-device AI runtime unavailable"))

    override suspend fun summarize(text: String): Result<String> =
        Result.failure(IllegalStateException("On-device AI runtime unavailable"))
}

/**
 * Manages user-imported model files inside app-private storage. Import validates size limits and
 * hashes the file; it never downloads anything and never leaves the device.
 */
class AiModelManager(private val modelsDir: File) {
    fun listModels(): List<LocalModelInfo> {
        if (!modelsDir.isDirectory) return emptyList()
        return modelsDir.listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.sortedBy { it.name }
            ?.map { file ->
                LocalModelInfo(
                    id = file.name,
                    displayName = file.nameWithoutExtension,
                    fileName = file.name,
                    sizeBytes = file.length(),
                    sha256 = sha256Of(file)
                )
            } ?: emptyList()
    }

    /** Copies [source] into app storage only if its extension is allowed and it fits [maxBytes]. */
    fun importModel(source: File, maxBytes: Long = MAX_MODEL_BYTES): Result<LocalModelInfo> {
        val name = source.name
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext !in ALLOWED_EXTENSIONS) {
            return Result.failure(IllegalArgumentException("Unsupported model file type: .$ext"))
        }
        if (!source.isFile) return Result.failure(IllegalArgumentException("Model file not found"))
        if (source.length() <= 0L) return Result.failure(IllegalArgumentException("Model file is empty"))
        if (source.length() > maxBytes) return Result.failure(IllegalArgumentException("Model file is too large"))
        return runCatching {
            if (!modelsDir.exists()) modelsDir.mkdirs()
            val target = File(modelsDir, name)
            source.inputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            LocalModelInfo(
                id = target.name,
                displayName = target.nameWithoutExtension,
                fileName = target.name,
                sizeBytes = target.length(),
                sha256 = sha256Of(target),
                bundled = false
            )
        }
    }

    fun deleteModel(id: String): Boolean {
        if (id.contains('/') || id.contains('\\') || id.contains("..")) return false
        val file = File(modelsDir, id)
        return file.isFile && file.delete()
    }

    companion object {
        const val MAX_MODEL_BYTES = 4L * 1024 * 1024 * 1024
        val ALLOWED_EXTENSIONS = setOf("gguf", "ggml", "bin", "tflite", "onnx")

        fun sha256Of(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
