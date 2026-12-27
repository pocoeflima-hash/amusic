package com.example.camera.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Pembesar AI (Real-ESRGAN kecil) untuk foto zoom tinggi. Mengembalikan null bila tidak dipakai atau gagal. */
object AiZoom {
    private const val MIN_ZOOM = 3f
    private const val TILE = 128
    private const val PAD = 8
    private const val SCALE = 4

    private var session: OrtSession? = null

    private fun open(): OrtSession {
        session?.let { return it }
        val model = AiZoom::class.java.classLoader!!.getResourceAsStream("assets/sr.onnx")!!.use { it.readBytes() }
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(4)
        return OrtEnvironment.getEnvironment().createSession(model, options).also { session = it }
    }

    @JvmStatic
    @Synchronized
    fun process(src: Bitmap, zoom: Float, lut: FloatArray?): Bitmap? {
        if (!(zoom >= MIN_ZOOM)) return null
        return try {
            // Masukan AI cukup besar agar detail asli tidak terbuang; hasil kembali seukuran foto asli.
            val long = maxOf(src.width, src.height)
            // Makin tinggi zoom, makin sedikit detail asli: AI bekerja dekat resolusi optik yang sebenarnya.
            val target = (long * 1.6f / zoom).toInt().coerceIn(704, 1024)
            val ratio = target.toFloat() / long
            val small = Bitmap.createScaledBitmap(src, (src.width * ratio).toInt(), (src.height * ratio).toInt(), true)
            val big = upscale(small)
            sharpen(big, 2, 0.5f)
            sharpen(big, 24, 0.15f)
            if (small !== src) small.recycle()
            val out = Bitmap.createScaledBitmap(big, src.width, src.height, true)
            if (out !== big) big.recycle()
            // Campur dengan foto asli supaya tekstur tetap alami, tidak seperti lukisan.
            val mix = Paint(Paint.FILTER_BITMAP_FLAG)
            mix.alpha = 56
            Canvas(out).drawBitmap(src, 0f, 0f, mix)
            if (lut != null && lut.size >= 20) applyColor(out, lut)
            out
        } catch (e: Throwable) {
            Log.w("AiZoom", "AI zoom gagal", e)
            null
        }
    }

    /** Unsharp mask pada kecerahan saja (tidak menambah bintik warna), diproses langsung di bitmap. */
    private fun sharpen(bitmap: Bitmap, radius: Int, amount: Float) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val luma = ByteArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            luma[i] = ((((c ushr 16) and 255) * 77 + ((c ushr 8) and 255) * 150 + (c and 255) * 29) ushr 8).toByte()
        }
        // rata-rata kotak dua arah
        val rows = ByteArray(w * h)
        for (y in 0 until h) box(luma, rows, y * w, 1, w, radius)
        val soft = ByteArray(w * h)
        for (x in 0 until w) box(rows, soft, x, w, h, radius)
        for (i in pixels.indices) {
            val diff = (luma[i].toInt() and 255) - (soft[i].toInt() and 255)
            if (diff > -3 && diff < 3) continue
            val add = (diff * amount).toInt().coerceIn(-28, 28)
            val c = pixels[i]
            val r = (((c ushr 16) and 255) + add).coerceIn(0, 255)
            val g = (((c ushr 8) and 255) + add).coerceIn(0, 255)
            val b = ((c and 255) + add).coerceIn(0, 255)
            pixels[i] = (255 shl 24) or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun box(src: ByteArray, dst: ByteArray, start: Int, step: Int, n: Int, r: Int) {
        var sum = 0
        for (i in -r..r) sum += src[start + i.coerceIn(0, n - 1) * step].toInt() and 255
        for (i in 0 until n) {
            dst[start + i * step] = (sum / (2 * r + 1)).toByte()
            sum += (src[start + (i + r + 1).coerceAtMost(n - 1) * step].toInt() and 255) -
                (src[start + (i - r).coerceAtLeast(0) * step].toInt() and 255)
        }
    }

    private fun upscale(input: Bitmap): Bitmap {
        val w = input.width
        val h = input.height
        val source = IntArray(w * h)
        input.getPixels(source, 0, w, 0, 0, w, h)
        val out = Bitmap.createBitmap(w * SCALE, h * SCALE, Bitmap.Config.ARGB_8888)
        val env = OrtEnvironment.getEnvironment()
        val active = open()
        var top = 0
        while (top < h) {
            val coreH = minOf(TILE, h - top)
            val y0 = maxOf(0, top - PAD)
            val th = minOf(h, top + coreH + PAD) - y0
            var left = 0
            while (left < w) {
                val coreW = minOf(TILE, w - left)
                val x0 = maxOf(0, left - PAD)
                val tw = minOf(w, left + coreW + PAD) - x0
                val data = ByteBuffer.allocateDirect(tw * th * 3 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                for (channel in 0 until 3) {
                    val shift = 16 - channel * 8
                    for (y in 0 until th) for (x in 0 until tw) {
                        data.put(((source[(y0 + y) * w + x0 + x] ushr shift) and 255) / 255f)
                    }
                }
                data.rewind()
                OnnxTensor.createTensor(env, data, longArrayOf(1, 3, th.toLong(), tw.toLong())).use { tensor ->
                    active.run(mapOf("x" to tensor)).use { result ->
                        val values = (result.get(0) as OnnxTensor).floatBuffer
                        val rw = tw * SCALE
                        val plane = rw * th * SCALE
                        val cw = coreW * SCALE
                        val ch = coreH * SCALE
                        val offX = (left - x0) * SCALE
                        val offY = (top - y0) * SCALE
                        val pixels = IntArray(cw * ch)
                        for (y in 0 until ch) for (x in 0 until cw) {
                            val at = (offY + y) * rw + offX + x
                            val r = byte(values.get(at))
                            val g = byte(values.get(plane + at))
                            val b = byte(values.get(plane * 2 + at))
                            pixels[y * cw + x] = (255 shl 24) or (r shl 16) or (g shl 8) or b
                        }
                        out.setPixels(pixels, 0, cw, left * SCALE, top * SCALE, cw, ch)
                    }
                }
                left += TILE
            }
            top += TILE
        }
        return out
    }

    private fun byte(v: Float): Int {
        val n = (v * 255f + 0.5f).toInt()
        return if (n < 0) 0 else if (n > 255) 255 else n
    }

    private fun applyColor(bitmap: Bitmap, matrix: FloatArray) {
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val paint = Paint()
        paint.colorFilter = ColorMatrixColorFilter(ColorMatrix(matrix.copyOf(20)))
        Canvas(bitmap).drawBitmap(copy, 0f, 0f, paint)
        copy.recycle()
    }
}
