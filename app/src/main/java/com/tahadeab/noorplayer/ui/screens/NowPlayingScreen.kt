package com.tahadeab.noorplayer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.playback.AbLoopState
import com.tahadeab.noorplayer.playback.lyrics.LrcDocument
import com.tahadeab.noorplayer.playback.lyrics.LrcParser
import com.tahadeab.noorplayer.playback.subtitles.SubtitleParser
import com.tahadeab.noorplayer.ui.components.NoorThumbnail
import com.tahadeab.noorplayer.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen Now Playing experience: artwork-tinted gradient, large rounded cover,
 * left-to-right seek bar, transport controls, quick pills (Equalizer, synced LRC lyrics,
 * Up Next queue, Favorite) and an expandable queue panel.
 */
@Composable
fun NowPlayingScreen(
    item: MediaItemEntity,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    queue: List<MediaItemEntity>,
    audioFiles: List<MediaItemEntity>,
    formatTime: (Long) -> String,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenEqualizer: () -> Unit,
    onPlayAudio: (MediaItemEntity) -> Unit,
    onPlayNextTrack: (MediaItemEntity) -> Unit,
    onClearQueue: () -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onDismiss: () -> Unit,
    skipSilenceEnabled: Boolean = false,
    onToggleSkipSilence: () -> Unit = {},
    abLoopState: AbLoopState = AbLoopState(),
    onCycleAbLoop: () -> Unit = {},
    sleepTimerRemainingMs: Long? = null,
    sleepTimerEndOfTrack: Boolean = false,
    onOpenSleepTimer: () -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveQueueItem: (MediaItemEntity) -> Unit = {},
    onSaveQueueAsPlaylist: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(0) } // 0 off, 1 all, 2 one
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSavePlaylistDialog by remember { mutableStateOf(false) }
    var playlistNameInput by remember { mutableStateOf("") }
    var lrcDocument by remember(item.id) { mutableStateOf<LrcDocument?>(null) }

    val lrcPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    val parsed = withContext(Dispatchers.Default) {
                        LrcParser.parse(SubtitleParser.decodeBytes(bytes))
                    }
                    if (parsed.lines.isNotEmpty()) {
                        lrcDocument = parsed
                        showLyrics = true
                    }
                }
            }
        }
    }

    BackHandler { onDismiss() }

    if (showSavePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showSavePlaylistDialog = false },
            title = { Text(stringResource(R.string.music_queue_save_playlist)) },
            text = {
                OutlinedTextField(
                    value = playlistNameInput,
                    onValueChange = { playlistNameInput = it },
                    label = { Text(stringResource(R.string.music_queue_playlist_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_playlist_name_field")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = playlistNameInput.trim()
                        if (name.isNotEmpty()) {
                            onSaveQueueAsPlaylist(name)
                            showSavePlaylistDialog = false
                            playlistNameInput = ""
                            showQueue = false
                        }
                    },
                    enabled = playlistNameInput.isNotBlank(),
                    modifier = Modifier.testTag("queue_playlist_save_confirm")
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePlaylistDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    val currentIndex = audioFiles.indexOfFirst { it.id == item.id }
    fun pickAdjacent(delta: Int) {
        if (audioFiles.isEmpty()) return
        val target = if (currentIndex < 0) 0 else (currentIndex + delta + audioFiles.size) % audioFiles.size
        onPlayAudio(audioFiles[target])
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .testTag("full_audio_player_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.ExpandMore,
                            contentDescription = stringResource(R.string.music_collapse),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(2f)
                ) {
                    Text(
                        text = stringResource(R.string.music_now_playing),
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = item.folderName.ifBlank { stringResource(R.string.music_unknown_album) },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = { if (lrcDocument != null) showLyrics = !showLyrics else lrcPicker.launch(arrayOf("*/*")) },
                    shape = CircleShape,
                    color = if (showLyrics && lrcDocument != null) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("music_lyrics_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Subtitles,
                            contentDescription = stringResource(R.string.music_lyrics),
                            tint = if (showLyrics && lrcDocument != null) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.weight(0.5f))

            if (showLyrics && lrcDocument != null) {
                val activeLyrics = lrcDocument
                val activeIndex = activeLyrics?.activeLineIndex(currentPosMs) ?: 0
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            RoundedCornerShape(24.dp)
                        )
                        .padding(12.dp)
                        .testTag("music_lyrics_panel")
                ) {
                    if (activeLyrics != null) {
                        val heading = listOfNotNull(activeLyrics.title, activeLyrics.artist).joinToString(" — ")
                        if (heading.isNotBlank()) {
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(
                                count = activeLyrics.lines.size,
                                key = { index -> index },
                                contentType = { "lyric_line" }
                            ) { index ->
                                val line = activeLyrics.lines[index]
                                val isActive = index == activeIndex
                                Text(
                                    text = line.text,
                                    textAlign = TextAlign.Center,
                                    fontSize = if (isActive) 17.sp else 14.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSeek((line.timeMs + activeLyrics.offsetMs).coerceAtLeast(0L)) }
                                        .padding(vertical = 6.dp, horizontal = 8.dp)
                                )
                            }
                        }
                    }
                    TextButton(onClick = { lrcPicker.launch(arrayOf("*/*")) }) {
                        Text(stringResource(R.string.music_lyrics_change), fontSize = 12.sp)
                    }
                }
            } else {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(28.dp),
                    shadowElevation = 14.dp,
                    modifier = Modifier.size(236.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        NoorThumbnail(
                            item = item,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 28.dp
                        )
                        if (item.isVideo) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                            ) {
                                Icon(
                                    Icons.Filled.MusicNote,
                                    contentDescription = stringResource(R.string.music_album_art),
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(0.6f))

            Text(
                text = item.title,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = listOf(
                    musicArtist(item, stringResource(R.string.music_unknown_artist)),
                    musicAlbum(item, stringResource(R.string.music_unknown_album))
                ).joinToString(" · "),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(12.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Slider(
                    value = currentPosMs.toFloat().coerceIn(0f, if (durationMs > 0) durationMs.toFloat() else 1000f),
                    onValueChange = { onSeek(it.toLong()) },
                    valueRange = 0f..(if (durationMs > 0) durationMs.toFloat() else 1000f),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = Formatters.isolateLtr(formatTime(currentPosMs)),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = Formatters.isolateLtr(formatTime(durationMs)),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = { shuffleEnabled = !shuffleEnabled },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Filled.Shuffle,
                        contentDescription = stringResource(R.string.music_shuffle),
                        tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = {
                        if (shuffleEnabled && audioFiles.size > 1) {
                            val candidates = audioFiles.filterNot { it.id == item.id }
                            candidates.randomOrNull()?.let(onPlayAudio)
                        } else {
                            pickAdjacent(-1)
                        }
                    },
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.SkipPrevious,
                            contentDescription = stringResource(R.string.music_previous),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 8.dp,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.music_play_pause),
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Surface(
                    onClick = {
                        if (shuffleEnabled && audioFiles.size > 1) {
                            val candidates = audioFiles.filterNot { it.id == item.id }
                            candidates.randomOrNull()?.let(onPlayAudio)
                        } else {
                            pickAdjacent(1)
                        }
                    },
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.music_next),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { repeatMode = (repeatMode + 1) % 3 },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        if (repeatMode == 2) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        contentDescription = stringResource(
                            when (repeatMode) {
                                2 -> R.string.music_repeat_one
                                1 -> R.string.music_repeat_all
                                else -> R.string.music_repeat_off
                            }
                        ),
                        tint = if (repeatMode > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            val abLoopLabel = when (abLoopState.phase) {
                AbLoopState.Phase.OFF -> stringResource(R.string.player_ab_loop)
                AbLoopState.Phase.A_SET -> stringResource(R.string.ab_loop_set_b_short)
                AbLoopState.Phase.ACTIVE -> stringResource(R.string.ab_loop_active)
            }
            val sleepTimerLabel = when {
                sleepTimerRemainingMs != null ->
                    Formatters.isolateLtr(Formatters.formatDuration(sleepTimerRemainingMs))
                sleepTimerEndOfTrack -> stringResource(R.string.sleep_timer_end_of_track)
                else -> stringResource(R.string.sleep_timer)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                NowPlayingPill(
                    icon = Icons.Filled.GraphicEq,
                    label = stringResource(R.string.music_equalizer),
                    active = false,
                    onClick = onOpenEqualizer,
                    testTag = "now_playing_equalizer_button"
                )
                NowPlayingPill(
                    icon = Icons.Filled.Subtitles,
                    label = stringResource(R.string.music_lyrics),
                    active = showLyrics && lrcDocument != null,
                    onClick = { if (lrcDocument != null) showLyrics = !showLyrics else lrcPicker.launch(arrayOf("*/*")) },
                    testTag = "now_playing_lyrics_pill"
                )
                NowPlayingPill(
                    icon = Icons.Filled.QueueMusic,
                    label = stringResource(R.string.music_queue_title),
                    active = showQueue,
                    onClick = { showQueue = !showQueue },
                    testTag = "now_playing_queue_button"
                )
                NowPlayingPill(
                    icon = if (item.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    label = stringResource(R.string.music_toggle_favorite),
                    active = item.isFavorite,
                    onClick = { onToggleFavorite(item) },
                    testTag = "now_playing_favorite_button"
                )
                NowPlayingPill(
                    icon = Icons.Filled.VolumeOff,
                    label = stringResource(R.string.player_skip_silence),
                    active = skipSilenceEnabled,
                    onClick = onToggleSkipSilence,
                    testTag = "now_playing_skip_silence_button"
                )
                NowPlayingPill(
                    icon = Icons.Filled.Repeat,
                    label = abLoopLabel,
                    active = abLoopState.phase != AbLoopState.Phase.OFF,
                    onClick = onCycleAbLoop,
                    testTag = "now_playing_ab_loop_button"
                )
                NowPlayingPill(
                    icon = Icons.Filled.Bedtime,
                    label = sleepTimerLabel,
                    active = sleepTimerRemainingMs != null || sleepTimerEndOfTrack,
                    onClick = onOpenSleepTimer,
                    testTag = "now_playing_sleep_timer_button"
                )
            }

            Spacer(Modifier.height(8.dp))
        }

        if (showQueue) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .testTag("now_playing_queue_panel")
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.music_queue),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (queue.isNotEmpty()) {
                            TextButton(
                                onClick = { showSavePlaylistDialog = true },
                                modifier = Modifier.testTag("queue_save_playlist_button")
                            ) {
                                Text(stringResource(R.string.music_queue_save_playlist), fontSize = 12.sp)
                            }
                            TextButton(onClick = onClearQueue) {
                                Text(stringResource(R.string.music_queue_clear), fontSize = 12.sp)
                            }
                        }
                    }
                    if (queue.isEmpty()) {
                        Text(
                            text = stringResource(R.string.music_queue_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.height(220.dp)) {
                            itemsIndexed(queue, key = { _, queued -> queued.id }) { index, queued ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onPlayNextTrack(queued)
                                            showQueue = false
                                        }
                                        .padding(vertical = 8.dp, horizontal = 6.dp)
                                ) {
                                    NoorThumbnail(
                                        item = queued,
                                        modifier = Modifier.size(38.dp),
                                        cornerRadius = 10.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = queued.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = queued.folderName,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = Formatters.isolateLtr(formatTime(queued.durationMs)),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    IconButton(
                                        onClick = { if (index > 0) onMoveQueueItem(index, index - 1) },
                                        enabled = index > 0,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("queue_item_up_$index")
                                    ) {
                                        Icon(
                                            Icons.Filled.ArrowUpward,
                                            contentDescription = stringResource(R.string.music_queue_move_up),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { if (index < queue.lastIndex) onMoveQueueItem(index, index + 1) },
                                        enabled = index < queue.lastIndex,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("queue_item_down_$index")
                                    ) {
                                        Icon(
                                            Icons.Filled.ArrowDownward,
                                            contentDescription = stringResource(R.string.music_queue_move_down),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveQueueItem(queued) },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("queue_item_remove_$index")
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = stringResource(R.string.music_queue_remove),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .height(46.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

internal fun musicArtist(item: MediaItemEntity, fallback: String): String {
    if (item.artist.isNotBlank()) return item.artist.trim()
    val title = item.title
    val idx = title.indexOf(" - ")
    return if (idx > 0) title.substring(0, idx).trim().ifBlank { fallback } else fallback
}

internal fun musicAlbum(item: MediaItemEntity, fallback: String): String =
    item.album.trim().ifBlank { item.folderName.trim() }.ifBlank { fallback }
