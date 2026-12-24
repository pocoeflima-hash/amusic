package com.example.brand

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.music.model.PlaybackMode

internal class Actions(
    val toggle: () -> Unit, val next: () -> Unit, val prev: () -> Unit,
    val seek: (Long) -> Unit, val mode: () -> Unit, val queue: () -> Unit
)

private fun modeGlyph(m: PlaybackMode) = when (m.ordinal) {
    1 -> Glyph.REPEAT
    2 -> Glyph.REPEAT_ONE
    3 -> Glyph.SHUFFLE
    else -> Glyph.ORDER
}

private fun playGlyph(playing: Boolean) = if (playing) Glyph.PAUSE else Glyph.PLAY
private fun playLabel(playing: Boolean) = if (playing) "Jeda" else "Putar"

@Composable
internal fun ControlsFor(style: Int, playing: Boolean, position: Long, duration: Long, mode: PlaybackMode, accent: Color, a: Actions) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        when (style) {
            1 -> XperiaControls(playing, position, duration, mode, accent, a)
            2 -> IosControls(playing, position, duration, mode, accent, a)
            3 -> ColorOsControls(playing, position, duration, mode, accent, a)
            else -> NothingControls(playing, position, duration, mode, a)
        }
    }
}

@Composable
private fun XperiaControls(playing: Boolean, position: Long, duration: Long, mode: PlaybackMode, accent: Color, a: Actions) {
    Scrubber(position, duration, a.seek, Modifier.fillMaxWidth().height(32.dp)) { f, held ->
        val y = size.height / 2
        drawLine(Color(0x55FFFFFF), Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        drawLine(Color.White, Offset(0f, y), Offset(size.width * f, y), 2.dp.toPx())
        drawCircle(Color.White, (if (held) 9 else 6).dp.toPx(), Offset(size.width * f, y))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Small(clock(position), Color(0xFFBDBDBD)); Small(clock(duration), Color(0xFFBDBDBD))
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Tap("Mode putar", 48.dp, a.mode) { Icon(modeGlyph(mode), if (mode.ordinal == 0) Color(0xFF9E9E9E) else accent, 22.dp) }
        Tap("Sebelumnya", 56.dp, a.prev) { Icon(Glyph.PREV, Color.White, 32.dp) }
        Tap(playLabel(playing), 72.dp, a.toggle, Modifier.background(Color.White)) { Icon(playGlyph(playing), Color.Black, 30.dp) }
        Tap("Berikutnya", 56.dp, a.next) { Icon(Glyph.NEXT, Color.White, 32.dp) }
        Tap("Antrean", 48.dp, a.queue) { Icon(Glyph.QUEUE, Color(0xFF9E9E9E), 22.dp) }
    }
}

@Composable
private fun IosControls(playing: Boolean, position: Long, duration: Long, mode: PlaybackMode, accent: Color, a: Actions) {
    var held by remember { mutableStateOf(false) }
    val thick by animateFloatAsState(if (held) 14f else 7f, label = "t")
    Scrubber(position, duration, a.seek, Modifier.fillMaxWidth().height(30.dp)) { f, dragging ->
        held = dragging
        val h = thick.dp.toPx()
        val top = Offset(0f, (size.height - h) / 2)
        val r = CornerRadius(h / 2)
        drawRoundRect(Color(0x38FFFFFF), top, Size(size.width, h), r)
        if (f > 0f) drawRoundRect(Color(0xE6FFFFFF), top, Size(maxOf(h, size.width * f), h), r)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Small(clock(position), Color(0x99FFFFFF)); Small("-" + clock(duration - position), Color(0x99FFFFFF))
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(0.82f), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Tap("Sebelumnya", 68.dp, a.prev) { Icon(Glyph.PREV, Color.White, 44.dp) }
        Tap(playLabel(playing), 76.dp, a.toggle) { Icon(playGlyph(playing), Color.White, 50.dp) }
        Tap("Berikutnya", 68.dp, a.next) { Icon(Glyph.NEXT, Color.White, 44.dp) }
    }
    Spacer(Modifier.height(10.dp))
    val glass = RoundedCornerShape(32.dp)
    Row(
        Modifier.clip(glass)
            .background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x14FFFFFF))))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x11FFFFFF))), glass)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp)
    ) {
        Tap("Mode putar", 48.dp, a.mode) { Icon(modeGlyph(mode), if (mode.ordinal == 0) Color(0x99FFFFFF) else accent, 24.dp) }
        Tap("Antrean", 48.dp, a.queue) { Icon(Glyph.QUEUE, Color(0xCCFFFFFF), 24.dp) }
    }
}

@Composable
private fun ColorOsControls(playing: Boolean, position: Long, duration: Long, mode: PlaybackMode, accent: Color, a: Actions) {
    Scrubber(position, duration, a.seek, Modifier.fillMaxWidth().height(36.dp)) { f, held ->
        val y = size.height / 2
        val x = size.width * f
        drawLine(Color(0x33FFFFFF), Offset(0f, y), Offset(size.width, y), 6.dp.toPx(), StrokeCap.Round)
        if (f > 0f) {
            val comet = Brush.horizontalGradient(listOf(accent.copy(alpha = 0.25f), accent, Color.White), 0f, maxOf(x, 1f))
            drawLine(comet, Offset(0f, y), Offset(x, y), 6.dp.toPx(), StrokeCap.Round)
        }
        val glow = (if (held) 20 else 14).dp.toPx()
        drawCircle(Brush.radialGradient(listOf(Color.White, accent.copy(alpha = 0.5f), Color.Transparent), Offset(x, y), glow), glow, Offset(x, y))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Small(clock(position), Color(0xCCFFFFFF)); Small(clock(duration), Color(0x99FFFFFF))
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Glass("Mode putar", 48.dp, 48.dp, a.mode) { Icon(modeGlyph(mode), if (mode.ordinal == 0) Color(0xCCFFFFFF) else accent, 22.dp) }
        Glass("Sebelumnya", 58.dp, 58.dp, a.prev) { Icon(Glyph.PREV, Color.White, 28.dp) }
        Glass(playLabel(playing), 88.dp, 64.dp, a.toggle, accent.copy(alpha = 0.55f)) { Icon(playGlyph(playing), Color.White, 30.dp) }
        Glass("Berikutnya", 58.dp, 58.dp, a.next) { Icon(Glyph.NEXT, Color.White, 28.dp) }
        Glass("Antrean", 48.dp, 48.dp, a.queue) { Icon(Glyph.QUEUE, Color(0xCCFFFFFF), 22.dp) }
    }
}

@Composable
private fun Glass(label: String, width: Dp, height: Dp, onClick: () -> Unit, tint: Color = Color(0x22FFFFFF), content: @Composable () -> Unit) {
    Box(
        Modifier.size(width, height).clip(CircleShape).background(tint)
            .border(1.dp, Brush.linearGradient(listOf(Color(0x80FFFFFF), Color(0x10FFFFFF), Color(0x40FFFFFF))), CircleShape)
            .clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun NothingControls(playing: Boolean, position: Long, duration: Long, mode: PlaybackMode, a: Actions) {
    val red = Color(0xFFD71921)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        DotText(clock(position), Color.White, 16.dp); DotText(clock(duration), Color(0xFF8A8A8A), 16.dp)
    }
    Scrubber(position, duration, a.seek, Modifier.fillMaxWidth().height(32.dp)) { f, held ->
        val n = 40
        val step = size.width / n
        val y = size.height / 2
        for (i in 0 until n) drawCircle(if (i < f * n) Color.White else Color(0xFF444444), 2.5.dp.toPx(), Offset((i + 0.5f) * step, y))
        drawCircle(red, (if (held) 9 else 6).dp.toPx(), Offset(size.width * f, y))
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Block("Sebelumnya", Modifier.weight(1f), Color(0xFF1B1B1B), a.prev) { Icon(Glyph.PREV, Color.White, 28.dp) }
        Block(playLabel(playing), Modifier.weight(1.4f), if (playing) red else Color.White, a.toggle) {
            Icon(playGlyph(playing), if (playing) Color.White else Color.Black, 28.dp)
        }
        Block("Berikutnya", Modifier.weight(1f), Color(0xFF1B1B1B), a.next) { Icon(Glyph.NEXT, Color.White, 28.dp) }
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Tap("Mode putar", 48.dp, a.mode, Modifier.background(Color(0xFF1B1B1B))) { Icon(modeGlyph(mode), if (mode.ordinal == 0) Color(0xFF8A8A8A) else red, 22.dp) }
        Tap("Antrean", 48.dp, a.queue, Modifier.background(Color(0xFF1B1B1B))) { Icon(Glyph.QUEUE, Color.White, 22.dp) }
    }
}

@Composable
private fun Block(label: String, modifier: Modifier, color: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier.height(60.dp).clip(RoundedCornerShape(30.dp)).background(color).clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { content() }
}
