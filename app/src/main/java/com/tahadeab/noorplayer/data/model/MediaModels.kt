package com.tahadeab.noorplayer.data.model

enum class DecoderType(val displayName: String) {
    HW("HW"),
    HW_PLUS("HW+"),
    SW("SW"),
    FFMPEG("FFmpeg")
}

enum class AspectRatioType {
    FIT,
    FILL,
    STRETCH,
    CROP,
    RATIO_16_9,
    RATIO_4_3,
    ORIGINAL
}

data class SubtitleTrack(
    val id: String,
    val name: String,
    val language: String,
    val delayMs: Long = 0L,
    val isExternal: Boolean = false,
    val srtLines: List<SrtLine> = emptyList()
)

data class SrtLine(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val text: String
)

data class AudioTrackInfo(
    val id: String,
    val name: String,
    val language: String,
    val channels: String = "Stereo 2.0",
    val bitRate: String = "192 kbps"
)

enum class MXThemeMode {
    SYSTEM,
    DARK,
    AMOLED,
    LIGHT,
    DYNAMIC
}
