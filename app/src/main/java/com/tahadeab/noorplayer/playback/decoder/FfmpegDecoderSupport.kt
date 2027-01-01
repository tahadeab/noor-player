package com.tahadeab.noorplayer.playback.decoder

/**
 * Detects an optionally bundled Media3 FFmpeg extension (`media3-decoder-ffmpeg`).
 *
 * Media3's FFmpeg extension is a native AAR that must be built with the NDK and is not
 * published as a prebuilt artifact on Google Maven, so Noor Player does not bundle GPL/LGPL
 * binaries by default. When a build adds the extension, Media3's standard
 * `EXTENSION_RENDERER_MODE_PREFER` path picks up `FfmpegAudioRenderer` automatically and the
 * `FFMPEG` decoder option becomes selectable; otherwise the app falls back to MediaCodec SW.
 */
object FfmpegDecoderSupport {

    const val FFMPEG_AUDIO_RENDERER_CLASS =
        "androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer"

    @Volatile
    private var cached: Boolean? = null

    fun isAvailable(): Boolean {
        val existing = cached
        if (existing != null) return existing
        val detected = hasClass(FFMPEG_AUDIO_RENDERER_CLASS, FfmpegDecoderSupport::class.java.classLoader)
        cached = detected
        return detected
    }

    internal fun hasClass(className: String, loader: ClassLoader?): Boolean =
        runCatching { Class.forName(className, false, loader) }.isSuccess

    internal fun resetCacheForTests() {
        cached = null
    }
}
