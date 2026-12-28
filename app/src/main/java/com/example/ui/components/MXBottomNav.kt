package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder as FolderFilled
import androidx.compose.material.icons.filled.LibraryMusic as LibraryMusicFilled
import androidx.compose.material.icons.filled.Settings as SettingsFilled
import androidx.compose.material.icons.filled.VideoLibrary as VideoLibraryFilled
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R

enum class MXNavTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    FOLDERS(R.string.nav_folders, FolderFilled, Icons.Outlined.Folder, "nav_folders_tab"),
    ALL_VIDEOS(R.string.nav_videos, VideoLibraryFilled, Icons.Outlined.VideoLibrary, "nav_all_videos_tab"),
    ONLINE(R.string.nav_streams, Icons.Outlined.Language, Icons.Outlined.Language, "nav_online_tab"),
    MUSIC(R.string.nav_music, LibraryMusicFilled, Icons.Outlined.LibraryMusic, "nav_music_tab"),
    SETTINGS(R.string.nav_settings, SettingsFilled, Icons.Outlined.Settings, "nav_settings_tab")
}

@Composable
fun MXBottomNav(
    currentTab: MXNavTab,
    onTabSelected: (MXNavTab) -> Unit
) {
    androidx.compose.foundation.layout.Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
        ) {
            MXNavTab.entries.forEach { tab ->
                val isSelected = tab == currentTab
                val label = stringResource(tab.labelRes)
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onTabSelected(tab) },
                    icon = {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = label
                        )
                    },
                    label = { Text(text = label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag(tab.testTag)
                )
            }
        }
    }
}
