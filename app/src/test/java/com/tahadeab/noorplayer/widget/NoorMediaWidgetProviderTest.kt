package com.tahadeab.noorplayer.widget

import android.content.Context
import android.widget.RemoteViews
import com.tahadeab.noorplayer.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoorMediaWidgetProviderTest {

    @Test
    fun savesAndLoadsWidgetState() {
        val context: Context = RuntimeEnvironment.getApplication()
        val state = WidgetState(
            title = "Noor Track",
            artist = "Taha",
            isPlaying = true,
            artworkPath = null
        )
        NoorMediaWidgetProvider.saveState(context, state)
        val loaded = NoorMediaWidgetProvider.loadState(context)
        assertEquals(state, loaded)
        assertTrue(loaded.isPlaying)
        assertNull(loaded.artworkPath)
    }

    @Test
    fun buildsRemoteViewsWithFallbackArtworkAndControls() {
        val context: Context = RuntimeEnvironment.getApplication()
        NoorMediaWidgetProvider.saveState(context, WidgetState())
        val views: RemoteViews = NoorMediaWidgetProvider.buildRemoteViews(
            context,
            WidgetState(title = "Song", artist = "Artist", isPlaying = true)
        )
        assertNotNull(views)
        // Verify the widget layout actually inflates and exposes the expected view ids.
        val inflated = views.apply(context, android.widget.FrameLayout(context))
        assertEquals("Song", inflated.findViewById<android.widget.TextView>(R.id.widget_title).text.toString())
        assertEquals("Artist", inflated.findViewById<android.widget.TextView>(R.id.widget_artist).text.toString())
        assertNotNull(inflated.findViewById(R.id.widget_prev))
        assertNotNull(inflated.findViewById(R.id.widget_play_pause))
        assertNotNull(inflated.findViewById(R.id.widget_next))
        assertNotNull(inflated.findViewById(R.id.widget_artwork))
    }

    @Test
    fun idleStateUsesLocalizedFallbackText() {
        val context: Context = RuntimeEnvironment.getApplication()
        val state = NoorMediaWidgetProvider.loadState(context).copy(title = "", artist = "")
        val views = NoorMediaWidgetProvider.buildRemoteViews(context, state)
        val inflated = views.apply(context, android.widget.FrameLayout(context))
        assertEquals(
            context.getString(R.string.widget_idle_title),
            inflated.findViewById<android.widget.TextView>(R.id.widget_title).text.toString()
        )
        assertFalse(inflated.findViewById<android.widget.TextView>(R.id.widget_artist).text.isBlank())
    }
}
