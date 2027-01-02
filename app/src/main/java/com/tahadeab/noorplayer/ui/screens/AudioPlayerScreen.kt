package com.tahadeab.noorplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.db.PlaylistEntity
import com.tahadeab.noorplayer.ui.components.AddToPlaylistDialog
import com.tahadeab.noorplayer.ui.components.MediaPermissionPrompt
import com.tahadeab.noorplayer.ui.components.NoorChip
import com.tahadeab.noorplayer.ui.components.NoorEmptyState
import com.tahadeab.noorplayer.ui.components.NoorThumbnail
import com.tahadeab.noorplayer.ui.components.PlaylistsDialog
import com.tahadeab.noorplayer.util.Formatters

private enum class MusicTab(val labelRes: Int, val testTag: String) {
    TRACKS(R.string.music_tab_tracks, "music_tab_tracks"),
    ARTISTS(R.string.music_tab_artists, "music_tab_artists"),
    ALBUMS(R.string.music_tab_albums, "music_tab_albums"),
    FOLDERS(R.string.music_tab_folders, "music_tab_folders"),
    PLAYLISTS(R.string.music_tab_playlists, "music_tab_playlists")
}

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
    onLoadPlaylistSongs: (Long, (List<MediaItemEntity>) -> Unit) -> Unit = { _, _ -> },
    onOpenNowPlaying: () -> Unit = {},
    onPlayNext: (MediaItemEntity) -> Unit = {},
    onToggleFavorite: (MediaItemEntity) -> Unit = {},
    onOpenTrackInfo: (MediaItemEntity) -> Unit = {},
    onEditTags: (MediaItemEntity) -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf(MusicTab.TRACKS) }
    var showPlaylistsDialog by remember { mutableStateOf(false) }
    var addToPlaylistFor by remember { mutableStateOf<MediaItemEntity?>(null) }
    var loadedPlaylist by remember { mutableStateOf<Pair<Long, List<MediaItemEntity>>?>(null) }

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

    val unknownArtist = stringResource(R.string.music_unknown_artist)
    val unknownAlbum = stringResource(R.string.music_unknown_album)

    fun playTrack(audio: MediaItemEntity) {
        onPlayAudio(audio)
        onOpenNowPlaying()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header actions (track count lives in the top bar subtitle; not duplicated here).
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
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

        // Structured library tabs.
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp)
        ) {
            MusicTab.entries.forEach { tab ->
                NoorChip(
                    label = stringResource(tab.labelRes),
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    modifier = Modifier.testTag(tab.testTag)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when (selectedTab) {
            MusicTab.TRACKS -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("audio_files_list")
            ) {
                items(audioFiles, key = { it.id }, contentType = { "audio" }) { audio ->
                    TrackRow(
                        audio = audio,
                        isCurrent = activeAudio?.id == audio.id,
                        isPlaying = isPlaying,
                        unknownArtist = unknownArtist,
                        unknownAlbum = unknownAlbum,
                        formatTime = formatTime,
                        onPlay = { playTrack(audio) },
                        onPlayNext = { onPlayNext(audio) },
                        onAddToPlaylist = { addToPlaylistFor = audio },
                        onToggleFavorite = { onToggleFavorite(audio) },
                        onOpenInfo = { onOpenTrackInfo(audio) },
                        onEditTags = { onEditTags(audio) }
                    )
                }
            }

            MusicTab.ARTISTS, MusicTab.ALBUMS, MusicTab.FOLDERS -> {
                val unknownLabel = when (selectedTab) {
                    MusicTab.ARTISTS -> unknownArtist
                    MusicTab.FOLDERS -> unknownAlbum
                    else -> unknownAlbum
                }
                val grouped = audioFiles.groupBy { audio ->
                    when (selectedTab) {
                        MusicTab.ARTISTS -> musicArtist(audio, unknownLabel)
                        MusicTab.ALBUMS -> musicAlbum(audio, unknownLabel)
                        else -> audio.folderName.trim().ifBlank { unknownLabel }
                    }
                }.toSortedMap(java.lang.String.CASE_INSENSITIVE_ORDER)
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("audio_grouped_list")
                ) {
                    grouped.forEach { (groupName, tracks) ->
                        item(key = "header_$groupName", contentType = "header") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp)
                            ) {
                                Text(
                                    text = groupName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = tracks.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(tracks, key = { it.id }, contentType = { "audio" }) { audio ->
                            TrackRow(
                                audio = audio,
                                isCurrent = activeAudio?.id == audio.id,
                                isPlaying = isPlaying,
                                unknownArtist = unknownArtist,
                                unknownAlbum = unknownAlbum,
                                formatTime = formatTime,
                                onPlay = { playTrack(audio) },
                                onPlayNext = { onPlayNext(audio) },
                                onAddToPlaylist = { addToPlaylistFor = audio },
                                onToggleFavorite = { onToggleFavorite(audio) },
                                onOpenInfo = { onOpenTrackInfo(audio) },
                                onEditTags = { onEditTags(audio) }
                            )
                        }
                    }
                }
            }

            MusicTab.PLAYLISTS -> {
                val loaded = loadedPlaylist
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("audio_playlists_list")
                ) {
                    item(key = "playlists_manage") {
                        Surface(
                            onClick = { showPlaylistsDialog = true },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.QueueMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.music_manage_playlists),
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                    if (playlists.isEmpty()) {
                        item(key = "playlists_empty") {
                            Text(
                                text = stringResource(R.string.playlist_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        }
                    } else {
                        items(playlists, key = { "playlist_${it.playlistId}" }) { playlist ->
                            Surface(
                                onClick = {
                                    onLoadPlaylistSongs(playlist.playlistId) { songs ->
                                        loadedPlaylist = playlist.playlistId to songs
                                    }
                                },
                                color = if (loaded?.first == playlist.playlistId)
                                    MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("music_playlist_${playlist.playlistId}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.playlist_play),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = playlist.name,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = if (loaded?.first == playlist.playlistId)
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        if (loaded != null) {
                            val playlistName = playlists.firstOrNull { it.playlistId == loaded.first }?.name.orEmpty()
                            item(key = "loaded_header_${loaded.first}") {
                                Text(
                                    text = playlistName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                )
                            }
                            if (loaded.second.isEmpty()) {
                                item(key = "loaded_empty_${loaded.first}") {
                                    Text(
                                        text = stringResource(R.string.playlist_no_songs),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                }
                            } else {
                                items(loaded.second, key = { "loaded_${it.id}" }) { audio ->
                                    TrackRow(
                                        audio = audio,
                                        isCurrent = activeAudio?.id == audio.id,
                                        isPlaying = isPlaying,
                                        unknownArtist = unknownArtist,
                                        unknownAlbum = unknownAlbum,
                                        formatTime = formatTime,
                                        onPlay = { playTrack(audio) },
                                        onPlayNext = { onPlayNext(audio) },
                                        onAddToPlaylist = { addToPlaylistFor = audio },
                                        onToggleFavorite = { onToggleFavorite(audio) },
                                        onOpenInfo = { onOpenTrackInfo(audio) },
                                        onEditTags = { onEditTags(audio) }
                                    )
                                }
                            }
                        }
                    }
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
                onOpenNowPlaying()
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

@Composable
private fun TrackRow(
    audio: MediaItemEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    unknownArtist: String,
    unknownAlbum: String,
    formatTime: (Long) -> String,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenInfo: () -> Unit,
    onEditTags: () -> Unit = {}
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
            .testTag("audio_item_${audio.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 8.dp, bottom = 8.dp)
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
                    text = listOf(
                        musicArtist(audio, unknownArtist),
                        musicAlbum(audio, unknownAlbum)
                    ).joinToString(" · "),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = Formatters.isolateLtr(formatTime(audio.durationMs)),
                fontSize = 11.sp,
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag("audio_item_menu_${audio.id}")
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.player_more),
                        tint = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_play_next)) },
                        leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onPlayNext()
                        },
                        modifier = Modifier.testTag("audio_play_next_${audio.id}")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_add_to)) },
                        leadingIcon = { Icon(Icons.Outlined.QueueMusic, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onAddToPlaylist()
                        },
                        modifier = Modifier.testTag("audio_add_playlist_${audio.id}")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_toggle_favorite)) },
                        leadingIcon = {
                            Icon(
                                if (audio.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleFavorite()
                        },
                        modifier = Modifier.testTag("audio_favorite_${audio.id}")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.audio_tags_edit)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onEditTags()
                        },
                        modifier = Modifier.testTag("audio_edit_tags_${audio.id}")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_track_info)) },
                        leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onOpenInfo()
                        },
                        modifier = Modifier.testTag("audio_info_${audio.id}")
                    )
                }
            }
        }
    }
}
