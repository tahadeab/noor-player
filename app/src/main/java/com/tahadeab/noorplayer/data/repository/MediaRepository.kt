package com.tahadeab.noorplayer.data.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import com.tahadeab.noorplayer.data.db.AppDatabase
import com.tahadeab.noorplayer.data.db.AppSettingsEntity
import com.tahadeab.noorplayer.data.db.MediaDao
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.local.MediaStoreScanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

class MediaRepository(private val context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val dao: MediaDao = db.mediaDao()

    val allVideos: Flow<List<MediaItemEntity>> = dao.getAllVisibleVideos()
    val allAudio: Flow<List<MediaItemEntity>> = dao.getAllAudioFiles()
    val networkStreams: Flow<List<MediaItemEntity>> = dao.getNetworkStreams()
    val vaultMedia: Flow<List<MediaItemEntity>> = dao.getVaultMedia()
    val favorites: Flow<List<MediaItemEntity>> = dao.getFavoriteMedia()
    val appSettings: Flow<AppSettingsEntity?> = dao.getAppSettingsFlow()

    /**
     * Creates the settings row if needed, migrates any legacy plaintext vault PIN to a salted
     * hash, and removes the old built-in demo media. No default PIN is ever created.
     */
    suspend fun prepareInitialData() {
        var currentSettings = dao.getAppSettings()
        if (currentSettings == null) {
            val fresh = AppSettingsEntity(id = 1)
            dao.insertOrUpdateSettings(fresh)
            currentSettings = fresh
        }
        runCatching {
            com.tahadeab.noorplayer.security.VaultRepository(context).migrateLegacyPinIfNeeded(currentSettings)
        }
        dao.deleteLegacyDemoData()
    }

    /**
     * Refreshes the library from MediaStore. Existing playback positions, favorites and
     * vault state are preserved, and media that no longer exists on the device is removed.
     */
    suspend fun refreshLibrary(scanVideos: Boolean, scanAudio: Boolean) {
        dao.deleteLegacyDemoData()
        val existing = dao.getAllMediaOnce().associateBy { it.id }
        val localIds = mutableSetOf<String>()

        suspend fun merge(scanned: List<MediaItemEntity>) {
            if (scanned.isEmpty()) return
            val merged = scanned.map { item ->
                localIds += item.id
                val old = existing[item.id]
                if (old == null) item else item.copy(
                    lastPositionMs = old.lastPositionMs,
                    isFavorite = old.isFavorite,
                    isHiddenInVault = old.isHiddenInVault
                )
            }
            dao.insertMediaItems(merged)
        }

        var videosScanned = false
        var audioScanned = false
        if (scanVideos) {
            val scanned = MediaStoreScanner.scanVideos(context)
            if (scanned != null) {
                videosScanned = true
                merge(scanned)
            }
        }
        if (scanAudio) {
            val scanned = MediaStoreScanner.scanAudio(context)
            if (scanned != null) {
                audioScanned = true
                merge(scanned)
            }
        }

        // Drop local rows whose files were deleted from the device (only after a successful scan,
        // so a failed query can never wipe saved progress/favorites).
        val staleLocal = existing.values.filter { old ->
            isLocalUri(old.uri) && old.id !in localIds &&
                ((old.isVideo && videosScanned) || (!old.isVideo && audioScanned))
        }
        staleLocal.forEach { dao.deleteMediaById(it.id) }
    }

    private fun isLocalUri(uri: String): Boolean =
        uri.startsWith("content://") || uri.startsWith("file://")

    suspend fun getMediaById(id: String): MediaItemEntity? = dao.getMediaById(id)

    suspend fun updatePlaybackPosition(id: String, positionMs: Long) {
        dao.updatePlaybackPosition(id, positionMs)
    }

    suspend fun toggleFavorite(id: String, isFavorite: Boolean) {
        dao.toggleFavorite(id, isFavorite)
    }

    suspend fun toggleVaultHidden(id: String, isHidden: Boolean) {
        dao.toggleVaultHidden(id, isHidden)
    }

    /**
     * Removes only the database record. Callers must first obtain confirmed file deletion (or
     * user confirmation for non-media entries such as saved streams).
     */
    suspend fun deleteMediaRecord(id: String) {
        dao.deleteMediaById(id)
    }

    suspend fun getLegacyHiddenMedia(): List<MediaItemEntity> = dao.getLegacyHiddenOnce()

    suspend fun setVaultHiddenLegacy(id: String, hidden: Boolean) {
        dao.toggleVaultHidden(id, hidden)
    }

    suspend fun addNewMediaStream(title: String, streamUrl: String, folder: String = "Network Stream"): MediaItemEntity {
        val newId = "stream_" + System.currentTimeMillis()
        val newItem = MediaItemEntity(
            id = newId,
            title = title,
            uri = streamUrl,
            folderName = folder,
            durationMs = 0L,
            fileSize = 0L,
            resolution = if (streamUrl.contains(".m3u8", ignoreCase = true)) "HLS" else "URL",
            isVideo = true,
            mimeType = if (streamUrl.contains(".m3u8", ignoreCase = true)) "application/x-mpegURL" else "video/mp4",
            dateAdded = System.currentTimeMillis()
        )
        dao.insertMediaItem(newItem)
        return newItem
    }

    suspend fun updateSettings(settings: AppSettingsEntity) {
        dao.insertOrUpdateSettings(settings)
    }
}
