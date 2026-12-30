package com.tahadeab.noorplayer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.db.PlaylistEntity
import com.tahadeab.noorplayer.playback.lyrics.LrcDocument
import com.tahadeab.noorplayer.playback.lyrics.LrcParser
import com.tahadeab.noorplayer.playback.subtitles.SubtitleParser
import com.tahadeab.noorplayer.ui.components.AddToPlaylistDialog
import com.tahadeab.noorplayer.ui.components.MediaPermissionPrompt
import com.tahadeab.noorplayer.ui.components.PlaylistsDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

@Composable
fun AudioPlayerScreen(
    audioFiles: List<MediaItemEntity>,
    activeAudio: MediaItemEntity?,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    onPlayAudio: (MediaItemEntity) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenEqualizer: () -> Unit,
    formatTime: (Long) -> String,
    hasPermission: Boolean = true,
    isScanning: Boolean = false,
    onRequestPermission: () -> Unit = {},
    onRescan: () -> Unit = {},
    playlists: List<PlaylistEntity> = emptyList(),
    onCreatePlaylist: (String) -> Unit = {},
    onDeletePlaylist: (Long) -> Unit = {},
    onAddToPlaylist: (Long, String) -> Unit = { _, _ -> },
    onRemoveFromPlaylist: (Long, String) -> Unit = { _, _ -> },
    onLoadPlaylistSongs: (Long, (List<MediaItemEntity>) -> Unit) -> Unit = { _, _ -> }
) {
    var showFullAudioPlayer by remember { mutableStateOf(false) }
    var showPlaylistsDialog by remember { mutableStateOf(false) }
    var addToPlaylistFor by remember { mutableStateOf<MediaItemEntity?>(null) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(0) } // 0 off, 1 all, 2 one
    var lrcDocument by remember { mutableStateOf<LrcDocument?>(null) }
    var lyricsForTrackId by remember { mutableStateOf<String?>(null) }
    var showLyrics by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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
                        lyricsForTrackId = activeAudio?.id
                        showLyrics = true
                    }
                }
            }
        }
    }
    fun pickLyrics() {
        lrcPicker.launch(arrayOf("*/*"))
    }
    val activeLyrics = lrcDocument?.takeIf { lyricsForTrackId == activeAudio?.id }

    BackHandler(enabled = showFullAudioPlayer) {
        showFullAudioPlayer = false
    }

    if (!hasPermission) {
        MediaPermissionPrompt(
            isScanning = isScanning,
            onRequestPermission = onRequestPermission
        )
        return
    }

    if (audioFiles.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = if (isScanning) stringResource(R.string.rescanning) else stringResource(R.string.no_audio_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!isScanning) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.no_audio_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(onClick = onRescan) {
                        Text(stringResource(R.string.rescan))
                    }
                }
            }
        }
        return
    }

    val currentIndex = audioFiles.indexOfFirst { it.id == activeAudio?.id }

    fun playOffset(delta: Int) {
        if (audioFiles.isEmpty()) return
        if (shuffleEnabled && audioFiles.size > 1) {
            var idx = currentIndex
            while (idx == currentIndex) idx = Random.nextInt(audioFiles.size)
            onPlayAudio(audioFiles[idx])
            return
        }
        val target = if (currentIndex < 0) 0 else (currentIndex + delta + audioFiles.size) % audioFiles.size
        onPlayAudio(audioFiles[target])
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pluralStringResource(R.plurals.count_tracks, audioFiles.size, audioFiles.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { showPlaylistsDialog = true },
                    modifier = Modifier.testTag("music_playlists_button")
                ) {
                    Icon(Icons.Outlined.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.playlists_title))
                }
                TextButton(
                    onClick = onOpenEqualizer,
                    modifier = Modifier.testTag("music_equalizer_button")
                ) {
                    Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.music_equalizer))
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("audio_files_list")
            ) {
                items(audioFiles, key = { it.id }) { audio ->
                    val isCurrent = activeAudio?.id == audio.id

                    Surface(
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onPlayAudio(audio)
                                showFullAudioPlayer = true
                            }
                            .testTag("audio_item_${audio.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = if (isCurrent) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = audio.title,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${audio.resolution} · ${formatTime(audio.durationMs)}",
                                    fontSize = 12.sp,
                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = { addToPlaylistFor = audio },
                                modifier = Modifier.testTag("audio_add_playlist_${audio.id}")
                            ) {
                                Icon(
                                    Icons.Outlined.QueueMusic,
                                    contentDescription = stringResource(R.string.playlist_add_to),
                                    tint = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (isCurrent) {
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(
                                        if (isPlaying) R.string.music_playing else R.string.music_paused
                                    ),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Mini player bar
        if (activeAudio != null && !showFullAudioPlayer) {
            val progress = if (durationMs > 0) (currentPosMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 3.dp,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .align(Alignment.BottomCenter)
                    .clickable { showFullAudioPlayer = true }
                    .testTag("mini_audio_player")
            ) {
                Column {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                activeAudio.title,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                formatTime(currentPosMs) + " / " + formatTime(durationMs),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(onClick = { playOffset(-1) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.music_previous),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("mini_player_play_pause")
                        ) {
                            Icon(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.music_play_pause),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        IconButton(onClick = { playOffset(1) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.music_next),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen Now Playing sheet
        if (showFullAudioPlayer && activeAudio != null) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("full_audio_player_screen")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(onClick = { showFullAudioPlayer = false }) {
                            Icon(
                                Icons.Outlined.ExpandMore,
                                contentDescription = stringResource(R.string.music_collapse),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.music_now_playing),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                if (activeLyrics != null) showLyrics = !showLyrics else pickLyrics()
                            },
                            modifier = Modifier.testTag("music_lyrics_button")
                        ) {
                            Icon(
                                Icons.Filled.Subtitles,
                                contentDescription = stringResource(R.string.music_lyrics),
                                tint = if (showLyrics && activeLyrics != null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onOpenEqualizer) {
                            Icon(
                                Icons.Outlined.GraphicEq,
                                contentDescription = stringResource(R.string.music_equalizer),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(0.6f))

                    if (showLyrics && activeLyrics != null) {
                        val activeIndex = activeLyrics.activeLineIndex(currentPosMs)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(10.dp)
                                .testTag("music_lyrics_panel")
                        ) {
                            val heading = listOfNotNull(activeLyrics.title, activeLyrics.artist).joinToString(" — ")
                            if (heading.isNotBlank()) {
                                Text(
                                    text = heading,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                items(activeLyrics.lines.size) { index ->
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
                            TextButton(onClick = { pickLyrics() }) {
                                Text(stringResource(R.string.music_lyrics_change), fontSize = 12.sp)
                            }
                        }
                    } else {
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = stringResource(R.string.music_album_art),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(88.dp)
                        )
                    }
                    }

                    Spacer(modifier = Modifier.weight(0.7f))

                    Text(
                        text = activeAudio.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${activeAudio.folderName} · ${activeAudio.resolution}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Slider(
                        value = currentPosMs.toFloat().coerceIn(0f, if (durationMs > 0) durationMs.toFloat() else 1000f),
                        onValueChange = { onSeek(it.toLong()) },
                        valueRange = 0f..(if (durationMs > 0) durationMs.toFloat() else 1000f),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                        )
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(formatTime(currentPosMs), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.weight(1f))
                        Text(formatTime(durationMs), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(onClick = { shuffleEnabled = !shuffleEnabled }) {
                            Icon(
                                Icons.Filled.Shuffle,
                                contentDescription = stringResource(R.string.music_shuffle),
                                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { playOffset(-1) }, modifier = Modifier.size(52.dp)) {
                            Icon(
                                Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.music_previous),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable { onTogglePlayPause() }
                        ) {
                            Icon(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.music_play_pause),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        IconButton(onClick = { playOffset(1) }, modifier = Modifier.size(52.dp)) {
                            Icon(
                                Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.music_next),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        IconButton(onClick = { repeatMode = (repeatMode + 1) % 3 }) {
                            Icon(
                                if (repeatMode == 2) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                contentDescription = stringResource(
                                    when (repeatMode) {
                                        2 -> R.string.music_repeat_one
                                        1 -> R.string.music_repeat_all
                                        else -> R.string.music_repeat_off
                                    }
                                ),
                                tint = if (repeatMode > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }

    if (showPlaylistsDialog) {
        PlaylistsDialog(
            playlists = playlists,
            onLoadSongs = onLoadPlaylistSongs,
            onPlaySong = { song ->
                onPlayAudio(song)
                showFullAudioPlayer = true
            },
            onCreate = onCreatePlaylist,
            onDelete = onDeletePlaylist,
            onRemoveFromPlaylist = onRemoveFromPlaylist,
            onDismiss = { showPlaylistsDialog = false }
        )
    }

    addToPlaylistFor?.let { song ->
        AddToPlaylistDialog(
            playlists = playlists,
            onAdd = { playlistId -> onAddToPlaylist(playlistId, song.id) },
            onDismiss = { addToPlaylistFor = null }
        )
    }
}
