package com.tahadeab.noorplayer.data.network

import android.content.Context
import android.util.Base64
import com.tahadeab.noorplayer.security.VaultCrypto
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistent store for LAN/NAS server bookmarks.
 *
 * Metadata lives in app-private SharedPreferences; the password is encrypted with
 * [VaultCrypto] (Android Keystore AES-GCM) and is excluded from JSON backups and Room.
 */
object NetworkServerStore {
    private const val PREFS = "noor_network_servers"
    private const val KEY_SERVERS = "servers"

    @Synchronized
    fun load(context: Context): List<NetworkServer> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SERVERS, null) ?: return emptyList()
        val servers = runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    val protocol = NetworkProtocol.fromKey(o.optString("protocol")) ?: continue
                    val server = NetworkServer(
                        id = o.optString("id"),
                        name = o.optString("name").ifBlank { o.optString("host") },
                        protocol = protocol,
                        host = o.optString("host"),
                        path = o.optString("path"),
                        useTls = o.optBoolean("useTls", false),
                        username = o.optString("username"),
                        encryptedPassword = o.optString("encryptedPassword")
                    )
                    if (server.id.isNotBlank() && server.host.isNotBlank()) add(server)
                }
            }
        }.getOrDefault(emptyList())
        servers.forEach { registerInMemory(it) }
        return servers
    }

    @Synchronized
    fun save(context: Context, server: NetworkServer, plainPassword: String?): NetworkServer {
        val existing = load(context)
        val previous = existing.firstOrNull { it.id == server.id }
        val encrypted = when {
            !plainPassword.isNullOrEmpty() -> encryptPassword(plainPassword)
            server.encryptedPassword.isNotBlank() -> server.encryptedPassword
            previous != null && previous.encryptedPassword.isNotBlank() -> previous.encryptedPassword
            else -> ""
        }
        val stored = server.copy(encryptedPassword = encrypted)
        val updated = existing.filterNot { it.id == stored.id } + stored
        persist(context, updated)
        registerInMemory(stored, plainPassword ?: decryptPassword(stored))
        return stored
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        val existing = load(context)
        val target = existing.firstOrNull { it.id == id }
        persist(context, existing.filterNot { it.id == id })
        if (target != null) {
            NetworkCredentialRegistry.remove(target.protocol, target.host)
        }
    }

    fun decryptPassword(server: NetworkServer): String {
        if (server.encryptedPassword.isBlank()) return ""
        return runCatching {
            val blob = Base64.decode(server.encryptedPassword, Base64.NO_WRAP)
            String(VaultCrypto.decryptChunk(blob, 0, blob.size), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun encryptPassword(plain: String): String {
        val bytes = plain.toByteArray(Charsets.UTF_8)
        val encrypted = VaultCrypto.encryptChunk(bytes, 0, bytes.size)
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun persist(context: Context, servers: List<NetworkServer>) {
        val array = JSONArray()
        servers.forEach { server ->
            array.put(
                JSONObject()
                    .put("id", server.id)
                    .put("name", server.name)
                    .put("protocol", server.protocol.key)
                    .put("host", server.host)
                    .put("path", server.path)
                    .put("useTls", server.useTls)
                    .put("username", server.username)
                    .put("encryptedPassword", server.encryptedPassword)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SERVERS, array.toString())
            .apply()
    }

    private fun registerInMemory(server: NetworkServer, password: String = decryptPassword(server)) {
        if (server.username.isNotBlank() || password.isNotBlank()) {
            NetworkCredentialRegistry.put(server.protocol, server.host, server.username, password)
        }
    }
}
