package am.music.life

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class MusicWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (!action.startsWith("am.music.life.widget.")) return
        val player = Audio.player
        if (player == null || player.currentMediaItem == null) {
            // Belum ada yang diputar: buka aplikasinya saja
            runCatching {
                context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return
        }
        when (action.substringAfterLast('.')) {
            "previous" -> player.seekToPrevious()
            "toggle" -> if (player.isPlaying) player.pause() else player.play()
            "next" -> player.seekToNext()
        }
    }

    companion object {
        fun refresh(context: Context) {
            Store.init(context)
            val player = Audio.player
            val metadata = player?.currentMediaItem?.mediaMetadata
            val views = RemoteViews(context.packageName, R.layout.widget_player).apply {
                setInt(
                    R.id.root, "setBackgroundResource",
                    when (Store.widgetStyle) {
                        "black" -> R.drawable.widget_black
                        "red" -> R.drawable.widget_red
                        else -> R.drawable.widget_bg
                    },
                )
                setTextViewText(R.id.title, metadata?.title ?: "aMusic")
                setTextViewText(R.id.artist, metadata?.artist ?: "Ketuk untuk membuka")
                setImageViewResource(
                    R.id.toggle,
                    if (player?.isPlaying == true) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                )
                setOnClickPendingIntent(
                    R.id.info,
                    PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
                )
                listOf(R.id.previous to "previous", R.id.toggle to "toggle", R.id.next to "next").forEach { (id, name) ->
                    val intent = Intent(context, MusicWidget::class.java).setAction("am.music.life.widget.$name")
                    setOnClickPendingIntent(id, PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_IMMUTABLE))
                }
            }
            AppWidgetManager.getInstance(context)
                .updateAppWidget(ComponentName(context, MusicWidget::class.java), views)
        }
    }
}
