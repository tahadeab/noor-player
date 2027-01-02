package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity

/**
 * Edits local audio metadata (title, artist, album). Saving updates Room and, when the file is a
 * MediaStore entry, best-effort syncs the same values back to MediaStore with system confirmation
 * on Android 11+.
 */
@Composable
fun AudioTagEditorDialog(
    item: MediaItemEntity,
    onSave: (title: String, artist: String, album: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(item.id) { mutableStateOf(item.title) }
    var artist by remember(item.id) {
        mutableStateOf(
            item.artist.ifBlank {
                val idx = item.title.indexOf(" - ")
                if (idx > 0) item.title.substring(0, idx).trim() else ""
            }
        )
    }
    var album by remember(item.id) {
        mutableStateOf(item.album.ifBlank { item.folderName })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("audio_tag_editor_dialog"),
        title = { Text(stringResource(R.string.audio_tags_edit)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(200) },
                    label = { Text(stringResource(R.string.audio_tags_title)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_tag_title")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it.take(200) },
                    label = { Text(stringResource(R.string.audio_tags_artist)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_tag_artist")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it.take(200) },
                    label = { Text(stringResource(R.string.audio_tags_album)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_tag_album")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, artist, album) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("audio_tag_save")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
