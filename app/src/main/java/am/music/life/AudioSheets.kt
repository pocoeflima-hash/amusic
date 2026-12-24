package am.music.life

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Nilai dalam desibel untuk 60, 230, 910, 3600, dan 14000 Hz. */
private val Presets = linkedMapOf(
    "Datar" to listOf(0, 0, 0, 0, 0),
    "Rock Power" to listOf(5, 3, -1, 3, 5),
    "Bass" to listOf(7, 4, 0, 0, 0),
    "Vokal" to listOf(-2, 0, 4, 3, 0),
    "Pop" to listOf(-1, 2, 4, 2, -1),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerSheet(onClose: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.padding(horizontal = 24.dp).verticalScroll(rememberScrollState())) {
            Text("Equalizer", style = MaterialTheme.typography.titleLarge)
            val eq = Audio.equalizer
            if (eq == null) {
                Text("Equalizer tidak tersedia. Putar lagu dulu, atau HP ini tidak mendukungnya.")
            } else {
                val min = eq.bandLevelRange[0].toFloat()
                val max = eq.bandLevelRange[1].toFloat()
                val frequencies = List(eq.numberOfBands.toInt()) { eq.getCenterFreq(it.toShort()) / 1000 }
                val levels = remember {
                    mutableStateListOf<Int>().apply {
                        repeat(frequencies.size) { add(eq.getBandLevel(it.toShort()).toInt()) }
                    }
                }
                fun set(band: Int, level: Int) {
                    levels[band] = level
                    Audio.setBand(context, band, level)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Presets.forEach { (name, decibels) ->
                        AssistChip(
                            onClick = {
                                // Jumlah pita tiap HP berbeda: pakai nilai dari frekuensi terdekat
                                val reference = listOf(60, 230, 910, 3600, 14000)
                                frequencies.forEachIndexed { band, hz ->
                                    val nearest = reference.indices.minBy { kotlin.math.abs(kotlin.math.ln(reference[it].toDouble() / hz.coerceAtLeast(1))) }
                                    set(band, (decibels[nearest] * 100).coerceIn(min.toInt(), max.toInt()))
                                }
                            },
                            label = { Text(name) },
                        )
                    }
                }
                frequencies.forEachIndexed { band, hz ->
                    Text("$hz Hz  (${levels[band] / 100} dB)", style = MaterialTheme.typography.labelMedium)
                    Slider(levels[band].toFloat(), { set(band, it.toInt()) }, valueRange = min..max)
                }
                var bass by remember { mutableIntStateOf(Audio.bassStrength(context)) }
                Text("Bass boost", style = MaterialTheme.typography.labelMedium)
                Slider(bass.toFloat(), { bass = it.toInt(); Audio.setBass(context, bass) }, valueRange = 0f..1000f)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text("Timer tidur", style = MaterialTheme.typography.titleLarge)
            val left = Audio.sleepAt - SystemClock.elapsedRealtime()
            if (Audio.sleepAt > 0 && left > 0) Text("Berhenti dalam sekitar ${left / 60_000 + 1} menit")
            listOf(0, 15, 30, 45, 60, 90).forEach { minutes ->
                TextButton(onClick = { Audio.sleep(minutes); onClose() }, Modifier.fillMaxWidth()) {
                    Text(if (minutes == 0) "Matikan timer" else "$minutes menit")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
