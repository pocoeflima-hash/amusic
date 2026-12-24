package am.music.life

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

class MainActivity : ComponentActivity() {
    private var controller by mutableStateOf<MediaController?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Store.accent,
                    onPrimary = Color.White,
                    onBackground = Color.White,
                    onSurface = Color.White,
                    background = Store.baseColor,
                    surface = Store.baseColor,
                    surfaceContainer = Color(0xFF171B24),
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    App(controller)
                    CrashDialog()
                }
            }
        }
    }

    private var future: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null

    override fun onStart() {
        super.onStart()
        stopService(Intent(this, FloatingService::class.java))
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val f = MediaController.Builder(this, token).buildAsync()
        future = f
        f.addListener({ if (!f.isCancelled) controller = f.get() }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        if (Store.floating && !isChangingConfigurations) {
            runCatching { startService(Intent(this, FloatingService::class.java)) }
        }
        future?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onStop()
    }
}

@Composable
private fun App(controller: MediaController?) {
    val context = LocalContext.current
    val audioPermission =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> granted = result[audioPermission] ?: granted }

    val permissions = remember {
        if (Build.VERSION.SDK_INT >= 33) arrayOf(audioPermission, Manifest.permission.POST_NOTIFICATIONS)
        else arrayOf(audioPermission)
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(permissions) }

    val version = Store.libraryVersion
    val songs by produceState<List<Song>?>(null, granted, version) {
        if (granted) value = loadSongs(context).map(Store::applyTags)
    }

    LibraryScreen(
        songs = songs,
        granted = granted,
        controller = controller,
        onRequestPermission = { launcher.launch(permissions) },
    )
}

@Composable
private fun CrashDialog() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var log by remember {
        mutableStateOf(crashFile(context).takeIf { it.exists() }?.readText())
    }
    val text = log ?: return
    fun close() {
        crashFile(context).delete()
        log = null
    }
    AlertDialog(
        onDismissRequest = ::close,
        title = { Text("Aplikasi sempat crash") },
        text = { Text(text.take(600)) },
        confirmButton = {
            TextButton(onClick = { clipboard.setText(AnnotatedString(text)); close() }) { Text("Salin log") }
        },
        dismissButton = { TextButton(onClick = ::close) { Text("Tutup") } },
    )
}
