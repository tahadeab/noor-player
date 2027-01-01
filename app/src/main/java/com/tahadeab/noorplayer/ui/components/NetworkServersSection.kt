package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.network.NetworkProtocol
import com.tahadeab.noorplayer.data.network.NetworkServer
import com.tahadeab.noorplayer.data.network.NetworkServerStore
import com.tahadeab.noorplayer.data.network.NetworkUrlValidator
import com.tahadeab.noorplayer.data.network.SmbClient
import com.tahadeab.noorplayer.data.network.WebDavClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private data class BrowseEntry(
    val name: String,
    val isDirectory: Boolean,
    val url: String,
    val browseTarget: String
)

/**
 * LAN/NAS server bookmarks and browser (WebDAV + SMB). Passwords are encrypted with Android
 * Keystore via [NetworkServerStore] and never leave the device or enter JSON backups.
 */
@Composable
fun NetworkServersSection(
    onPlayUrl: (url: String, title: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val servers = remember { mutableStateListOf<NetworkServer>() }
    var showEditor by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<NetworkServer?>(null) }
    var browseServer by remember { mutableStateOf<NetworkServer?>(null) }

    suspend fun reload() {
        val loaded = withContext(Dispatchers.IO) { NetworkServerStore.load(context) }
        servers.clear()
        servers.addAll(loaded)
    }

    LaunchedEffect(Unit) { reload() }

    if (showEditor) {
        ServerEditorDialog(
            existing = editingServer,
            onDismiss = { showEditor = false },
            onSave = { server, password ->
                scope.launch {
                    withContext(Dispatchers.IO) { NetworkServerStore.save(context, server, password) }
                    showEditor = false
                    reload()
                }
            }
        )
    }

    browseServer?.let { server ->
        ServerBrowserDialog(
            server = server,
            onPlay = { url, title ->
                onPlayUrl(url, title)
            },
            onDismiss = { browseServer = null }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.lan_nas_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.lan_nas_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                onClick = {
                    editingServer = null
                    showEditor = true
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.testTag("lan_nas_add_server")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.lan_nas_add), modifier = Modifier.size(20.dp))
                }
            }
        }

        if (servers.isEmpty()) {
            Text(
                text = stringResource(R.string.lan_nas_empty),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        } else {
            servers.forEach { server ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("lan_server_${server.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = server.name,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${server.protocol.key.uppercase()} • ${server.baseUrl()}",
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = { browseServer = server },
                            modifier = Modifier.testTag("lan_server_browse_${server.id}")
                        ) {
                            Text(stringResource(R.string.lan_nas_browse))
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { NetworkServerStore.delete(context, server.id) }
                                    reload()
                                }
                            },
                            modifier = Modifier.testTag("lan_server_delete_${server.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.lan_nas_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
    }
}

@Composable
private fun ServerEditorDialog(
    existing: NetworkServer?,
    onDismiss: () -> Unit,
    onSave: (NetworkServer, String?) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var protocol by remember { mutableStateOf(existing?.protocol ?: NetworkProtocol.WEBDAV) }
    var host by remember { mutableStateOf(existing?.host.orEmpty()) }
    var path by remember { mutableStateOf(existing?.path.orEmpty()) }
    var useTls by remember { mutableStateOf(existing?.useTls ?: false) }
    var username by remember { mutableStateOf(existing?.username.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var errorKey by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lan_nas_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = protocol == NetworkProtocol.WEBDAV,
                        onClick = { protocol = NetworkProtocol.WEBDAV },
                        label = { Text(stringResource(R.string.lan_nas_protocol_webdav)) },
                        modifier = Modifier.testTag("lan_editor_webdav_chip")
                    )
                    FilterChip(
                        selected = protocol == NetworkProtocol.SMB,
                        onClick = { protocol = NetworkProtocol.SMB },
                        label = { Text(stringResource(R.string.lan_nas_protocol_smb)) },
                        modifier = Modifier.testTag("lan_editor_smb_chip")
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.lan_nas_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lan_editor_name")
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text(stringResource(R.string.lan_nas_host_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lan_editor_host")
                )
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = {
                        Text(
                            stringResource(
                                if (protocol == NetworkProtocol.SMB) R.string.lan_nas_smb_path_label
                                else R.string.lan_nas_path_label
                            )
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lan_editor_path")
                )
                if (protocol == NetworkProtocol.WEBDAV) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.lan_nas_tls_label),
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = useTls,
                            onCheckedChange = { useTls = it },
                            modifier = Modifier.testTag("lan_editor_tls")
                        )
                    }
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(R.string.lan_nas_username_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lan_editor_username")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.lan_nas_password_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lan_editor_password")
                )
                errorKey?.let { key ->
                    Text(
                        text = stringResource(
                            when (key) {
                                "smb_path" -> R.string.lan_nas_error_smb_path
                                else -> R.string.lan_nas_error_host
                            }
                        ),
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val problem = NetworkUrlValidator.validate(protocol, host, path)
                    if (problem != null) {
                        errorKey = problem
                    } else {
                        val normalizedHost = NetworkUrlValidator.normalizeHost(host)
                        val normalizedPath = NetworkUrlValidator.normalizePath(path)
                        val server = NetworkServer(
                            id = existing?.id ?: UUID.randomUUID().toString(),
                            name = name.trim().ifBlank { normalizedHost },
                            protocol = protocol,
                            host = normalizedHost,
                            path = normalizedPath,
                            useTls = useTls && protocol == NetworkProtocol.WEBDAV,
                            username = username.trim(),
                            encryptedPassword = existing?.encryptedPassword.orEmpty()
                        )
                        onSave(server, password.takeIf { it.isNotEmpty() })
                    }
                },
                modifier = Modifier.testTag("lan_editor_save")
            ) {
                Text(stringResource(R.string.lan_nas_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun ServerBrowserDialog(
    server: NetworkServer,
    onPlay: (url: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val entries = remember { mutableStateListOf<BrowseEntry>() }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var reloadTick by remember { mutableIntStateOf(0) }

    // WebDAV stack of absolute URLs; SMB stack of share-relative directory paths.
    val stack = remember {
        mutableStateListOf(
            if (server.protocol == NetworkProtocol.SMB) {
                NetworkUrlValidator.normalizePath(server.path)
                    .split('/')
                    .filter { it.isNotBlank() }
                    .drop(1)
                    .joinToString("/")
            } else {
                ""
            }
        )
    }
    val current = stack.lastOrNull().orEmpty()

    val credentials = remember(server.id, server.encryptedPassword) {
        server.username to NetworkServerStore.decryptPassword(server)
    }

    fun resolveSmbShareAndPath(): Pair<String, String> {
        val segments = NetworkUrlValidator.normalizePath(server.path).split('/').filter { it.isNotBlank() }
        val share = segments.firstOrNull().orEmpty()
        return share to segments.drop(1).joinToString("/")
    }

    suspend fun loadWebDav(target: String) {
        val result = withContext(Dispatchers.IO) {
            val base = if (target.isBlank()) server.baseUrl() else target
            WebDavClient(username = credentials.first, password = credentials.second).list(base)
        }
        result.onSuccess { list ->
            entries.clear()
            entries.addAll(
                list.filter { it.href.trimEnd('/') != (if (target.isBlank()) server.baseUrl() else target).trimEnd('/') }
                    .map { entry ->
                        BrowseEntry(
                            name = entry.name,
                            isDirectory = entry.isCollection,
                            url = entry.href,
                            browseTarget = entry.href
                        )
                    }
            )
            failed = false
        }.onFailure {
            entries.clear()
            failed = true
        }
    }

    suspend fun loadSmb(target: String) {
        val (share, _) = resolveSmbShareAndPath()
        // `target` is always the full share-relative directory path (stack starts at baseDir).
        val result = withContext(Dispatchers.IO) {
            runCatching {
                SmbClient().list(
                    host = server.host,
                    shareName = share,
                    remotePath = target,
                    username = credentials.first,
                    password = credentials.second
                )
            }
        }
        result.onSuccess { list ->
            entries.clear()
            entries.addAll(
                list.map { entry ->
                    BrowseEntry(
                        name = entry.name,
                        isDirectory = entry.isDirectory,
                        url = SmbClient.buildSmbUrl(server.host, share, entry.path),
                        browseTarget = entry.path
                    )
                }
            )
            failed = false
        }.onFailure {
            entries.clear()
            failed = true
        }
    }

    LaunchedEffect(current, reloadTick) {
        loading = true
        if (server.protocol == NetworkProtocol.WEBDAV) loadWebDav(current) else loadSmb(current)
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lan_nas_browse_title, server.name, server.protocol.key.uppercase())) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
                        enabled = stack.size > 1,
                        modifier = Modifier.testTag("lan_browse_up")
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = stringResource(R.string.lan_nas_up))
                    }
                    Text(
                        text = current.ifBlank {
                            if (server.protocol == NetworkProtocol.WEBDAV) server.baseUrl() else server.path
                        },
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider()
                when {
                    loading -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                    failed -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.lan_nas_browse_error),
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(onClick = { reloadTick++ }) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                    entries.isEmpty() -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.lan_nas_empty_folder),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(modifier = Modifier.height(240.dp)) {
                            items(entries, key = { "${it.isDirectory}_${it.url}" }) { entry ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .padding(vertical = 6.dp, horizontal = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (entry.isDirectory) Icons.Default.Folder else Icons.Default.Movie,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = entry.name,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (entry.isDirectory) {
                                        TextButton(
                                            onClick = { stack.add(entry.browseTarget) },
                                            modifier = Modifier.testTag("lan_browse_dir_${entry.name}")
                                        ) {
                                            Text(stringResource(R.string.lan_nas_open))
                                        }
                                    } else {
                                        TextButton(
                                            onClick = {
                                                onPlay(entry.url, entry.name)
                                                onDismiss()
                                            },
                                            modifier = Modifier.testTag("lan_browse_file_${entry.name}")
                                        ) {
                                            Text(stringResource(R.string.play))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
