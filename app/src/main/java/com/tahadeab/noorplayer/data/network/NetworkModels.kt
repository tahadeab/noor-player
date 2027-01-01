package com.tahadeab.noorplayer.data.network

import java.util.concurrent.ConcurrentHashMap

enum class NetworkProtocol(val key: String) {
    WEBDAV("webdav"),
    SMB("smb");

    companion object {
        fun fromKey(value: String): NetworkProtocol? =
            entries.firstOrNull { it.key.equals(value, ignoreCase = true) }
    }
}

/**
 * A saved LAN/NAS server bookmark. The password is stored only as an Android Keystore encrypted
 * blob (see [NetworkServerStore]) and is never written to Room or exported in JSON backups.
 */
data class NetworkServer(
    val id: String,
    val name: String,
    val protocol: NetworkProtocol,
    val host: String,
    val path: String = "",
    val useTls: Boolean = false,
    val username: String = "",
    val encryptedPassword: String = ""
) {
    /** WebDAV base URL, or SMB UNC-style URL for the configured share root. */
    fun baseUrl(): String = when (protocol) {
        NetworkProtocol.WEBDAV -> NetworkUrlValidator.webDavBaseUrl(host, path, useTls)
        NetworkProtocol.SMB -> NetworkUrlValidator.smbBaseUrl(host, path)
    }
}

data class ServerCredentials(val username: String, val password: String)

/**
 * In-memory credential registry used by the OkHttp/SMB transport layers. Values are loaded from
 * the Keystore-encrypted server store and never persisted in plaintext.
 */
object NetworkCredentialRegistry {
    private val credentials = ConcurrentHashMap<String, ServerCredentials>()

    private fun keys(protocol: NetworkProtocol, host: String): List<String> {
        val clean = host.trim().lowercase().trimEnd('/')
        val result = mutableListOf("${protocol.key}|$clean")
        val hostNoPort = clean.substringBefore(':')
        result += "${protocol.key}|$hostNoPort"
        val port = clean.substringAfter(':', "")
        if (port.isNotEmpty()) result += "${protocol.key}|$hostNoPort:$port"
        return result.distinct()
    }

    fun put(protocol: NetworkProtocol, host: String, username: String, password: String) {
        keys(protocol, host).forEach { credentials[it] = ServerCredentials(username, password) }
    }

    fun get(protocol: NetworkProtocol, host: String): ServerCredentials? {
        for (key in keys(protocol, host)) {
            credentials[key]?.let { return it }
        }
        return null
    }

    fun remove(protocol: NetworkProtocol, host: String) {
        keys(protocol, host).forEach { credentials.remove(it) }
    }

    fun clear() = credentials.clear()
}

/** Pure helpers for server URL validation/normalisation (unit-tested). */
object NetworkUrlValidator {
    private val hostPattern = Regex("^[A-Za-z0-9._-]+(:\\d{1,5})?$")

    fun normalizeHost(raw: String): String {
        var value = raw.trim()
        value = value.removePrefix("smb://").removePrefix("SMB://")
        value = value.removePrefix("http://").removePrefix("https://")
        value = value.removePrefix("HTTP://").removePrefix("HTTPS://")
        value = value.substringBefore('/').trim().trimEnd(':')
        return value
    }

    fun isValidHost(raw: String): Boolean {
        val host = normalizeHost(raw)
        if (host.isEmpty() || host.length > 253) return false
        if (!hostPattern.matches(host)) return false
        val port = host.substringAfter(':', "")
        if (port.isNotEmpty()) {
            val portNum = port.toIntOrNull() ?: return false
            if (portNum !in 1..65535) return false
        }
        return true
    }

    fun normalizePath(raw: String): String {
        val cleaned = raw.trim().replace('\\', '/')
        val segments = cleaned.split('/').filter { it.isNotBlank() && it != "." && it != ".." }
        return segments.joinToString("/")
    }

    fun webDavBaseUrl(host: String, path: String, useTls: Boolean): String {
        val scheme = if (useTls) "https" else "http"
        val cleanHost = normalizeHost(host)
        val cleanPath = normalizePath(path)
        return if (cleanPath.isEmpty()) "$scheme://$cleanHost" else "$scheme://$cleanHost/$cleanPath"
    }

    fun smbBaseUrl(host: String, path: String): String {
        val cleanHost = normalizeHost(host).substringBefore(':')
        val cleanPath = normalizePath(path)
        return if (cleanPath.isEmpty()) "smb://$cleanHost" else "smb://$cleanHost/$cleanPath"
    }

    /** Splits an SMB URL into host, share name and share-relative path. */
    data class SmbLocation(val host: String, val share: String, val path: String)

    fun parseSmbUrl(url: String): SmbLocation? {
        val trimmed = url.trim()
        if (!trimmed.startsWith("smb://", ignoreCase = true)) return null
        val rest = trimmed.substring(6).trimStart('/')
        val host = rest.substringBefore('/').substringBefore(':')
        if (host.isBlank()) return null
        val afterHost = rest.substringAfter('/', "")
        val segments = afterHost.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return null
        val share = segments.first()
        val relative = segments.drop(1).joinToString("/")
        return SmbLocation(host, share, relative)
    }

    /**
     * Validates a WebDAV/SMB bookmark before saving. Returns null when valid, otherwise a short
     * machine-readable error key ("host", "smb_path").
     */
    fun validate(protocol: NetworkProtocol, host: String, path: String): String? {
        if (!isValidHost(host)) return "host"
        return when (protocol) {
            NetworkProtocol.WEBDAV -> null
            NetworkProtocol.SMB -> {
                val clean = normalizePath(path)
                if (clean.isEmpty()) "smb_path" else null
            }
        }
    }
}
