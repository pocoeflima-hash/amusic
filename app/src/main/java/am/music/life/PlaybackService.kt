package am.music.life

import android.content.Context
import android.media.AudioManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val player = ExoPlayer.Builder(this)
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
        session = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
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
