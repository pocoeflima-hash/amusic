@file:JvmName("SelectKt")
package com.example.camera.ai

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.camera.model.MediaItem
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.MediaGridTile
import java.util.concurrent.Executors

private val Amber = Color(0xFFFFB300)
private val selected = mutableStateMapOf<Uri, MediaItem>()
private var confirm by mutableStateOf<List<MediaItem>?>(null)
private val worker = Executors.newSingleThreadExecutor()

private fun shown(): List<MediaItem> = currentList().filterIsInstance<MediaItem>()

private fun toggle(item: MediaItem) {
    val uri = item.getUri()
    if (selected.containsKey(uri)) selected.remove(uri) else selected[uri] = item
}

private fun markAll() = shown().forEach { selected[it.getUri()] = it }

/** Kotak galeri asli, ditambah tekan-tahan (menu) dan mode pilih banyak. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SelectTile(mediaItem: MediaItem, onClick: () -> Unit) {
    val context = LocalContext.current
    val menu = remember { mutableStateOf(false) }
    val picked = selected.containsKey(mediaItem.getUri())
    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
        MediaGridTile(mediaItem, onClick)
        // Lapisan atas menerima sentuhan, jadi kotak asli tidak ikut membuka foto.
        var overlay = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
        if (picked) overlay = overlay.background(Color(0x66FFB300)).border(3.dp, Amber, RoundedCornerShape(8.dp))
        Box(overlay.combinedClickable(
            onClick = { if (selected.isEmpty()) onClick() else toggle(mediaItem) },
            onLongClick = { menu.value = true }
        ))
        if (selected.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.TopStart).padding(6.dp).size(22.dp).clip(CircleShape)
                    .background(if (picked) Amber else Color(0x99000000)).border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) { if (picked) Text("✓", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
        DropdownMenu(expanded = menu.value, onDismissRequest = { menu.value = false }) {
            fun close(action: () -> Unit) { menu.value = false; action() }
            DropdownMenuItem(text = { Text(if (picked) "Batal tandai" else "Tandai") }, onClick = { close { toggle(mediaItem) } })
            DropdownMenuItem(text = { Text("Tandai semua") }, onClick = { close { markAll() } })
            if (selected.isNotEmpty()) {
                DropdownMenuItem(text = { Text("Batalkan pilihan") }, onClick = { close { selected.clear() } })
            }
            DropdownMenuItem(text = { Text("Bagikan") }, onClick = {
                close { share(context, if (picked) selected.values.toList() else listOf(mediaItem)) }
            })
            DropdownMenuItem(text = { Text(if (picked && selected.size > 1) "Hapus yang ditandai" else "Hapus") }, onClick = {
                close { confirm = if (picked) selected.values.toList() else listOf(mediaItem) }
            })
            DropdownMenuItem(text = { Text("Hapus semua", color = Color(0xFFFF5252)) }, onClick = { close { confirm = shown() } })
        }
    }
}

/** Layar galeri asli ditambah bilah aksi saat memilih dan konfirmasi hapus. */
@Composable
fun GalleryHost(
    mediaList: List<MediaItem>, onBack: () -> Unit, onDeleteMedia: (MediaItem) -> Unit,
    onShareMedia: (MediaItem) -> Unit, onOpenExternal: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val owner = activity(context) as? ComponentActivity
        // Muat ulang daftar setelah dialog hapus milik sistem ditutup.
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh(context) }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            selected.clear()
            confirm = null
        }
    }
    Box(Modifier.fillMaxSize()) {
        GalleryScreen(mediaList, onBack, onDeleteMedia, onShareMedia, onOpenExternal)
        if (selected.isNotEmpty()) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 56.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp)).background(Color(0xF0202024)).padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${selected.size} dipilih", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
                Action("Semua") { markAll() }
                Action("Bagikan") { share(context, selected.values.toList()) }
                Action("Hapus", Color(0xFFFF5252)) { confirm = selected.values.toList() }
                Action("Batal") { selected.clear() }
            }
        }
    }
    BackHandler(enabled = selected.isNotEmpty()) { selected.clear() }
    val pending = confirm
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Hapus ${pending.size} file?") },
            text = { Text("Foto/video yang dihapus tidak bisa dikembalikan.") },
            confirmButton = { TextButton(onClick = { confirm = null; delete(context, pending) }) { Text("Hapus", color = Color(0xFFFF5252)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Batal") } }
        )
    }
}

@Composable
private fun Action(label: String, color: Color = Amber, onClick: () -> Unit) {
    Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { onClick() }.padding(horizontal = 8.dp, vertical = 10.dp))
}

private fun share(context: Context, items: List<MediaItem>) {
    if (items.isEmpty()) return
    try {
        val uris = ArrayList(items.map { it.getUri() })
        val videos = items.count { it.isVideo() }
        val send = Intent(Intent.ACTION_SEND_MULTIPLE)
        send.type = if (videos == 0) "image/*" else if (videos == items.size) "video/*" else "*/*"
        send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(send, "Bagikan")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    } catch (e: Throwable) {
        Log.w("Select", "bagikan gagal", e)
        Toast.makeText(context, "Gagal membagikan, coba pilih lebih sedikit", Toast.LENGTH_SHORT).show()
    }
}

private fun delete(context: Context, items: List<MediaItem>) {
    selected.clear()
    val app = context.applicationContext
    val main = Handler(Looper.getMainLooper())
    worker.execute {
        val refused = ArrayList<Uri>()
        var done = 0
        for (item in items) {
            try {
                if (app.contentResolver.delete(item.getUri(), null, null) > 0) done++ else refused.add(item.getUri())
            } catch (e: Throwable) {
                refused.add(item.getUri())
            }
        }
        main.post {
            refresh(context)
            // File yang bukan buatan aplikasi ini perlu izin lewat dialog Android.
            if (refused.isNotEmpty() && Build.VERSION.SDK_INT >= 30) {
                try {
                    val request = MediaStore.createDeleteRequest(app.contentResolver, refused)
                    activity(context)?.startIntentSenderForResult(request.intentSender, 4711, null, 0, 0, 0)
                } catch (e: Throwable) {
                    Log.w("Select", "izin hapus gagal", e)
                    Toast.makeText(app, "Sebagian file gagal dihapus", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(app, "$done file dihapus", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

private fun activity(context: Context): Activity? {
    var c: Context? = context
    while (c != null && c !is Activity) c = (c as? ContextWrapper)?.baseContext
    return c as? Activity
}

@Suppress("UNCHECKED_CAST")
private fun refresh(context: Context) {
    try {
        val owner = activity(context) as? ComponentActivity ?: return
        val type = Class.forName("com.example.camera.CameraViewModel") as Class<ViewModel>
        type.getMethod("refreshMediaList").invoke(ViewModelProvider(owner)[type])
    } catch (e: Throwable) {
        Log.w("Select", "muat ulang gagal", e)
    }
}
