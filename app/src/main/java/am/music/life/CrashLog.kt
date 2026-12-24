package am.music.life

import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/** Menyimpan error terakhir saat crash, supaya bisa disalin dari dalam aplikasi. */
class AMusicApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                crashFile(this).writeText(
                    "AMusic ${packageManager.getPackageInfo(packageName, 0).versionName}, " +
                        "Android ${Build.VERSION.RELEASE}, ${Build.MODEL}\n" +
                        Log.getStackTraceString(error).take(8000)
                )
            }
            // Layar log berjalan di proses terpisah, jadi tetap muncul walau aplikasi mati saat dibuka
            val shown = runCatching {
                startActivity(
                    Intent(this, CrashActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            }.isSuccess
            if (shown) Process.killProcess(Process.myPid()) else previous?.uncaughtException(thread, error)
        }
    }
}

class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val log = crashFile(this).takeIf { it.exists() }?.readText() ?: "Log tidak ditemukan"
        val copy = Button(this).apply {
            text = "Salin log error"
            setOnClickListener {
                getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("AMusic crash", log))
            }
        }
        val body = TextView(this).apply {
            text = log
            setTextIsSelectable(true)
        }
        setContentView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                fitsSystemWindows = true
                setPadding(32, 96, 32, 32)
                addView(copy)
                addView(ScrollView(context).apply { addView(body) })
            }
        )
    }
}

fun crashFile(context: Context) = File(context.filesDir, "crash.txt")
