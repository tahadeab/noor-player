package com.tahadeab.noorplayer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.GraphicEq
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
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.tahadeab.noorplayer.ui.components.NoorChip
import com.tahadeab.noorplayer.ui.components.NoorEmptyState
import com.tahadeab.noorplayer.ui.components.NoorThumbnail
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
        NoorEmptyState(
            icon = Icons.Outlined.LibraryMusic,
            title = if (isScanning) stringResource(R.string.rescanning) else stringResource(R.string.no_audio_title),
            description = stringResource(R.string.no_audio_desc),
            actionLabel = if (isScanning) null else stringResource(R.string.rescan),
            onAction = if (isScanning) null else onRescan,
            modifier = Modifier.fillMaxSize()
        )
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = pluralStringResource(R.plurals.count_tracks, audioFiles.size, audioFiles.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                NoorChip(
                    label = stringResource(R.string.playlists_title),
                    selected = false,
                    onClick = { showPlaylistsDialog = true },
                    icon = Icons.Outlined.QueueMusic,
                    modifier = Modifier.testTag("music_playlists_button")
                )
                NoorChip(
                    label = stringResource(R.string.music_equalizer),
                    selected = false,
                    onClick = onOpenEqualizer,
                    icon = Icons.Filled.GraphicEq,
                    modifier = Modifier.testTag("music_equalizer_button")
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("audio_files_list")
            ) {
                items(audioFiles, key = { it.id }, contentType = { "audio" }) { audio ->
                    val isCurrent = activeAudio?.id == audio.id
                    Surface(
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onPlayAudio(audio)
                                showFullAudioPlayer = true
                            }
                            .testTag("audio_item_${audio.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Box(modifier = Modifier.size(48.dp)) {
                                NoorThumbnail(
                                    item = audio,
                                    modifier = Modifier.fillMaxSize(),
                                    cornerRadius = 12.dp
                                )
                                if (isCurrent) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.Black.copy(alpha = 0.42f))
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(
                                                if (isPlaying) R.string.music_playing else R.string.music_paused
                                            ),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = audio.title,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = formatTime(audio.durationMs),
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
                shadowElevation = 10.dp,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { showFullAudioPlayer = true }
                    .testTag("mini_audio_player")
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 6.dp)
                    ) {
                        Box(modifier = Modifier.size(42.dp)) {
                            NoorThumbnail(
                                item = activeAudio,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 12.dp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                activeAudio.title,
                                fontWeight = FontWeight.SemiBold,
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
                        Surface(
                            onClick = onTogglePlayPause,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("mini_player_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.music_play_pause),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        IconButton(onClick = { playOffset(1) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.music_next),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .padding(bottom = 10.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }

        // Fullscreen Now Playing
        if (showFullAudioPlayer && activeAudio != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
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
                            onClick = { showFullAudioPlayer = false },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(40.dp)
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
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.music_now_playing),
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = activeAudio.folderName,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            onClick = {
                                if (activeLyrics != null) showLyrics = !showLyrics else pickLyrics()
                            },
                            shape = CircleShape,
                            color = if (showLyrics && activeLyrics != null) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("music_lyrics_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Subtitles,
                                    contentDescription = stringResource(R.string.music_lyrics),
                                    tint = if (showLyrics && activeLyrics != null) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = onOpenEqualizer,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.GraphicEq,
                                    contentDescription = stringResource(R.string.music_equalizer),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(0.6f))

                    if (showLyrics && activeLyrics != null) {
                        val activeIndex = activeLyrics.activeLineIndex(currentPosMs)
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
                            TextButton(onClick = { pickLyrics() }) {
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
                                    item = activeAudio,
                                    modifier = Modifier.fillMaxSize(),
                                    cornerRadius = 28.dp
                                )
                                if (activeAudio.isVideo) {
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

                    Spacer(Modifier.weight(0.7f))

                    Text(
                        text = activeAudio.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = activeAudio.folderName,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(14.dp))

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
                        Spacer(Modifier.weight(1f))
                        Text(formatTime(durationMs), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(onClick = { shuffleEnabled = !shuffleEnabled }) {
                            Icon(
                                Icons.Filled.Shuffle,
                                contentDescription = stringResource(R.string.music_shuffle),
                                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            onClick = { playOffset(-1) },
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
                            onClick = { playOffset(1) },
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
                                tint = if (repeatMode > 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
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
