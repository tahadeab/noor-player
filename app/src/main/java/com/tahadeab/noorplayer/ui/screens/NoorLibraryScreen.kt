package com.tahadeab.noorplayer.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.ui.components.NoorBadge
import com.tahadeab.noorplayer.ui.components.NoorChip
import com.tahadeab.noorplayer.ui.components.NoorEmptyState
import com.tahadeab.noorplayer.ui.components.NoorThumbnail
import com.tahadeab.noorplayer.util.Formatters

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
    onPlayUrl: (String, String) -> Unit = { _, _ -> },
    onOpenVault: () -> Unit,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    formatTime: (Long) -> String,
    formatSize: (Long) -> String
) {
    Column(modifier = Modifier.fillMaxSize().testTag("library_screen")) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(LibrarySection.entries, key = { it.name }, contentType = { "section_chip" }) { entry ->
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
                    onOpenNetworkStreamDialog = onOpenNetworkStreamDialog,
                    onPlayUrl = onPlayUrl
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
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(favorites, key = { it.id }, contentType = { "favorite" }) { item ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onPlayVideo(item) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(8.dp)
                                    ) {
                                        Box(modifier = Modifier.size(width = 104.dp, height = 64.dp)) {
                                            NoorThumbnail(
                                                item = item,
                                                modifier = Modifier.fillMaxSize(),
                                                cornerRadius = 12.dp
                                            )
                                            NoorBadge(
                                                text = Formatters.isolateLtr(formatTime(item.durationMs)),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = listOf(
                                                    item.folderName,
                                                    Formatters.isolateLtr(formatTime(item.durationMs)),
                                                    Formatters.isolateLtr(formatSize(item.fileSize))
                                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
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
                                }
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
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                    )
                                )
                        ) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = stringResource(R.string.library_vault),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.library_vault_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(Modifier.height(22.dp))
                        Surface(
                            onClick = onOpenVault,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("library_open_vault")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp)
                            ) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = stringResource(R.string.library_open_vault),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
