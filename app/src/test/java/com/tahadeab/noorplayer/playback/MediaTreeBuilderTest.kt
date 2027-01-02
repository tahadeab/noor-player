package com.tahadeab.noorplayer.playback

import androidx.media3.common.MediaMetadata
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.db.PlaylistEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaTreeBuilderTest {

    private fun audio(
        id: String,
        title: String,
        artist: String = "",
        album: String = "",
        folder: String = "",
        favorite: Boolean = false,
        lastPosition: Long = 0L,
        dateAdded: Long = 1L,
        hidden: Boolean = false
    ) = MediaItemEntity(
        id = id,
        title = title,
        uri = "content://media/audio/$id",
        folderName = folder,
        durationMs = 1000L,
        fileSize = 10L,
        resolution = "",
        isVideo = false,
        lastPositionMs = lastPosition,
        isFavorite = favorite,
        isHiddenInVault = hidden,
        dateAdded = dateAdded,
        mimeType = "audio/mpeg",
        artist = artist,
        album = album
    )

    @Test
    fun rootExposesFiveLibraryBranches() {
        val root = MediaTreeBuilder.root()
        assertEquals(MediaTreeBuilder.ROOT_ID, root.mediaId)
        assertTrue(MediaTreeBuilder.item(MediaTreeBuilder.ROOT_ID, emptyList()) == root)
        val ids = MediaTreeBuilder.children(MediaTreeBuilder.ROOT_ID, emptyList()).map { it.mediaId }
        assertEquals(
            listOf(
                MediaTreeBuilder.RECENT_ID,
                MediaTreeBuilder.TRACKS_ID,
                MediaTreeBuilder.PLAYLISTS_ID,
                MediaTreeBuilder.ALBUMS_ID,
                MediaTreeBuilder.ARTISTS_ID
            ),
            ids
        )
    }

    @Test
    fun tracksAlbumsAndArtistsAreDerivedFromMetadata() {
        val tracks = listOf(
            audio("1", "Track One", artist = "Alice", album = "First", dateAdded = 10L, lastPosition = 5L),
            audio("2", "Track Two", artist = "Bob", album = "Second", dateAdded = 20L),
            audio("3", "Alice - Legacy", album = "", folder = "FolderAlbum"),
            audio("4", "Hidden", artist = "Alice", hidden = true)
        )

        val trackItems = MediaTreeBuilder.children(MediaTreeBuilder.TRACKS_ID, tracks)
        assertEquals(listOf("3", "1", "2"), trackItems.map { it.mediaId.removePrefix(MediaTreeBuilder.TRACK_PREFIX) })
        assertTrue(trackItems.all { it.mediaMetadata.isPlayable == true })
        assertEquals("Alice", trackItems.first { it.mediaId == "track:1" }.mediaMetadata.artist)
        assertEquals("First", trackItems.first { it.mediaId == "track:1" }.mediaMetadata.albumTitle)

        val recent = MediaTreeBuilder.children(MediaTreeBuilder.RECENT_ID, tracks)
        assertEquals("track:1", recent.first().mediaId)

        val albums = MediaTreeBuilder.children(MediaTreeBuilder.ALBUMS_ID, tracks)
        assertEquals(
            listOf("First", "FolderAlbum", "Second"),
            albums.map { it.mediaId.removePrefix(MediaTreeBuilder.ALBUM_PREFIX) }
        )
        val albumTracks = MediaTreeBuilder.children(
            MediaTreeBuilder.ALBUM_PREFIX + "First", tracks
        )
        assertEquals(listOf("track:1"), albumTracks.map { it.mediaId })

        val artists = MediaTreeBuilder.children(MediaTreeBuilder.ARTISTS_ID, tracks)
        assertEquals(
            listOf("Alice", "Bob", MediaTreeBuilder.UNKNOWN_ARTIST),
            artists.map { it.mediaId.removePrefix(MediaTreeBuilder.ARTIST_PREFIX) }
        )
        assertEquals(
            listOf("track:1"),
            MediaTreeBuilder.children(MediaTreeBuilder.ARTIST_PREFIX + "Alice", tracks).map { it.mediaId }
        )
    }

    @Test
    fun playlistsAndSearchResolveItems() {
        val tracks = listOf(
            audio("1", "Morning Light", artist = "Noor", album = "Dawn"),
            audio("2", "Night Drive", artist = "Other", album = "Dusk")
        )
        val playlist = PlaylistEntity(playlistId = 7L, name = "Focus")
        val rootPlaylists = MediaTreeBuilder.children(
            MediaTreeBuilder.PLAYLISTS_ID, tracks, playlists = listOf(playlist)
        )
        assertEquals("playlist:7", rootPlaylists.single().mediaId)
        val children = MediaTreeBuilder.children(
            MediaTreeBuilder.PLAYLIST_PREFIX + "7",
            tracks,
            playlists = listOf(playlist),
            playlistTracks = mapOf(7L to listOf(tracks[1]))
        )
        assertEquals(listOf("track:2"), children.map { it.mediaId })

        assertNotNull(MediaTreeBuilder.item(MediaTreeBuilder.PLAYLIST_PREFIX + "7", tracks, listOf(playlist)))
        assertNull(MediaTreeBuilder.item("track:missing", tracks))
        assertNull(MediaTreeBuilder.item("album:Missing", tracks))

        val byArtist = MediaTreeBuilder.search("noor", tracks)
        assertEquals(listOf("track:1"), byArtist.map { it.mediaId })
        val byAlbum = MediaTreeBuilder.search("Dusk", tracks)
        assertEquals(listOf("track:2"), byAlbum.map { it.mediaId })
        assertTrue(MediaTreeBuilder.search("   ", tracks).isEmpty())
        assertFalse(MediaTreeBuilder.search("zzz", tracks).any { it.mediaMetadata.mediaType == MediaMetadata.MEDIA_TYPE_FOLDER_MIXED })
    }
}
