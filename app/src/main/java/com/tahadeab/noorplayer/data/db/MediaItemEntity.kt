package com.tahadeab.noorplayer.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val uri: String,
    val folderName: String,
    val durationMs: Long,
    val fileSize: Long,
    val resolution: String,
    val isVideo: Boolean = true,
    val lastPositionMs: Long = 0L,
    val isFavorite: Boolean = false,
    val isHiddenInVault: Boolean = false,
    val dateAdded: Long = System.currentTimeMillis(),
    val mimeType: String = "video/mp4",
    val thumbnailUri: String? = null,
    val defaultDecoder: String = "HW_PLUS",
    val artist: String = "",
    val album: String = ""
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val playlistId: Long = 0,
    val name: String,
    val createdDate: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_items")
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val mediaId: String
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val vaultPin: String = "",
    val defaultDecoder: String = "HW_PLUS",
    val themeMode: String = "DARK",
    val volumeBoostEnabled: Boolean = true,
    val maxAudioVolumePercent: Int = 200,
    val backgroundPlayMode: Boolean = false,
    val autoResumePlayback: Boolean = true,
    val equalizerPreset: String = "Flat",
    val subtitleFontSizeSp: Int = 18,
    val subtitleTextColorHex: String = "#FFFFFF",
    val subtitleBgColorHex: String = "#80000000",
    val vaultPinSalt: String = "",
    val vaultPinHash: String = "",
    val vaultAutoLockMinutes: Int = 5,
    val vaultBiometricEnabled: Boolean = false,
    val homeSections: String = "continue_watching,recently_added,continue_listening,quick_actions"
)

/**
 * Metadata for a file stored encrypted inside the Noor vault. The encrypted bytes live in
 * app-private storage and are never readable from MediaStore or other apps.
 */
@Entity(tableName = "vault_entries")
data class VaultEntryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val isVideo: Boolean = true,
    val originalUri: String? = null,
    val sha256: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val originalDeleted: Boolean = false
)
