package com.tahadeab.noorplayer.ui.screens

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.awaitPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.model.AspectRatioType
import com.tahadeab.noorplayer.data.model.DecoderType
import com.tahadeab.noorplayer.data.model.SubtitleTrack
import com.tahadeab.noorplayer.playback.AbLoopState
import com.tahadeab.noorplayer.playback.DecoderDiagnosticsState
import com.tahadeab.noorplayer.playback.TimelinePreviewCache
import com.tahadeab.noorplayer.ui.components.GestureHUDOverlay
import com.tahadeab.noorplayer.ui.components.SubtitleViewOverlay
import com.tahadeab.noorplayer.ui.components.VideoPlayerOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, title: String): Boolean = runCatching {
    val cleanName = title.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_\\- ]"), "_").trim()
        .ifBlank { "frame" }.take(40)
    val fileName = "${cleanName}_${System.currentTimeMillis()}.png"
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NoorPlayer")
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NoorPlayer")
            if (!dir.exists()) dir.mkdirs()
            put(MediaStore.Images.Media.DATA, File(dir, fileName).absolutePath)
        }
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
    resolver.openOutputStream(uri)?.use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) } ?: false
}.getOrDefault(false)

private fun captureFrameFallback(context: Context, uriString: String, positionMs: Long): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        when {
            uriString.startsWith("content://") || uriString.startsWith("android.resource://") ->
                retriever.setDataSource(context, android.net.Uri.parse(uriString))
            uriString.startsWith("file://") -> retriever.setDataSource(android.net.Uri.parse(uriString).path)
            uriString.contains("://") -> retriever.setDataSource(uriString, emptyMap())
            else -> retriever.setDataSource(uriString)
        }
        retriever.getFrameAtTime(positionMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    } catch (e: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Full-screen video surface. Rendering is driven by the shared [player] owned by
 * PlaybackService (via MediaController), so playback continues in the media notification /
 * Picture-in-Picture while this screen is not composed.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerActivityScreen(
    mediaItem: MediaItemEntity,
    player: Player?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackError: String?,
    currentPositionMs: Long,
    durationMs: Long,
    decoderType: DecoderType,
    aspectRatio: AspectRatioType,
    playbackSpeed: Float,
    volumePercent: Int,
    brightnessPercent: Float,
    isScreenLocked: Boolean,
    subtitleTrack: SubtitleTrack?,
    secondarySubtitleTrack: SubtitleTrack? = null,
    subtitleDelayMs: Long,
    embeddedSubtitleText: String = "",
    inPipMode: Boolean = false,
    diagnostics: DecoderDiagnosticsState? = null,
    onOpenTranscript: (() -> Unit)? = null,
    onOpenStudyNotes: (() -> Unit)? = null,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekByOffset: (Long) -> Unit,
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
    backgroundAudioPlay: Boolean = false,
    onToggleBackgroundAudio: () -> Unit = {},
    skipSilenceEnabled: Boolean = false,
    onToggleSkipSilence: () -> Unit = {},
    abLoopState: AbLoopState = AbLoopState(),
    onCycleAbLoop: () -> Unit = {},
    sleepTimerRemainingMs: Long? = null,
    sleepTimerEndOfTrack: Boolean = false,
    onOpenSleepTimer: () -> Unit = {},
    onBack: () -> Unit,
    formatTime: (Long) -> String
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val safeDurationMs = durationMs.coerceAtLeast(1000L)
    val previewCache = remember(mediaItem.uri) { TimelinePreviewCache(context, mediaItem.uri) }
    DisposableEffect(previewCache) {
        onDispose { previewCache.release() }
    }

    var isOverlayVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    // HUD temporary state
    var hudBrightness by remember { mutableStateOf<Float?>(null) }
    var hudVolume by remember { mutableStateOf<Int?>(null) }
    var hudSeekDiffText by remember { mutableStateOf<String?>(null) }
    var hudSeekTargetTimeText by remember { mutableStateOf<String?>(null) }
    var doubleTapRewind by remember { mutableStateOf(false) }
    var doubleTapForward by remember { mutableStateOf(false) }
    var isSpeedBoosting by remember { mutableStateOf(false) }
    var speedBeforeBoost by remember { mutableStateOf(1f) }
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestSpeed by rememberUpdatedState(playbackSpeed)
    val latestOnSpeedSelected by rememberUpdatedState(onSpeedSelected)
    var resumedBannerText by remember { mutableStateOf<String?>(null) }

    fun markInteraction() {
        interactionTick++
        isOverlayVisible = true
    }

    LaunchedEffect(mediaItem.id) {
        zoomScale = 1f
        panX = 0f
        panY = 0f
        if (currentPositionMs > 1000L) {
            resumedBannerText = context.getString(R.string.player_resumed_from, formatTime(currentPositionMs))
            delay(3200)
            resumedBannerText = null
        }
    }

    // System volume (0–100% part). The 100–200% boost is applied by PlaybackService via LoudnessEnhancer.
    LaunchedEffect(volumePercent) {
        val effective = volumePercent.coerceIn(0, 200)
        val maxIndex = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val systemIndex = ((effective.coerceAtMost(100) / 100f) * maxIndex).roundToInt().coerceIn(0, maxIndex)
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, systemIndex, 0) }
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

    // When playback ends, show the controls again.
    LaunchedEffect(isPlaying, currentPositionMs, safeDurationMs) {
        if (!isPlaying && safeDurationMs > 0 && currentPositionMs >= safeDurationMs - 500L) {
            isOverlayVisible = true
        }
    }

    // Controls overlay auto-hide while playing (3.5s); stay visible when paused.
    LaunchedEffect(isOverlayVisible, interactionTick, isScrubbing, isScreenLocked, inPipMode, isPlaying) {
        if (isOverlayVisible && isPlaying && !isScreenLocked && !isScrubbing && !inPipMode) {
            delay(3500)
            isOverlayVisible = false
        }
    }

    // Hide controls when entering Picture-in-Picture
    LaunchedEffect(inPipMode) {
        if (inPipMode) isOverlayVisible = false
    }

    LaunchedEffect(doubleTapRewind, doubleTapForward) {
        if (doubleTapRewind || doubleTapForward) {
            delay(550)
            doubleTapRewind = false
            doubleTapForward = false
        }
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

    fun reportCapture(saved: Boolean) {
        Toast.makeText(
            context,
            context.getString(if (saved) R.string.frame_capture_saved else R.string.frame_capture_failed),
            Toast.LENGTH_SHORT
        ).show()
    }

    fun saveCaptured(bitmap: Bitmap) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { saveBitmapToGallery(context, bitmap, mediaItem.title) }
            reportCapture(ok)
        }
    }

    fun captureFallback(pos: Long) {
        val fallbackBitmap = captureFrameFallback(context, mediaItem.uri, pos)
        if (fallbackBitmap != null) {
            saveCaptured(fallbackBitmap)
        } else {
            reportCapture(false)
        }
    }

    fun captureCurrentFrame() {
        val pos = currentPositionMs.coerceAtLeast(0L)
        val view = playerView
        val surface = view?.videoSurfaceView
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && view != null &&
            surface is SurfaceView && view.width > 0 && view.height > 0
        ) {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val handler = Handler(Looper.getMainLooper())
            runCatching {
                PixelCopy.request(surface, bitmap, { result ->
                    if (result == PixelCopy.SUCCESS) {
                        saveCaptured(bitmap)
                    } else {
                        runCatching { bitmap.recycle() }
                        captureFallback(pos)
                    }
                }, handler)
            }.onFailure {
                runCatching { bitmap.recycle() }
                captureFallback(pos)
            }
        } else {
            captureFallback(pos)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("full_video_player_container")
            .pointerInput(isScreenLocked) {
                if (isScreenLocked) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var multiTouch = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            multiTouch = true
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                            zoomScale = newScale
                            if (newScale > 1f) {
                                val maxPanX = size.width * (newScale - 1f) / 2f
                                val maxPanY = size.height * (newScale - 1f) / 2f
                                panX = (panX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                panY = (panY + panChange.y).coerceIn(-maxPanY, maxPanY)
                            } else {
                                panX = 0f
                                panY = 0f
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (multiTouch || pressedCount == 0) {
                            break
                        }
                    }
                }
            }
            .pointerInput(isScreenLocked) {
                if (isScreenLocked) {
                    detectTapGestures(onTap = { isOverlayVisible = !isOverlayVisible })
                    return@pointerInput
                }
                detectTapGestures(
                    onPress = {
                        try {
                            tryAwaitRelease()
                        } finally {
                            if (isSpeedBoosting) {
                                isSpeedBoosting = false
                                latestOnSpeedSelected(speedBeforeBoost)
                            }
                        }
                    },
                    onLongPress = {
                        if (latestIsPlaying && latestSpeed < 2f && !isSpeedBoosting) {
                            speedBeforeBoost = latestSpeed
                            isSpeedBoosting = true
                            latestOnSpeedSelected(2f)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            markInteraction()
                        }
                    },
                    onTap = {
                        interactionTick++
                        isOverlayVisible = !isOverlayVisible
                    },
                    onDoubleTap = { offset ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val screenWidth = size.width
                        if (offset.x < screenWidth / 2) {
                            val target = (currentPositionMs - 10_000L).coerceAtLeast(0L)
                            onSeek(target)
                            doubleTapRewind = true
                        } else {
                            val target = (currentPositionMs + 10_000L).coerceAtMost(safeDurationMs)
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
                        dragStartPosMs = currentPositionMs
                        dragStartBrightness = brightnessPercent
                        dragStartVolume = volumePercent
                        accumulatedDx = 0f
                        accumulatedDy = 0f
                        dragType = 0
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (zoomScale > 1.01f) {
                            val maxPanX = size.width * (zoomScale - 1f) / 2f
                            val maxPanY = size.height * (zoomScale - 1f) / 2f
                            panX = (panX + dragAmount.x).coerceIn(-maxPanX, maxPanX)
                            panY = (panY + dragAmount.y).coerceIn(-maxPanY, maxPanY)
                            return@detectDragGestures
                        }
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
                                val target = (dragStartPosMs + offsetMs).coerceIn(0L, safeDurationMs)
                                val diffSecs = ((target - dragStartPosMs) / 1000).toInt()
                                hudSeekDiffText = if (diffSecs >= 0) "+${diffSecs}s" else "${diffSecs}s"
                                hudSeekTargetTimeText = "[ ${formatTime(target)} / ${formatTime(safeDurationMs)} ]"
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
        // Video surface bound to the shared service player.
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }.also { playerView = it }
            },
            update = { view ->
                if (view.player !== player) view.player = player
                view.resizeMode = resizeMode
                view.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
                    ?.setAspectRatio(forcedAspectRatio)
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panX
                    translationY = panY
                }
        )

        if (zoomScale > 1.01f && !inPipMode) {
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        zoomScale = 1f
                        panX = 0f
                        panY = 0f
                    }
                    .testTag("zoom_reset_pill")
            ) {
                Text(
                    text = stringResource(
                        R.string.player_zoom_reset_value,
                        String.format(java.util.Locale.US, "%.1fx", zoomScale)
                    ),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Subtitles
        SubtitleViewOverlay(
            currentPositionMs = currentPositionMs,
            subtitleTrack = subtitleTrack,
            secondarySubtitleTrack = secondarySubtitleTrack,
            delayMs = subtitleDelayMs,
            embeddedText = embeddedSubtitleText
        )

        if (isSpeedBoosting) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 20.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.player_speed_boost_badge),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }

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
            visible = isBuffering && playbackError == null && !inPipMode,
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
                    modifier = Modifier
                        .padding(18.dp)
                        .size(34.dp)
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
                        text = stringResource(R.string.player_unable_title),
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

        // Full controls overlay
        VideoPlayerOverlay(
            isVisible = isOverlayVisible && !inPipMode,
            title = mediaItem.title,
            isPlaying = isPlaying,
            currentPositionMs = currentPositionMs,
            durationMs = safeDurationMs,
            decoderType = decoderType,
            aspectRatio = aspectRatio,
            playbackSpeed = playbackSpeed,
            isScreenLocked = isScreenLocked,
            onUserInteraction = { interactionTick++ },
            onScrubbingChanged = { isScrubbing = it },
                previewKey = mediaItem.uri,
                previewLoader = { pos -> previewCache.frameAt(pos) },
                diagnostics = diagnostics,
                onOpenTranscript = onOpenTranscript,
                onOpenStudyNotes = onOpenStudyNotes,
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
                val target = (currentPositionMs + offset).coerceIn(0L, safeDurationMs)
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
            onRotateScreen = {
                activity?.let { act ->
                    val landscape = act.resources.configuration.orientation ==
                        android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    act.requestedOrientation = if (landscape) {
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    } else {
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    }
                }
            },
            backgroundAudioPlay = backgroundAudioPlay,
            onToggleBackgroundAudio = onToggleBackgroundAudio,
            skipSilenceEnabled = skipSilenceEnabled,
            onToggleSkipSilence = onToggleSkipSilence,
            abLoopState = abLoopState,
            onCycleAbLoop = onCycleAbLoop,
            sleepTimerRemainingMs = sleepTimerRemainingMs,
            sleepTimerEndOfTrack = sleepTimerEndOfTrack,
            onOpenSleepTimer = onOpenSleepTimer,
            zoomScale = zoomScale,
            onResetZoom = {
                zoomScale = 1f
                panX = 0f
                panY = 0f
            },
            onCaptureFrame = { captureCurrentFrame() },
            onBack = onBack,
            formatTime = formatTime
        )
    }
}
