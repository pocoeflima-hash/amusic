package com.example.brand

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape

internal fun clock(ms: Long): String {
    val s = (if (ms < 0) 0L else ms) / 1000
    val m = s / 60
    val r = s % 60
    return "" + m + ":" + (if (r < 10) "0" else "") + r
}

internal enum class Glyph { PLAY, PAUSE, PREV, NEXT, SHUFFLE, REPEAT, REPEAT_ONE, ORDER, QUEUE, SKIP_PREV, SKIP_NEXT, DOWN, HEART, HEART_FULL, LYRICS, TIMER, EDIT, EQ, PALETTE }

/** Ikon digambar sendiri pada kisi 24x24. */
internal fun DrawScope.glyph(g: Glyph, c: Color) {
    val u = size.minDimension / 24f
    fun tri(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        val p = Path()
        p.moveTo(x1 * u, y1 * u); p.lineTo(x2 * u, y2 * u); p.lineTo(x3 * u, y3 * u); p.close()
        drawPath(p, c)
        drawPath(p, c, style = Stroke(1.6f * u, join = StrokeJoin.Round))
    }
    fun bar(x: Float, y: Float, w: Float, h: Float) =
        drawRoundRect(c, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(u, u))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(c, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 2f * u, StrokeCap.Round)
    when (g) {
        Glyph.PLAY -> tri(7f, 4.5f, 20f, 12f, 7f, 19.5f)
        Glyph.PAUSE -> { bar(6f, 4.5f, 4f, 15f); bar(14f, 4.5f, 4f, 15f) }
        Glyph.NEXT -> { tri(3f, 6f, 11.5f, 12f, 3f, 18f); tri(12.5f, 6f, 21f, 12f, 12.5f, 18f) }
        Glyph.PREV -> { tri(21f, 6f, 12.5f, 12f, 21f, 18f); tri(11.5f, 6f, 3f, 12f, 11.5f, 18f) }
        Glyph.SHUFFLE -> {
            line(3f, 7f, 7f, 7f); line(7f, 7f, 15f, 17f); line(15f, 17f, 20f, 17f)
            line(3f, 17f, 7f, 17f); line(7f, 17f, 15f, 7f); line(15f, 7f, 20f, 7f)
            line(18f, 4.5f, 20.5f, 7f); line(20.5f, 7f, 18f, 9.5f)
            line(18f, 14.5f, 20.5f, 17f); line(20.5f, 17f, 18f, 19.5f)
        }
        Glyph.REPEAT, Glyph.REPEAT_ONE -> {
            line(4f, 12f, 4f, 9f); line(4f, 9f, 7f, 7f); line(7f, 7f, 19f, 7f); line(16.5f, 4.5f, 19f, 7f); line(19f, 7f, 16.5f, 9.5f)
            line(20f, 12f, 20f, 15f); line(20f, 15f, 17f, 17f); line(17f, 17f, 5f, 17f); line(7.5f, 14.5f, 5f, 17f); line(5f, 17f, 7.5f, 19.5f)
            if (g == Glyph.REPEAT_ONE) { line(12.5f, 10f, 12.5f, 14f); line(11f, 11f, 12.5f, 10f) }
        }
        Glyph.ORDER -> { line(4f, 12f, 19f, 12f); line(15f, 8f, 19f, 12f); line(19f, 12f, 15f, 16f) }
        Glyph.SKIP_NEXT -> { tri(5f, 5f, 16f, 12f, 5f, 19f); bar(17f, 4.5f, 2.6f, 15f) }
        Glyph.SKIP_PREV -> { tri(19f, 5f, 8f, 12f, 19f, 19f); bar(4.4f, 4.5f, 2.6f, 15f) }
        Glyph.DOWN -> { line(5f, 9f, 12f, 16f); line(12f, 16f, 19f, 9f) }
        Glyph.HEART, Glyph.HEART_FULL -> {
            val p = Path()
            p.moveTo(12f * u, 20.5f * u)
            p.cubicTo(-1f * u, 12f * u, 4f * u, 0.5f * u, 12f * u, 7f * u)
            p.cubicTo(20f * u, 0.5f * u, 25f * u, 12f * u, 12f * u, 20.5f * u)
            p.close()
            if (g == Glyph.HEART_FULL) drawPath(p, c) else drawPath(p, c, style = Stroke(2f * u, join = StrokeJoin.Round))
        }
        Glyph.LYRICS -> { line(4f, 6f, 14f, 6f); line(4f, 11f, 12f, 11f); line(4f, 16f, 9f, 16f); line(19f, 6f, 19f, 17f); drawCircle(c, 3f * u, Offset(16.5f * u, 17.5f * u)) }
        Glyph.TIMER -> { drawCircle(c, 8f * u, Offset(12f * u, 13f * u), style = Stroke(2f * u)); line(12f, 13f, 12f, 9f); line(9.5f, 2.5f, 14.5f, 2.5f) }
        Glyph.EDIT -> { line(5f, 19f, 8.5f, 18.5f); line(8.5f, 18.5f, 19f, 8f); line(19f, 8f, 16f, 5f); line(16f, 5f, 5.5f, 15.5f); line(5.5f, 15.5f, 5f, 19f) }
        Glyph.EQ -> { line(5f, 10f, 5f, 14f); line(8.5f, 7f, 8.5f, 17f); line(12f, 4f, 12f, 20f); line(15.5f, 7f, 15.5f, 17f); line(19f, 10f, 19f, 14f) }
        Glyph.PALETTE -> {
            drawCircle(c, 9f * u, Offset(12f * u, 12f * u), style = Stroke(2f * u))
            for ((x, y) in listOf(8f to 10f, 12f to 7.5f, 16f to 10f, 9f to 15f)) drawCircle(c, 1.5f * u, Offset(x * u, y * u))
        }
        Glyph.QUEUE -> {
            line(4f, 6f, 17f, 6f); line(4f, 11f, 17f, 11f); line(4f, 16f, 11f, 16f)
            tri(15f, 14f, 21f, 17.5f, 15f, 21f)
        }
    }
}

@Composable
internal fun Icon(g: Glyph, color: Color, size: Dp) {
    Canvas(Modifier.size(size)) { glyph(g, color) }
}

@Composable
internal fun Tap(label: String, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).then(modifier).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Area geser untuk posisi lagu; [draw] menerima pecahan 0..1 dan status sedang digeser. */
@Composable
internal fun Scrubber(position: Long, duration: Long, onSeek: (Long) -> Unit, modifier: Modifier, draw: DrawScope.(Float, Boolean) -> Unit) {
    var drag by remember { mutableFloatStateOf(-1f) }
    val dur by rememberUpdatedState(duration)
    val seek by rememberUpdatedState(onSeek)
    val played = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Canvas(
        modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                drag = (down.position.x / size.width).coerceIn(0f, 1f)
                var cancelled = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null) { cancelled = true; break }
                    if (!change.pressed) break
                    drag = (change.position.x / size.width).coerceIn(0f, 1f)
                    change.consume()
                }
                if (!cancelled && dur > 0) seek((drag * dur).toLong())
                drag = -1f
            }
        }
    ) { draw(if (drag >= 0f) drag else played, drag >= 0f) }
}

@Composable
internal fun Small(text: String, color: Color, weight: FontWeight = FontWeight.Normal) {
    Text(text, color = color, fontSize = 12.sp, fontWeight = weight, maxLines = 1)
}

/* Huruf titik 5x7 buatan sendiri untuk angka waktu. */
private val dots = arrayOf(
    "01110100011001110101110011000101110", "00100011000010000100001000010001110",
    "01110100010000100010001000100011111", "11110000010000101110000010000111110",
    "00010001100101010010111110001000010", "11111100001111000001000011000101110",
    "00110010001000011110100011000101110", "11111000010001000100010000100001000",
    "01110100011000101110100011000101110", "01110100011000101111000010001001100"
)
private const val COLON = "00000001000010000000001000010000000"

@Composable
internal fun DotText(text: String, color: Color, height: Dp) {
    val cols = text.length * 6 - 1
    Canvas(Modifier.size(height / 7f * cols.toFloat(), height)) {
        val cell = size.height / 7f
        text.forEachIndexed { i, ch ->
            val map = if (ch == ':') COLON else if (ch in '0'..'9') dots[ch - '0'] else return@forEachIndexed
            for (k in 0 until 35) if (map[k] == '1') {
                drawCircle(color, cell * 0.44f, Offset((i * 6 + k % 5 + 0.5f) * cell, (k / 5 + 0.5f) * cell))
            }
        }
    }
}
