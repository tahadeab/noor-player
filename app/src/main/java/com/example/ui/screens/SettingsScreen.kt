package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.DecoderType
import com.example.data.model.MXThemeMode
import com.example.data.update.UpdateInfo
import com.example.data.update.UpdateManager
import com.example.data.update.VersionUtils
import com.example.ui.components.UpdateAvailableDialog
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    currentDecoder: DecoderType,
    currentTheme: MXThemeMode,
    onDecoderChanged: (DecoderType) -> Unit,
    onThemeChanged: (MXThemeMode) -> Unit,
    onOpenEqualizer: () -> Unit
) {
    var isBackgroundAudioDefault by remember { mutableStateOf(false) }
    var isAudioBoostDefault by remember { mutableStateOf(true) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember { UpdateManager(context) }
    var checkingUpdates by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("settings_screen")
    ) {
        Text("Noor Player Preferences", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))

        // Hardware Decoder Section
        SettingsGroupHeader("Decoder & Hardware Acceleration", Icons.Default.Memory)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                DecoderType.entries.forEach { decoder ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onDecoderChanged(decoder) }
                            .padding(vertical = 8.dp, horizontal = 8.dp)
                            .testTag("settings_decoder_${decoder.name}")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(decoder.displayName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(decoder.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RadioButton(
                            selected = currentDecoder == decoder,
                            onClick = { onDecoderChanged(decoder) },
                            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Appearance & Themes Section
        SettingsGroupHeader("Theme & Visual Style", Icons.Default.ColorLens)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                MXThemeMode.entries.forEach { theme ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onThemeChanged(theme) }
                            .padding(vertical = 8.dp, horizontal = 8.dp)
                            .testTag("settings_theme_${theme.name}")
                    ) {
                        Text(theme.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        RadioButton(
                            selected = currentTheme == theme,
                            onClick = { onThemeChanged(theme) },
                            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Audio & Sound
        SettingsGroupHeader("Audio & Equalizer", Icons.Default.GraphicEq)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenEqualizer() }
                        .padding(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Equalizer & Volume Booster", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Configure 5-band equalizer and 200% sound boost", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Default.GraphicEq, contentDescription = "EQ", tint = MaterialTheme.colorScheme.primary)
                }

                Divider(modifier = Modifier.padding(vertical = 4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Background Audio Playback", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Continue playing video audio in background", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = isBackgroundAudioDefault,
                        onCheckedChange = { isBackgroundAudioDefault = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Updates
        SettingsGroupHeader("Updates", Icons.Default.Refresh)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Installed version: v${BuildConfig.VERSION_NAME}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Updates are published on GitHub Releases and checked automatically.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                updateMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(msg, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            if (checkingUpdates) return@Button
                            checkingUpdates = true
                            updateMessage = null
                            scope.launch {
                                updateManager.fetchLatestRelease()
                                    .onSuccess { info ->
                                        if (info == null) {
                                            updateMessage = "No published release found yet."
                                        } else if (VersionUtils.isNewer(info.version, updateManager.currentVersion)) {
                                            pendingUpdate = info
                                            updateMessage = "Update available: v${info.version}"
                                        } else {
                                            updateMessage = "You are on the latest version."
                                        }
                                    }
                                    .onFailure {
                                        updateMessage = "Could not check for updates: ${it.message ?: "network error"}"
                                    }
                                checkingUpdates = false
                            }
                        },
                        enabled = !checkingUpdates
                    ) {
                        Text("Check for updates")
                    }
                    if (checkingUpdates) {
                        Spacer(modifier = Modifier.width(12.dp))
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
                pendingUpdate?.let { info ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = { showUpdateDialog = true }) {
                        Text("Download & install v${info.version}")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // About Noor Player
        SettingsGroupHeader("About Noor Player", Icons.Default.Info)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Noor Player v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Features: HW+ Decoder, Multi-audio & Subtitle sync, Volume Booster, Gesture Controls, Private Vault, Network Streaming.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
    }

    if (showUpdateDialog) {
        pendingUpdate?.let { info ->
            UpdateAvailableDialog(
                info = info,
                currentVersion = updateManager.currentVersion,
                onDismiss = { showUpdateDialog = false }
            )
        }
    }
}

@Composable
private fun SettingsGroupHeader(title: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
