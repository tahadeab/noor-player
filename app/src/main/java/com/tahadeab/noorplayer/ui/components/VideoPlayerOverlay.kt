package com.tahadeab.noorplayer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import android.graphics.Bitmap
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
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.model.AspectRatioType
import com.tahadeab.noorplayer.data.model.DecoderType
import com.tahadeab.noorplayer.playback.DecoderDiagnosticsState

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
    onUserInteraction: () -> Unit = {},
    onScrubbingChanged: (Boolean) -> Unit = {},
    previewKey: Any? = null,
    previewLoader: suspend (Long) -> Bitmap? = { null },
    diagnostics: DecoderDiagnosticsState? = null,
    onOpenTranscript: (() -> Unit)? = null,
    onOpenStudyNotes: (() -> Unit)? = null,
    formatTime: (Long) -> String
) {
    var showMoreMenu by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableStateOf<Long?>(null) }
    val scrubPreview by produceState<Bitmap?>(initialValue = null, scrubPositionMs, previewKey) {
        val pos = scrubPositionMs
        value = if (pos != null) previewLoader(pos) else null
    }

    val glass = Color.White.copy(alpha = 0.12f)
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.82f),
                        0.28f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.9f)
                    )
                )
        ) {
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
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = { onUserInteraction(); onBack() },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .testTag("player_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.player_back),
                        tint = Color.White
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when (decoderType) {
                                        DecoderType.HW_PLUS -> primary
                                        DecoderType.HW -> secondary
                                        DecoderType.SW -> Color.White.copy(alpha = 0.22f)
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
                                    DecoderType.SW -> Color.White
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                        if (playbackSpeed != 1.0f) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${trimSpeed(playbackSpeed)}x",
                                color = secondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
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
                            text = {
                                Text(
                                    stringResource(R.string.player_speed_title, trimSpeed(playbackSpeed)),
                                    color = Color.White
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Speed, contentDescription = null, tint = secondary) },
                            onClick = {
                                showMoreMenu = false
                                onOpenSpeedSheet()
                            },
                            modifier = Modifier.testTag("speed_selector_button")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_file_details), color = Color.White) },
                            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = Color.White) },
                            onClick = {
                                showMoreMenu = false
                                onOpenInfo()
                            },
                            modifier = Modifier.testTag("file_info_button")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_audio_tracks), color = Color.White) },
                            leadingIcon = { Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color.White) },
                            onClick = {
                                showMoreMenu = false
                                onOpenAudioSubSheet()
                            },
                            modifier = Modifier.testTag("audio_track_button")
                        )
                        if (onOpenStudyNotes != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_study_notes), color = Color.White) },
                                leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null, tint = primary) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenStudyNotes()
                                },
                                modifier = Modifier.testTag("player_study_notes_button")
                            )
                        }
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
                    }
                }
            }

            if (showStats && diagnostics != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 72.dp, end = 12.dp)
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
                    val res = if (diagnostics.width > 0 && diagnostics.height > 0) "${diagnostics.width}×${diagnostics.height}" else "—"
                    val fps = if (diagnostics.frameRate > 0f) String.format(java.util.Locale.US, "%.1f fps", diagnostics.frameRate) else "—"
                    val bitrate = if (diagnostics.bitrate > 0) "${diagnostics.bitrate / 1000} kbps" else "—"
                    listOf(
                        stringResource(R.string.player_stats_title) to "",
                        stringResource(R.string.stats_decoder) to "$dec ($hw)",
                        stringResource(R.string.stats_format) to "$format · $res",
                        stringResource(R.string.stats_fps) to fps,
                        stringResource(R.string.stats_bitrate) to bitrate,
                        stringResource(R.string.stats_dropped) to diagnostics.droppedFrames.toString()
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

            // ---------- CENTER TRANSPORT CONTROLS ----------
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
            ) {
                TransportButton(
                    icon = Icons.Default.Replay10,
                    contentDescription = stringResource(R.string.player_rewind),
                    sizeDp = 54,
                    iconSizeDp = 28,
                    container = Color.Black.copy(alpha = 0.42f),
                    border = glassBorder,
                    tint = Color.White,
                    testTag = "rewind_10s_button",
                    onClick = { onSeekByOffset(-10_000L) }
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
                    icon = Icons.Default.Forward10,
                    contentDescription = stringResource(R.string.player_forward),
                    sizeDp = 54,
                    iconSizeDp = 28,
                    container = Color.Black.copy(alpha = 0.42f),
                    border = glassBorder,
                    tint = Color.White,
                    testTag = "forward_10s_button",
                    onClick = { onSeekByOffset(10_000L) }
                )
            }

            // ---------- BOTTOM PANEL ----------
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(1.dp, glassBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                scrubPositionMs?.let { pos ->
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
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
                                text = formatTime(pos),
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
                        text = formatTime(displayPos),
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
                        text = formatTime(durationMs),
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(2.dp))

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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(glass)
                            .border(1.dp, glassBorder, RoundedCornerShape(18.dp))
                            .clickable { onUserInteraction(); onCycleAspectRatio() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("aspect_ratio_button")
                    ) {
                        Icon(
                            Icons.Default.AspectRatio,
                            contentDescription = stringResource(R.string.player_aspect_ratio),
                            tint = secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            aspectRatioLabel(aspectRatio),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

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

@Composable
private fun OverlayIconButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.32f))
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(22.dp))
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
    if (speed == speed.toInt().toFloat()) speed.toInt().toString() else speed.toString()
