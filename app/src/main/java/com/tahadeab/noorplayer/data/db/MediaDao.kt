package com.tahadeab.noorplayer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items WHERE isHiddenInVault = 0 AND isVideo = 1 AND uri NOT LIKE 'http%' AND uri NOT LIKE 'rtsp%' AND uri NOT LIKE 'rtmp%' ORDER BY dateAdded DESC")
    fun getAllVisibleVideos(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isHiddenInVault = 0 AND isVideo = 0 AND uri NOT LIKE 'http%' AND uri NOT LIKE 'rtsp%' ORDER BY title COLLATE NOCASE ASC")
    fun getAllAudioFiles(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isVideo = 1 AND (uri LIKE 'http%' OR uri LIKE 'rtsp%' OR uri LIKE 'rtmp%') ORDER BY dateAdded DESC")
    fun getNetworkStreams(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items")
    suspend fun getAllMediaOnce(): List<MediaItemEntity>

    @Query(
        "DELETE FROM media_items WHERE id IN ('vid_1','vid_2','vid_3','vid_4','vid_5','vid_6','vid_vault_1','aud_1','aud_2','aud_3') " +
            "OR uri LIKE '%gtv-videos-bucket%' OR uri LIKE '%soundhelix.com%'"
    )
    suspend fun deleteLegacyDemoData()

    @Query("SELECT * FROM media_items WHERE isHiddenInVault = 1 ORDER BY dateAdded DESC")
    fun getVaultMedia(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isHiddenInVault = 1 ORDER BY dateAdded DESC")
    suspend fun getLegacyHiddenOnce(): List<MediaItemEntity>

    // Encrypted vault (v2)
    @Query("SELECT * FROM vault_entries ORDER BY createdAt DESC")
    fun getVaultEntries(): Flow<List<VaultEntryEntity>>

    @Query("SELECT * FROM vault_entries WHERE id = :id LIMIT 1")
    suspend fun getVaultEntryById(id: String): VaultEntryEntity?

    @Query("SELECT * FROM vault_entries WHERE id = :id LIMIT 1")
    fun getVaultEntryByIdSync(id: String): VaultEntryEntity?

    @Query("SELECT * FROM vault_entries ORDER BY createdAt DESC")
    suspend fun getVaultEntriesOnce(): List<VaultEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultEntry(entry: VaultEntryEntity)

    @Query("DELETE FROM vault_entries WHERE id = :id")
    suspend fun deleteVaultEntryById(id: String)

    @Query("UPDATE vault_entries SET originalDeleted = :deleted WHERE id = :id")
    suspend fun setVaultOriginalDeleted(id: String, deleted: Boolean)

    @Query("SELECT * FROM media_items WHERE isFavorite = 1 AND isHiddenInVault = 0 ORDER BY title ASC")
    fun getFavoriteMedia(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getMediaById(id: String): MediaItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaItems(items: List<MediaItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaItem(item: MediaItemEntity)

    @Update
    suspend fun updateMediaItem(item: MediaItemEntity)

    @Query("UPDATE media_items SET lastPositionMs = :positionMs WHERE id = :id")
    suspend fun updatePlaybackPosition(id: String, positionMs: Long)

    @Query("UPDATE media_items SET title = :title, artist = :artist, album = :album, folderName = :album WHERE id = :id")
    suspend fun updateMediaTags(id: String, title: String, artist: String, album: String)

    @Query("UPDATE media_items SET isFavorite = :isFav WHERE id = :id")
    suspend fun toggleFavorite(id: String, isFav: Boolean)

    @Query("UPDATE media_items SET isHiddenInVault = :isHidden WHERE id = :id")
    suspend fun toggleVaultHidden(id: String, isHidden: Boolean)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteMediaById(id: String)

    // Settings
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun getAppSettingsFlow(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getAppSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateSettings(settings: AppSettingsEntity)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY name ASC")
    fun getAllPlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY id ASC")
    fun getPlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistItem(item: PlaylistItemEntity): Long

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaId = :mediaId")
    suspend fun removePlaylistItem(playlistId: Long, mediaId: String)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun deletePlaylistItems(playlistId: Long)

    @Query("SELECT m.* FROM media_items m INNER JOIN playlist_items pi ON m.id = pi.mediaId WHERE pi.playlistId = :playlistId ORDER BY pi.id ASC")
    fun getPlaylistMedia(playlistId: Long): Flow<List<MediaItemEntity>>

    @Query("SELECT m.* FROM media_items m INNER JOIN playlist_items pi ON m.id = pi.mediaId WHERE pi.playlistId = :playlistId ORDER BY pi.id ASC")
    suspend fun getPlaylistMediaOnce(playlistId: Long): List<MediaItemEntity>

    @Query("SELECT COUNT(*) FROM playlist_items WHERE playlistId = :playlistId")
    fun getPlaylistItemCount(playlistId: Long): Flow<Int>

    @Query("SELECT * FROM playlists ORDER BY name ASC")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY id ASC")
    suspend fun getPlaylistItemsOnce(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT * FROM study_notes ORDER BY createdAt DESC")
    fun getAllStudyNotes(): Flow<List<StudyNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyNote(note: StudyNoteEntity): Long

    @Query("DELETE FROM study_notes WHERE id = :id")
    suspend fun deleteStudyNote(id: Long)

    @Query("SELECT * FROM study_notes ORDER BY positionMs ASC")
    suspend fun getAllStudyNotesOnce(): List<StudyNoteEntity>
}
