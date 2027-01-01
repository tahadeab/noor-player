package com.tahadeab.noorplayer.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.model.AspectRatioType
import com.tahadeab.noorplayer.data.model.DecoderType
import com.tahadeab.noorplayer.playback.AbLoopState
import com.tahadeab.noorplayer.playback.DecoderDiagnosticsState
import com.tahadeab.noorplayer.util.Formatters

@Composable
fun aspectRatioLabel(type: AspectRatioType): String = stringResource(
    when (type) {
        AspectRatioType.FIT -> R.string.aspect_fit
        AspectRatioType.FILL -> R.string.aspect_fill
        AspectRatioType.STRETCH -> R.string.aspect_stretch
        AspectRatioType.CROP -> R.string.aspect_crop
        AspectRatioType.RATIO_16_9 -> R.string.aspect_16_9
        AspectRatioType.RATIO_4_3 -> R.string.aspect_4_3
        AspectRatioType.ORIGINAL -> R.string.aspect_original
    }
)

@Composable
fun VideoPlayerOverlay(
    isVisible: Boolean,
    title: String,
    isPlaying: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    decoderType: DecoderType,
    aspectRatio: AspectRatioType,
    playbackSpeed: Float,
    isScreenLocked: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekByOffset: (Long) -> Unit,
    onToggleDecoder: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onOpenSpeedSheet: () -> Unit = {},
    onToggleLock: () -> Unit,
    onOpenAudioSubSheet: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenInfo: () -> Unit,
    onTogglePip: () -> Unit = {},
    onBack: () -> Unit,
    onRotateScreen: () -> Unit = {},
    backgroundAudioPlay: Boolean = false,
    onToggleBackgroundAudio: () -> Unit = {},
    skipSilenceEnabled: Boolean = false,
    onToggleSkipSilence: () -> Unit = {},
    abLoopState: AbLoopState = AbLoopState(),
    onCycleAbLoop: () -> Unit = {},
    sleepTimerRemainingMs: Long? = null,
    sleepTimerEndOfTrack: Boolean = false,
    onOpenSleepTimer: () -> Unit = {},
    onUserInteraction: () -> Unit = {},
    onScrubbingChanged: (Boolean) -> Unit = {},
    previewKey: Any? = null,
    previewLoader: suspend (Long) -> Bitmap? = { null },
    diagnostics: DecoderDiagnosticsState? = null,
    onOpenTranscript: (() -> Unit)? = null,
    onOpenStudyNotes: (() -> Unit)? = null,
    zoomScale: Float = 1f,
    onResetZoom: () -> Unit = {},
    onCaptureFrame: (() -> Unit)? = null,
    formatTime: (Long) -> String
) {
    var showMoreMenu by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableStateOf<Long?>(null) }
    val scrubPreview by produceState<Bitmap?>(initialValue = null, scrubPositionMs, previewKey) {
        val pos = scrubPositionMs
        value = if (pos != null) previewLoader(pos) else null
    }

    val glass = Color.White.copy(alpha = 0.14f)
    val glassBorder = Color.White.copy(alpha = 0.18f)
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val secondary = MaterialTheme.colorScheme.secondary
    val onSecondary = MaterialTheme.colorScheme.onSecondary

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Translucent vertical gradient scrims (top + bottom) instead of boxed frames.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.72f),
                            0.22f to Color.Transparent,
                            0.62f to Color.Transparent,
                            0.82f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
            )

            if (isScreenLocked) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(20.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(1.dp, glassBorder, RoundedCornerShape(24.dp))
                            .clickable { onToggleLock() }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("unlock_screen_button")
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = stringResource(R.string.player_unlock_screen),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.player_unlock_hint),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                return@AnimatedVisibility
            }

            // ---------- TOP BAR ----------
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                IconButton(
                    onClick = { onUserInteraction(); onBack() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.player_back),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when (decoderType) {
                                    DecoderType.HW_PLUS -> primary
                                    DecoderType.HW -> secondary
                                    DecoderType.SW, DecoderType.FFMPEG -> Color.White.copy(alpha = 0.22f)
                                }
                            )
                            .clickable { onUserInteraction(); onToggleDecoder() }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("decoder_toggle_badge")
                    ) {
                        Text(
                            text = decoderType.displayName,
                            color = when (decoderType) {
                                DecoderType.HW_PLUS -> onPrimary
                                DecoderType.HW -> onSecondary
                                DecoderType.SW, DecoderType.FFMPEG -> Color.White
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }

                OverlayIconButton(
                    icon = Icons.Default.ClosedCaption,
                    contentDescription = stringResource(R.string.player_subtitles_audio),
                    testTag = "subtitles_button",
                    onClick = { onUserInteraction(); onOpenAudioSubSheet() }
                )
                OverlayIconButton(
                    icon = Icons.Default.Equalizer,
                    contentDescription = stringResource(R.string.player_equalizer),
                    testTag = "player_equalizer_button",
                    onClick = { onUserInteraction(); onOpenEqualizer() }
                )
                if (onOpenStudyNotes != null) {
                    OverlayIconButton(
                        icon = Icons.Default.EditNote,
                        contentDescription = stringResource(R.string.player_study_notes),
                        testTag = "player_study_notes_button",
                        onClick = { onUserInteraction(); onOpenStudyNotes() }
                    )
                }

                Box {
                    OverlayIconButton(
                        icon = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.player_more),
                        testTag = "player_more_button",
                        onClick = { showMoreMenu = true }
                    )
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        containerColor = Color(0xFF15171F),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_file_details), color = Color.White) },
                            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = Color.White) },
                            onClick = {
                                showMoreMenu = false
                                onOpenInfo()
                            },
                            modifier = Modifier.testTag("file_info_button")
                        )
                        if (onCaptureFrame != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_capture_frame), color = Color.White) },
                                leadingIcon = { Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Color.White) },
                                onClick = {
                                    showMoreMenu = false
                                    onCaptureFrame()
                                    onUserInteraction()
                                },
                                modifier = Modifier.testTag("capture_frame_button")
                            )
                        }
                        if (zoomScale > 1.01f) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_zoom_reset), color = Color.White) },
                                leadingIcon = { Icon(Icons.Default.AspectRatio, contentDescription = null, tint = Color.White) },
                                onClick = {
                                    showMoreMenu = false
                                    onResetZoom()
                                    onUserInteraction()
                                },
                                modifier = Modifier.testTag("reset_zoom_button")
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_audio_tracks), color = Color.White) },
                            leadingIcon = { Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color.White) },
                            onClick = {
                                showMoreMenu = false
                                onOpenAudioSubSheet()
                            },
                            modifier = Modifier.testTag("audio_track_button")
                        )
                        if (onOpenTranscript != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_transcript), color = Color.White) },
                                leadingIcon = { Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color.White) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenTranscript()
                                },
                                modifier = Modifier.testTag("player_transcript_button")
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_stats_title), color = Color.White) },
                            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = Color.White) },
                            onClick = {
                                showMoreMenu = false
                                showStats = !showStats
                                onUserInteraction()
                            },
                            modifier = Modifier.testTag("player_stats_button")
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(
                                        if (skipSilenceEnabled) R.string.player_skip_silence_on
                                        else R.string.player_skip_silence_off
                                    ),
                                    color = Color.White
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.VolumeOff, contentDescription = null, tint = Color.White) },
                            onClick = {
                                showMoreMenu = false
                                onToggleSkipSilence()
                                onUserInteraction()
                            },
                            modifier = Modifier.testTag("player_skip_silence_button")
                        )
                        val abLoopLabel = when (abLoopState.phase) {
                            AbLoopState.Phase.OFF -> stringResource(R.string.ab_loop_off)
                            AbLoopState.Phase.A_SET -> stringResource(R.string.ab_loop_set_b)
                            AbLoopState.Phase.ACTIVE -> stringResource(R.string.ab_loop_clear)
                        }
                        DropdownMenuItem(
                            text = { Text(abLoopLabel, color = Color.White) },
                            leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null, tint = Color.White) },
                            onClick = {
                                showMoreMenu = false
                                onCycleAbLoop()
                                onUserInteraction()
                            },
                            modifier = Modifier.testTag("ab_loop_button")
                        )
                        val sleepLabel = when {
                            sleepTimerRemainingMs != null -> stringResource(
                                R.string.sleep_timer_remaining,
                                Formatters.isolateLtr(Formatters.formatDuration(sleepTimerRemainingMs))
                            )
                            sleepTimerEndOfTrack -> stringResource(R.string.sleep_timer_end_of_track)
                            else -> stringResource(R.string.sleep_timer)
                        }
                        DropdownMenuItem(
                            text = { Text(sleepLabel, color = Color.White) },
                            leadingIcon = { Icon(Icons.Default.Bedtime, contentDescription = null, tint = Color.White) },
                            onClick = {
                                showMoreMenu = false
                                onOpenSleepTimer()
                                onUserInteraction()
                            },
                            modifier = Modifier.testTag("sleep_timer_button")
                        )
                    }
                }
            }

            if (showStats && diagnostics != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 60.dp, end = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, glassBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("player_stats_panel")
                ) {
                    val dec = diagnostics.decoderName ?: "—"
                    val hw = when (diagnostics.decoderHardwareAccelerated) {
                        true -> stringResource(R.string.stats_hardware)
                        false -> stringResource(R.string.stats_software)
                        null -> "—"
                    }
                    val format = diagnostics.videoMimeType ?: "—"
                    val res = if (diagnostics.width > 0 && diagnostics.height > 0) {
                        "${diagnostics.width}×${diagnostics.height}"
                    } else "—"
                    val fps = if (diagnostics.frameRate > 0f) {
                        String.format(java.util.Locale.US, "%.1f fps", diagnostics.frameRate)
                    } else "—"
                    val bitrate = if (diagnostics.bitrate > 0) "${diagnostics.bitrate / 1000} kbps" else "—"
                    listOf(
                        stringResource(R.string.player_stats_title) to "",
                        stringResource(R.string.stats_decoder) to Formatters.isolateLtr("$dec ($hw)"),
                        stringResource(R.string.stats_format) to Formatters.isolateLtr("$format · $res"),
                        stringResource(R.string.stats_fps) to Formatters.isolateLtr(fps),
                        stringResource(R.string.stats_bitrate) to Formatters.isolateLtr(bitrate),
                        stringResource(R.string.stats_dropped) to Formatters.isolateLtr(diagnostics.droppedFrames.toString())
                    ).forEach { (label, value) ->
                        Text(
                            text = if (value.isEmpty()) label else "$label: $value",
                            color = Color.White.copy(alpha = if (value.isEmpty()) 0.9f else 0.78f),
                            fontSize = 11.sp,
                            fontWeight = if (value.isEmpty()) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            // ---------- CENTER TRANSPORT CONTROLS (always LTR) ----------
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                ) {
                    TransportButton(
                        icon = Icons.Rounded.Replay10,
                        contentDescription = stringResource(R.string.player_rewind),
                        sizeDp = 56,
                        iconSizeDp = 30,
                        container = Color.Black.copy(alpha = 0.36f),
                        border = glassBorder,
                        tint = Color.White,
                        testTag = "rewind_10s_button",
                        onClick = { onUserInteraction(); onSeekByOffset(-10_000L) }
                    )

                    Spacer(Modifier.width(34.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(primary)
                            .border(2.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                            .clickable { onUserInteraction(); onTogglePlayPause() }
                            .testTag("play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = stringResource(
                                if (isPlaying) R.string.player_pause else R.string.player_play
                            ),
                            tint = onPrimary,
                            modifier = Modifier.size(42.dp)
                        )
                    }

                    Spacer(Modifier.width(34.dp))

                    TransportButton(
                        icon = Icons.Rounded.Forward10,
                        contentDescription = stringResource(R.string.player_forward),
                        sizeDp = 56,
                        iconSizeDp = 30,
                        container = Color.Black.copy(alpha = 0.36f),
                        border = glassBorder,
                        tint = Color.White,
                        testTag = "forward_10s_button",
                        onClick = { onUserInteraction(); onSeekByOffset(10_000L) }
                    )
                }
            }

            // ---------- BOTTOM GRADIENT AREA ----------
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    scrubPositionMs?.let { pos ->
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(6.dp)
                            ) {
                                scrubPreview?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(148.dp)
                                            .height(84.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.height(4.dp))
                                }
                                Text(
                                    text = Formatters.isolateLtr(formatTime(pos)),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val displayPos = scrubPositionMs ?: currentPositionMs
                        Text(
                            text = Formatters.isolateLtr(formatTime(displayPos)),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )

                        Slider(
                            value = displayPos.toFloat().coerceIn(0f, (if (durationMs > 0) durationMs.toFloat() else 1000f)),
                            onValueChange = { value ->
                                scrubPositionMs = value.toLong()
                                onScrubbingChanged(true)
                                onUserInteraction()
                            },
                            onValueChangeFinished = {
                                scrubPositionMs?.let { onSeek(it) }
                                scrubPositionMs = null
                                onScrubbingChanged(false)
                            },
                            valueRange = 0f..(if (durationMs > 0) durationMs.toFloat() else 1000f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                                .testTag("video_seek_slider")
                        )

                        Text(
                            text = Formatters.isolateLtr(formatTime(durationMs)),
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OverlayIconButton(
                            icon = Icons.Default.LockOpen,
                            contentDescription = stringResource(R.string.player_lock_controls),
                            testTag = "lock_screen_button",
                            onClick = onToggleLock
                        )

                        // Speed pill
                        QuickPill(
                            icon = Icons.Default.Speed,
                            label = "${trimSpeed(playbackSpeed)}x",
                            contentDescription = stringResource(R.string.speed_title),
                            active = playbackSpeed != 1.0f,
                            testTag = "speed_selector_button",
                            onClick = { onUserInteraction(); onOpenSpeedSheet() }
                        )

                        // Aspect ratio / Fit pill
                        QuickPill(
                            icon = Icons.Default.AspectRatio,
                            label = aspectRatioLabel(aspectRatio),
                            contentDescription = stringResource(R.string.player_aspect_ratio),
                            active = false,
                            testTag = "aspect_ratio_button",
                            onClick = { onUserInteraction(); onCycleAspectRatio() }
                        )

                        OverlayIconButton(
                            icon = Icons.Default.ScreenRotation,
                            contentDescription = stringResource(R.string.player_rotate),
                            testTag = "rotate_screen_button",
                            onClick = { onUserInteraction(); onRotateScreen() }
                        )

                        OverlayIconButton(
                            icon = Icons.Default.MusicNote,
                            contentDescription = stringResource(R.string.player_background_audio),
                            testTag = "background_audio_button",
                            tint = if (backgroundAudioPlay) primary else Color.White,
                            active = backgroundAudioPlay,
                            onClick = { onUserInteraction(); onToggleBackgroundAudio() }
                        )

                        OverlayIconButton(
                            icon = Icons.Default.PictureInPicture,
                            contentDescription = stringResource(R.string.player_pip),
                            testTag = "pip_button",
                            onClick = { onUserInteraction(); onTogglePip() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayIconButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
    active: Boolean = false
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) Color.White.copy(alpha = 0.18f) else Color.Transparent)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(23.dp))
    }
}

@Composable
private fun QuickPill(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag)
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (active) MaterialTheme.colorScheme.primary else Color.White,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun TransportButton(
    icon: ImageVector,
    contentDescription: String,
    sizeDp: Int,
    iconSizeDp: Int,
    container: Color,
    border: Color,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(container)
            .border(1.dp, border, CircleShape)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSizeDp.dp))
    }
}

private fun trimSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) String.format(java.util.Locale.US, "%.1f", speed)
    else String.format(java.util.Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
