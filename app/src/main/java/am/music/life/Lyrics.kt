package am.music.life

import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import java.io.File
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private data class Line(val time: Long, val text: String)

private val Stamp = Regex("""^\[(\d+):(\d+(?:\.\d+)?)](.*)$""")

private fun parse(raw: String): List<Line> = raw.lines().mapNotNull { line ->
    val match = Stamp.find(line.trim())
    when {
        match != null -> {
            val (minutes, seconds, text) = match.destructured
            Line(minutes.toLong() * 60_000 + (seconds.toDouble() * 1000).toLong(), text.trim())
        }
        line.isBlank() || line.startsWith("[") -> null
        else -> Line(-1, line.trim())
    }
}

private suspend fun download(title: String, artist: String): String {
    val cleanTitle = title.replace(Regex("""\.(mp3|m4a|flac)$""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""[\[(].*?[\])]|www\.\S+|#"""), " ").trim()
    val who = if (artist == "Tidak diketahui") "" else artist
    val results = JSONArray(httpGet("https://lrclib.net/api/search?q=${encode("$cleanTitle $who".trim())}"))
    var plain = ""
    for (i in 0 until results.length()) {
        val result = results.getJSONObject(i)
        if (!result.isNull("syncedLyrics")) return result.getString("syncedLyrics")
        if (plain.isEmpty() && !result.isNull("plainLyrics")) plain = result.getString("plainLyrics")
    }
    check(plain.isNotEmpty()) { "Lirik tidak ditemukan" }
    return plain
}

private fun latin(text: String): String =
    if (Build.VERSION.SDK_INT >= 29) android.icu.text.Transliterator.getInstance("Any-Latin").transliterate(text) else text

private fun cacheFile(context: Context, id: String) =
    File(context.filesDir, "lirik_${id.hashCode()}.lrc")

@Composable
fun LyricsScreen(item: MediaItem, controller: MediaController, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val title = item.mediaMetadata.title?.toString().orEmpty()
    val artist = item.mediaMetadata.artist?.toString().orEmpty()
    val file = remember(item.mediaId) { cacheFile(context, item.mediaId) }
    var raw by remember(item.mediaId) { mutableStateOf(file.takeIf { it.exists() }?.readText()) }
    var status by remember(item.mediaId) { mutableStateOf("Mencari lirik…") }
    var romanize by remember { mutableStateOf(false) }
    var translate by remember(item.mediaId) { mutableStateOf(false) }
    val translated = remember(item.mediaId) { mutableStateMapOf<String, String>() }
    var offset by remember(item.mediaId) { mutableLongStateOf(0L) }

    LaunchedEffect(item.mediaId) {
        if (raw == null) {
            runCatching { download(title, artist) }
                .onSuccess { raw = it; file.writeText(it) }
                .onFailure { status = "Lirik tidak bisa diambil: ${it.message}" }
        }
    }

    val lines = remember(raw) { parse(raw.orEmpty()) }
    LaunchedEffect(translate, lines) {
        if (!translate) return@LaunchedEffect
        for (text in lines.map { it.text }.filter { it.isNotBlank() }.distinct()) {
            if (text in translated) continue
            val result = runCatching {
                val json = JSONObject(
                    httpGet("https://api.mymemory.translated.net/get?langpair=Autodetect%7Cid&q=${encode(text.take(450))}")
                )
                check(json.getInt("responseStatus") == 200) { "kuota habis" }
                json.getJSONObject("responseData").getString("translatedText")
            }
            translated[text] = result.getOrNull() ?: break
        }
    }
    var active by remember { mutableIntStateOf(-1) }
    LaunchedEffect(lines, offset) {
        while (true) {
            val now = controller.currentPosition + offset
            active = lines.indexOfLast { it.time in 0..now }
            delay(300)
        }
    }
    val state = rememberLazyListState()
    LaunchedEffect(active) { if (active >= 0) state.animateScrollToItem(active, -300) }

    Surface(Modifier.fillMaxSize()) {
        Backdrop(item.mediaMetadata.artworkUri)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), maxLines = 1, fontWeight = FontWeight.Bold)
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Tutup") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(romanize, { romanize = !romanize }, { Text("Latin") })
                FilterChip(translate, { translate = !translate }, { Text("Terjemah") })
                AssistChip({ offset -= 500 }, { Text("-0,5 d") })
                AssistChip({ offset += 500 }, { Text("+0,5 d") })
                AssistChip({ file.delete(); raw = null; status = "Lirik dihapus. Buka lagi untuk mengunduh ulang." }, { Text("Hapus") })
            }
            if (lines.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(status) }
            } else {
                LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(vertical = 24.dp)) {
                    itemsIndexed(lines) { index, line ->
                        val shown = remember(line, romanize) { if (romanize) latin(line.text) else line.text }
                        val meaning = if (translate) translated[line.text] else null
                        Text(
                            shown.ifEmpty { "♪" } + if (meaning != null) "\n$meaning" else "",
                            Modifier.fillMaxWidth()
                                .clickable(enabled = line.time >= 0) { controller.seekTo(line.time - offset) }
                                .padding(vertical = 8.dp),
                            color = if (index == active) Store.accent else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (index == active) FontWeight.Bold else FontWeight.Normal,
                            fontSize = Store.lyricsSize.sp,
                            lineHeight = (Store.lyricsSize * 1.35f).sp,
                        )
                    }
                }
            }
        }
    }
}
