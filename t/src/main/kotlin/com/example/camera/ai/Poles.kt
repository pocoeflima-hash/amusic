@file:JvmName("PolesKt")
package com.example.camera.ai

import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.ExifInterface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.camera.model.MediaItem
import com.example.ui.screens.ZoomablePhotoViewer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/* 1 = sedang diproses, 2 = sudah tersimpan */
private val status = mutableStateMapOf<String, Int>()
private val worker = Executors.newSingleThreadExecutor()

/** Penampil foto asli ditambah tombol Poles HD. */
@Composable
fun PolesViewer(mediaItem: MediaItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Box(modifier.fillMaxSize()) {
        ZoomablePhotoViewer(mediaItem, Modifier)
        val name = mediaItem.getDisplayName()
        if (!name.contains("_HD")) {
            val state = status[name] ?: 0
            Text(
                if (state == 1) "Memoles… tunggu" else if (state == 2) "Versi HD tersimpan ✓" else "✨ Poles HD",
                color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 112.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (state == 0) Color(0xFFFFB300) else Color(0xFFBDBDBD))
                    .clickable(enabled = state == 0) { start(context, mediaItem) }
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    }
}

private fun start(context: Context, item: MediaItem) {
    val name = item.getDisplayName()
    status[name] = 1
    val app = context.applicationContext
    val uri = item.getUri()
    val taken = item.getDateTaken()
    val main = Handler(Looper.getMainLooper())
    worker.execute {
        val ok = try {
            val source = load(app, uri)
            val result = AiZoom.process(source, 10f, null)
            if (result != null) {
                save(app, result, name.substringBeforeLast('.') + "_HD.jpg", taken)
                result.recycle()
            }
            source.recycle()
            result != null
        } catch (e: Throwable) {
            Log.w("Poles", "gagal", e)
            false
        }
        main.post {
            if (ok) status[name] = 2 else status.remove(name)
            Toast.makeText(app, if (ok) "Foto HD tersimpan di galeri" else "Gagal memoles foto", Toast.LENGTH_SHORT).show()
            if (ok) refresh(context)
        }
    }
}

private fun load(context: Context, uri: android.net.Uri): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > 4608) decoder.setTargetSize(info.size.width * 4608 / long, info.size.height * 4608 / long)
        }
    }
    return context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it)!! }
}

private fun save(context: Context, bitmap: Bitmap, name: String, taken: Long) {
    val resolver = context.contentResolver
    val values = ContentValues()
    values.put("_display_name", name)
    values.put("mime_type", "image/jpeg")
    values.put("datetaken", taken + 1000)
    if (Build.VERSION.SDK_INT >= 29) {
        values.put("relative_path", "DCIM/CameraPlus")
        values.put("is_pending", 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
    try {
        resolver.openOutputStream(uri)!!.use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 97, it)) }
        if (Build.VERSION.SDK_INT >= 26) {
            // Tanggal ditulis ke EXIF supaya versi HD muncul bersebelahan dengan aslinya.
            resolver.openFileDescriptor(uri, "rw")!!.use { fd ->
                val exif = ExifInterface(fd.fileDescriptor)
                val date = Date(taken + 1000)
                val stamp = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(date)
                val offset = SimpleDateFormat("XXX", Locale.US).format(date)
                exif.setAttribute("DateTimeOriginal", stamp)
                exif.setAttribute("DateTime", stamp)
                exif.setAttribute("OffsetTimeOriginal", offset)
                exif.saveAttributes()
            }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val done = ContentValues()
            done.put("is_pending", 0)
            resolver.update(uri, done, null, null)
        }
    } catch (e: Throwable) {
        resolver.delete(uri, null, null)
        throw e
    }
}

/* Muat ulang daftar foto di galeri aplikasi. */
@Suppress("UNCHECKED_CAST")
private fun refresh(context: Context) {
    try {
        var c: Context? = context
        while (c != null && c !is ComponentActivity) c = (c as? ContextWrapper)?.baseContext
        val owner = c as? ComponentActivity ?: return
        val type = Class.forName("com.example.camera.CameraViewModel") as Class<ViewModel>
        val model = ViewModelProvider(owner)[type]
        type.getMethod("refreshMediaList").invoke(model)
    } catch (e: Throwable) {
        Log.w("Poles", "muat ulang gagal", e)
    }
}
