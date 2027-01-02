package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.model.SrtLine

private fun formatTranscriptTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(java.util.Locale.US, "%02d:%02d", m, s)
}

/**
 * Scrollable transcript of the active subtitle track. Tapping a line seeks to it; the text can be
 * exported as SRT or WebVTT to app-private external storage for the user to share manually.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranscriptSheet(
    title: String,
    lines: List<SrtLine>,
    delayMs: Long = 0L,
    onSeek: (Long) -> Unit,
    onExportSrt: () -> Unit,
    onExportVtt: () -> Unit,
    isTranscribing: Boolean = false,
    transcriptionProgress: Float? = null,
    onTranscribe: () -> Unit = {},
    onCancelTranscribe: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("transcript_sheet")
        ) {
            Text(
                text = stringResource(R.string.transcript_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(10.dp))

            if (lines.isEmpty()) {
                Text(
                    text = stringResource(R.string.transcript_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .height(360.dp)
                ) {
                    itemsIndexed(lines, contentType = { _, _ -> "transcript_line" }) { _, line ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeek((line.startTimeMs + delayMs).coerceAtLeast(0L)) }
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = formatTranscriptTime(line.startTimeMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(64.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            if (isTranscribing) {
                Text(
                    text = stringResource(R.string.transcript_generating) +
                        (transcriptionProgress?.let { " ${(it * 100).toInt()}%" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { transcriptionProgress?.coerceIn(0f, 1f) ?: 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transcript_progress")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onCancelTranscribe,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transcript_cancel")
                ) {
                    Text(stringResource(R.string.cancel), fontSize = 13.sp)
                }
            } else {
                Button(
                    onClick = onTranscribe,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transcript_generate_srt")
                ) {
                    Text(stringResource(R.string.transcript_generate_srt), fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onExportSrt,
                    enabled = lines.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("transcript_export_srt")
                ) {
                    Text(stringResource(R.string.transcript_export_srt), fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = onExportVtt,
                    enabled = lines.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("transcript_export_vtt")
                ) {
                    Text(stringResource(R.string.transcript_export_vtt), fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
