package am.music.life

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class PlayerTheme(val label: String, val accent: Color) {
    Glass("Apple Music Live Glass", Color(0xFFFF2D55)),
    Vinyl("Classic Vinyl Turntable", Color(0xFFFF2D55)),
    Cyberpunk("Cyberpunk Neon Wave", Color(0xFF00F5A0)),
    Cupertino("Minimalist Cupertino", Color(0xFF0A84FF)),
    Cassette("Retro Cassette Tape", Color(0xFFFFCC00)),
}

enum class VisualizerStyle(val label: String) {
    Bars("Spectrum Bars 3D"),
    Ring("Circular Radial Ring"),
    Wave("Liquid Neon Fluid Wave"),
    Meter("Stereo Analog VU Meter"),
    Pulse("Beat Pulse Glow"),
    Dots("Dot Matrix Digital Grid"),
    Off("Nonaktif"),
}

/** Detik yang hanya maju selagi lagu diputar. Dibaca di tahap gambar saja agar ringan. */
@Composable
private fun rememberClock(running: Boolean): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        var last = 0L
        while (running) {
            withFrameNanos { now ->
                if (last != 0L) time.floatValue += (now - last) / 1_000_000_000f
                last = now
            }
        }
    }
    return time
}

@Composable
fun ThemeArt(theme: PlayerTheme, art: Any?, title: String, playing: Boolean, modifier: Modifier = Modifier) {
    val clock = rememberClock(playing)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(min(maxWidth, maxHeight), 340.dp) - 16.dp
        when (theme) {
            PlayerTheme.Glass -> Cover(art, side, Modifier.shadow(24.dp, RoundedCornerShape(12.dp)))
            PlayerTheme.Cupertino -> Cover(art, side * 0.82f)
            PlayerTheme.Cyberpunk -> Box(
                Modifier.border(2.dp, theme.accent, CutCornerShape(24.dp)).padding(10.dp)
            ) { Cover(art, side - 20.dp, Modifier.clip(CutCornerShape(18.dp))) }
            PlayerTheme.Vinyl -> Box(
                Modifier.size(side).graphicsLayer { rotationZ = (clock.value * Store.vinylSpeed * 6f) % 360f },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Color(0xFF101010))
                    for (i in 0..14) {
                        drawCircle(Color(0x22FFFFFF), size.minDimension / 2 * (0.6f + i * 0.026f), style = Stroke(1f))
                    }
                }
                Cover(art, side * 0.52f, Modifier.clip(CircleShape))
                Box(Modifier.size(14.dp).background(Color(0xFF101010), CircleShape))
            }
            PlayerTheme.Cassette -> Column(
                Modifier.width(side)
                    .border(2.dp, theme.accent, RoundedCornerShape(18.dp))
                    .background(Color(0xE61C1C20), RoundedCornerShape(18.dp))
                    .padding(14.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().background(Color(0xFFF3EBD8), RoundedCornerShape(8.dp)).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(art, 36.dp)
                    Text(
                        title, Modifier.padding(start = 8.dp), color = Color.Black, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium,
                    )
                }
                Canvas(Modifier.fillMaxWidth().padding(top = 12.dp).height(side * 0.34f)) {
                    drawRoundRect(Color(0xFF08080A), cornerRadius = CornerRadius(24f))
                    listOf(0.26f, 0.74f).forEach { x ->
                        val center = Offset(size.width * x, size.height / 2)
                        val radius = size.height * 0.3f
                        drawCircle(Color.White, radius, center)
                        drawCircle(Color(0xFF08080A), radius * 0.6f, center)
                        rotate((clock.value * 180f) % 360f, center) {
                            for (i in 0 until 3) rotate(i * 60f, center) {
                                drawLine(Color.White, center.copy(x = center.x - radius * 0.6f), center.copy(x = center.x + radius * 0.6f), 8f)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Memakai spektrum asli bila ada, selain itu gerak hiasan. */
private fun level(i: Int, t: Float): Float =
    Spectrum.level(i) ?: (0.15f + 0.85f * abs(sin(t * (2.1f + (i % 5) * 0.63f) + i * 1.7f) * cos(t * 1.3f + i * 0.4f))).coerceIn(0f, 1f)

@Composable
fun BeatVisualizer(style: VisualizerStyle, playing: Boolean, color: Color, modifier: Modifier = Modifier) {
    if (style == VisualizerStyle.Off) return
    val clock = rememberClock(playing)
    Canvas(modifier) { draw(style, clock.value, color) }
}

private fun DrawScope.draw(style: VisualizerStyle, t: Float, color: Color) {
    val mid = Offset(size.width / 2, size.height / 2)
    when (style) {
        VisualizerStyle.Bars -> {
            val step = size.width / 32
            repeat(32) { i ->
                val h = size.height * level(i, t)
                drawRoundRect(color, Offset(i * step, size.height - h), Size(step * 0.65f, h), CornerRadius(6f))
                drawRect(Color.White, Offset(i * step, size.height - h), Size(step * 0.65f, 3f))
            }
        }
        VisualizerStyle.Ring -> repeat(48) { i ->
            val angle = i / 48f * 2 * PI.toFloat()
            val inner = size.height * 0.22f
            val outer = inner + size.height * 0.28f * level(i, t)
            val direction = Offset(cos(angle), sin(angle))
            drawLine(color, mid + direction * inner, mid + direction * outer, 6f, StrokeCap.Round)
        }
        VisualizerStyle.Wave -> repeat(3) { layer ->
            val path = Path()
            for (i in 0..60) {
                val x = size.width * i / 60
                val y = mid.y + sin(i * 0.22f + t * (3 + layer) + layer) * size.height * 0.4f * level(layer, t * 0.7f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color.copy(alpha = 1f - layer * 0.3f), style = Stroke(5f))
        }
        VisualizerStyle.Meter -> repeat(2) { channel ->
            val pivot = Offset(size.width * (0.27f + channel * 0.46f), size.height * 0.95f)
            val length = size.height * 0.8f
            drawArc(
                Color.Gray, 215f, 110f, false, Offset(pivot.x - length, pivot.y - length),
                Size(length * 2, length * 2), style = Stroke(3f),
            )
            val angle = (215f + 110f * level(channel * 7, t)) * PI.toFloat() / 180f
            drawLine(color, pivot, pivot + Offset(cos(angle), sin(angle)) * length, 5f, StrokeCap.Round)
        }
        VisualizerStyle.Pulse -> {
            val beat = level(3, t)
            repeat(4) { i ->
                drawCircle(color.copy(alpha = 0.35f - i * 0.07f), size.height * (0.12f + i * 0.1f) * (0.6f + beat * 0.6f), mid)
            }
        }
        VisualizerStyle.Dots -> {
            val step = size.width / 24
            val rows = (size.height / step).toInt().coerceAtLeast(1)
            for (x in 0 until 24) for (y in 0 until rows) {
                val lit = y < level(x, t) * rows
                drawCircle(
                    if (lit) color else Color(0x26FFFFFF), step * 0.25f,
                    Offset(x * step + step / 2, size.height - y * step - step / 2),
                )
            }
        }
        VisualizerStyle.Off -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> PickerSheet(title: String, options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            options.forEach { option ->
                TextButton(onClick = { onPick(option); onClose() }, Modifier.fillMaxWidth()) {
                    Text((if (option == selected) "✓  " else "") + label(option))
                }
            }
        }
    }
}
