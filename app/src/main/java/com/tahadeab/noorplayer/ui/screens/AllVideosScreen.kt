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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.ui.components.MediaPermissionPrompt
import com.tahadeab.noorplayer.ui.components.NoorBadge
import com.tahadeab.noorplayer.ui.components.NoorChip
import com.tahadeab.noorplayer.ui.components.NoorEmptyState
import com.tahadeab.noorplayer.ui.components.NoorThumbnail

@Composable
fun AllVideosScreen(
    videos: List<MediaItemEntity>,
    onPlayVideo: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onMoveToVault: (MediaItemEntity) -> Unit,
    onOpenInfo: (MediaItemEntity) -> Unit,
    onDeleteVideo: (MediaItemEntity) -> Unit,
    formatTime: (Long) -> String,
    formatSize: (Long) -> String,
    hasPermission: Boolean = true,
    isScanning: Boolean = false,
    onRequestPermission: () -> Unit = {},
    onRescan: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    headerTitle: String? = null
) {
    var filter by remember { mutableStateOf("all") }

    if (!hasPermission) {
        MediaPermissionPrompt(
            isScanning = isScanning,
            onRequestPermission = onRequestPermission
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (onBack != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("folder_detail_back")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (headerTitle != null) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (videos.isEmpty()) {
            if (!isScanning) {
                NoorEmptyState(
                    icon = Icons.Outlined.VideoLibrary,
                    title = stringResource(R.string.no_videos_title),
                    description = stringResource(R.string.no_videos_desc),
                    actionLabel = stringResource(R.string.rescan),
                    onAction = onRescan,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.rescanning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Column
        }

        val shown = when (filter) {
            "favorites" -> videos.filter { it.isFavorite }
            "continue" -> videos.filter { it.lastPositionMs > 0L }
            else -> videos
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                NoorChip(
                    label = stringResource(R.string.filter_all, videos.size),
                    selected = filter == "all",
                    onClick = { filter = "all" }
                )
            }
            item {
                NoorChip(
                    label = stringResource(R.string.filter_favorites, videos.count { it.isFavorite }),
                    selected = filter == "favorites",
                    onClick = { filter = "favorites" }
                )
            }
            item {
                NoorChip(
                    label = stringResource(R.string.filter_continue, videos.count { it.lastPositionMs > 0L }),
                    selected = filter == "continue",
                    onClick = { filter = "continue" }
                )
            }
        }

        if (shown.isEmpty()) {
            NoorEmptyState(
                icon = if (filter == "favorites") Icons.Outlined.FavoriteBorder else Icons.Outlined.VideoLibrary,
                title = stringResource(
                    if (filter == "favorites") R.string.no_favorites_title else R.string.no_continue_title
                ),
                description = stringResource(
                    if (filter == "favorites") R.string.no_favorites_desc else R.string.no_continue_desc
                ),
                modifier = Modifier.fillMaxSize()
            )
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("all_videos_list")
        ) {
            items(shown, key = { it.id }, contentType = { "video" }) { video ->
                VideoRow(
                    video = video,
                    formatTime = formatTime,
                    formatSize = formatSize,
                    onClick = { onPlayVideo(video) },
                    onToggleFavorite = { onToggleFavorite(video) },
                    onMoveToVault = { onMoveToVault(video) },
                    onOpenInfo = { onOpenInfo(video) },
                    onDelete = { onDeleteVideo(video) }
                )
            }
        }
    }
}

@Composable
private fun VideoRow(
    video: MediaItemEntity,
    formatTime: (Long) -> String,
    formatSize: (Long) -> String,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToVault: () -> Unit,
    onOpenInfo: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember(video.id) { mutableStateOf(false) }
    val hasPlayed = video.lastPositionMs > 0L
    val progress = if (video.durationMs > 0L) (video.lastPositionMs.toFloat() / video.durationMs) else 0f

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("video_item_${video.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 124.dp, height = 74.dp)
            ) {
                NoorThumbnail(
                    item = video,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 13.dp
                )
                if (video.durationMs > 0L) {
                    NoorBadge(
                        text = formatTime(video.durationMs),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                    )
                }
                if (video.resolution.isNotBlank()) {
                    NoorBadge(
                        text = video.resolution,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp),
                        container = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                        content = MaterialTheme.colorScheme.onPrimary
                    )
                }
                if (hasPlayed) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (video.isVideo) {
                        "${video.folderName} · ${formatSize(video.fileSize)}"
                    } else {
                        formatSize(video.fileSize)
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("video_menu_${video.id}")
                ) {
                    Icon(
                        Icons.Filled.MoreHoriz,
                        contentDescription = stringResource(R.string.menu_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (hasPlayed) R.string.action_resume else R.string.action_play_video
                                )
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onClick()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (video.isFavorite) R.string.action_remove_favorite else R.string.action_add_favorite
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (video.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            showMenu = false
                            onToggleFavorite()
                        }
                    )
                    if (video.isVideo) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_move_to_vault)) },
                            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onMoveToVault()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_properties)) },
                        leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onOpenInfo()
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}
