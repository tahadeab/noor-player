package com.tahadeab.noorplayer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.tahadeab.noorplayer.data.db.MediaItemEntity

@Composable
fun FolderDetailScreen(
    folderName: String,
    videos: List<MediaItemEntity>,
    onPlayVideo: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onMoveToVault: (MediaItemEntity) -> Unit,
    onOpenInfo: (MediaItemEntity) -> Unit,
    onDeleteVideo: (MediaItemEntity) -> Unit,
    formatTime: (Long) -> String,
    formatSize: (Long) -> String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("folder_detail_screen")
    ) {
        AllVideosScreen(
            videos = videos,
            onPlayVideo = onPlayVideo,
            onToggleFavorite = onToggleFavorite,
            onMoveToVault = onMoveToVault,
            onOpenInfo = onOpenInfo,
            onDeleteVideo = onDeleteVideo,
            formatTime = formatTime,
            formatSize = formatSize,
            hasPermission = true,
            isScanning = false,
            onRequestPermission = {},
            onRescan = {}
        )
    }
}
