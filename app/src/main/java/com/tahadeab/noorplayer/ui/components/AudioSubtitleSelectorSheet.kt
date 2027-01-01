package com.tahadeab.noorplayer.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.model.AudioTrackInfo
import com.tahadeab.noorplayer.data.model.SubtitleTrack
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSubtitleSelectorSheet(
    availableSubtitles: List<SubtitleTrack>,
    selectedSubtitle: SubtitleTrack?,
    secondarySubtitle: SubtitleTrack? = null,
    subtitleDelayMs: Long,
    availableAudioTracks: List<AudioTrackInfo>,
    selectedAudioTrack: AudioTrackInfo?,
    volumePercent: Int,
    audioDelayMs: Int = 0,
    initialTabIndex: Int = 0,
    onSelectSubtitle: (SubtitleTrack?) -> Unit,
    onSelectSecondarySubtitle: (SubtitleTrack?) -> Unit = {},
    onLoadLocalSrt: (String, String) -> Unit = { _, _ -> },
    onLoadLocalSubtitleBytes: (String, ByteArray) -> Unit = { _, _ -> },
    onAdjustSubtitleDelay: (Long) -> Unit,
    onSelectAudioTrack: (AudioTrackInfo?) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onAudioDelayChange: (Int) -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTabIndex by remember { mutableIntStateOf(initialTabIndex) }
    var showPasteSrtDialog by remember { mutableStateOf(false) }
    var pasteSrtText by remember { mutableStateOf("") }
    var pasteSrtName by remember { mutableStateOf("custom_subtitles.srt") }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { picked ->
            val fileName = picked.lastPathSegment?.substringAfterLast("/") ?: "local_subtitles.srt"
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val bytes = runCatching {
                    context.contentResolver.openInputStream(picked)?.use { it.readBytes() }
                }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        onLoadLocalSubtitleBytes(fileName, bytes)
                    }
                }
            }
        }
    }

    if (showPasteSrtDialog) {
        AlertDialog(
            onDismissRequest = { showPasteSrtDialog = false },
            title = { Text(stringResource(R.string.tracks_paste_title)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = pasteSrtName,
                        onValueChange = { pasteSrtName = it },
                        label = { Text(stringResource(R.string.tracks_paste_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pasteSrtText,
                        onValueChange = { pasteSrtText = it },
                        label = { Text(stringResource(R.string.tracks_paste_text_label)) },
                        placeholder = { Text(stringResource(R.string.tracks_paste_placeholder)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pasteSrtText.isNotBlank()) {
                            onLoadLocalSrt(pasteSrtName, pasteSrtText)
                        }
                        showPasteSrtDialog = false
                    }
                ) {
                    Text(stringResource(R.string.tracks_load_subtitle))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteSrtDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.tracks_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))

            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = {
                        Text(
                            stringResource(R.string.tracks_subtitles_tab, availableSubtitles.size),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("subtitles_tab")
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    text = {
                        Text(
                            stringResource(R.string.tracks_audio_tab, availableAudioTracks.size),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("audio_tracks_tab")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (selectedTabIndex == 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.tracks_subtitle_delay, subtitleDelayMs.toInt()),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onAdjustSubtitleDelay(-500L) }, modifier = Modifier.testTag("sub_delay_minus")) {
                        Text(stringResource(R.string.tracks_sub_delay_minus))
                    }
                    TextButton(onClick = { onAdjustSubtitleDelay(500L) }, modifier = Modifier.testTag("sub_delay_plus")) {
                        Text(stringResource(R.string.tracks_sub_delay_plus))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { filePickerLauncher.launch("*/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_local_srt_button")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.tracks_open_srt), fontSize = 13.sp)
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    TextButton(
                        onClick = { showPasteSrtDialog = true },
                        modifier = Modifier.testTag("paste_srt_button")
                    ) {
                        Icon(Icons.Default.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.tracks_paste_srt), fontSize = 13.sp)
                    }
                }

                val dualCandidates = availableSubtitles.filter { it.srtLines.isNotEmpty() }
                if (dualCandidates.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.tracks_secondary_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = secondarySubtitle == null,
                            onClick = { onSelectSecondarySubtitle(null) },
                            label = { Text(stringResource(R.string.tracks_secondary_off), fontSize = 12.sp) },
                            modifier = Modifier.testTag("secondary_subtitle_off")
                        )
                        dualCandidates.forEach { track ->
                            FilterChip(
                                selected = secondarySubtitle?.id == track.id,
                                onClick = { onSelectSecondarySubtitle(track) },
                                label = { Text(track.name, fontSize = 12.sp, maxLines = 1) },
                                modifier = Modifier.testTag("secondary_subtitle_${track.id}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(modifier = Modifier.height(220.dp)) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectSubtitle(null) }
                                .padding(vertical = 10.dp, horizontal = 12.dp)
                                .testTag("disable_subtitles_option")
                        ) {
                            Icon(
                                Icons.Default.SubtitlesOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.tracks_none),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            RadioButton(
                                selected = selectedSubtitle == null,
                                onClick = { onSelectSubtitle(null) },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                        }
                    }

                    items(availableSubtitles, key = { it.id }, contentType = { "subtitle" }) { track ->
                        val isSelected = selectedSubtitle?.id == track.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectSubtitle(track) }
                                .padding(vertical = 10.dp, horizontal = 12.dp)
                                .testTag("sub_track_${track.id}")
                        ) {
                            Icon(
                                Icons.Default.ClosedCaption,
                                contentDescription = track.name,
                                tint = if (track.isExternal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(track.name, fontWeight = FontWeight.SemiBold)
                                    if (track.isExternal) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f))
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                stringResource(R.string.tracks_local_srt_badge),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                                Text(
                                    stringResource(R.string.tracks_language, track.language),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectSubtitle(track) },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            } else {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.tracks_volume_boost, volumePercent),
                            fontWeight = FontWeight.SemiBold,
                            color = if (volumePercent > 100) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Slider(
                        value = volumePercent.toFloat(),
                        onValueChange = { onVolumeChange(it.toInt()) },
                        valueRange = 0f..200f,
                        colors = SliderDefaults.colors(
                            thumbColor = if (volumePercent > 100) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            activeTrackColor = if (volumePercent > 100) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("volume_booster_slider")
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.tracks_audio_delay, audioDelayMs),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onAudioDelayChange((audioDelayMs - 50).coerceIn(-5000, 5000)) },
                            modifier = Modifier.testTag("audio_delay_minus")
                        ) {
                            Text(stringResource(R.string.tracks_audio_delay_minus))
                        }
                        TextButton(
                            onClick = { onAudioDelayChange((audioDelayMs + 50).coerceIn(-5000, 5000)) },
                            modifier = Modifier.testTag("audio_delay_plus")
                        ) {
                            Text(stringResource(R.string.tracks_audio_delay_plus))
                        }
                    }
                    Text(
                        stringResource(R.string.tracks_audio_delay_hint),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Text(
                        stringResource(R.string.tracks_audio_streams),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (availableAudioTracks.isEmpty()) {
                        Text(
                            stringResource(R.string.tracks_no_audio_streams),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.height(190.dp)) {
                            items(availableAudioTracks, key = { it.id }, contentType = { "audio_track" }) { audio ->
                                val isSelected = selectedAudioTrack?.id == audio.id
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSelectAudioTrack(audio) }
                                        .testTag("audio_track_${audio.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = audio.language.uppercase(),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.secondary
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = audio.name,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${audio.channels} • ${audio.bitRate}",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { onSelectAudioTrack(audio) },
                                            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
