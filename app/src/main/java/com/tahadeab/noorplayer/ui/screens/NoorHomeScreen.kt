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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.ui.components.NoorBadge
import com.tahadeab.noorplayer.ui.components.NoorEmptyState
import com.tahadeab.noorplayer.ui.components.NoorSectionHeader
import com.tahadeab.noorplayer.ui.components.NoorSwitchRow
import com.tahadeab.noorplayer.ui.components.NoorThumbnail
import com.tahadeab.noorplayer.util.Formatters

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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen")
    ) {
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
                NoorSectionHeader(
                    title = stringResource(R.string.home_continue_watching),
                    actionLabel = stringResource(R.string.home_sections_title),
                    onAction = { showCustomize = true }
                )
            }
            item {
                val hero = continueWatching.first()
                HeroContinueCard(
                    item = hero,
                    subtitle = stringResource(
                        R.string.home_progress_subtitle,
                        Formatters.isolateLtr(formatTime(hero.lastPositionMs)),
                        Formatters.isolateLtr(formatTime(hero.durationMs))
                    ),
                    formatTime = formatTime,
                    onClick = { onPlayVideo(hero) }
                )
            }
            if (continueWatching.size > 1) {
                item {
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(continueWatching.drop(1), key = { it.id }, contentType = { "video" }) { item ->
                            PosterMediaCard(
                                item = item,
                                subtitle = stringResource(
                                    R.string.home_progress_subtitle,
                                    Formatters.isolateLtr(formatTime(item.lastPositionMs)),
                                    Formatters.isolateLtr(formatTime(item.durationMs))
                                ),
                                badge = formatTime(item.durationMs),
                                progress = if (item.durationMs > 0L)
                                    item.lastPositionMs.toFloat() / item.durationMs else 0f,
                                onClick = { onPlayVideo(item) },
                                testTag = "home_continue_${item.id}"
                            )
                        }
                    }
                }
            }
        }

        if ("recently_added" in homeSections && recentlyAdded.isNotEmpty()) {
            item {
                NoorSectionHeader(title = stringResource(R.string.home_recently_added))
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentlyAdded, key = { it.id }, contentType = { "video" }) { item ->
                        PosterMediaCard(
                            item = item,
                            subtitle = listOf(
                                Formatters.isolateLtr(item.resolution),
                                Formatters.isolateLtr(formatSize(item.fileSize))
                            )
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            badge = formatTime(item.durationMs),
                            progress = if (item.lastPositionMs > 0L && item.durationMs > 0L)
                                item.lastPositionMs.toFloat() / item.durationMs else 0f,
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
            items(continueListening, key = { "audio_${it.id}" }, contentType = { "audio" }) { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onPlayAudio(item) }
                        .padding(vertical = 6.dp)
                        .testTag("home_listen_${item.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    ) {
                        Icon(
                            Icons.Outlined.Headphones,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.home_progress_subtitle,
                                Formatters.isolateLtr(formatTime(item.lastPositionMs)),
                                Formatters.isolateLtr(formatTime(item.durationMs))
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        val progress = if (item.durationMs > 0L)
                            (item.lastPositionMs.toFloat() / item.durationMs).coerceIn(0f, 1f) else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.play),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAction(
                            icon = Icons.Outlined.Refresh,
                            label = stringResource(R.string.home_quick_rescan),
                            onClick = onRescan,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_rescan"
                        )
                        QuickAction(
                            icon = Icons.Outlined.Cast,
                            label = stringResource(R.string.home_quick_cast),
                            onClick = onOpenCast,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_cast"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAction(
                            icon = Icons.Outlined.Settings,
                            label = stringResource(R.string.home_quick_settings),
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_settings"
                        )
                        QuickAction(
                            icon = Icons.Outlined.Tune,
                            label = stringResource(R.string.home_sections_title),
                            onClick = { showCustomize = true },
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_customize"
                        )
                    }
                }
            }
        }

        if (isScanning) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 10.dp)
                ) {
                    Icon(
                        Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.rescanning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    if (showCustomize) {
        AlertDialog(
            onDismissRequest = { showCustomize = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    stringResource(R.string.home_sections_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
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
private fun HeroContinueCard(
    item: MediaItemEntity,
    subtitle: String,
    formatTime: (Long) -> String,
    onClick: () -> Unit
) {
    val progress = if (item.durationMs > 0L)
        (item.lastPositionMs.toFloat() / item.durationMs).coerceIn(0f, 1f) else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("home_continue_${item.id}")
    ) {
        NoorThumbnail(
            item = item,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 24.dp
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.35f to Color.Black.copy(alpha = 0.16f),
                        0.6f to Color.Black.copy(alpha = 0.42f),
                        1f to Color.Black.copy(alpha = 0.92f)
                    )
                )
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .size(58.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
        ) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.play),
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
        NoorBadge(
            text = Formatters.isolateLtr(formatTime(item.durationMs)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        )
    }
}

@Composable
private fun PosterMediaCard(
    item: MediaItemEntity,
    subtitle: String,
    badge: String,
    progress: Float,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .width(168.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp)
        ) {
            NoorThumbnail(
                item = item,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 16.dp
            )
            if (badge.isNotBlank() && badge != "00:00") {
                NoorBadge(
                    text = Formatters.isolateLtr(badge),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                )
            }
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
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

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(19.dp)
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
