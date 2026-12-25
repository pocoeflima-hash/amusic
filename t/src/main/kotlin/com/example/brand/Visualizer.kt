@file:JvmName("Vis")
package com.example.brand

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

private const val BANDS = 16
private const val RINGS = 6
private const val STARS = 56

/** Keadaan gerak: diperbarui tiap bingkai layar, dibaca hanya saat menggambar. */
private class Motion {
    val level = FloatArray(BANDS)
    val average = FloatArray(BANDS)
    val peak = FloatArray(BANDS)
    var bass = 0f
    var high = 0f
    var kick = 0f          // hentakan beat, naik seketika lalu meluruh
    var lastBeat = 0f
    var sinceBeat = 1f
    var time = 0f
    var travel = 0f        // waktu yang dipercepat oleh hentakan
    val ringAge = FloatArray(RINGS) { 9f }
    val ringPower = FloatArray(RINGS)
    var nextRing = 0

    private fun follow(from: Float, to: Float, dt: Float, up: Float, down: Float) =
        from + (to - from) * (1f - exp(-dt * if (to > from) up else down))

    fun step(dt: Float, bands: List<Float>, beat: Float, playing: Boolean) {
        time += dt
        sinceBeat += dt
        for (i in 0 until BANDS) {
            val raw = if (playing && i < bands.size) bands[i].coerceIn(0f, 1f) else 0f
            average[i] = follow(average[i], raw, dt, 2.5f, 2.5f)
            // Perbesar lonjakan di atas rata-rata supaya gerak mengikuti ketukan, bukan diam di puncak.
            val target = (raw.pow(1.8f) * 0.6f + maxOf(0f, raw - average[i]) * 2.2f).coerceIn(0f, 1f)
            level[i] = follow(level[i], target, dt, 38f, 9f)
            peak[i] = maxOf(level[i], peak[i] - dt * 0.55f)
        }
        bass = (level[0] + level[1] + level[2] + level[3]) / 4f
        var h = 0f
        for (i in 8 until BANDS) h += level[i]
        high = h / 8f
        val hit = playing && sinceBeat > 0.17f && beat > 0.32f && beat - lastBeat > 0.09f
        lastBeat = beat
        kick *= exp(-dt * 6f)
        for (i in 0 until RINGS) ringAge[i] += dt
        if (hit) {
            sinceBeat = 0f
            kick = maxOf(kick, beat)
            ringAge[nextRing] = 0f
            ringPower[nextRing] = beat
            nextRing = (nextRing + 1) % RINGS
        }
        travel += dt * (if (playing) 0.35f + kick * 2.4f + bass * 0.8f else 0.1f)
    }

    /** Nilai halus di posisi 0..1 sepanjang spektrum. */
    fun at(x: Float): Float {
        val p = x.coerceIn(0f, 1f) * (BANDS - 1)
        val i = p.toInt().coerceAtMost(BANDS - 2)
        val f = p - i
        val s = f * f * (3 - 2 * f)
        return level[i] * (1 - s) + level[i + 1] * s
    }
}

@Composable
fun Visualizer(bands: List<Float>, beat: Float, preset: Any, accent: Long, isPlaying: Boolean, modifier: Modifier) {
    val motion = remember { Motion() }
    val latestBands by rememberUpdatedState(bands)
    val latestBeat by rememberUpdatedState(beat)
    val frame = remember { mutableLongStateOf(0L) }
    val hidden = covered.intValue > 0
    LaunchedEffect(isPlaying, hidden) {
        if (hidden) return@LaunchedEffect
        var last = withFrameNanos { it }
        var idle = 0f
        while (isPlaying || idle < 1.2f) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
            last = now
            if (!isPlaying) idle += dt
            motion.step(dt, latestBands, latestBeat, isPlaying)
            frame.longValue = now
        }
    }
    val style = (preset as Enum<*>).ordinal
    val color = Color(accent.toULong())
    Canvas(modifier) {
        frame.longValue
        when (style) {
            0 -> bars(motion, color)
            1 -> ring(motion, color)
            2 -> fluid(motion, color)
            3 -> meters(motion, color)
            4 -> pulse(motion, color)
            5 -> matrix(motion, color)
            else -> stardust(motion, color)
        }
    }
}

private fun light(c: Color, amount: Float) = lerp(c, Color.White, amount)

/* Kapsul tipis simetris dari garis tengah. */
private fun DrawScope.bars(m: Motion, c: Color) {
    val n = 41
    val step = size.width * 0.94f / n
    val w = step * 0.46f
    val left = size.width * 0.03f
    val brush = Brush.verticalGradient(listOf(c, light(c, 0.65f), c))
    for (i in 0 until n) {
        val d = kotlin.math.abs(i - n / 2) / (n / 2f)   // bass di tengah, nada tinggi ke tepi
        val h = w + m.at(d) * size.height * 0.82f * (1f - 0.35f * d)
        drawRoundRect(brush, Offset(left + i * step, (size.height - h) / 2), Size(w, h), CornerRadius(w / 2), alpha = 1f - 0.45f * d)
    }
}

/* Satu cincin ramping dengan jari-jari halus yang bernapas. */
private fun DrawScope.ring(m: Motion, c: Color) {
    val r = size.height * 0.24f * (1f + m.kick * 0.16f)
    val n = 72
    for (i in 0 until n) {
        val a = i * 2f * PI.toFloat() / n - PI.toFloat() / 2
        val half = if (i <= n / 2) i / (n / 2f) else (n - i) / (n / 2f)
        val len = 1.dp.toPx() + m.at(half) * size.height * 0.22f
        val dir = Offset(cos(a), sin(a))
        drawLine(light(c, half * 0.5f), center + dir * (r + 3.dp.toPx()), center + dir * (r + 3.dp.toPx() + len), 1.8.dp.toPx(), StrokeCap.Round)
    }
    drawCircle(c.copy(alpha = 0.18f + m.kick * 0.3f), r)
    drawCircle(light(c, 0.6f), r, style = Stroke(1.4.dp.toPx()))
    // garis sayap kiri dan kanan
    val gap = size.height * 0.56f
    for (side in listOf(-1f, 1f)) {
        val from = center + Offset(side * gap, 0f)
        val to = Offset(center.x + side * size.width * 0.47f, center.y)
        drawLine(Brush.horizontalGradient(listOf(c, c.copy(alpha = 0f)), from.x, to.x), from, to, (1f + m.bass * 2.5f).dp.toPx(), StrokeCap.Round)
    }
}

/* Tiga lapis gelombang cair. */
private fun DrawScope.fluid(m: Motion, c: Color) {
    val tints = listOf(c, light(c, 0.35f), light(c, 0.75f))
    for (k in 0 until 3) {
        val top = Path()
        val n = 48
        for (i in 0..n) {
            val x = i / n.toFloat()
            val edge = sin(x * PI.toFloat())                 // tepi tetap menempel garis tengah
            val energy = 0.05f + m.at((x + k * 0.21f) % 1f) * 0.55f + m.kick * 0.22f
            val y = center.y + sin(x * (7f + k * 2.6f) + m.travel * (3f + k) + k * 2f) * edge * energy * size.height * 0.55f
            if (i == 0) top.moveTo(0f, y) else top.lineTo(x * size.width, y)
        }
        drawPath(top, tints[k].copy(alpha = 0.95f - k * 0.2f), style = Stroke((2.4f - k * 0.6f).dp.toPx(), cap = StrokeCap.Round))
        val fill = Path()
        fill.addPath(top)
        fill.lineTo(size.width, center.y); fill.lineTo(0f, center.y); fill.close()
        drawPath(fill, tints[k].copy(alpha = 0.10f))
    }
}

/* Dua meter busur dengan jarum: kiri nada rendah, kanan nada tinggi. */
private fun DrawScope.meters(m: Motion, c: Color) {
    val r = minOf(size.height * 0.78f, size.width * 0.21f)
    for ((k, value) in listOf(m.bass, m.high).withIndex()) {
        val v = (value * 1.15f + m.kick * 0.12f).coerceIn(0f, 1f)
        val pivot = Offset(size.width * (0.27f + 0.46f * k), size.height * 0.92f)
        val ticks = 25
        for (i in 0 until ticks) {
            val t = i / (ticks - 1f)
            val a = PI.toFloat() * (1.18f + 0.64f * t)
            val dir = Offset(cos(a), sin(a))
            val on = t <= v
            val tint = if (t > 0.8f) Color(0xFFFF453A) else light(c, 0.35f)
            drawLine(if (on) tint else Color(0x33FFFFFF), pivot + dir * (r * 0.86f), pivot + dir * r, 1.8.dp.toPx(), StrokeCap.Round)
        }
        val a = PI.toFloat() * (1.18f + 0.64f * v)
        drawLine(Color.White, pivot, pivot + Offset(cos(a), sin(a)) * (r * 0.78f), 1.6.dp.toPx(), StrokeCap.Round)
        drawCircle(c, 3.5.dp.toPx(), pivot)
    }
}

/* Riak yang lahir tepat pada setiap ketukan. */
private fun DrawScope.pulse(m: Motion, c: Color) {
    val reach = size.width * 0.48f
    for (i in 0 until RINGS) {
        val t = m.ringAge[i] / 0.9f
        if (t >= 1f) continue
        val out = 1f - (1f - t) * (1f - t)
        val rx = size.height * 0.2f + out * reach
        val ry = size.height * (0.2f + out * 0.26f)
        drawOval(light(c, 0.3f).copy(alpha = (1f - t) * m.ringPower[i]), center - Offset(rx, ry), Size(rx * 2, ry * 2), style = Stroke((1f + 2f * (1f - t)).dp.toPx()))
    }
    val core = size.height * (0.14f + m.bass * 0.10f + m.kick * 0.12f)
    drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.55f), Color.Transparent), center, core * 2.4f), core * 2.4f)
    drawCircle(light(c, 0.55f), core)
}

/* Kisi titik dengan puncak yang jatuh perlahan. */
private fun DrawScope.matrix(m: Motion, c: Color) {
    val rows = 9
    val cell = size.height * 0.84f / rows
    val cols = (size.width * 0.94f / cell).toInt().coerceAtLeast(1)
    val left = (size.width - cols * cell) / 2
    val top = (size.height - rows * cell) / 2
    for (x in 0 until cols) {
        val pos = x / (cols - 1f).coerceAtLeast(1f)
        val lit = (m.at(pos) * rows).toInt()
        val p = pos * (BANDS - 1)
        val peakRow = (m.peak[p.toInt()] * (rows - 1)).toInt()
        for (y in 0 until rows) {
            val color = when {
                y == peakRow && m.peak[p.toInt()] > 0.05f -> Color.White
                y <= lit && m.at(pos) > 0.02f -> light(c, y / (rows * 1.6f))
                else -> Color(0x1FFFFFFF)
            }
            drawCircle(color, cell * 0.28f, Offset(left + (x + 0.5f) * cell, top + (rows - y - 0.5f) * cell))
        }
    }
}

/* Debu bintang yang melaju dan menyala saat beat. */
private fun DrawScope.stardust(m: Motion, c: Color) {
    for (i in 0 until STARS) {
        val a = (i * 0.618034f) % 1f
        val b = (i * 0.754877f) % 1f
        val x = ((a + m.travel * (0.03f + b * 0.07f)) % 1f) * size.width
        val band = m.level[i % BANDS]
        val y = center.y + (b - 0.5f) * size.height * (0.5f + band * 0.45f) + sin(m.time * 1.3f + i) * size.height * 0.05f
        val r = (0.9f + (i % 4) * 0.45f + band * 2.4f + m.kick * 1.8f).dp.toPx()
        val tint = light(c, (i % 5) / 5f)
        val alpha = (0.3f + band * 0.5f + m.kick * 0.4f).coerceIn(0f, 1f)
        drawCircle(tint.copy(alpha = alpha * 0.22f), r * 2.8f, Offset(x, y))
        drawCircle(tint.copy(alpha = alpha), r, Offset(x, y))
    }
}
