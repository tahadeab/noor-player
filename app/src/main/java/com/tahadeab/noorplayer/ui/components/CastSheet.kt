package com.tahadeab.noorplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.tahadeab.noorplayer.data.cast.DlnaClient
import com.tahadeab.noorplayer.data.cast.DlnaEntry
import com.tahadeab.noorplayer.data.cast.UpnpDevice
import com.tahadeab.noorplayer.data.cast.UpnpDiscovery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * DLNA / UPnP casting sheet:
 *  1. discovers media renderers (TVs, speakers) and media servers on the local network,
 *  2. lets the user browse a server's ContentDirectory,
 *  3. sends the selected item to the chosen renderer via AVTransport.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isDiscovering by remember { mutableStateOf(true) }
    var devices by remember { mutableStateOf<List<UpnpDevice>>(emptyList()) }
    var selectedRenderer by remember { mutableStateOf<UpnpDevice?>(null) }
    var activeServer by remember { mutableStateOf<UpnpDevice?>(null) }
    var folderStack by remember { mutableStateOf<List<String>>(emptyList()) }
    var entries by remember { mutableStateOf<List<DlnaEntry>>(emptyList()) }
    var isBrowsing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val renderers = devices.filter { it.isRenderer }
    val servers = devices.filter { it.isServer }

    fun discover() {
        isDiscovering = true
        statusMessage = null
        scope.launch {
            val found = withContext(Dispatchers.IO) { UpnpDiscovery.discover(context) }
            devices = found
            if (selectedRenderer == null) selectedRenderer = found.firstOrNull { it.isRenderer }
            isDiscovering = false
            if (found.isEmpty()) {
                statusMessage = context.getString(R.string.cast_no_devices)
            }
        }
    }

    fun browseInto(server: UpnpDevice, objectId: String) {
        isBrowsing = true
        statusMessage = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { DlnaClient.browse(server, objectId) }.getOrDefault(emptyList())
            }
            entries = result
            isBrowsing = false
            if (result.isEmpty()) statusMessage = context.getString(R.string.cast_empty_folder)
        }
    }

    fun openServer(server: UpnpDevice) {
        activeServer = server
        folderStack = listOf("0")
        entries = emptyList()
        if (renderers.isNotEmpty() && selectedRenderer == null) selectedRenderer = renderers.first()
        browseInto(server, "0")
    }

    fun goBackFolder() {
        val server = activeServer ?: return
        if (folderStack.size <= 1) {
            activeServer = null
            entries = emptyList()
            statusMessage = null
            return
        }
        val parentStack = folderStack.dropLast(1)
        folderStack = parentStack
        browseInto(server, parentStack.last())
    }

    fun cast(entry: DlnaEntry) {
        val url = entry.url ?: return
        val renderer = selectedRenderer ?: renderers.firstOrNull()
        if (renderer == null) {
            statusMessage = context.getString(R.string.cast_choose_renderer)
            return
        }
        selectedRenderer = renderer
        statusMessage = context.getString(R.string.cast_sending, entry.title, renderer.name)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                DlnaClient.castToRenderer(renderer, url, entry.title, entry.mimeType)
            }
            statusMessage = result.fold(
                onSuccess = { context.getString(R.string.cast_success, renderer.name) },
                onFailure = { context.getString(R.string.cast_failed, it.message ?: context.getString(R.string.cast_unknown_error)) }
            )
        }
    }

    LaunchedEffect(Unit) { discover() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
                .testTag("cast_sheet")
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (activeServer != null) {
                    IconButton(onClick = { goBackFolder() }, modifier = Modifier.testTag("cast_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Cast, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeServer?.name ?: stringResource(R.string.cast_title),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeServer?.let { stringResource(R.string.cast_server_subtitle) } ?: stringResource(R.string.cast_subtitle),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        activeServer = null
                        entries = emptyList()
                        discover()
                    },
                    enabled = !isDiscovering,
                    modifier = Modifier.testTag("cast_refresh_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.cast_refresh), tint = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(Modifier.height(8.dp))

            statusMessage?.let { message ->
                Text(
                    text = message,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .testTag("cast_status_message")
                )
                Spacer(Modifier.height(4.dp))
            }

            if (activeServer == null) {
                if (isDiscovering) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 18.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.cast_searching), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Column(
                    modifier = Modifier
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (renderers.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.cast_section_renderers))
                        renderers.forEach { renderer ->
                            val selected = selectedRenderer?.location == renderer.location
                            SelectableRow(
                                icon = Icons.Default.Tv,
                                title = renderer.name,
                                subtitle = stringResource(R.string.cast_renderer_desc),
                                selected = selected,
                                onClick = { selectedRenderer = renderer; statusMessage = context.getString(R.string.cast_selected_renderer, renderer.name) },
                                testTag = "renderer_${renderer.name}"
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (servers.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.cast_section_servers))
                        servers.forEach { server ->
                            SelectableRow(
                                icon = Icons.Default.Folder,
                                title = server.name,
                                subtitle = stringResource(R.string.cast_server_desc),
                                selected = false,
                                showCheck = false,
                                onClick = { openServer(server) },
                                testTag = "server_${server.name}"
                            )
                        }
                    }

                    if (!isDiscovering && devices.isEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp)
                        ) {
                            Icon(
                                Icons.Default.Cast,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(R.string.cast_no_devices_title),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.cast_no_devices),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                // Server browser
                selectedRenderer?.let { renderer ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.cast_playing_on, renderer.name),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isBrowsing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 18.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.cast_loading), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Column(
                    modifier = Modifier
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    entries.forEach { entry ->
                        val clickable = entry.isContainer || entry.url != null
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                                .clickable(enabled = clickable) {
                                    if (entry.isContainer) {
                                        folderStack = folderStack + entry.id
                                        browseInto(activeServer!!, entry.id)
                                    } else {
                                        cast(entry)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                                .testTag("dlna_entry_${entry.id}")
                        ) {
                            Icon(
                                imageVector = if (entry.isContainer) Icons.Default.Folder else Icons.Default.Movie,
                                contentDescription = null,
                                tint = if (entry.isContainer) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!entry.isContainer) {
                                    Text(
                                        text = entry.mimeType ?: stringResource(R.string.cast_media),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!entry.isContainer) {
                                Icon(
                                    Icons.Default.Cast,
                                    contentDescription = stringResource(R.string.cast_title),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp, start = 2.dp)
    )
}

@Composable
private fun SelectableRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    showCheck: Boolean = true
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (showCheck && selected) {
            Icon(Icons.Default.Check, contentDescription = stringResource(R.string.selected), tint = MaterialTheme.colorScheme.primary)
        }
    }
}
