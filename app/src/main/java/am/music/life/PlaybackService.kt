package am.music.life

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())

    /** Menurunkan volume di akhir lagu dan menaikkannya di awal lagu berikutnya. */
    private fun fade(player: Player) {
        val fadeMs = Store.fadeSeconds * 1000L
        player.volume = if (fadeMs > 0 && player.isPlaying && player.duration > 0) {
            val edge = minOf(player.currentPosition, player.duration - player.currentPosition)
            (edge.toFloat() / fadeMs).coerceIn(0.05f, 1f)
        } else 1f
        handler.postDelayed({ fade(player) }, if (fadeMs > 0 && player.isPlaying) 100 else 1000)
    }

    override fun onCreate() {
        super.onCreate()
        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        Store.init(this)
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context).setAudioProcessors(arrayOf(Analyzer())).build()
        }
        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(attributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        val audioSession = getSystemService(AudioManager::class.java).generateAudioSessionId()
        player.audioSessionId = audioSession
        Audio.attach(this, player, audioSession)
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                item?.let { addHistory(this@PlaybackService, it.mediaId) }
            }
        })
        player.addListener(object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                // Perubahan volume saat fade tidak perlu memperbarui widget
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_MEDIA_METADATA_CHANGED,
                    )
                ) MusicWidget.refresh(this@PlaybackService)
            }
        })
        fade(player)
        session = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        Audio.release()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}

/** Riwayat putar, terbaru di depan, maksimal 100 lagu. */
fun readHistory(context: Context): List<String> =
    context.getSharedPreferences("amusic", Context.MODE_PRIVATE)
        .getString("history", "")!!.split(',').filter { it.isNotEmpty() }

private fun addHistory(context: Context, id: String) {
    val list = (listOf(id) + (readHistory(context) - id)).take(100)
    context.getSharedPreferences("amusic", Context.MODE_PRIVATE)
        .edit().putString("history", list.joinToString(",")).apply()
}
