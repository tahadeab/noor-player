package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R

@Composable
private fun TopBarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = tint,
        modifier = modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
fun NoorTopBar(
    title: String,
    subtitle: String? = null,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isSearchMode: Boolean = false,
    onSearchModeChange: (Boolean) -> Unit = {},
    onOpenNetworkStream: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenEqualizer: () -> Unit,
    onOpenCast: () -> Unit = {},
    sortOption: String = "date",
    onSortOptionSelected: (String) -> Unit,
    onBackClick: (() -> Unit)? = null,
    showSearchAction: Boolean = true,
    showSettingsAction: Boolean = true,
    showVaultAction: Boolean = true
) {
    var showMoreMenu by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val sortChoices = listOf(
        "date" to stringResource(R.string.sort_newest),
        "name" to stringResource(R.string.sort_name),
        "size" to stringResource(R.string.sort_size),
        "duration" to stringResource(R.string.sort_duration)
    )

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 8.dp)
        ) {
            if (isSearchMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TopBarAction(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.search_close),
                        onClick = {
                            onSearchModeChange(false)
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.testTag("close_search_button")
                    )
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                stringResource(R.string.search_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.search_clear))
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("search_input_field")
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (onBackClick != null) {
                        TopBarAction(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            onClick = onBackClick,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("back_button")
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        ) {
                            Text(
                                text = "N",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showSearchAction) {
                            TopBarAction(
                                icon = Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.search_open),
                                onClick = { onSearchModeChange(true) },
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("open_search_button")
                            )
                        }
                        if (showSettingsAction) {
                            TopBarAction(
                                icon = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.nav_settings),
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("settings_button")
                            )
                        }
                        Box {
                            TopBarAction(
                                icon = Icons.Filled.MoreHoriz,
                                contentDescription = stringResource(R.string.menu_more),
                                onClick = { showMoreMenu = true },
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("sort_menu_button")
                            )
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                if (showVaultAction) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.vault_button)) },
                                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            onOpenVault()
                                        },
                                        modifier = Modifier.testTag("private_vault_button")
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_cast)) },
                                    leadingIcon = { Icon(Icons.Outlined.Cast, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenCast()
                                    },
                                    modifier = Modifier.testTag("cast_button")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_network_stream)) },
                                    leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenNetworkStream()
                                    },
                                    modifier = Modifier.testTag("network_stream_button")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.menu_equalizer)) },
                                    leadingIcon = { Icon(Icons.Outlined.Equalizer, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenEqualizer()
                                    },
                                    modifier = Modifier.testTag("equalizer_button")
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 12.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                                Text(
                                    text = stringResource(R.string.sort_by),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                                sortChoices.forEach { (key, label) ->
                                    val selected = key == sortOption
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                label,
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (selected) Icons.Default.Check else Icons.Outlined.Sort,
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        onClick = {
                                            onSortOptionSelected(key)
                                            showMoreMenu = false
                                        },
                                        modifier = Modifier.testTag("sort_option_$key")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
