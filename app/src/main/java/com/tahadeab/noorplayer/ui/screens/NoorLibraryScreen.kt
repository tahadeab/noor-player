package com.tahadeab.noorplayer.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.ui.components.NoorChip
import com.tahadeab.noorplayer.ui.components.NoorEmptyState
import com.tahadeab.noorplayer.ui.components.NoorMediaCard

enum class LibrarySection(val labelRes: Int, val testTag: String) {
    FOLDERS(R.string.library_folders, "library_folders"),
    STREAMS(R.string.library_streams, "library_streams"),
    FAVORITES(R.string.library_favorites, "library_favorites"),
    VAULT(R.string.library_vault, "library_vault")
}

/**
 * Library hub: folders, saved streams, favourites and the private vault entry point.
 * On tablets this sits next to the navigation rail; the section chips remain reachable.
 */
@Composable
fun NoorLibraryScreen(
    section: LibrarySection,
    onSectionChange: (LibrarySection) -> Unit,
    videos: List<MediaItemEntity>,
    filteredVideos: List<MediaItemEntity>,
    favorites: List<MediaItemEntity>,
    streams: List<MediaItemEntity>,
    selectedFolder: String?,
    hasVideoPermission: Boolean,
    isScanning: Boolean,
    onFolderClick: (String) -> Unit,
    onFolderBack: () -> Unit,
    onPlayVideo: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onMoveToVault: (MediaItemEntity) -> Unit,
    onOpenInfo: (MediaItemEntity) -> Unit,
    onDeleteVideo: (MediaItemEntity) -> Unit,
    onPlayStream: (MediaItemEntity) -> Unit,
    onRemoveStream: (MediaItemEntity) -> Unit,
    onOpenNetworkStreamDialog: () -> Unit,
    onOpenVault: () -> Unit,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    formatTime: (Long) -> String,
    formatSize: (Long) -> String
) {
    Column(modifier = Modifier.fillMaxSize().testTag("library_screen")) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            LibrarySection.entries.forEach { entry ->
                NoorChip(
                    label = stringResource(entry.labelRes),
                    selected = entry == section,
                    onClick = { onSectionChange(entry) },
                    modifier = Modifier.testTag(entry.testTag)
                )
            }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            when (section) {
                LibrarySection.FOLDERS -> {
                    if (selectedFolder != null) {
                        FolderDetailScreen(
                            folderName = selectedFolder,
                            videos = filteredVideos,
                            onPlayVideo = onPlayVideo,
                            onToggleFavorite = onToggleFavorite,
                            onMoveToVault = onMoveToVault,
                            onOpenInfo = onOpenInfo,
                            onDeleteVideo = onDeleteVideo,
                            formatTime = formatTime,
                            formatSize = formatSize
                        )
                    } else {
                        LocalFoldersScreen(
                            videos = videos,
                            onFolderClick = onFolderClick,
                            hasPermission = hasVideoPermission,
                            isScanning = isScanning,
                            onRequestPermission = onRequestPermission,
                            onRescan = onRescan
                        )
                    }
                }
                LibrarySection.STREAMS -> OnlineStreamsScreen(
                    streams = streams,
                    onPlayStream = onPlayStream,
                    onRemoveStream = onRemoveStream,
                    onOpenNetworkStreamDialog = onOpenNetworkStreamDialog
                )
                LibrarySection.FAVORITES -> {
                    if (favorites.isEmpty()) {
                        NoorEmptyState(
                            icon = Icons.Outlined.FavoriteBorder,
                            title = stringResource(R.string.library_favorites_empty),
                            description = stringResource(R.string.library_favorites_empty_desc),
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(favorites, key = { it.id }) { item ->
                                NoorMediaCard(
                                    title = item.title,
                                    subtitle = listOf(item.folderName, formatTime(item.durationMs), formatSize(item.fileSize))
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    leading = {
                                        Icon(
                                            Icons.Outlined.Movie,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    },
                                    trailing = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { onToggleFavorite(item) }) {
                                                Icon(
                                                    Icons.Filled.Favorite,
                                                    contentDescription = stringResource(R.string.favorite_remove),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = { onDeleteVideo(item) }) {
                                                Icon(
                                                    Icons.Outlined.Delete,
                                                    contentDescription = stringResource(R.string.delete),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    },
                                    onClick = { onPlayVideo(item) }
                                )
                            }
                        }
                    }
                }
                LibrarySection.VAULT -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.library_vault),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.library_vault_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        NoorChip(
                            label = stringResource(R.string.library_open_vault),
                            selected = true,
                            onClick = onOpenVault,
                            modifier = Modifier.testTag("library_open_vault")
                        )
                    }
                }
            }
        }
    }
}
