package am.music.life

import android.app.Application
import android.content.Context
import android.os.Build
import android.util.Log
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
            previous?.uncaughtException(thread, error)
        }
    }
}

fun crashFile(context: Context) = File(context.filesDir, "crash.txt")
