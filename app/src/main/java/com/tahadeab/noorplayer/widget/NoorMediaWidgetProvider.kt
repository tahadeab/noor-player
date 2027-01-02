package com.tahadeab.noorplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.media3.session.MediaButtonReceiver
import com.tahadeab.noorplayer.R
import java.io.File

/** Snapshot rendered by the home-screen media widget. */
data class WidgetState(
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val artworkPath: String? = null
)

/**
 * Resizable 4x1 / 4x2 home-screen media widget. Playback state and artwork are pushed by
 * [com.tahadeab.noorplayer.playback.PlaybackService] into shared preferences; widget buttons send
 * real media-button key events through Media3's MediaButtonReceiver so playback stays in sync with
 * the foreground PlaybackService.
 */
class NoorMediaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val state = loadState(context)
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context, state))
        }
    }

    companion object {
        private const val PREFS = "noor_widget_prefs"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_PLAYING = "is_playing"
        private const val KEY_ARTWORK_PATH = "artwork_path"

        private const val REQ_PREV = 1001
        private const val REQ_PLAY_PAUSE = 1002
        private const val REQ_NEXT = 1003

        fun saveState(context: Context, state: WidgetState) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_TITLE, state.title)
                .putString(KEY_ARTIST, state.artist)
                .putBoolean(KEY_PLAYING, state.isPlaying)
                .putString(KEY_ARTWORK_PATH, state.artworkPath)
                .apply()
            updateAll(context)
        }

        fun loadState(context: Context): WidgetState {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return WidgetState(
                title = prefs.getString(KEY_TITLE, "") ?: "",
                artist = prefs.getString(KEY_ARTIST, "") ?: "",
                isPlaying = prefs.getBoolean(KEY_PLAYING, false),
                artworkPath = prefs.getString(KEY_ARTWORK_PATH, null)
            )
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(
                ComponentName(context, NoorMediaWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val state = loadState(context)
            val views = buildRemoteViews(context, state)
            ids.forEach { id -> runCatching { manager.updateAppWidget(id, views) } }
        }

        fun buildRemoteViews(context: Context, state: WidgetState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_noor_media)
            val title = state.title.ifBlank { context.getString(R.string.widget_idle_title) }
            val artist = state.artist.ifBlank { context.getString(R.string.widget_idle_artist) }
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            )
            views.setContentDescription(
                R.id.widget_play_pause,
                context.getString(
                    if (state.isPlaying) R.string.widget_pause_desc else R.string.widget_play_desc
                )
            )
            val artworkPath = state.artworkPath
            val bitmap = artworkPath?.let { path ->
                val file = File(path)
                if (file.isFile && file.length() > 0L) {
                    runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                } else null
            }
            if (bitmap != null) {
                views.setImageViewBitmap(R.id.widget_artwork, bitmap)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.mipmap.ic_launcher)
            }
            views.setOnClickPendingIntent(R.id.widget_prev, mediaButtonPendingIntent(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS, REQ_PREV))
            views.setOnClickPendingIntent(R.id.widget_play_pause, mediaButtonPendingIntent(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, REQ_PLAY_PAUSE))
            views.setOnClickPendingIntent(R.id.widget_next, mediaButtonPendingIntent(context, KeyEvent.KEYCODE_MEDIA_NEXT, REQ_NEXT))
            return views
        }

        private fun mediaButtonPendingIntent(context: Context, keyCode: Int, requestCode: Int): PendingIntent {
            val intent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                setClass(context, MediaButtonReceiver::class.java)
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
