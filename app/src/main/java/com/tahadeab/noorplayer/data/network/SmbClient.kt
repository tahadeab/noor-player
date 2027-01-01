package com.tahadeab.noorplayer.data.network

import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import java.io.IOException
import java.util.concurrent.TimeUnit

data class SmbEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

/** Directory browsing over SMB2/3 using the pure-Java smbj library. */
class SmbClient {

    fun list(host: String, shareName: String, remotePath: String, username: String, password: String): List<SmbEntry> {
        val client = SMBClient(defaultConfig())
        var connection: com.hierynomus.smbj.connection.Connection? = null
        var session: com.hierynomus.smbj.session.Session? = null
        var share: DiskShare? = null
        try {
            connection = client.connect(host)
            session = connection.authenticate(authContext(username, password))
            share = session.connectShare(shareName) as? DiskShare
                ?: throw IOException("Share $shareName is not a disk share")
            val normalized = remotePath.trim().trim('\\', '/').replace('/', '\\')
            val listing = share.list(normalized)
            return listing.map { info ->
                val directory = (info.fileAttributes and FILE_ATTRIBUTE_DIRECTORY) != 0L
                val childName = info.fileName
                val childPath = if (normalized.isEmpty()) childName else "$normalized\\$childName"
                SmbEntry(
                    name = childName,
                    path = childPath.replace('\\', '/'),
                    isDirectory = directory,
                    sizeBytes = info.endOfFile.coerceAtLeast(0L)
                )
            }.filter { it.name != "." && it.name != ".." }
                .sortedWith(compareByDescending<SmbEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
        } finally {
            runCatching { share?.close() }
            runCatching { session?.close() }
            runCatching { connection?.close() }
        }
    }

    companion object {
        const val FILE_ATTRIBUTE_DIRECTORY = 0x10L

        fun defaultConfig(): SmbConfig = SmbConfig.builder()
            .withTimeout(15, TimeUnit.SECONDS)
            .withReadTimeout(30, TimeUnit.SECONDS)
            .withWriteTimeout(30, TimeUnit.SECONDS)
            .build()

        fun authContext(username: String, password: String): AuthenticationContext {
            if (username.isBlank()) return AuthenticationContext.anonymous()
            return AuthenticationContext(username, password.toCharArray(), "")
        }

        /** Joins an SMB base path and child names to a Media3-playable `smb://` URL. */
        fun buildSmbUrl(host: String, share: String, path: String): String {
            val cleanHost = NetworkUrlValidator.normalizeHost(host).substringBefore(':')
            val segments = listOf(share.trim('/')) +
                path.trim('/').split('/').filter { it.isNotBlank() }
            return "smb://$cleanHost/" + segments.joinToString("/")
        }
    }
}
