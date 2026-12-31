package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.playback.DecoderDiagnosticsState
import com.tahadeab.noorplayer.util.Formatters
import java.text.DateFormat
import java.util.Date

@Composable
fun VideoInfoDialog(
    item: MediaItemEntity,
    formatTime: (Long) -> String,
    formatSize: (Long) -> String,
    diagnostics: DecoderDiagnosticsState? = null,
    onDismiss: () -> Unit
) {
    val addedText = remember(item.dateAdded) {
        runCatching {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.dateAdded))
        }.getOrDefault("")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.info_title), fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                InfoRow(stringResource(R.string.info_title_label), item.title)
                InfoRow(
                    stringResource(R.string.info_location),
                    if (item.uri.startsWith("http", ignoreCase = true) ||
                        item.uri.startsWith("rtsp", ignoreCase = true) ||
                        item.uri.startsWith("rtmp", ignoreCase = true)
                    ) item.uri else item.uri.substringAfterLast('/')
                )
                if (item.resolution.isNotBlank()) {
                    val quality = Formatters.qualityLabel(item.resolution)
                    val dimensions = Formatters.formatDimensions(item.resolution)
                    val value = if (quality.isNotBlank()) "$quality · $dimensions" else dimensions
                    InfoRow(stringResource(R.string.info_resolution), Formatters.isolateLtr(value))
                }
                if (item.durationMs > 0L) {
                    InfoRow(stringResource(R.string.info_duration), Formatters.isolateLtr(formatTime(item.durationMs)))
                }
                if (item.fileSize > 0L) {
                    InfoRow(stringResource(R.string.info_size), Formatters.isolateLtr(formatSize(item.fileSize)))
                }
                if (item.folderName.isNotBlank()) {
                    InfoRow(stringResource(R.string.info_folder), item.folderName)
                }
                if (item.mimeType.isNotBlank()) {
                    InfoRow(stringResource(R.string.info_mime), item.mimeType)
                }
                if (addedText.isNotBlank()) {
                    InfoRow(stringResource(R.string.info_added), addedText)
                }
                if (diagnostics != null) {
                    val decoderText = when {
                        diagnostics.decoderName.isNullOrBlank() -> stringResource(R.string.decoder_unknown)
                        diagnostics.decoderHardwareAccelerated == true ->
                            diagnostics.decoderName + " • " + stringResource(R.string.decoder_hardware_yes)
                        diagnostics.decoderHardwareAccelerated == false ->
                            diagnostics.decoderName + " • " + stringResource(R.string.decoder_hardware_no)
                        else -> diagnostics.decoderName
                    }
                    InfoRow(stringResource(R.string.decoder_active_label), decoderText)
                    diagnostics.videoMimeType?.takeIf { it.isNotBlank() }?.let {
                        InfoRow(stringResource(R.string.info_mime), it)
                    }
                    if (diagnostics.width > 0 && diagnostics.height > 0) {
                        val fps = if (diagnostics.frameRate > 0f) String.format(java.util.Locale.US, " @ %.2f fps", diagnostics.frameRate) else ""
                        InfoRow(
                            stringResource(R.string.info_resolution),
                            Formatters.isolateLtr("${diagnostics.width}×${diagnostics.height}$fps")
                        )
                    }
                    if (diagnostics.bitrate > 0) {
                        InfoRow("Bitrate", Formatters.isolateLtr("${diagnostics.bitrate / 1000} kbps"))
                    }
                    if (diagnostics.droppedFrames > 0) {
                        InfoRow("Dropped frames", Formatters.isolateLtr(diagnostics.droppedFrames.toString()))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_info_dialog_button")) {
                Text(stringResource(R.string.close), fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        Text(
            value,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}
