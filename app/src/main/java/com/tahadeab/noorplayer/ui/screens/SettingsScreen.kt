package com.tahadeab.noorplayer.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.BuildConfig
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.ai.LocalModelInfo
import com.tahadeab.noorplayer.playback.CrossfadeOptions
import com.tahadeab.noorplayer.ui.components.NoorSearchField
import com.tahadeab.noorplayer.ui.theme.NoorAccent
import com.tahadeab.noorplayer.data.model.DecoderType
import com.tahadeab.noorplayer.data.model.MXThemeMode
import com.tahadeab.noorplayer.data.update.UpdateInfo
import com.tahadeab.noorplayer.data.update.UpdateManager
import com.tahadeab.noorplayer.data.update.VersionUtils
import com.tahadeab.noorplayer.ui.components.UpdateAvailableDialog
import com.tahadeab.noorplayer.util.AppLocale
import kotlinx.coroutines.launch

private fun themeSwatch(mode: MXThemeMode): List<Color> = when (mode) {
    MXThemeMode.SYSTEM -> listOf(Color(0xFF0B0D12), Color(0xFFE8A94B))
    MXThemeMode.DARK -> listOf(Color(0xFF111319), Color(0xFFE8A94B))
    MXThemeMode.AMOLED -> listOf(Color(0xFF000000), Color(0xFFE8A94B))
    MXThemeMode.LIGHT -> listOf(Color(0xFFF7F4EE), Color(0xFFB4701A))
    MXThemeMode.DYNAMIC -> listOf(Color(0xFFEADDFF), Color(0xFF6750A4))
}

@Composable
private fun themeLabel(mode: MXThemeMode): String = when (mode) {
    MXThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    MXThemeMode.DARK -> stringResource(R.string.theme_dark)
    MXThemeMode.AMOLED -> stringResource(R.string.theme_amoled)
    MXThemeMode.LIGHT -> stringResource(R.string.theme_light)
    MXThemeMode.DYNAMIC -> stringResource(R.string.theme_dynamic)
}

@Composable
private fun accentLabel(accent: NoorAccent): String = when (accent) {
    NoorAccent.VIOLET -> stringResource(R.string.accent_violet)
    NoorAccent.CYAN -> stringResource(R.string.accent_cyan)
    NoorAccent.EMERALD -> stringResource(R.string.accent_emerald)
    NoorAccent.AMBER -> stringResource(R.string.accent_amber)
    NoorAccent.ROSE -> stringResource(R.string.accent_rose)
    NoorAccent.SKY -> stringResource(R.string.accent_sky)
}

@Composable
private fun decoderTitle(decoder: DecoderType): String = when (decoder) {
    DecoderType.HW_PLUS -> stringResource(R.string.decoder_hw_plus_title)
    DecoderType.HW -> stringResource(R.string.decoder_hw_title)
    DecoderType.SW -> stringResource(R.string.decoder_sw_title)
    DecoderType.FFMPEG -> stringResource(R.string.decoder_ffmpeg_title)
}

@Composable
private fun decoderDescription(decoder: DecoderType, ffmpegAvailable: Boolean): String = when (decoder) {
    DecoderType.HW_PLUS -> stringResource(R.string.decoder_hw_plus_desc)
    DecoderType.HW -> stringResource(R.string.decoder_hw_desc)
    DecoderType.SW -> stringResource(R.string.decoder_sw_desc)
    DecoderType.FFMPEG -> stringResource(
        if (ffmpegAvailable) R.string.decoder_ffmpeg_desc
        else R.string.decoder_ffmpeg_unavailable
    )
}

@Composable
fun SettingsScreen(
    currentDecoder: DecoderType,
    currentTheme: MXThemeMode,
    currentAccent: NoorAccent,
    currentLanguage: String,
    onDecoderChanged: (DecoderType) -> Unit,
    onThemeChanged: (MXThemeMode) -> Unit,
    onAccentChanged: (NoorAccent) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onOpenEqualizer: () -> Unit,
    hasVideoPermission: Boolean,
    hasAudioPermission: Boolean,
    isScanning: Boolean,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onClearCache: () -> Unit = {},
    updateManager: UpdateManager,
    checkingUpdates: Boolean = false,
    updateMessage: String? = null,
    availableUpdate: UpdateInfo? = null,
    onCheckForUpdate: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    ffmpegAvailable: Boolean = false,
    autoFrameRate: Boolean = true,
    onAutoFrameRateChanged: (Boolean) -> Unit = {},
    crossfadeSeconds: Int = 0,
    onCrossfadeChanged: (Int) -> Unit = {},
    models: List<LocalModelInfo> = emptyList(),
    onImportModel: (Uri) -> Unit = {},
    onDeleteModel: (String) -> Unit = {}
) {
    val uriHandler = LocalUriHandler.current
    var showUpdateDialog by remember { mutableStateOf(false) }
    var settingsQuery by remember { mutableStateOf("") }
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportModel(uri)
    }
    val q = settingsQuery.trim().lowercase()
    fun matches(vararg keys: String): Boolean =
        q.isBlank() || keys.any { it.lowercase().contains(q) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("settings_screen")
    ) {
        NoorSearchField(
            value = settingsQuery,
            onValueChange = { settingsQuery = it },
            placeholder = stringResource(R.string.settings_search_hint),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .testTag("settings_search")
        )

        // ---------- APPEARANCE ----------
        if (matches(stringResource(R.string.settings_appearance), stringResource(R.string.settings_theme), stringResource(R.string.appearance_accent), stringResource(R.string.settings_language))) {
        SettingsGroupHeader(stringResource(R.string.settings_appearance), Icons.Outlined.Palette)
        SettingsCard {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // System theme spans the full row; the four explicit themes form a balanced
                    // 2-column grid below it.
                    ThemeOption(
                        theme = MXThemeMode.SYSTEM,
                        selected = currentTheme == MXThemeMode.SYSTEM,
                        onClick = { onThemeChanged(MXThemeMode.SYSTEM) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    listOf(
                        listOf(MXThemeMode.DARK, MXThemeMode.AMOLED),
                        listOf(MXThemeMode.LIGHT, MXThemeMode.DYNAMIC)
                    ).forEach { rowThemes ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowThemes.forEach { theme ->
                                ThemeOption(
                                    theme = theme,
                                    selected = currentTheme == theme,
                                    onClick = { onThemeChanged(theme) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.appearance_accent),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NoorAccent.entries.forEach { accent ->
                        val selected = currentAccent == accent
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAccentChanged(accent) }
                                .padding(vertical = 4.dp)
                                .testTag("settings_accent_${accent.name}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(accent.color)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = stringResource(R.string.selected),
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.settings_language),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val languages = listOf(
                        AppLocale.SYSTEM to stringResource(R.string.language_system),
                        AppLocale.ENGLISH to stringResource(R.string.language_english),
                        AppLocale.ARABIC to stringResource(R.string.language_arabic)
                    )
                    languages.forEach { (code, label) ->
                        val selected = currentLanguage == code
                        FilterChip(
                            selected = selected,
                            onClick = { if (!selected) onLanguageChanged(code) },
                            label = { Text(label, fontSize = 12.sp) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier.testTag("settings_language_$code")
                        )
                    }
                }
            }
        }

        }

        Spacer(Modifier.height(18.dp))

        // ---------- PLAYBACK ----------
        if (matches(stringResource(R.string.settings_playback), "decoder", "hw", "sw", "frame rate", "fps")) {
        SettingsGroupHeader(stringResource(R.string.settings_playback), Icons.Outlined.Memory)
        SettingsCard {
            Column(modifier = Modifier.padding(8.dp)) {
                DecoderType.entries.forEach { decoder ->
                    val selected = currentDecoder == decoder
                    val decoderAvailable = decoder != DecoderType.FFMPEG || ffmpegAvailable
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                else Color.Transparent
                            )
                            .clickable(enabled = decoderAvailable) { onDecoderChanged(decoder) }
                            .padding(vertical = 10.dp, horizontal = 10.dp)
                            .testTag("settings_decoder_${decoder.name}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = decoder.displayName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = decoderTitle(decoder),
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = if (decoderAvailable) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = decoderDescription(decoder, ffmpegAvailable),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = stringResource(R.string.selected),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp, horizontal = 10.dp)
                        .testTag("settings_auto_frame_rate_row")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_auto_frame_rate_title),
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_auto_frame_rate_desc),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoFrameRate,
                        onCheckedChange = onAutoFrameRateChanged,
                        modifier = Modifier.testTag("settings_auto_frame_rate_switch")
                    )
                }
            }
        }

        }

        Spacer(Modifier.height(18.dp))

        // ---------- CROSSFADE ----------
        if (matches(stringResource(R.string.settings_crossfade_title), stringResource(R.string.settings_crossfade_desc), "crossfade", "gapless", "fade")) {
            SettingsGroupHeader(stringResource(R.string.settings_crossfade_title), Icons.Outlined.GraphicEq)
            SettingsCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_crossfade_desc),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        CrossfadeOptions.DURATIONS_SECONDS.forEach { seconds ->
                            val selected = CrossfadeOptions.sanitize(crossfadeSeconds) == seconds
                            FilterChip(
                                selected = selected,
                                onClick = { onCrossfadeChanged(seconds) },
                                label = {
                                    Text(
                                        if (seconds == 0) stringResource(R.string.crossfade_off)
                                        else stringResource(R.string.crossfade_seconds_value, seconds),
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("settings_crossfade_$seconds")
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        // ---------- AUDIO ----------
        if (matches(stringResource(R.string.settings_audio), stringResource(R.string.settings_eq_title), "equalizer")) {
        SettingsGroupHeader(stringResource(R.string.settings_audio), Icons.Outlined.GraphicEq)
        SettingsCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenEqualizer() }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_eq_title),
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_eq_desc),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    Icons.Outlined.GraphicEq,
                    contentDescription = stringResource(R.string.music_equalizer),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        }

        Spacer(Modifier.height(18.dp))

        // ---------- LIBRARY ----------
        if (matches(stringResource(R.string.settings_library), stringResource(R.string.settings_library_privacy), "permission", "rescan")) {
        SettingsGroupHeader(stringResource(R.string.settings_library), Icons.Outlined.Storage)
        SettingsCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.settings_rescan_desc),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onRescan,
                        enabled = !isScanning && (hasVideoPermission || hasAudioPermission),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.rescanning))
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.rescan))
                        }
                    }
                    if (!hasVideoPermission || !hasAudioPermission) {
                        TextButton(onClick = onRequestPermission) {
                            Text(stringResource(R.string.permission_grant))
                        }
                    }
                }
            }
        }

        }

        Spacer(Modifier.height(18.dp))

        // ---------- ON-DEVICE AI MODELS ----------
        if (matches(stringResource(R.string.settings_ai_models), stringResource(R.string.settings_ai_models_desc), "ai", "model", "gguf", "onnx", "tflite", "whisper", "speech")) {
            SettingsGroupHeader(stringResource(R.string.settings_ai_models), Icons.Outlined.Memory)
            SettingsCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_ai_models_desc),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.ai_models_runtime_unavailable),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { modelPicker.launch(arrayOf("*/*")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("ai_models_import_button")
                    ) {
                        Text(stringResource(R.string.ai_models_import), fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    if (models.isEmpty()) {
                        Text(
                            text = stringResource(R.string.ai_models_empty),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("ai_models_empty")
                        )
                    } else {
                        models.forEach { model ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .testTag("ai_model_${model.id}")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = model.fileName,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = formatModelSize(model.sizeBytes),
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = { onDeleteModel(model.id) },
                                        modifier = Modifier.testTag("ai_model_delete_${model.id}")
                                    ) {
                                        Text(stringResource(R.string.ai_models_delete))
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.ai_models_sha256) + ": " + model.sha256,
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        // ---------- UPDATES ----------
        if (matches(stringResource(R.string.settings_updates), stringResource(R.string.check_updates), stringResource(R.string.settings_about), "update", "version")) {
        SettingsGroupHeader(stringResource(R.string.settings_updates), Icons.Outlined.SystemUpdate)
        SettingsCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.build_label, BuildConfig.VERSION_CODE),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                updateMessage?.let { msg ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        msg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onCheckForUpdate,
                        enabled = !checkingUpdates,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.check_updates))
                    }
                    if (checkingUpdates) {
                        Spacer(Modifier.width(12.dp))
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
                availableUpdate?.let { info ->
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { showUpdateDialog = true },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.download_install, info.version))
                    }
                }
            }
        }

        }

        Spacer(Modifier.height(18.dp))

        // ---------- BACKUP & STORAGE ----------
        if (matches(stringResource(R.string.settings_backup), stringResource(R.string.backup_desc), "backup", "restore", "export", "import", "cache")) {
            SettingsGroupHeader(stringResource(R.string.settings_backup), Icons.Outlined.Info)
            SettingsCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.backup_desc),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onExportBackup,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("backup_export_button")
                        ) {
                            Text(stringResource(R.string.backup_export), fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = onImportBackup,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("backup_import_button")
                        ) {
                            Text(stringResource(R.string.backup_import), fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onClearCache,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("clear_cache_button")
                    ) {
                        Text(stringResource(R.string.settings_clear_cache), fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // ---------- ABOUT ----------
        if (matches(stringResource(R.string.settings_about), stringResource(R.string.about_desc), "github", "source", "license")) {
        SettingsGroupHeader(stringResource(R.string.settings_about), Icons.Outlined.Info)
        SettingsCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.about_desc),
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
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.about_releases), fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                uriHandler.openUri("https://github.com/tahadeab/noor-player")
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.about_source), fontSize = 13.sp)
                    }
                }
            }
        }

        }
        if (q.isNotBlank() && listOf(
                stringResource(R.string.settings_appearance), stringResource(R.string.settings_playback),
                stringResource(R.string.settings_crossfade_title), stringResource(R.string.settings_ai_models),
                stringResource(R.string.settings_audio), stringResource(R.string.settings_library),
                stringResource(R.string.settings_updates), stringResource(R.string.settings_about),
                stringResource(R.string.settings_backup)
            ).none { it.lowercase().contains(q) }
        ) {
            Text(
                text = stringResource(R.string.settings_no_results),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        }

        Spacer(Modifier.height(28.dp))
    }

    if (showUpdateDialog) {
        availableUpdate?.let { info ->
            UpdateAvailableDialog(
                info = info,
                currentVersion = updateManager.currentVersion,
                onDismiss = {
                    showUpdateDialog = false
                    onDismissUpdate()
                }
            )
        }
    }
}

private fun formatModelSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L ->
        String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L ->
        String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L ->
        String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
private fun ThemeOption(
    theme: MXThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val swatch = themeSwatch(theme)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .testTag("settings_theme_${theme.name}")
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(swatch.first())
                .border(2.dp, swatch.last(), CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = themeLabel(theme),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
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
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            letterSpacing = 0.2.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
