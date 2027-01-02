package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.StudyNoteEntity
import com.tahadeab.noorplayer.study.PomodoroPhase
import com.tahadeab.noorplayer.study.PomodoroPreset
import com.tahadeab.noorplayer.study.PomodoroState
import com.tahadeab.noorplayer.study.StudyNotesExporter
import java.util.Locale

private fun formatPomodoroTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

/**
 * Study Mode notes for the active media: add a note at the current playback position, jump to any
 * saved timestamp, delete notes and export the whole list as Markdown. All data stays on device.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyNotesSheet(
    mediaTitle: String,
    currentPositionMs: Long,
    notes: List<StudyNoteEntity>,
    onSeek: (Long) -> Unit,
    onAddNote: (Long, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onExportMarkdown: () -> Unit,
    pomodoroState: PomodoroState = PomodoroState(),
    pomodoroAutoPause: Boolean = false,
    onPomodoroPreset: (PomodoroPreset) -> Unit = {},
    onPomodoroStart: () -> Unit = {},
    onPomodoroPause: () -> Unit = {},
    onPomodoroReset: () -> Unit = {},
    onPomodoroAutoPauseChanged: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember { mutableStateOf("") }
    val sorted = remember(notes) { notes.sortedBy { it.positionMs } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("study_notes_sheet")
        ) {
            Text(
                text = stringResource(R.string.study_notes_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = mediaTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(2000) },
                label = { Text(stringResource(R.string.study_note_hint)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_note_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        onAddNote(currentPositionMs, draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("study_note_add_button")
                ) {
                    Text(stringResource(R.string.study_note_add))
                }
                Text(
                    text = stringResource(
                        R.string.study_note_at_time,
                        StudyNotesExporter.formatTimestamp(currentPositionMs)
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))

            // Focus timer (Pomodoro)
            Text(
                text = stringResource(R.string.pomodoro_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = pomodoroState.preset == PomodoroPreset.FOCUS_25_5,
                    onClick = { onPomodoroPreset(PomodoroPreset.FOCUS_25_5) },
                    label = { Text(stringResource(R.string.pomodoro_25_5), fontSize = 12.sp) },
                    modifier = Modifier.testTag("pomodoro_preset_25")
                )
                FilterChip(
                    selected = pomodoroState.preset == PomodoroPreset.FOCUS_50_10,
                    onClick = { onPomodoroPreset(PomodoroPreset.FOCUS_50_10) },
                    label = { Text(stringResource(R.string.pomodoro_50_10), fontSize = 12.sp) },
                    modifier = Modifier.testTag("pomodoro_preset_50")
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatPomodoroTime(pomodoroState.remainingMs),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (pomodoroState.phase == PomodoroPhase.FOCUS)
                        MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.testTag("pomodoro_remaining")
                )
            }
            Text(
                text = stringResource(
                    if (pomodoroState.phase == PomodoroPhase.FOCUS) R.string.pomodoro_focus
                    else R.string.pomodoro_break
                ) + " · " + stringResource(
                    R.string.pomodoro_sessions, pomodoroState.completedFocusSessions
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        if (pomodoroState.running) onPomodoroPause() else onPomodoroStart()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("pomodoro_toggle")
                ) {
                    Text(
                        stringResource(
                            if (pomodoroState.running) R.string.pomodoro_pause
                            else R.string.pomodoro_start
                        )
                    )
                }
                OutlinedButton(
                    onClick = onPomodoroReset,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("pomodoro_reset")
                ) {
                    Text(stringResource(R.string.pomodoro_reset))
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.pomodoro_auto_pause),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = pomodoroAutoPause,
                    onCheckedChange = onPomodoroAutoPauseChanged,
                    modifier = Modifier.testTag("pomodoro_auto_pause_switch")
                )
            }
            Spacer(Modifier.height(12.dp))

            if (sorted.isEmpty()) {
                Text(
                    text = stringResource(R.string.study_notes_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .testTag("study_notes_list")
                ) {
                    items(sorted, key = { it.id }, contentType = { "note" }) { note ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeek(note.positionMs) }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = StudyNotesExporter.formatTimestamp(note.positionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(72.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = note.note.ifBlank { stringResource(R.string.study_note_bookmark) },
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.study_note_delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onExportMarkdown,
                enabled = sorted.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_notes_export_button")
            ) {
                Text(stringResource(R.string.study_notes_export), fontSize = 13.sp)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
