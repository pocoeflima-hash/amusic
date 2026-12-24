package am.music.life

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.Player

/** Efek audio dan timer tidur. Hidup di proses yang sama dengan layanan pemutar. */
object Audio {
    var equalizer: Equalizer? = null
        private set
    private var bass: BassBoost? = null
    var player: Player? = null
        private set
    private val handler = Handler(Looper.getMainLooper())
    private val stop = Runnable { player?.pause(); sleepAt = 0L }
    var sleepAt = 0L
        private set

    private fun prefs(context: Context) = context.getSharedPreferences("audio", Context.MODE_PRIVATE)

    fun attach(context: Context, newPlayer: Player, sessionId: Int) {
        player = newPlayer
        val saved = prefs(context)
        // Sebagian HP tidak mendukung efek ini, jadi kegagalan diabaikan
        equalizer = runCatching {
            Equalizer(0, sessionId).apply {
                enabled = true
                for (band in 0 until numberOfBands) {
                    setBandLevel(band.toShort(), saved.getInt("band$band", 0).toShort())
                }
            }
        }.getOrNull()
        bass = runCatching {
            BassBoost(0, sessionId).apply {
                enabled = true
                setStrength(saved.getInt("bass", 0).toShort())
            }
        }.getOrNull()
    }

    fun release() {
        handler.removeCallbacks(stop)
        sleepAt = 0L
        equalizer?.release()
        bass?.release()
        equalizer = null
        bass = null
        player = null
    }

    fun bassStrength(context: Context) = prefs(context).getInt("bass", 0)

    fun setBass(context: Context, strength: Int) {
        runCatching { bass?.setStrength(strength.toShort()) }
        prefs(context).edit().putInt("bass", strength).apply()
    }

    fun setBand(context: Context, band: Int, level: Int) {
        runCatching { equalizer?.setBandLevel(band.toShort(), level.toShort()) }
        prefs(context).edit().putInt("band$band", level).apply()
    }

    fun sleep(minutes: Int) {
        handler.removeCallbacks(stop)
        sleepAt = 0L
        if (minutes > 0) {
            val delay = minutes * 60_000L
            sleepAt = SystemClock.elapsedRealtime() + delay
            // uptimeMillis berhenti saat HP tidur, tapi wake lock pemutar menjaganya tetap bangun
            handler.postDelayed(stop, delay)
        }
    }
}
