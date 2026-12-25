@file:JvmName("XperiaUi")
package com.example.brand

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.music.model.PlaybackMode
import com.example.music.model.Track
import kotlin.math.sqrt

/* Lebih dari nol saat layar penuh menutupi visualizer, supaya animasinya berhenti. */
internal val covered = mutableIntStateOf(0)

/* Status dialog milik layar asli, ditangkap dari smali supaya tombol di layar ini bisa membukanya. */
private var queueState: MutableState<Boolean>? = null
private var eqState: MutableState<Boolean>? = null
private var timerState: MutableState<Boolean>? = null
private var presetState: MutableState<Boolean>? = null
private var lyricsState: MutableState<Boolean>? = null

@Suppress("UNCHECKED_CAST")
private fun cast(o: Any?) = o as? MutableState<Boolean>
fun capQueue(o: Any?) { queueState = cast(o) }
fun capEq(o: Any?) { eqState = cast(o) }
fun capTimer(o: Any?) { timerState = cast(o) }
fun capPreset(o: Any?) { presetState = cast(o) }
fun capLyrics(o: Any?) { lyricsState = cast(o) }

@Composable
fun XperiaScreen(
    track: Track, isPlaying: Boolean, position: Long, duration: Long, mode: PlaybackMode, preset: Any, isFavorite: Boolean,
    onPlayPause: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit, onSeek: (Long) -> Unit, onMode: () -> Unit,
    onFavorite: () -> Unit, onClose: () -> Unit, onEdit: () -> Unit
) {
    if ((preset as Enum<*>).ordinal != 1 || lyricsState?.value == true) return
    DisposableEffect(Unit) {
        covered.intValue++
        onDispose { covered.intValue-- }
    }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("brand", Context.MODE_PRIVATE) }
    var half by remember { mutableStateOf(prefs.getBoolean("half_disc", false)) }
    fun choose(value: Boolean) { half = value; prefs.edit().putBoolean("half_disc", value).apply() }

    Box(Modifier.fillMaxSize().leather().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tap("Tutup", 48.dp, onClose) { Icon(Glyph.DOWN, Color(0xFFE6E6E6), 28.dp) }
                Spacer(Modifier.width(48.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(track.getTitle(), color = Color(0xFFE6E6E6), fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    Text(track.getArtist(), color = Color(0xFF9A9A9A), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                Ring("Equalizer", Glyph.EQ) { eqState?.value = true }
                Ring("Ganti tema", Glyph.PALETTE) { presetState?.value = true }
            }
            Row(horizontalArrangement = Arrangement.Center) {
                Dot("Piringan penuh", !half) { choose(false) }
                Dot("Setengah piringan", half) { choose(true) }
            }
            Turntable(track, isPlaying, position, duration, half,
                Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total < -60f) choose(true) else if (total > 60f) choose(false) }
                    ) { _, amount -> total += amount }
                })
            Row(Modifier.fillMaxWidth(0.72f), horizontalArrangement = Arrangement.SpaceBetween) {
                Tap("Favorit", 48.dp, onFavorite) { Icon(if (isFavorite) Glyph.HEART_FULL else Glyph.HEART, Color(0xFFD8D8D8), 28.dp) }
                Tap("Lirik", 48.dp, { lyricsState?.value = true }) { Icon(Glyph.LYRICS, Color(0xFFB4B4B4), 26.dp) }
                Tap("Timer tidur", 48.dp, { timerState?.value = true }) { Icon(Glyph.TIMER, Color(0xFFB4B4B4), 26.dp) }
                Tap("Edit info lagu", 48.dp, onEdit) { Icon(Glyph.EDIT, Color(0xFFB4B4B4), 26.dp) }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 18.dp)) {
                XperiaControls(isPlaying, position, duration, mode, Color.White,
                    Actions(onPlayPause, onNext, onPrevious, onSeek, onMode, { queueState?.value = true }))
            }
        }
    }
}

/* Latar gelap bertekstur kulit: butiran acak yang tetap. */
private fun Modifier.leather() = drawWithCache {
    val random = java.util.Random(7)
    val count = (size.width * size.height / 130f).toInt().coerceAtMost(22000)
    val light = ArrayList<Offset>(count / 2)
    val dark = ArrayList<Offset>(count / 2)
    for (i in 0 until count) {
        val at = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height)
        if (i % 2 == 0) light.add(at) else dark.add(at)
    }
    val base = Brush.verticalGradient(listOf(Color(0xFF303030), Color(0xFF2A2A2A), Color(0xFF151515)))
    onDrawBehind {
        drawRect(base)
        drawPoints(light, PointMode.Points, Color(0x12FFFFFF), 2.dp.toPx(), StrokeCap.Round)
        drawPoints(dark, PointMode.Points, Color(0x38000000), 2.6.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun Ring(label: String, glyph: Glyph, onClick: () -> Unit) {
    Tap(label, 48.dp, onClick) {
        Box(Modifier.size(32.dp).border(2.dp, Color(0xFFD8D8D8), CircleShape), contentAlignment = Alignment.Center) {
            Icon(glyph, Color(0xFFD8D8D8), 18.dp)
        }
    }
}

@Composable
private fun Dot(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(if (selected) 9.dp else 6.dp).clip(CircleShape).background(if (selected) Color(0xFFE0E0E0) else Color(0xFF7A7A7A)))
    }
}

@Composable
private fun Turntable(track: Track, playing: Boolean, position: Long, duration: Long, half: Boolean, modifier: Modifier) {
    val angle = spin(playing, 6f)
    val played = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val arm = animateFloatAsState(if (playing) played * 8f else -22f, tween(600), label = "arm")
    BoxWithConstraints(modifier.clipToBounds()) {
        val w = maxWidth
        val h = maxHeight
        val side = min(w, h)
        val disc = if (half) min(h * 0.98f, w * 1.3f) else side * 0.84f
        val left = if (half) disc * -0.5f else (w - side) / 2 + side * 0.05f
        val top = if (half) (h - disc) / 2 else (h - side) / 2 + side * 0.11f
        Vinyl(track, angle, Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset(left, top).requiredSize(disc))
        Canvas(Modifier.fillMaxSize()) {
            val pivot: Offset
            val head: Offset
            val unit: Float
            if (half) {
                val r = disc.toPx() / 2
                val cy = size.height / 2
                unit = size.width * 0.92f
                pivot = Offset(size.width * 0.84f, maxOf(cy - r * 0.78f, unit * 0.13f))
                head = Offset(r * 0.70f, cy + r * 0.34f)
            } else {
                unit = side.toPx()
                val origin = Offset((size.width - unit) / 2, (size.height - unit) / 2)
                pivot = origin + Offset(unit * 0.857f, unit * 0.17f)
                head = origin + Offset(unit * 0.762f, unit * 0.71f)
            }
            tonearm(pivot, head, unit, arm.value, half)
        }
    }
}

@Composable
private fun Vinyl(track: Track, angle: State<Float>, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val disc = maxWidth
        Canvas(Modifier.fillMaxSize().shadow(18.dp, CircleShape)) {
            val r = size.minDimension / 2
            drawCircle(Color(0xFF050505), r)
            var g = r * 0.54f
            var i = 0
            while (g < r * 0.97f) {
                drawCircle(if (i % 5 == 0) Color(0xFF242424) else Color(0xFF131313), g, style = Stroke(1.dp.toPx()))
                g += 2.6.dp.toPx(); i++
            }
            val shine = Color(0x1FFFFFFF)
            val clear = Color.Transparent
            drawCircle(Brush.sweepGradient(listOf(clear, clear, shine, clear, clear, clear, shine, clear, clear)), r * 0.97f)
        }
        // Kilau dan goresan alur ikut berputar supaya gerak piringan terlihat.
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle.value }) {
            val r = size.minDimension / 2
            fun glint(radius: Float, start: Float, sweep: Float, alpha: Float) {
                val rr = r * radius
                drawArc(Color.White, start, sweep, false, center - Offset(rr, rr), Size(rr * 2, rr * 2), alpha, Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
            }
            glint(0.90f, 10f, 46f, 0.22f); glint(0.81f, 130f, 30f, 0.16f); glint(0.72f, 232f, 52f, 0.20f)
            glint(0.63f, 320f, 26f, 0.16f); glint(0.93f, 200f, 18f, 0.14f)
        }
        Box(
            Modifier.size(disc * 0.50f).graphicsLayer { rotationZ = angle.value }.clip(CircleShape).border(2.dp, Color(0xFF8C8C8C), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Art(track, Modifier.fillMaxSize())
        }
        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFD0D0D0)))
    }
}

/* Lengan jarum dari poros ke kepala; [rest] memutar lengan menjauhi piringan saat jeda. */
private fun DrawScope.tonearm(pivot: Offset, head: Offset, s: Float, rest: Float, long: Boolean) {
    drawCircle(Color(0xFF0A0A0A), s * 0.078f, pivot)
    drawCircle(Brush.linearGradient(listOf(Color(0xFF555555), Color(0xFF1C1C1C)), pivot - Offset(s * 0.07f, s * 0.07f), pivot + Offset(s * 0.07f, s * 0.07f)), s * 0.068f, pivot)
    rotate(rest, pivot) {
        val elbow = Offset(pivot.x - (pivot.x - head.x) * 0.04f, pivot.y + (head.y - pivot.y) * 0.54f)
        val tube = Path()
        tube.moveTo(pivot.x, pivot.y)
        if (long) {
            // Lengan panjang: satu lengkungan halus sampai ke kepala jarum.
            val dx = pivot.x - head.x
            val dy = head.y - pivot.y
            tube.cubicTo(pivot.x - dx * 0.05f, pivot.y + dy * 0.55f, head.x + dx * 0.32f, head.y - dy * 0.04f, head.x + s * 0.022f, head.y - s * 0.02f)
        } else {
            tube.lineTo(elbow.x, elbow.y)
            tube.quadraticTo(elbow.x - s * 0.007f, pivot.y + (head.y - pivot.y) * 0.74f, head.x + s * 0.022f, head.y - s * 0.035f)
        }
        drawPath(tube, Color(0xFF2A2A2A), style = Stroke(s * 0.022f, cap = StrokeCap.Round))
        drawPath(tube, Color(0xFFC9C9C9), style = Stroke(s * 0.013f, cap = StrokeCap.Round))
        val black = Color(0xFF111111)
        drawRoundRect(black, Offset(pivot.x - s * 0.026f, pivot.y - s * 0.12f), Size(s * 0.052f, s * 0.075f), CornerRadius(s * 0.01f))
        drawRoundRect(black, Offset(pivot.x - s * 0.028f, pivot.y - s * 0.04f), Size(s * 0.056f, s * 0.085f), CornerRadius(s * 0.012f))
        drawRoundRect(black, Offset(pivot.x, pivot.y - s * 0.02f), Size(s * 0.072f, s * 0.038f), CornerRadius(s * 0.008f))
        rotate(58f, head) {
            val from = head - Offset(s * 0.028f, s * 0.055f)
            drawRoundRect(Color(0xFFAFAFAF), from, Size(s * 0.056f, s * 0.11f), CornerRadius(s * 0.008f))
            for (k in 1..7) drawLine(Color(0xFF4A4A4A), from + Offset(s * 0.002f, s * (0.005f + k * 0.012f)), from + Offset(s * 0.054f, s * (0.005f + k * 0.012f)), 1.dp.toPx())
        }
    }
    drawCircle(Color(0xFF777777), s * 0.012f, pivot)
}
