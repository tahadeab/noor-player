package com.tahadeab.noorplayer.security

import android.provider.MediaStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaTagSyncTest {

    @Test
    fun recognizesMediaStoreUrisOnly() {
        assertTrue(MediaTagSync.canSync("content://media/external/audio/media/42"))
        assertFalse(MediaTagSync.canSync("https://example.com/song.mp3"))
        assertFalse(MediaTagSync.canSync("file:///storage/emulated/0/song.mp3"))
    }

    @Test
    fun buildsContentValuesWithAllThreeTags() {
        val values = MediaTagSync.values("Title", "Artist", "Album")
        assertEquals("Title", values.getAsString(MediaStore.Audio.Media.TITLE))
        assertEquals("Title", values.getAsString(MediaStore.Audio.Media.DISPLAY_NAME))
        assertEquals("Artist", values.getAsString(MediaStore.Audio.Media.ARTIST))
        assertEquals("Album", values.getAsString(MediaStore.Audio.Media.ALBUM))
    }
}
