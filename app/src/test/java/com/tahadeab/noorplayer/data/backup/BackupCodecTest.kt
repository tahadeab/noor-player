package com.tahadeab.noorplayer.data.backup

import com.tahadeab.noorplayer.data.db.AppSettingsEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupCodecTest {
    @Test
    fun roundTripsPreferencesWithoutSecrets() {
        val settings = AppSettingsEntity(
            vaultPinHash = "secret-hash",
            vaultPinSalt = "secret-salt",
            themeMode = "AMOLED",
            defaultDecoder = "SW",
            subtitleFontSizeSp = 22,
            homeSections = "continue_watching,quick_actions"
        )
        val snapshot = BackupSnapshot(
            settings = settings,
            streams = listOf(BackupStream("Radio", "https://example.com/live.m3u8", "application/x-mpegURL")),
            playlists = listOf(BackupPlaylist("Favorites mix", listOf("aud_1", "aud_2"))),
            favoriteIds = listOf("vid_10")
        )
        val json = BackupCodec.encode(snapshot)
        assertFalse(json.contains("secret-hash"))
        assertFalse(json.contains("secret-salt"))
        val decoded = BackupCodec.decode(json)!!
        assertEquals("AMOLED", decoded.settings.themeMode)
        assertEquals("SW", decoded.settings.defaultDecoder)
        assertEquals(22, decoded.settings.subtitleFontSizeSp)
        assertEquals("continue_watching,quick_actions", decoded.settings.homeSections)
        assertEquals("", decoded.settings.vaultPinHash)
        assertEquals(1, decoded.streams.size)
        assertEquals("https://example.com/live.m3u8", decoded.streams[0].uri)
        assertEquals(listOf("aud_1", "aud_2"), decoded.playlists[0].mediaIds)
        assertEquals(listOf("vid_10"), decoded.favoriteIds)
        assertTrue(BackupCodec.encode(snapshot).contains("\"format\": \"noor-backup\""))
    }

    @Test
    fun rejectsInvalidOrUnsupportedBackups() {
        assertNull(BackupCodec.decode("not json"))
        assertNull(BackupCodec.decode("{\"format\":\"other\",\"version\":1}"))
        assertNull(BackupCodec.decode("{\"format\":\"noor-backup\",\"version\":99}"))
    }

    @Test
    fun excludesLanNasCredentialsFromExportAndImport() {
        val snapshot = BackupSnapshot(
            settings = AppSettingsEntity(),
            streams = emptyList(),
            playlists = emptyList(),
            favoriteIds = emptyList()
        )
        val json = BackupCodec.encode(snapshot)
        assertFalse(json.contains("networkServers"))
        assertFalse(json.contains("encryptedPassword"))
        assertFalse(json.contains("password"))

        // Unknown network server blocks in a crafted backup are ignored.
        val crafted = json.replace(
            "\"favorites\": []",
            "\"networkServers\": [{\"host\":\"nas.local\",\"password\":\"leak\"}], \"favorites\": []"
        )
        val decoded = BackupCodec.decode(crafted)
        assertTrue(decoded != null)
        assertTrue(decoded!!.streams.isEmpty())
        assertTrue(decoded.favoriteIds.isEmpty())
    }
}
