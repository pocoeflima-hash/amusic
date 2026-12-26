package com.example.frames

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Preview size toggle that lives in the top bar instead of on the preview. */
object Toggle {
    private val slots = Array(3) { mutableStateOf<MutableState<Boolean>?>(null) }

    @JvmStatic
    fun register(id: Int, expanded: MutableState<Boolean>) {
        slots[id].value = expanded
    }

    @JvmStatic
    @Composable
    fun Action(id: Int) {
        val expanded = slots[id].value ?: return
        Box(Modifier.size(40.dp).clickable { expanded.value = !expanded.value }, contentAlignment = Alignment.Center) {
            val on = expanded.value
            Canvas(Modifier.size(18.dp)) {
                val s = size.width
                val arm = s * 0.32f
                val color = Color(0xFF9C9CAB)
                val w = 2.2.dp.toPx()
                for (sx in listOf(0f, 1f)) for (sy in listOf(0f, 1f)) {
                    val dx = if (sx == 0f) 1f else -1f
                    val dy = if (sy == 0f) 1f else -1f
                    val corner = Offset(sx * s, sy * s)
                    // expanded: corners point inward (shrink); otherwise outward (enlarge)
                    val p = if (on) Offset(corner.x + dx * arm, corner.y + dy * arm) else corner
                    val d = if (on) -1f else 1f
                    drawLine(color, p, Offset(p.x + d * dx * arm, p.y), w)
                    drawLine(color, p, Offset(p.x, p.y + d * dy * arm), w)
                }
            }
        }
    }
}
