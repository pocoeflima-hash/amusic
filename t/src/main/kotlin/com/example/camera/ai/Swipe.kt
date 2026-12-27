@file:JvmName("SwipeKt")
package com.example.camera.ai

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.camera.model.MediaItem
import com.example.ui.screens.MediaViewerDialog
import kotlin.math.abs

/* Ditangkap dari layar galeri asli. */
private var selected: MutableState<Any?>? = null
private var items: List<Any?> = emptyList()
private var scale: MutableFloatState? = null

@Suppress("UNCHECKED_CAST")
fun capSelected(state: Any?) { selected = state as? MutableState<Any?> }
fun capList(list: Any?) { items = list as? List<*> ?: emptyList<Any?>() }
fun capScale(state: Any?) { scale = state as? MutableFloatState }

private fun move(step: Int) {
    val state = selected ?: return
    val current = state.value as? MediaItem ?: return
    val at = items.indexOfFirst { (it as? MediaItem)?.getUri() == current.getUri() }
    if (at < 0) return
    val next = items.getOrNull(at + step) ?: return
    scale = null
    state.value = next
}

/** Penampil asli ditambah geser kiri/kanan untuk pindah foto atau video. */
@Composable
fun SwipeViewer(
    mediaItem: MediaItem, onDismiss: () -> Unit, onShare: () -> Unit, onInfo: () -> Unit, onOpen: () -> Unit, onDelete: () -> Unit
) {
    Box(
        Modifier.fillMaxSize().pointerInput(mediaItem.getUri()) {
            // Hanya mengamati, tidak memakan sentuhan, jadi zoom dan tombol tetap berfungsi.
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var last = down.position
                var many = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.size > 1) many = true
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    last = change.position
                    if (!change.pressed) break
                }
                val dx = last.x - down.position.x
                val dy = last.y - down.position.y
                val zoomed = !mediaItem.isVideo() && (scale?.floatValue ?: 1f) > 1.05f
                if (!many && !zoomed && abs(dx) > 60.dp.toPx() && abs(dx) > abs(dy) * 1.8f) move(if (dx < 0) 1 else -1)
            }
        }
    ) {
        // Tiap foto/video mendapat penampil baru (zoom dan pemutar tidak terbawa).
        key(mediaItem.getUri()) { MediaViewerDialog(mediaItem, onDismiss, onShare, onInfo, onOpen, onDelete) }
    }
}
fun currentList(): List<Any?> = items
