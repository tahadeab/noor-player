package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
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

private fun themeSwatch(mode: MXThemeMode): List<Color> = when (mode) {
    MXThemeMode.SOPHISTICATED_DARK -> listOf(Color(0xFF6D7CFF), Color(0xFF5EEAD4))
    MXThemeMode.CLASSIC_DARK -> listOf(Color(0xFF60A5FA), Color(0xFF38BDF8))
    MXThemeMode.AMOLED_BLACK -> listOf(Color(0xFF6D7CFF), Color(0xFF1F1F1F))
    MXThemeMode.CYBER_BLUE -> listOf(Color(0xFF38BDF8), Color(0xFF22D3EE))
    MXThemeMode.SUNSET_GOLD -> listOf(Color(0xFFF59E0B), Color(0xFFFB7185))
    MXThemeMode.LIGHT_BLUE -> listOf(Color(0xFFE0E7FF), Color(0xFF4F46E5))
}

@Composable
fun SettingsScreen(
    currentDecoder: DecoderType,
    currentTheme: MXThemeMode,
    onDecoderChanged: (DecoderType) -> Unit,
    onThemeChanged: (MXThemeMode) -> Unit,
    onOpenEqualizer: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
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
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("settings_screen")
    ) {
        // ---------- APPEARANCE ----------
        SettingsGroupHeader("Appearance", Icons.Default.ColorLens)
        SettingsCard {
            Column(modifier = Modifier.padding(10.dp)) {
                MXThemeMode.entries.chunked(2).forEach { rowThemes ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        rowThemes.forEach { theme ->
                            val selected = currentTheme == theme
                            val swatch = themeSwatch(theme)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onThemeChanged(theme) }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                                    .testTag("settings_theme_${theme.name}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(swatch))
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = theme.title,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        if (rowThemes.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // ---------- PLAYBACK ----------
        SettingsGroupHeader("Decoder & playback", Icons.Default.Memory)
        SettingsCard {
            Column(modifier = Modifier.padding(10.dp)) {
                DecoderType.entries.forEach { decoder ->
                    val selected = currentDecoder == decoder
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else Color.Transparent
                            )
                            .clickable { onDecoderChanged(decoder) }
                            .padding(vertical = 9.dp, horizontal = 10.dp)
                            .testTag("settings_decoder_${decoder.name}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when (decoder) {
                                        DecoderType.HW_PLUS -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                        DecoderType.HW -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                                        DecoderType.SW -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = decoder.displayName,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                color = when (decoder) {
                                    DecoderType.HW_PLUS -> MaterialTheme.colorScheme.primary
                                    DecoderType.HW -> MaterialTheme.colorScheme.secondary
                                    DecoderType.SW -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (decoder) {
                                    DecoderType.HW_PLUS -> "HW+ Enhanced"
                                    DecoderType.HW -> "Hardware (HW)"
                                    DecoderType.SW -> "Software (SW)"
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = decoder.description,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // ---------- AUDIO ----------
        SettingsGroupHeader("Audio & gestures", Icons.Default.GraphicEq)
        SettingsCard {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenEqualizer() }
                        .padding(vertical = 10.dp, horizontal = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Equalizer & volume boost", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "5-band EQ, presets and up to 200% loudness boost",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Default.GraphicEq, contentDescription = "EQ", tint = MaterialTheme.colorScheme.primary)
                }

                Spacer(
                    Modifier
                        .padding(horizontal = 10.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Player gestures", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "Swipe left for brightness · right for volume · horizontal to seek · double-tap to skip 10s",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // ---------- UPDATES ----------
        SettingsGroupHeader("Updates", Icons.Default.SystemUpdate)
        SettingsCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Noor Player v${BuildConfig.VERSION_NAME}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Build ${BuildConfig.VERSION_CODE} · checked automatically from GitHub Releases",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                updateMessage?.let { msg ->
                    Spacer(Modifier.height(10.dp))
                    Text(msg, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                }

                Spacer(Modifier.height(12.dp))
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
                                            updateMessage = "You're on the latest version."
                                        }
                                    }
                                    .onFailure {
                                        updateMessage = "Couldn't check for updates: ${it.message ?: "network error"}"
                                    }
                                checkingUpdates = false
                            }
                        },
                        enabled = !checkingUpdates,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Check for updates")
                    }
                    if (checkingUpdates) {
                        Spacer(Modifier.width(12.dp))
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
                pendingUpdate?.let { info ->
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { showUpdateDialog = true },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Download & install v${info.version}")
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // ---------- ABOUT ----------
        SettingsGroupHeader("About", Icons.Default.Info)
        SettingsCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Noor Player",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Offline-first Android media player built with Kotlin, Jetpack Compose, Media3 and Room. " +
                        "Hardware decoding, gesture controls, private vault, equalizer, Picture-in-Picture and in-app updates.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                uriHandler.openUri("https://github.com/tahadeab/noor-player/releases/latest")
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Releases", fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                uriHandler.openUri("https://github.com/tahadeab/noor-player")
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Source", fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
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
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
    ) {
        content()
    }
}

@Composable
private fun SettingsGroupHeader(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp, top = 2.dp)
    ) {
        Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
