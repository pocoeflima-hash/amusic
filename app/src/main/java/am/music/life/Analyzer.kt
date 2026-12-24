package am.music.life

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

private const val BANDS = 32
private const val WINDOW = 1024

/** Hasil analisis suara, dibaca oleh visualizer. */
object Spectrum {
    private val frames = ArrayDeque<Pair<Long, FloatArray>>()
    private var current = FloatArray(BANDS)
    private var updated = 0L
    // Suara dianalisis sebelum keluar dari speaker, jadi tampilannya ditunda sedikit
    private const val DELAY = 350L

    @Synchronized
    fun push(levels: FloatArray) {
        frames.addLast(SystemClock.uptimeMillis() to levels)
        while (frames.size > 200) frames.removeFirst()
    }

    @Synchronized
    fun level(i: Int): Float? {
        val now = SystemClock.uptimeMillis()
        while (frames.isNotEmpty() && now - frames.first().first >= DELAY) {
            current = frames.removeFirst().second
            updated = now
        }
        return if (now - updated < 1000) current[i.mod(BANDS)] else null
    }
}

/** Membaca spektrum, dan bila diminta menyamakan kenyaringan antar lagu. */
class Analyzer : BaseAudioProcessor() {
    private val mono = FloatArray(WINDOW)
    private var filled = 0
    private var gain = 1f
    private var loudness = 0.12f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val output = replaceOutputBuffer(inputBuffer.remaining())
        val channels = inputAudioFormat.channelCount
        val normalize = Store.normalize
        while (inputBuffer.remaining() >= 2 * channels) {
            var sum = 0f
            repeat(channels) {
                val sample = inputBuffer.short / 32768f
                sum += sample
                val out = if (normalize) (sample * gain).coerceIn(-1f, 1f) else sample
                output.putShort((out * 32767f).toInt().toShort())
            }
            mono[filled++] = sum / channels
            if (filled == WINDOW) analyze()
        }
        output.flip()
    }

    private fun analyze() {
        filled = 0
        val rms = sqrt(mono.fold(0f) { total, s -> total + s * s } / WINDOW)
        // Bagian hening diabaikan supaya tidak dikuatkan berlebihan
        if (rms > 0.01f) loudness += (rms - loudness) * 0.02f
        gain += ((0.14f / loudness).coerceIn(0.5f, 2f) - gain) * 0.05f
        val rate = inputAudioFormat.sampleRate
        Spectrum.push(
            FloatArray(BANDS) { band ->
                val frequency = 50f * 220f.pow(band / (BANDS - 1f))
                val coefficient = 2f * cos(2f * PI.toFloat() * frequency / rate)
                var a = 0f
                var b = 0f
                for (sample in mono) {
                    val next = sample + coefficient * a - b
                    b = a
                    a = next
                }
                val power = sqrt((a * a + b * b - coefficient * a * b).coerceAtLeast(0f)) / (WINDOW / 2)
                (sqrt(power) * 2.2f).coerceIn(0.03f, 1f)
            }
        )
    }
}
