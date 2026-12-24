package am.music.life

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.Player

/** Mini player melayang di atas aplikasi lain. */
class FloatingService : Service() {
    private var view: LinearLayout? = null
    private var listener: Player.Listener? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val player = Audio.player
        if (view != null) return START_NOT_STICKY
        if (player?.currentMediaItem == null || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val windows = getSystemService(WindowManager::class.java)
        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
        Store.init(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 40; y = 200; alpha = Store.floatingOpacity }

        val density = resources.displayMetrics.density
        val title = TextView(this).apply {
            setTextColor(Color.WHITE)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            width = (130 * density).toInt()
        }
        fun button(icon: Int, action: () -> Unit) = ImageButton(this).apply {
            setImageResource(icon)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(Color.WHITE)
            setOnClickListener { action() }
        }
        val toggle = button(android.R.drawable.ic_media_pause) { if (player.isPlaying) player.pause() else player.play() }
        val box = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(32, 8, 8, 8)
            background = GradientDrawable().apply {
                cornerRadius = 100f
                setColor(0xE6202430.toInt())
                setStroke(2, 0x66FFFFFF)
            }
            addView(title)
            if (Store.floatingSkip) addView(button(android.R.drawable.ic_media_previous) { player.seekToPrevious() })
            addView(toggle)
            if (Store.floatingSkip) addView(button(android.R.drawable.ic_media_next) { player.seekToNext() })
            addView(button(android.R.drawable.ic_menu_close_clear_cancel) { stopSelf() })
        }
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        title.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { startX = params.x; startY = params.y; touchX = event.rawX; touchY = event.rawY }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    windows.updateViewLayout(box, params)
                }
            }
            true
        }
        fun refresh() {
            title.text = player.currentMediaItem?.mediaMetadata?.title ?: "aMusic"
            toggle.setImageResource(if (player.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        }
        refresh()
        listener = object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) = refresh()
        }.also { player.addListener(it) }
        runCatching { windows.addView(box, params); view = box }.onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        listener?.let { Audio.player?.removeListener(it) }
        view?.let { getSystemService(WindowManager::class.java).removeView(it) }
        view = null
        super.onDestroy()
    }
}
