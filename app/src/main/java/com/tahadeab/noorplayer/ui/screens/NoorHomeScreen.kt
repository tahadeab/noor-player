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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.ui.components.NoorEmptyState
import com.tahadeab.noorplayer.ui.components.NoorSectionHeader
import com.tahadeab.noorplayer.ui.components.NoorSwitchRow

@Composable
fun NoorHomeScreen(
    videos: List<MediaItemEntity>,
    audio: List<MediaItemEntity>,
    homeSections: List<String>,
    hasVideoPermission: Boolean,
    isScanning: Boolean,
    onPlayVideo: (MediaItemEntity) -> Unit,
    onPlayAudio: (MediaItemEntity) -> Unit,
    onOpenStreams: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCast: () -> Unit,
    onRescan: () -> Unit,
    onRequestPermission: () -> Unit,
    onToggleSection: (String) -> Unit,
    onResetSections: () -> Unit,
    formatTime: (Long) -> String,
    formatSize: (Long) -> String
) {
    var showCustomize by remember { mutableStateOf(false) }

    val continueWatching = remember(videos) {
        videos.filter { it.lastPositionMs > 0L && it.lastPositionMs < it.durationMs }
            .sortedByDescending { it.lastPositionMs }
            .take(8)
    }
    val recentlyAdded = remember(videos) {
        videos.sortedByDescending { it.dateAdded }.take(10)
    }
    val continueListening = remember(audio) {
        audio.filter { it.lastPositionMs > 0L }.sortedByDescending { it.lastPositionMs }.take(8)
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen")
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_greeting),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.home_subtitle, videos.size, audio.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showCustomize = true },
                    modifier = Modifier.testTag("home_customize_button")
                ) {
                    Icon(
                        Icons.Outlined.Tune,
                        contentDescription = stringResource(R.string.home_sections_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (!hasVideoPermission && videos.isEmpty()) {
            item {
                NoorEmptyState(
                    icon = Icons.Outlined.VideoLibrary,
                    title = stringResource(R.string.home_empty_title),
                    description = stringResource(R.string.home_empty_desc),
                    actionLabel = stringResource(R.string.permission_grant),
                    onAction = onRequestPermission
                )
            }
        }

        if ("continue_watching" in homeSections && continueWatching.isNotEmpty()) {
            item {
                NoorSectionHeader(title = stringResource(R.string.home_continue_watching))
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(continueWatching, key = { it.id }) { item ->
                        HomeMediaTile(
                            title = item.title,
                            subtitle = stringResource(
                                R.string.home_progress_subtitle,
                                formatTime(item.lastPositionMs),
                                formatTime(item.durationMs)
                            ),
                            icon = Icons.Outlined.PlayCircle,
                            onClick = { onPlayVideo(item) },
                            testTag = "home_continue_${item.id}"
                        )
                    }
                }
            }
        }

        if ("recently_added" in homeSections && recentlyAdded.isNotEmpty()) {
            item {
                NoorSectionHeader(title = stringResource(R.string.home_recently_added))
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recentlyAdded, key = { it.id }) { item ->
                        HomeMediaTile(
                            title = item.title,
                            subtitle = listOf(item.resolution, formatSize(item.fileSize))
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            icon = Icons.Outlined.Movie,
                            onClick = { onPlayVideo(item) },
                            testTag = "home_recent_${item.id}"
                        )
                    }
                }
            }
        }

        if ("continue_listening" in homeSections && continueListening.isNotEmpty()) {
            item {
                NoorSectionHeader(title = stringResource(R.string.home_continue_listening))
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(continueListening, key = { it.id }) { item ->
                        HomeMediaTile(
                            title = item.title,
                            subtitle = stringResource(
                                R.string.home_progress_subtitle,
                                formatTime(item.lastPositionMs),
                                formatTime(item.durationMs)
                            ),
                            icon = Icons.Outlined.Headphones,
                            onClick = { onPlayAudio(item) },
                            testTag = "home_listen_${item.id}"
                        )
                    }
                }
            }
        }

        if ("quick_actions" in homeSections) {
            item {
                NoorSectionHeader(title = stringResource(R.string.home_quick_actions))
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickAction(
                            icon = Icons.Outlined.Link,
                            label = stringResource(R.string.home_quick_streams),
                            onClick = onOpenStreams,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_streams"
                        )
                        QuickAction(
                            icon = Icons.Outlined.Lock,
                            label = stringResource(R.string.home_quick_vault),
                            onClick = onOpenVault,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_vault"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickAction(
                            icon = Icons.Outlined.Refresh,
                            label = stringResource(R.string.home_quick_rescan),
                            onClick = onRescan,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_rescan"
                        )
                        QuickAction(
                            icon = Icons.Outlined.GraphicEq,
                            label = stringResource(R.string.home_quick_cast),
                            onClick = onOpenCast,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_cast"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickAction(
                            icon = Icons.Outlined.Settings,
                            label = stringResource(R.string.home_quick_settings),
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_settings"
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (isScanning) {
            item {
                Text(
                    text = stringResource(R.string.rescanning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showCustomize) {
        AlertDialog(
            onDismissRequest = { showCustomize = false },
            title = { Text(stringResource(R.string.home_sections_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    HomeSectionToggle("continue_watching", R.string.home_section_continue_watching, homeSections, onToggleSection)
                    HomeSectionToggle("recently_added", R.string.home_section_recently_added, homeSections, onToggleSection)
                    HomeSectionToggle("continue_listening", R.string.home_section_continue_listening, homeSections, onToggleSection)
                    HomeSectionToggle("quick_actions", R.string.home_section_quick_actions, homeSections, onToggleSection)
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomize = false }) {
                    Text(stringResource(R.string.close))
                }
            },
            dismissButton = {
                TextButton(onClick = { onResetSections() }) {
                    Text(stringResource(R.string.home_section_reset))
                }
            }
        )
    }
}

@Composable
private fun HomeSectionToggle(
    key: String,
    labelRes: Int,
    homeSections: List<String>,
    onToggle: (String) -> Unit
) {
    val label = stringResource(labelRes)
    NoorSwitchRow(
        title = label,
        description = "",
        checked = key in homeSections,
        onCheckedChange = { onToggle(key) },
        testTag = "home_section_toggle_$key"
    )
}

@Composable
private fun HomeMediaTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(190.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
