package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.db.MediaItemEntity
import com.example.data.model.AspectRatioType
import com.example.data.model.DecoderType
import com.example.data.model.SubtitleTrack
import com.example.ui.components.GestureHUDOverlay
import com.example.ui.components.SubtitleViewOverlay
import com.example.ui.components.VideoPlayerOverlay
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Owns the LoudnessEnhancer used for the 100–200% volume boost. */
private class AudioBoostController {
    private var enhancer: LoudnessEnhancer? = null
    private var percent: Int = 100

    fun attach(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        runCatching {
            enhancer?.release()
            enhancer = LoudnessEnhancer(sessionId)
            apply(percent)
        }
    }

    fun setPercent(value: Int) {
        percent = value
        runCatching { apply(value) }
    }

    private fun apply(value: Int) {
        val e = enhancer ?: return
        if (value > 100) {
            e.setTargetGain((value - 100) * 10) // up to +10 dB at 200%
            e.enabled = true
        } else {
            e.enabled = false
        }
    }

    fun release() {
        runCatching { enhancer?.release() }
        enhancer = null
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerActivityScreen(
    mediaItem: MediaItemEntity,
    isPlaying: Boolean,
    currentPositionMs: Long,
    decoderType: DecoderType,
    aspectRatio: AspectRatioType,
    playbackSpeed: Float,
    volumePercent: Int,
    brightnessPercent: Float,
    isScreenLocked: Boolean,
    subtitleTrack: SubtitleTrack?,
    subtitleDelayMs: Long,
    inPipMode: Boolean = false,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekByOffset: (Long) -> Unit,
    onPositionUpdate: (Long) -> Unit = {},
    onDurationUpdate: (Long) -> Unit = {},
    onPlayingChanged: (Boolean) -> Unit = {},
    onToggleDecoder: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onOpenSpeedSheet: () -> Unit = {},
    onVolumeChanged: (Int) -> Unit,
    onBrightnessChanged: (Float) -> Unit,
    onToggleLock: () -> Unit,
    onOpenAudioSubSheet: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenInfo: () -> Unit,
    onTogglePip: () -> Unit = {},
    onBack: () -> Unit,
    formatTime: (Long) -> String
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val haptics = LocalHapticFeedback.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val boostController = remember { AudioBoostController() }

    var isOverlayVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    // HUD Temporary State
    var hudBrightness by remember { mutableStateOf<Float?>(null) }
    var hudVolume by remember { mutableStateOf<Int?>(null) }
    var hudSeekDiffText by remember { mutableStateOf<String?>(null) }
    var hudSeekTargetTimeText by remember { mutableStateOf<String?>(null) }
    var doubleTapRewind by remember { mutableStateOf(false) }
    var doubleTapForward by remember { mutableStateOf(false) }
    var resumedBannerText by remember { mutableStateOf<String?>(null) }

    fun markInteraction() {
        interactionTick++
        isOverlayVisible = true
    }

    LaunchedEffect(Unit) {
        if (currentPositionMs > 1000L) {
            resumedBannerText = "Resumed from ${formatTime(currentPositionMs)}"
            delay(3200)
            resumedBannerText = null
        }
    }

    // ExoPlayer Setup — created once per media item
    val exoPlayer = remember(mediaItem.id) {
        ExoPlayer.Builder(context)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    true
                )
                setMediaItem(MediaItem.fromUri(Uri.parse(mediaItem.uri)))
                prepare()
                if (currentPositionMs > 0L) seekTo(currentPositionMs)
                setPlaybackSpeed(playbackSpeed)
                playWhenReady = true
            }
    }

    // Track playback state, buffering, errors and audio session for the booster
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) {
                    exoPlayer.seekTo(0L)
                    onPlayingChanged(false)
                    isOverlayVisible = true
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage ?: "This media could not be played."
                isBuffering = false
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                boostController.attach(audioSessionId)
            }
        }
        exoPlayer.addListener(listener)
        boostController.attach(exoPlayer.audioSessionId)
        onDispose {
            exoPlayer.removeListener(listener)
            boostController.release()
        }
    }

    // Keep the activity state in sync with user controls
    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(volumePercent) {
        val effective = volumePercent.coerceIn(0, 200)
        val maxIndex = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val systemIndex = ((effective.coerceAtMost(100) / 100f) * maxIndex).roundToInt().coerceIn(0, maxIndex)
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, systemIndex, 0) }
        boostController.setPercent(effective)
        exoPlayer.volume = 1.0f
    }

    LaunchedEffect(isPlaying) {
        if (isPlaying) exoPlayer.play() else exoPlayer.pause()
    }

    // Apply brightness to the window (and restore on exit)
    DisposableEffect(activity) {
        val window = activity?.window
        val original = window?.attributes?.screenBrightness
        onDispose {
            window?.let { w ->
                val lp = w.attributes
                lp.screenBrightness = original ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                w.attributes = lp
            }
        }
    }

    LaunchedEffect(brightnessPercent) {
        val w = activity?.window ?: return@LaunchedEffect
        val lp = w.attributes
        lp.screenBrightness = brightnessPercent.coerceIn(0.01f, 1.0f)
        w.attributes = lp
    }

    // Keep the screen on while the player screen is open
    DisposableEffect(activity) {
        val w = activity?.window
        w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Track playback position
    var realPosMs by remember { mutableLongStateOf(currentPositionMs) }
    var durationMs by remember { mutableLongStateOf(if (mediaItem.durationMs > 0) mediaItem.durationMs else 1000L) }

    LaunchedEffect(exoPlayer) {
        while (true) {
            if (exoPlayer.isPlaying) {
                val pos = exoPlayer.currentPosition
                realPosMs = pos
                onPositionUpdate(pos)
                val d = exoPlayer.duration
                if (d > 0 && d != durationMs) {
                    durationMs = d
                    onDurationUpdate(d)
                }
            }
            delay(400)
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            val finalPos = exoPlayer.currentPosition
            if (finalPos > 0L) onPositionUpdate(finalPos)
            exoPlayer.release()
        }
    }

    // Controls overlay auto-hide
    LaunchedEffect(isOverlayVisible, interactionTick, isScrubbing, isScreenLocked, inPipMode) {
        if (isOverlayVisible && !isScreenLocked && !isScrubbing && !inPipMode) {
            delay(4500)
            isOverlayVisible = false
        }
    }

    // Hide controls when entering Picture-in-Picture
    LaunchedEffect(inPipMode) {
        if (inPipMode) isOverlayVisible = false
    }

    val resizeMode = when (aspectRatio) {
        AspectRatioType.FIT, AspectRatioType.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        // Fill/Zoom crop-to-fill while preserving aspect; Stretch intentionally distorts to fill.
        AspectRatioType.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        AspectRatioType.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        AspectRatioType.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        AspectRatioType.RATIO_16_9, AspectRatioType.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
    }
    val forcedAspectRatio = when (aspectRatio) {
        AspectRatioType.RATIO_16_9 -> 16f / 9f
        AspectRatioType.RATIO_4_3 -> 4f / 3f
        else -> 0f // AspectRatioFrameLayout.ASPECT_RATIO_UNSET
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("full_video_player_container")
            .pointerInput(isScreenLocked) {
                if (isScreenLocked) {
                    detectTapGestures(onTap = { isOverlayVisible = !isOverlayVisible })
                    return@pointerInput
                }
                detectTapGestures(
                    onTap = {
                        interactionTick++
                        isOverlayVisible = !isOverlayVisible
                    },
                    onDoubleTap = { offset ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val screenWidth = size.width
                        if (offset.x < screenWidth / 2) {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            onSeek(target)
                            doubleTapRewind = true
                        } else {
                            val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)
                            onSeek(target)
                            doubleTapForward = true
                        }
                        markInteraction()
                    }
                )
            }
            .pointerInput(isScreenLocked, brightnessPercent, volumePercent) {
                if (isScreenLocked) return@pointerInput

                var initialX = 0f
                var dragStartPosMs = 0L
                var dragStartBrightness = 0f
                var dragStartVolume = 0
                var accumulatedDx = 0f
                var accumulatedDy = 0f
                var dragType = 0 // 0: undetermined, 1: brightness, 2: volume, 3: horizontal seek

                detectDragGestures(
                    onDragStart = { offset ->
                        initialX = offset.x
                        dragStartPosMs = exoPlayer.currentPosition
                        dragStartBrightness = brightnessPercent
                        dragStartVolume = volumePercent
                        accumulatedDx = 0f
                        accumulatedDy = 0f
                        dragType = 0
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val screenWidth = size.width
                        accumulatedDx += dragAmount.x
                        accumulatedDy += dragAmount.y

                        if (dragType == 0) {
                            val absX = kotlin.math.abs(accumulatedDx)
                            val absY = kotlin.math.abs(accumulatedDy)
                            if (absX > 18f || absY > 18f) {
                                dragType = when {
                                    absX > absY -> 3
                                    initialX < screenWidth / 2 -> 1
                                    else -> 2
                                }
                            }
                        }

                        when (dragType) {
                            1 -> {
                                val delta = -accumulatedDy / 380f
                                val newB = (dragStartBrightness + delta).coerceIn(0f, 1f)
                                onBrightnessChanged(newB)
                                hudBrightness = newB
                            }
                            2 -> {
                                val deltaVol = (-accumulatedDy / 3.2f).toInt()
                                val newV = (dragStartVolume + deltaVol).coerceIn(0, 200)
                                onVolumeChanged(newV)
                                hudVolume = newV
                            }
                            3 -> {
                                val offsetMs = (accumulatedDx * 140L).toLong()
                                val target = (dragStartPosMs + offsetMs).coerceIn(0L, durationMs)
                                val diffSecs = ((target - dragStartPosMs) / 1000).toInt()
                                hudSeekDiffText = if (diffSecs >= 0) "+${diffSecs}s" else "${diffSecs}s"
                                hudSeekTargetTimeText = "[ ${formatTime(target)} / ${formatTime(durationMs)} ]"
                                onSeek(target)
                            }
                        }
                    },
                    onDragEnd = {
                        hudBrightness = null
                        hudVolume = null
                        hudSeekDiffText = null
                        hudSeekTargetTimeText = null
                    },
                    onDragCancel = {
                        hudBrightness = null
                        hudVolume = null
                        hudSeekDiffText = null
                        hudSeekTargetTimeText = null
                    }
                )
            }
    ) {
        // Video surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.resizeMode = resizeMode
                view.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
                    ?.setAspectRatio(forcedAspectRatio)
            },
            modifier = Modifier.fillMaxSize()
        )

        // Subtitles
        SubtitleViewOverlay(
            currentPositionMs = realPosMs,
            subtitleTrack = subtitleTrack,
            delayMs = subtitleDelayMs
        )

        // Gesture HUDs
        GestureHUDOverlay(
            brightnessPercent = hudBrightness,
            volumePercent = hudVolume,
            seekScrubDiffText = hudSeekDiffText,
            seekTargetTimeText = hudSeekTargetTimeText,
            doubleTapRewind = doubleTapRewind,
            doubleTapForward = doubleTapForward
        )

        // Buffering indicator
        AnimatedVisibility(
            visible = isBuffering && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(20.dp)
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 3.dp,
                    modifier = Modifier.padding(18.dp).size(34.dp)
                )
            }
        }

        // Playback error state
        playbackError?.let { message ->
            if (!inPipMode) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp)
                        .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(20.dp))
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Unable to play this media",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = message,
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Resumed playback banner
        AnimatedVisibility(
            visible = resumedBannerText != null && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 78.dp)
        ) {
            resumedBannerText?.let { text ->
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(
                        text = text,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }
        }

        LaunchedEffect(doubleTapRewind, doubleTapForward) {
            if (doubleTapRewind || doubleTapForward) {
                delay(550)
                doubleTapRewind = false
                doubleTapForward = false
            }
        }

        // Full controls overlay
        VideoPlayerOverlay(
            isVisible = isOverlayVisible && !inPipMode,
            title = mediaItem.title,
            isPlaying = isPlaying,
            currentPositionMs = realPosMs,
            durationMs = durationMs,
            decoderType = decoderType,
            aspectRatio = aspectRatio,
            playbackSpeed = playbackSpeed,
            isScreenLocked = isScreenLocked,
            onUserInteraction = { interactionTick++ },
            onScrubbingChanged = { isScrubbing = it },
            onTogglePlayPause = {
                markInteraction()
                onTogglePlayPause()
            },
            onSeek = { target ->
                interactionTick++
                onSeek(target)
            },
            onSeekByOffset = { offset ->
                interactionTick++
                val target = (exoPlayer.currentPosition + offset).coerceIn(0L, durationMs)
                onSeek(target)
            },
            onToggleDecoder = onToggleDecoder,
            onCycleAspectRatio = onCycleAspectRatio,
            onSpeedSelected = onSpeedSelected,
            onOpenSpeedSheet = onOpenSpeedSheet,
            onToggleLock = onToggleLock,
            onOpenAudioSubSheet = onOpenAudioSubSheet,
            onOpenEqualizer = onOpenEqualizer,
            onOpenInfo = onOpenInfo,
            onTogglePip = onTogglePip,
            onBack = onBack,
            formatTime = formatTime
        )
    }
}
