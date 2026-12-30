package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tahadeab.noorplayer.R

/**
 * Four primary destinations from the Noor Design System: Home, Videos, Music, Library.
 * Settings and the vault are reached from the top bar so the bottom bar stays uncluttered.
 */
enum class MXNavTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home_tab"),
    VIDEOS(R.string.nav_videos, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_videos_tab"),
    MUSIC(R.string.nav_music, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_music_tab"),
    LIBRARY(R.string.nav_library, Icons.Filled.Folder, Icons.Outlined.Folder, "nav_library_tab")
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTextColor = MaterialTheme.colorScheme.onSurface,
    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun railItemColors() = NavigationRailItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTextColor = MaterialTheme.colorScheme.onSurface,
    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)

/** Bottom navigation used on phones / portrait. */
@Composable
fun NoorBottomBar(
    currentTab: MXNavTab,
    onTabSelected: (MXNavTab) -> Unit
) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp
        ) {
            MXNavTab.entries.forEach { tab -> selectableTab(tab, currentTab, onTabSelected) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.selectableTab(
    tab: MXNavTab,
    currentTab: MXNavTab,
    onTabSelected: (MXNavTab) -> Unit
) {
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
        colors = navItemColors(),
        modifier = Modifier.testTag(tab.testTag)
    )
}

/** Navigation rail used on tablets and landscape wide screens. */
@Composable
fun NoorNavigationRail(
    currentTab: MXNavTab,
    onTabSelected: (MXNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    ) {
        MXNavTab.entries.forEach { tab ->
            val isSelected = tab == currentTab
            val label = stringResource(tab.labelRes)
            NavigationRailItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = label
                    )
                },
                label = { Text(text = label) },
                colors = railItemColors(),
                modifier = Modifier.testTag(tab.testTag)
            )
        }
    }
}

/** Legacy wrapper retained for existing call sites. */
@Composable
fun MXBottomNav(
    currentTab: MXNavTab,
    onTabSelected: (MXNavTab) -> Unit
) = NoorBottomBar(currentTab, onTabSelected)
