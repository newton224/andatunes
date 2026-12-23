package com.andatunes.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.widget.RemoteViews
import androidx.media3.common.Player
import coil.imageLoader
import coil.request.ImageRequest
import com.andatunes.app.MainActivity
import com.andatunes.app.R
import com.andatunes.app.data.Favorites
import com.andatunes.app.data.Track
import com.andatunes.app.playback.PlayerService
import org.json.JSONObject

class WideWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context)
}
class SquareWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context)
}
class SlimWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context)
}
class CoverWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context)
}

/** Handles taps on widget buttons. */
class WidgetActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val player = PlayerService.current
        if (player == null || player.mediaItemCount == 0) {
            // Nothing is loaded, so open the app.
            runCatching {
                context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return
        }
        when (intent.action) {
            "play" -> if (player.isPlaying) player.pause() else {
                player.prepare()
                player.play()
            }
            "next" -> player.seekToNext()
            "previous" -> player.seekToPrevious()
            "like" -> {
                val track = Widgets.track(player) ?: return
                val store = Favorites(context)
                val all = store.all()
                store.save(if (all.any { it.key == track.key }) all.filterNot { it.key == track.key } else listOf(track) + all)
                Widgets.refresh(context)
            }
        }
    }
}

/** Draws every Andatunes widget from the player's state. */
class Widgets(private val context: Context, private val player: Player) {
    private var artUri: String? = null
    private var art: Bitmap? = null
    private var backdrop: Bitmap? = null

    init {
        instance = this
    }

    fun update() {
        val uri = player.currentMediaItem?.mediaMetadata?.artworkUri?.toString()
        if (uri != artUri) {
            artUri = uri
            art = null
            backdrop = null
            if (uri != null) context.imageLoader.enqueue(
                ImageRequest.Builder(context).data(uri).size(300).allowHardware(false).target { drawable ->
                    if (uri != artUri) return@target
                    val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: return@target
                    art = rounded(bitmap, 300, 300, 48f, 0)
                    // A tiny copy stretched out gives a blurred, glassy background.
                    val tiny = Bitmap.createScaledBitmap(bitmap, 8, 8, true)
                    backdrop = rounded(tiny, 400, 220, 40f, 0xB3264653.toInt())
                    draw(player.isPlaying)
                }.build(),
            )
        }
        draw(player.isPlaying)
    }

    fun progress() = draw(true)

    fun stopped() {
        draw(false)
        instance = null
    }

    private fun draw(playing: Boolean) {
        val manager = AppWidgetManager.getInstance(context)
        val data = player.currentMediaItem?.mediaMetadata
        val track = track(player)
        val liked = track != null && Favorites(context).all().any { it.key == track.key }
        val length = player.duration.coerceAtLeast(0)
        val done = if (length > 0) (player.currentPosition * 1000 / length).toInt() else 0

        for ((provider, layout) in layouts) {
            val ids = manager.getAppWidgetIds(ComponentName(context, provider))
            if (ids.isEmpty()) continue
            val views = RemoteViews(context.packageName, layout)
            views.setTextViewText(R.id.title, data?.title ?: "Andatunes")
            views.setTextViewText(R.id.artist, data?.artist ?: "Tap to play music")
            art?.let { views.setImageViewBitmap(R.id.art, it) } ?: views.setImageViewResource(R.id.art, R.drawable.widget_art)
            backdrop?.let { views.setImageViewBitmap(R.id.backdrop, it) }
                ?: views.setImageViewResource(R.id.backdrop, R.drawable.widget_glass)
            views.setImageViewResource(R.id.play, if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play)
            views.setImageViewResource(R.id.like, if (liked) R.drawable.ic_w_heart_on else R.drawable.ic_w_heart)
            views.setProgressBar(R.id.progress, 1000, done, false)

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.root, open)
            listOf(R.id.play to "play", R.id.next to "next", R.id.previous to "previous", R.id.like to "like")
                .forEach { (id, action) ->
                    val send = PendingIntent.getBroadcast(
                        context, action.hashCode(), Intent(context, WidgetActions::class.java).setAction(action),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                    views.setOnClickPendingIntent(id, send)
                }
            manager.updateAppWidget(ids, views)
        }
    }

    companion object {
        private var instance: Widgets? = null

        val layouts = listOf(
            WideWidget::class.java to R.layout.widget_wide,
            SquareWidget::class.java to R.layout.widget_square,
            SlimWidget::class.java to R.layout.widget_slim,
            CoverWidget::class.java to R.layout.widget_cover,
        )

        fun track(player: Player): Track? = runCatching {
            Track.fromJson(JSONObject(player.currentMediaItem!!.mediaMetadata.extras!!.getString("track")!!))
        }.getOrNull()

        fun refresh(context: Context) {
            // Without a running player the layouts' own defaults are shown, with working taps.
            instance?.update() ?: run {
                val manager = AppWidgetManager.getInstance(context)
                val open = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                )
                for ((provider, layout) in layouts) {
                    val ids = manager.getAppWidgetIds(ComponentName(context, provider))
                    if (ids.isEmpty()) continue
                    val views = RemoteViews(context.packageName, layout)
                    listOf(R.id.root, R.id.play, R.id.next, R.id.previous, R.id.like)
                        .forEach { views.setOnClickPendingIntent(it, open) }
                    manager.updateAppWidget(ids, views)
                }
            }
        }

        private fun rounded(source: Bitmap, width: Int, height: Int, radius: Float, tint: Int): Bitmap {
            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(source, Rect(0, 0, source.width, source.height), Rect(0, 0, width, height), paint)
            if (tint != 0) {
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                paint.color = tint
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            }
            return out
        }
    }
}
