package com.tahadeab.noorplayer.playback

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.db.PlaylistEntity

/**
 * Pure builder for the Media3 library tree exposed to Android Auto, Wear and other
 * MediaBrowser/MediaController clients. Backed entirely by the local Room library.
 */
object MediaTreeBuilder {
    const val ROOT_ID = "noor_root"
    const val RECENT_ID = "noor_recent"
    const val TRACKS_ID = "noor_tracks"
    const val PLAYLISTS_ID = "noor_playlists"
    const val ALBUMS_ID = "noor_albums"
    const val ARTISTS_ID = "noor_artists"
    const val TRACK_PREFIX = "track:"
    const val PLAYLIST_PREFIX = "playlist:"
    const val ALBUM_PREFIX = "album:"
    const val ARTIST_PREFIX = "artist:"
    const val EXTRA_MEDIA_ID = "noor_media_id"

    const val UNKNOWN_ARTIST = "Unknown artist"
    const val UNKNOWN_ALBUM = "Unknown album"

    private const val RECENT_LIMIT = 50

    fun artistOf(item: MediaItemEntity): String {
        if (item.artist.isNotBlank()) return item.artist.trim()
        val idx = item.title.indexOf(" - ")
        return if (idx > 0) item.title.substring(0, idx).trim().ifBlank { UNKNOWN_ARTIST }
        else UNKNOWN_ARTIST
    }

    fun albumOf(item: MediaItemEntity): String =
        item.album.trim().ifBlank { item.folderName.trim().ifBlank { UNKNOWN_ALBUM } }

    fun root(): MediaItem = folderItem(ROOT_ID, "Noor Player", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)

    fun trackItem(item: MediaItemEntity): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(item.title)
            .setArtist(artistOf(item))
            .setAlbumTitle(albumOf(item))
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setExtras(Bundle().apply { putString(EXTRA_MEDIA_ID, item.id) })
            .build()
        return MediaItem.Builder()
            .setMediaId(TRACK_PREFIX + item.id)
            .setUri(item.uri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun folderItem(id: String, title: String, mediaType: Int = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setMediaType(mediaType)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(metadata)
            .build()
    }

    fun children(
        parentId: String,
        tracks: List<MediaItemEntity>,
        playlists: List<PlaylistEntity> = emptyList(),
        playlistTracks: Map<Long, List<MediaItemEntity>> = emptyMap()
    ): List<MediaItem> {
        val audio = tracks.filter { !it.isVideo && !it.isHiddenInVault }
        return when {
            parentId == ROOT_ID -> listOf(
                folderItem(RECENT_ID, "Recent"),
                folderItem(TRACKS_ID, "Tracks", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                folderItem(PLAYLISTS_ID, "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
                folderItem(ALBUMS_ID, "Albums", MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
                folderItem(ARTISTS_ID, "Artists", MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS)
            )
            parentId == RECENT_ID -> audio
                .sortedWith(compareByDescending<MediaItemEntity> { it.lastPositionMs > 0L }.thenByDescending { it.dateAdded })
                .take(RECENT_LIMIT)
                .map(::trackItem)
            parentId == TRACKS_ID -> audio
                .sortedBy { it.title.lowercase() }
                .map(::trackItem)
            parentId == PLAYLISTS_ID -> playlists
                .sortedBy { it.name.lowercase() }
                .map { folderItem(PLAYLIST_PREFIX + it.playlistId, it.name, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED) }
            parentId.startsWith(PLAYLIST_PREFIX) -> {
                val playlistId = parentId.removePrefix(PLAYLIST_PREFIX).toLongOrNull() ?: return emptyList()
                playlistTracks[playlistId].orEmpty().map(::trackItem)
            }
            parentId == ALBUMS_ID -> audio
                .groupBy(::albumOf)
                .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                .map { (album, _) -> folderItem(ALBUM_PREFIX + album, album, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED) }
            parentId.startsWith(ALBUM_PREFIX) -> {
                val album = parentId.removePrefix(ALBUM_PREFIX)
                audio.filter { albumOf(it) == album }.sortedBy { it.title.lowercase() }.map(::trackItem)
            }
            parentId == ARTISTS_ID -> audio
                .groupBy(::artistOf)
                .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                .map { (artist, _) -> folderItem(ARTIST_PREFIX + artist, artist, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED) }
            parentId.startsWith(ARTIST_PREFIX) -> {
                val artist = parentId.removePrefix(ARTIST_PREFIX)
                audio.filter { artistOf(it) == artist }.sortedBy { it.title.lowercase() }.map(::trackItem)
            }
            else -> emptyList()
        }
    }

    fun item(
        mediaId: String,
        tracks: List<MediaItemEntity>,
        playlists: List<PlaylistEntity> = emptyList(),
        playlistTracks: Map<Long, List<MediaItemEntity>> = emptyMap()
    ): MediaItem? {
        if (mediaId == ROOT_ID) return root()
        if (mediaId in setOf(RECENT_ID, TRACKS_ID, PLAYLISTS_ID, ALBUMS_ID, ARTISTS_ID)) {
            return when (mediaId) {
                RECENT_ID -> folderItem(RECENT_ID, "Recent")
                TRACKS_ID -> folderItem(TRACKS_ID, "Tracks", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                PLAYLISTS_ID -> folderItem(PLAYLISTS_ID, "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                ALBUMS_ID -> folderItem(ALBUMS_ID, "Albums", MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS)
                else -> folderItem(ARTISTS_ID, "Artists", MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS)
            }
        }
        if (mediaId.startsWith(TRACK_PREFIX)) {
            val id = mediaId.removePrefix(TRACK_PREFIX)
            return tracks.firstOrNull { it.id == id }?.let(::trackItem)
        }
        if (mediaId.startsWith(PLAYLIST_PREFIX)) {
            val pid = mediaId.removePrefix(PLAYLIST_PREFIX).toLongOrNull() ?: return null
            return playlists.firstOrNull { it.playlistId == pid }
                ?.let { folderItem(PLAYLIST_PREFIX + it.playlistId, it.name, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED) }
        }
        if (mediaId.startsWith(ALBUM_PREFIX)) {
            val album = mediaId.removePrefix(ALBUM_PREFIX)
            if (tracks.any { !it.isVideo && albumOf(it) == album }) {
                return folderItem(mediaId, album, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            }
            return null
        }
        if (mediaId.startsWith(ARTIST_PREFIX)) {
            val artist = mediaId.removePrefix(ARTIST_PREFIX)
            if (tracks.any { !it.isVideo && artistOf(it) == artist }) {
                return folderItem(mediaId, artist, MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            }
            return null
        }
        return null
    }

    fun search(query: String, tracks: List<MediaItemEntity>): List<MediaItem> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return tracks.filter { !it.isVideo && !it.isHiddenInVault }
            .filter { item ->
                item.title.contains(q, ignoreCase = true) ||
                    artistOf(item).contains(q, ignoreCase = true) ||
                    albumOf(item).contains(q, ignoreCase = true)
            }
            .sortedBy { it.title.lowercase() }
            .map(::trackItem)
    }
}
