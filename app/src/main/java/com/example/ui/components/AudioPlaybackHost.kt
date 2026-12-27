package com.example.ui.components

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.db.MediaItemEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

/**
 * Headless audio playback engine. Active while an audio MediaItem is selected
 * (music tab), driving the mini/full player UI through the shared ViewModel.
 */
@OptIn(UnstableApi::class)
@Composable
fun AudioPlaybackHost(
    mediaItem: MediaItemEntity,
    isPlaying: Boolean,
    playbackSpeed: Float,
    seekRequests: Flow<Long>,
    onPositionUpdate: (Long) -> Unit,
    onDurationUpdate: (Long) -> Unit,
    onPlayingChanged: (Boolean) -> Unit,
    onPersistPosition: (Long) -> Unit
) {
    val context = LocalContext.current
    val exoPlayer = remember(mediaItem.id) {
        val startPos = if (mediaItem.durationMs > 0 && mediaItem.lastPositionMs >= mediaItem.durationMs - 3000L) {
            0L
        } else {
            mediaItem.lastPositionMs
        }
        ExoPlayer.Builder(context)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    true
                )
                setMediaItem(MediaItem.fromUri(Uri.parse(mediaItem.uri)))
                prepare()
                if (startPos > 0L) seekTo(startPos)
                setPlaybackSpeed(playbackSpeed)
                playWhenReady = true
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    exoPlayer.seekTo(0L)
                    onPlayingChanged(false)
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                onPlayingChanged(false)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            val pos = exoPlayer.currentPosition
            if (pos > 0L) onPersistPosition(pos)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isPlaying) {
        if (isPlaying) exoPlayer.play() else exoPlayer.pause()
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(seekRequests) {
        seekRequests.collect { target -> exoPlayer.seekTo(target) }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            if (exoPlayer.isPlaying) {
                val pos = exoPlayer.currentPosition
                onPositionUpdate(pos)
                val d = exoPlayer.duration
                if (d > 0L) onDurationUpdate(d)
            }
            delay(400)
        }
    }
}
