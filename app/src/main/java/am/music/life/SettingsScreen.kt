package am.music.life

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.imageLoader

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().glass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(options: List<Pair<String, T>>, selected: T, onPick: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (label, value) -> FilterChip(value == selected, { onPick(value) }, { Text(label) }) }
    }
}

@Composable
fun SettingsScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            Store.chooseImage(uri.toString())
        }
    }
    var cleared by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp).padding(bottom = 200.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.ArrowBack, "Kembali") }
            Text("Pengaturan", style = MaterialTheme.typography.titleLarge)
        }
        Section("Warna aksen") {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf(0xFFFF2D55, 0xFF0A84FF, 0xFF30D158, 0xFFBF5AF2, 0xFFFF9F0A, 0xFF64D2FF).forEach {
                    Box(Modifier.size(36.dp).background(Color(it), CircleShape).clickable { Store.chooseAccent(it) })
                }
            }
        }
        Section("Mode tema") {
            Choices(
                listOf("AMOLED Hitam" to 0xFF000000, "Midnight Navy" to 0xFF0B1024, "Cyberpunk Dark" to 0xFF120820, "Bawaan" to 0xFF0B0D12),
                null as Long?,
            ) { Store.chooseBase(it!!.toLong()) }
        }
        Section("Latar belakang") {
            Choices(listOf("Sampul album" to "art", "Nonaktif" to "none"), Store.background, Store::chooseBackground)
            OutlinedButton(onClick = { pickImage.launch(arrayOf("image/*")) }) { Text("Pilih gambar sendiri") }
        }
        Section("Ukuran lirik") {
            Choices(listOf("Kecil" to 16, "Standar" to 20, "Besar" to 26), Store.lyricsSize, Store::chooseLyricsSize)
        }
        Section("Kecepatan piringan vinyl") {
            Choices(listOf("45 RPM" to 45f, "33 RPM" to 33f, "Lambat" to 12f, "Diam" to 0f), Store.vinylSpeed, Store::chooseVinyl)
        }
        Section("Transisi halus (fade antar lagu)") {
            Choices(listOf("Mati" to 0, "2 detik" to 2, "4 detik" to 4, "8 detik" to 8), Store.fadeSeconds, Store::chooseFade)
        }
        Section("Normalisasi volume") {
            Choices(listOf("Mati" to false, "Aktif" to true), Store.normalize, Store::chooseNormalize)
        }
        Section("Tampilan floating player") {
            Choices(listOf("Pekat" to 1f, "Standar" to 0.9f, "Tembus" to 0.6f), Store.floatingOpacity, Store::chooseFloatingOpacity)
            Choices(listOf("Dengan tombol lompat" to true, "Ringkas" to false), Store.floatingSkip, Store::chooseFloatingSkip)
        }
        Section("Gaya widget") {
            Choices(listOf("Kaca" to "glass", "Hitam" to "black", "Merah" to "red"), Store.widgetStyle) {
                Store.chooseWidgetStyle(it)
                MusicWidget.refresh(context)
            }
        }
        Section("Floating mini player") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Muncul saat aplikasi diminimalkan", Modifier.weight(1f))
                Switch(Store.floating, {
                    if (it && !Settings.canDrawOverlays(context)) {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    }
                    Store.chooseFloating(it)
                })
            }
        }
        Section("Penyimpanan") {
            OutlinedButton(onClick = { Store.rescan() }) { Text("Pindai ulang lagu") }
            OutlinedButton(onClick = {
                context.imageLoader.memoryCache?.clear()
                context.cacheDir.deleteRecursively()
                cleared = true
            }) { Text(if (cleared) "Cache sudah bersih" else "Bersihkan cache") }
        }
        Section("Tentang") {
            Text("aMusic ${context.packageManager.getPackageInfo(context.packageName, 0).versionName}")
            Text("Designed By Amdroid17")
        }
    }
}
