package com.example.playback

import android.content.Intent
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlin.math.roundToInt

/**
 * Foreground media playback host.
 *
 * Owns the single ExoPlayer instance and publishes it through a Media3 [MediaSession], which
 * gives us:
 *  - background audio/video playback that survives activity pauses and tab changes,
 *  - a system media notification with play/pause/seek controls (and lockscreen/headset keys),
 *  - a [androidx.media3.session.MediaController] connection for the Compose UI.
 *
 * A custom session command controls the LoudnessEnhancer gain (volume boost above 100%).
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var enhancer: LoudnessEnhancer? = null
    private var equalizer: Equalizer? = null
    private var boostPercent: Int = 100
    private var eqEnabled: Boolean = true
    private var eqGainsDb: FloatArray = FloatArray(5)

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                attachEnhancerIfNeeded(player)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                attachEnhancerIfNeeded(player)
            }
        })

        mediaSession = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        .buildUpon()
                        .add(SessionCommand(COMMAND_SET_BOOST, Bundle.EMPTY))
                        .add(SessionCommand(COMMAND_SET_EQ, Bundle.EMPTY))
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
                    if (customCommand.customAction == COMMAND_SET_BOOST) {
                        setBoost(args.getInt(KEY_BOOST_PERCENT, 100))
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    if (customCommand.customAction == COMMAND_SET_EQ) {
                        setEq(
                            args.getBoolean(KEY_EQ_ENABLED, true),
                            args.getFloatArray(KEY_EQ_GAINS) ?: FloatArray(5)
                        )
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    return super.onCustomCommand(session, controller, customCommand, args)
                }
            })
            .build()
    }

    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private fun attachEnhancerIfNeeded(player: ExoPlayer) {
        val sessionId = player.audioSessionId
        attachEnhancer(sessionId)
    }

    private fun attachEnhancer(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        if (sessionId == attachedSessionId && (enhancer != null || equalizer != null)) return
        attachedSessionId = sessionId
        runCatching {
            enhancer?.release()
            enhancer = LoudnessEnhancer(sessionId)
            applyBoost(boostPercent)
        }
        runCatching {
            equalizer?.release()
            equalizer = Equalizer(0, sessionId)
            applyEq()
        }
    }

    private fun setEq(enabled: Boolean, gainsDb: FloatArray) {
        eqEnabled = enabled
        eqGainsDb = if (gainsDb.size == 5) gainsDb.copyOf() else FloatArray(5)
        runCatching { applyEq() }
    }

    private fun applyEq() {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange // [minMillibels, maxMillibels]
        val minMb = range.getOrNull(0) ?: -1500
        val maxMb = range.getOrNull(1) ?: 1500
        val count = eq.numberOfBands.toInt()
        if (count > 0) {
            for (band in 0 until count) {
                val uiIndex = (band * 4.0 / (count - 1).coerceAtLeast(1)).roundToInt().coerceIn(0, 4)
                val gainMb = (eqGainsDb[uiIndex] * 100f).roundToInt()
                    .coerceIn(minMb.toInt(), maxMb.toInt())
                    .toShort()
                runCatching { eq.setBandLevel(band.toShort(), gainMb) }
            }
        }
        eq.enabled = eqEnabled
    }

    private fun setBoost(percent: Int) {
        boostPercent = percent.coerceIn(0, 200)
        runCatching { applyBoost(boostPercent) }
    }

    private fun applyBoost(percent: Int) {
        val e = enhancer ?: return
        if (percent > 100) {
            e.setTargetGain((percent - 100) * 10) // up to +10 dB at 200%
            e.enabled = true
        } else {
            e.enabled = false
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        runCatching { enhancer?.release() }
        enhancer = null
        runCatching { equalizer?.release() }
        equalizer = null
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val COMMAND_SET_BOOST = "com.tahadeab.noorplayer.SET_BOOST"
        const val KEY_BOOST_PERCENT = "percent"
        const val COMMAND_SET_EQ = "com.tahadeab.noorplayer.SET_EQ"
        const val KEY_EQ_ENABLED = "enabled"
        const val KEY_EQ_GAINS = "gains"
    }
}
