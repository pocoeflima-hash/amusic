package com.example.brand

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.min
import com.example.music.model.Track
import com.example.music.ui.components.TrackCoverImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Animasi berulang yang hanya berjalan saat lagu diputar. */
@Composable
private fun loop(active: Boolean, from: Float, to: Float, ms: Int, mode: RepeatMode = RepeatMode.Restart): Float {
    if (!active) return from
    val t = rememberInfiniteTransition(label = "loop")
    val v by t.animateFloat(from, to, infiniteRepeatable(tween(ms, easing = LinearEasing), mode), label = "v")
    return v
}

@Composable
internal fun Art(track: Track, modifier: Modifier) {
    TrackCoverImage(track, modifier, ContentScale.Crop, track.getTitle(), 1024)
}

/** [style]: 1 Xperia, 2 iOS 27, 3 ColorOS 17, 4 Nothing. */
@Composable
internal fun HeroFor(style: Int, track: Track, playing: Boolean, position: Long, duration: Long, accent: Color) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = min(maxWidth, maxHeight)
        when (style) {
            1 -> Unit // Xperia digambar satu layar penuh oleh XperiaScreen
            2 -> Ios(track, playing, Modifier.size(side))
            3 -> ColorOs(track, playing, accent, Modifier.size(side))
            else -> Nothing(track, playing, position, duration, Modifier.size(side))
        }
    }
}

/** Sudut putar yang berjalan saat diputar dan berhenti di posisinya saat dijeda. */
@Composable
internal fun spin(playing: Boolean, secondsPerTurn: Float): State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (playing) {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                angle.floatValue = (angle.floatValue + (now - last) / 1e9f * 360f / secondsPerTurn) % 360f
                last = now
            }
        }
    }
    return angle
}

/* Gaya iOS: sampul besar membulat yang mengecil saat jeda, tepi kaca. */
@Composable
private fun Ios(track: Track, playing: Boolean, modifier: Modifier) {
    val scale by animateFloatAsState(if (playing) 0.96f else 0.76f, spring(dampingRatio = 0.62f, stiffness = 220f), label = "s")
    val shape = RoundedCornerShape(26.dp)
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow(28.dp, shape)
                .clip(shape)
                .border(1.dp, Brush.linearGradient(listOf(Color(0x99FFFFFF), Color(0x14FFFFFF), Color(0x55FFFFFF))), shape)
        ) { Art(track, Modifier.fillMaxSize()) }
    }
}

/* Gaya ColorOS: kartu kaca buram, pendar kontur yang berputar. */
@Composable
private fun ColorOs(track: Track, playing: Boolean, accent: Color, modifier: Modifier) {
    val angle = loop(playing, 0f, 360f, 7000)
    Box(
        modifier.drawWithContent {
            val r = CornerRadius(40.dp.toPx())
            val a = angle * PI.toFloat() / 180f
            val half = size.minDimension / 2
            val from = center + Offset(cos(a) * half, sin(a) * half)
            val to = center - Offset(cos(a) * half, sin(a) * half)
            val brush = Brush.linearGradient(listOf(accent, Color(0xFF7DF9FF), Color(0x00FFFFFF), Color(0xFFFF8AD8)), from, to)
            for (i in 4 downTo 1) drawRoundRect(brush, cornerRadius = r, style = Stroke((i * 5).dp.toPx()), alpha = 0.07f)
            drawContent()
            drawRoundRect(brush, cornerRadius = r, style = Stroke(1.5.dp.toPx()))
        }.clip(RoundedCornerShape(40.dp)).background(Color(0x26FFFFFF)).padding(10.dp)
    ) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(32.dp))) {
            Art(track, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color.Transparent, Color.Transparent, Color(0x40000000)))))
        }
    }
}

/* Gaya Nothing: monokrom, sampul bundar berkisi titik, cincin progres titik, aksen merah. */
@Composable
private fun Nothing(track: Track, playing: Boolean, position: Long, duration: Long, modifier: Modifier) {
    val blink = loop(playing, 1f, 0.25f, 800, RepeatMode.Reverse)
    val angle = spin(playing, 12f)
    val wave = spin(playing, 2.4f)
    val played = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Box(modifier.clip(RoundedCornerShape(36.dp)).background(Color(0xFF0B0B0B)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(14.dp)) {
            val n = 60
            val radius = size.minDimension / 2 - 3.dp.toPx()
            val phase = wave.value * PI.toFloat() / 180f
            for (i in 0 until n) {
                val a = (i * 2 * PI / n - PI / 2).toFloat()
                // Gelombang berjalan mengelilingi sampul selama lagu diputar.
                val lift = if (playing) maxOf(0f, sin(i * 2 * PI.toFloat() * 3 / n - phase * 2)) else 0f
                val rr = radius - 2.dp.toPx() + lift * 3.dp.toPx()
                val p = center + Offset(cos(a) * rr, sin(a) * rr)
                val base = if (i < played * n) Color.White else Color(0xFF3A3A3A)
                drawCircle(lerp(base, Color(0xFFD71921), lift * lift * 0.85f), (2.2f + lift * 1.6f).dp.toPx(), p)
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(min(maxWidth, maxHeight)).clip(CircleShape)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val cell = size.width / 52f
                        val mask = Path()
                        mask.fillType = PathFillType.EvenOdd
                        mask.addRect(Rect(0f, 0f, size.width, size.height))
                        for (x in 0 until 52) for (y in 0 until 52) {
                            val cx = (x + 0.5f) * cell
                            val cy = (y + 0.5f) * cell
                            mask.addOval(Rect(cx - cell * 0.44f, cy - cell * 0.44f, cx + cell * 0.44f, cy + cell * 0.44f))
                        }
                        onDrawWithContent {
                            drawContent()
                            drawRect(Color.Gray, blendMode = BlendMode.Saturation)
                            drawPath(mask, Color(0xFF0B0B0B))
                        }
                    }
            ) { Art(track, Modifier.fillMaxSize().graphicsLayer { rotationZ = angle.value }) }
        }
        Canvas(Modifier.align(Alignment.TopEnd).padding(18.dp).size(10.dp)) {
            drawCircle(Color(0xFFD71921), alpha = blink)
        }
    }
}
