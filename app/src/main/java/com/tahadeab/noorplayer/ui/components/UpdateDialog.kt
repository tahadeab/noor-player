package com.tahadeab.noorplayer.ui.components

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.update.UpdateInfo
import com.tahadeab.noorplayer.data.update.UpdateManager
import kotlinx.coroutines.launch

/**
 * Dialog shown when a newer GitHub release is available. Lets the user
 * download the APK (with progress), verify it and launch the installer.
 */
@Composable
fun UpdateAvailableDialog(
    info: UpdateInfo,
    currentVersion: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { UpdateManager(context) }
    var status by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val installPermissionText = stringResource(R.string.update_dialog_install_permission)
    val downloadingText = stringResource(R.string.update_dialog_downloading)
    val openingText = stringResource(R.string.update_dialog_opening)
    val installerErrorText = stringResource(R.string.update_dialog_installer_error)
    val downloadFailedText = stringResource(R.string.update_dialog_download_failed)

    fun downloadAndInstall() {
        if (busy) return
        if (!manager.canInstallPackages()) {
            error = installPermissionText
            manager.openInstallPermissionSettings()
            return
        }
        busy = true
        error = null
        status = downloadingText
        progress = 0
        scope.launch {
            val result = manager.downloadApk(info) { progress = it }
            result.mapCatching { apk ->
                manager.verifyDownloadedApk(apk, info).getOrThrow()
                apk
            }.onSuccess { apk ->
                status = openingText
                runCatching { manager.installApk(apk) }
                    .onFailure { error = it.message ?: installerErrorText }
                busy = false
            }.onFailure {
                error = it.message ?: downloadFailedText
                busy = false
            }        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.update_dialog_title), fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Text(
                    stringResource(R.string.update_dialog_version, info.version, currentVersion),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                if (info.notes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(info.notes.take(1200), fontSize = 13.sp)
                }
                if (status.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(status, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
                val p = progress
                if (busy && p != null) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { p / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { downloadAndInstall() }, enabled = !busy) {
                Text(
                    stringResource(
                        if (error != null) R.string.update_dialog_retry else R.string.update_dialog_update_now
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.update_dialog_later))
            }
        }
    )
}

/**
 * Small inline helper used by Settings to report the current build version.
 */
fun currentAppVersion(context: Context): String = UpdateManager(context).currentVersion
