package com.tahadeab.noorplayer.playback

import android.content.Context
import android.content.Intent
import android.media.audiofx.LoudnessEnhancer
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.tahadeab.noorplayer.playback.dsp.Biquad
import com.tahadeab.noorplayer.playback.dsp.TenBandEqualizerProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Real diagnostics reported by ExoPlayer's decoder and analytics callbacks. */
data class DecoderDiagnosticsState(
    val decoderName: String? = null,
    val decoderHardwareAccelerated: Boolean? = null,
    val videoMimeType: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val bitrate: Int = 0,
    val droppedFrames: Int = 0,
    val audioMimeType: String? = null,
    val containerMimeType: String? = null,
    val lastError: String? = null
)

object PlaybackDiagnostics {
    private val _state = MutableStateFlow(DecoderDiagnosticsState())
    val state: StateFlow<DecoderDiagnosticsState> = _state.asStateFlow()

    internal fun update(transform: (DecoderDiagnosticsState) -> DecoderDiagnosticsState) {
        _state.value = transform(_state.value)
    }

    internal fun resetForNewMedia() {
        _state.value = DecoderDiagnosticsState()
    }
}

/**
 * Foreground media playback host. Owns the single ExoPlayer instance and publishes it through a
 * Media3 MediaSession. Decoder preference is applied with a real MediaCodecSelector that filters
 * hardware/software decoders; switching preference rebuilds the player while preserving state.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var enhancer: LoudnessEnhancer? = null
    private val dspProcessor = TenBandEqualizerProcessor()
    private var boostPercent: Int = 100
    private var eqEnabled: Boolean = true
    private var eqGainsDb: FloatArray = FloatArray(Biquad.BAND_COUNT)
    private var decoderMode: String = "HW_PLUS"
    private var skipSilenceEnabled: Boolean = false

    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            val mime = PlaybackDiagnostics.state.value.videoMimeType
            val hardware = runCatching {
                if (mime.isNullOrBlank()) null
                else MediaCodecUtil.getDecoderInfos(mime, false, false)
                    .firstOrNull { it.name == decoderName }?.hardwareAccelerated
            }.getOrNull()
            PlaybackDiagnostics.update { it.copy(decoderName = decoderName, decoderHardwareAccelerated = hardware) }
        }

        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
        ) {
            PlaybackDiagnostics.update {
                it.copy(
                    videoMimeType = format.sampleMimeType ?: it.videoMimeType,
                    width = if (format.width > 0) format.width else it.width,
                    height = if (format.height > 0) format.height else it.height,
                    frameRate = if (format.frameRate > 0f) format.frameRate else it.frameRate,
                    bitrate = if (format.bitrate > 0) format.bitrate else it.bitrate
                )
            }
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
        ) {
            PlaybackDiagnostics.update { it.copy(audioMimeType = format.sampleMimeType ?: it.audioMimeType) }
        }

        override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
            PlaybackDiagnostics.update { it.copy(droppedFrames = droppedFrames) }
        }

        override fun onPlayerError(eventTime: AnalyticsListener.EventTime, error: androidx.media3.common.PlaybackException) {
            PlaybackDiagnostics.update { it.copy(lastError = error.errorCodeName + ": " + (error.localizedMessage ?: "")) }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            attachEnhancerIfNeeded()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            attachEnhancerIfNeeded()
        }
    }

    private class ModeCodecSelector(private val mode: String) : MediaCodecSelector {
        private val delegate = MediaCodecSelector.DEFAULT
        override fun getDecoderInfos(
            mimeType: String,
            requiresSecureDecoder: Boolean,
            requiresTunnel: Boolean
        ): List<MediaCodecInfo> {
            val all = delegate.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnel)
            return when (mode) {
                "SW", "FFMPEG" -> all.filter { it.softwareOnly }
                "HW" -> all.filter { !it.softwareOnly }
                // HW_PLUS keeps the full framework priority list (hardware first, with real
                // software fallback only when no hardware decoder supports the format).
                else -> all
            }
        }
    }

    private fun buildPlayer(): ExoPlayer {
        // Install the 10-band DSP processor in the audio sink. The processor is notified through
        // custom session commands so slider changes never require rebuilding the player.
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf<AudioProcessor>(dspProcessor))
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
        renderersFactory.setMediaCodecSelector(ModeCodecSelector(decoderMode))
        if (decoderMode == "FFMPEG") {
            // Uses media3-decoder-ffmpeg when the optional extension is bundled; MediaCodec
            // software decoding remains the fallback when it is not present.
            renderersFactory.setExtensionRendererMode(
                DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            )
        }
        val built = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        built.setSkipSilenceEnabled(skipSilenceEnabled)
        built.addListener(playerListener)
        built.addAnalyticsListener(analyticsListener)
        return built
    }

    override fun onCreate() {
        super.onCreate()
        val initial = buildPlayer()
        player = initial
        mediaSession = MediaSession.Builder(this, initial)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        .buildUpon()
                        .add(SessionCommand(COMMAND_SET_BOOST, Bundle.EMPTY))
                        .add(SessionCommand(COMMAND_SET_EQ, Bundle.EMPTY))
                        .add(SessionCommand(COMMAND_SET_DECODER, Bundle.EMPTY))
                        .add(SessionCommand(COMMAND_SET_SKIP_SILENCE, Bundle.EMPTY))
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(sessionCommands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        COMMAND_SET_BOOST -> setBoost(args.getInt(KEY_BOOST_PERCENT, 100))
                        COMMAND_SET_EQ -> setEq(
                            args.getBoolean(KEY_EQ_ENABLED, true),
                            args.getFloatArray(KEY_EQ_GAINS) ?: FloatArray(Biquad.BAND_COUNT)
                        )
                        COMMAND_SET_DECODER -> setDecoderMode(args.getString(KEY_DECODER_NAME) ?: "HW_PLUS")
                        COMMAND_SET_SKIP_SILENCE -> setSkipSilence(
                            args.getBoolean(KEY_SKIP_SILENCE, false)
                        )
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
            .build()
    }

    private fun setDecoderMode(mode: String) {
        if (mode == decoderMode) return
        decoderMode = mode
        val old = player ?: return
        val item = old.currentMediaItem
        val position = old.currentPosition
        val playWhenReady = old.playWhenReady
        val speed = old.playbackParameters
        val boosted = boostPercent
        val newPlayer = buildPlayer()
        player = newPlayer
        runCatching { mediaSession?.setPlayer(newPlayer) }
        attachEnhancer(newPlayer)
        newPlayer.playbackParameters = speed
        if (item != null) {
            newPlayer.setMediaItem(item, position)
            newPlayer.prepare()
            if (playWhenReady) newPlayer.play()
        }
        old.removeListener(playerListener)
        old.removeAnalyticsListener(analyticsListener)
        old.release()
        runCatching { applyBoost(boosted) }
    }

    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private fun attachEnhancerIfNeeded() {
        val p = player ?: return
        attachEnhancer(p)
    }

    private fun attachEnhancer(exoPlayer: ExoPlayer) {
        val sessionId = exoPlayer.audioSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        if (sessionId == attachedSessionId && enhancer != null) return
        attachedSessionId = sessionId
        runCatching {
            enhancer?.release()
            enhancer = LoudnessEnhancer(sessionId)
            applyBoost(boostPercent)
        }
    }

    private fun setEq(enabled: Boolean, gainsDb: FloatArray) {
        eqEnabled = enabled
        eqGainsDb = FloatArray(Biquad.BAND_COUNT) { index ->
            gainsDb.getOrElse(index) { 0f }.coerceIn(-12f, 12f)
        }
        dspProcessor.update(eqEnabled, eqGainsDb)
    }

    private fun setSkipSilence(enabled: Boolean) {
        skipSilenceEnabled = enabled
        player?.setSkipSilenceEnabled(enabled)
    }

    private fun setBoost(percent: Int) {
        boostPercent = percent.coerceIn(0, 200)
        runCatching { applyBoost(boostPercent) }
    }

    private fun applyBoost(percent: Int) {
        val e = enhancer ?: return
        if (percent > 100) {
            e.setTargetGain((percent - 100) * 10)
            e.enabled = true
        } else {
            e.enabled = false
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        runCatching { enhancer?.release() }
        enhancer = null
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }

    companion object {
        const val COMMAND_SET_BOOST = "com.tahadeab.noorplayer.SET_BOOST"
        const val KEY_BOOST_PERCENT = "percent"
        const val COMMAND_SET_EQ = "com.tahadeab.noorplayer.SET_EQ"
        const val KEY_EQ_ENABLED = "enabled"
        const val KEY_EQ_GAINS = "gains"
        const val COMMAND_SET_DECODER = "com.tahadeab.noorplayer.SET_DECODER"
        const val KEY_DECODER_NAME = "decoder"
        const val COMMAND_SET_SKIP_SILENCE = "com.tahadeab.noorplayer.SET_SKIP_SILENCE"
        const val KEY_SKIP_SILENCE = "skipSilence"
    }
}
