package com.tahadeab.noorplayer.data.backup

import com.tahadeab.noorplayer.data.db.AppSettingsEntity
import org.json.JSONArray
import org.json.JSONObject

data class BackupStream(val title: String, val uri: String, val mimeType: String)

data class BackupPlaylist(val name: String, val mediaIds: List<String>)

/**
 * User-controlled, human-inspectable backup of non-secret preferences and library metadata.
 * Never contains vault PIN hashes/salts, vault entries, encrypted files or any encryption key.
 */
data class BackupSnapshot(
    val settings: AppSettingsEntity,
    val streams: List<BackupStream>,
    val playlists: List<BackupPlaylist>,
    val favoriteIds: List<String>
)

object BackupCodec {
    const val FORMAT = "noor-backup"
    const val VERSION = 1

    fun encode(snapshot: BackupSnapshot): String {
        val s = snapshot.settings
        val settings = JSONObject()
            .put("defaultDecoder", s.defaultDecoder)
            .put("themeMode", s.themeMode)
            .put("volumeBoostEnabled", s.volumeBoostEnabled)
            .put("maxAudioVolumePercent", s.maxAudioVolumePercent)
            .put("backgroundPlayMode", s.backgroundPlayMode)
            .put("autoResumePlayback", s.autoResumePlayback)
            .put("equalizerPreset", s.equalizerPreset)
            .put("subtitleFontSizeSp", s.subtitleFontSizeSp)
            .put("subtitleTextColorHex", s.subtitleTextColorHex)
            .put("subtitleBgColorHex", s.subtitleBgColorHex)
            .put("vaultAutoLockMinutes", s.vaultAutoLockMinutes)
            .put("vaultBiometricEnabled", s.vaultBiometricEnabled)
            .put("homeSections", s.homeSections)
        val streams = JSONArray()
        snapshot.streams.forEach {
            streams.put(
                JSONObject()
                    .put("title", it.title)
                    .put("uri", it.uri)
                    .put("mimeType", it.mimeType)
            )
        }
        val playlists = JSONArray()
        snapshot.playlists.forEach { playlist ->
            playlists.put(
                JSONObject()
                    .put("name", playlist.name)
                    .put("mediaIds", JSONArray().apply { playlist.mediaIds.forEach { put(it) } })
            )
        }
        val favorites = JSONArray().apply { snapshot.favoriteIds.forEach { put(it) } }
        return JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("settings", settings)
            .put("streams", streams)
            .put("playlists", playlists)
            .put("favorites", favorites)
            .toString(2)
    }

    /** Returns null for malformed JSON, wrong format or unsupported versions. */
    fun decode(json: String): BackupSnapshot? = runCatching {
        val root = JSONObject(json)
        if (root.optString("format") != FORMAT) return null
        if (root.optInt("version", -1) != VERSION) return null
        val settingsJson = root.optJSONObject("settings") ?: JSONObject()
        val defaults = AppSettingsEntity()
        val settings = defaults.copy(
            defaultDecoder = settingsJson.optString("defaultDecoder", defaults.defaultDecoder),
            themeMode = settingsJson.optString("themeMode", defaults.themeMode),
            volumeBoostEnabled = settingsJson.optBoolean("volumeBoostEnabled", defaults.volumeBoostEnabled),
            maxAudioVolumePercent = settingsJson.optInt("maxAudioVolumePercent", defaults.maxAudioVolumePercent)
                .coerceIn(100, 400),
            backgroundPlayMode = settingsJson.optBoolean("backgroundPlayMode", defaults.backgroundPlayMode),
            autoResumePlayback = settingsJson.optBoolean("autoResumePlayback", defaults.autoResumePlayback),
            equalizerPreset = settingsJson.optString("equalizerPreset", defaults.equalizerPreset),
            subtitleFontSizeSp = settingsJson.optInt("subtitleFontSizeSp", defaults.subtitleFontSizeSp)
                .coerceIn(10, 48),
            subtitleTextColorHex = settingsJson.optString("subtitleTextColorHex", defaults.subtitleTextColorHex),
            subtitleBgColorHex = settingsJson.optString("subtitleBgColorHex", defaults.subtitleBgColorHex),
            vaultAutoLockMinutes = settingsJson.optInt("vaultAutoLockMinutes", defaults.vaultAutoLockMinutes)
                .coerceIn(0, 120),
            vaultBiometricEnabled = settingsJson.optBoolean("vaultBiometricEnabled", false),
            homeSections = settingsJson.optString("homeSections", defaults.homeSections)
        )
        val streams = mutableListOf<BackupStream>()
        val streamsArray = root.optJSONArray("streams") ?: JSONArray()
        for (i in 0 until streamsArray.length()) {
            val o = streamsArray.optJSONObject(i) ?: continue
            val uri = o.optString("uri").trim()
            if (uri.isEmpty()) continue
            streams += BackupStream(
                title = o.optString("title").trim().ifEmpty { "Stream" }.take(200),
                uri = uri,
                mimeType = o.optString("mimeType", "video/mp4")
            )
        }
        val playlists = mutableListOf<BackupPlaylist>()
        val playlistsArray = root.optJSONArray("playlists") ?: JSONArray()
        for (i in 0 until playlistsArray.length()) {
            val o = playlistsArray.optJSONObject(i) ?: continue
            val name = o.optString("name").trim().take(80)
            if (name.isEmpty()) continue
            val ids = mutableListOf<String>()
            val idsArray = o.optJSONArray("mediaIds") ?: JSONArray()
            for (j in 0 until idsArray.length()) {
                idsArray.optString(j).takeIf { it.isNotBlank() }?.let { ids += it }
            }
            playlists += BackupPlaylist(name, ids)
        }
        val favorites = mutableListOf<String>()
        val favoritesArray = root.optJSONArray("favorites") ?: JSONArray()
        for (i in 0 until favoritesArray.length()) {
            favoritesArray.optString(i).takeIf { it.isNotBlank() }?.let { favorites += it }
        }
        BackupSnapshot(settings, streams, playlists, favorites)
    }.getOrNull()
}
