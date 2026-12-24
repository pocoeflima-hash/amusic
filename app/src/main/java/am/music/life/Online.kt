package am.music.life

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private data class Stream(val id: String, val title: String, val by: String, val url: String, val art: String?)

private suspend fun audius(query: String): List<Stream> {
    val base = "https://api.audius.co/v1/tracks"
    val url = if (query.isBlank()) "$base/trending?app_name=AMusic" else "$base/search?app_name=AMusic&query=${encode(query)}"
    val data = JSONObject(httpGet(url)).getJSONArray("data")
    return List(data.length()) {
        val t = data.getJSONObject(it)
        val id = t.getString("id")
        Stream(
            "audius$id", t.getString("title"), t.getJSONObject("user").optString("name"),
            "$base/$id/stream?app_name=AMusic",
            t.optJSONObject("artwork")?.optString("480x480")?.takeIf { a -> a.isNotBlank() },
        )
    }
}

private suspend fun radio(query: String): List<Stream> {
    val filter = if (query.isBlank()) "countrycode=ID" else "name=${encode(query)}"
    val data = JSONArray(
        httpGet("https://de1.api.radio-browser.info/json/stations/search?$filter&limit=60&order=clickcount&reverse=true&hidebroken=true")
    )
    return List(data.length()) {
        val s = data.getJSONObject(it)
        Stream(
            "radio" + s.getString("stationuuid"), s.getString("name").trim(), "Radio " + s.optString("country"),
            s.getString("url_resolved"), s.optString("favicon").takeIf { a -> a.isNotBlank() },
        )
    }
}

private fun Stream.toMediaItem() = MediaItem.Builder()
    .setMediaId(id)
    .setUri(url)
    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(by).setArtworkUri(art?.let(Uri::parse)).build())
    .build()

@Composable
fun OnlineScreen(controller: MediaController?, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var isRadio by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var list by remember { mutableStateOf<List<Stream>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun load() {
        job?.cancel()
        status = "Memuat…"
        list = emptyList()
        job = scope.launch {
            runCatching { if (isRadio) radio(query) else audius(query) }
                .onSuccess { list = it; status = if (it.isEmpty()) "Tidak ada hasil" else "" }
                .onFailure { if (it !is kotlinx.coroutines.CancellationException) status = "Gagal memuat: ${it.message}" }
        }
    }
    LaunchedEffect(isRadio) { load() }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.ArrowBack, "Kembali") }
            Text("Streaming & Online", style = MaterialTheme.typography.titleLarge)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!isRadio, { isRadio = false }, { Text("Audius") })
            FilterChip(isRadio, { isRadio = true }, { Text("Radio") })
        }
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Cari lalu tekan ikon") },
            trailingIcon = { IconButton(onClick = { load() }) { Icon(Icons.Rounded.Search, "Cari") } },
        )
        if (status.isNotEmpty()) Text(status, Modifier.padding(12.dp))
        LazyColumn(
            contentPadding = PaddingValues(top = 8.dp, bottom = 200.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(list) { index, stream ->
                Row(
                    Modifier.fillMaxWidth().glass().clickable {
                        controller?.run { setMediaItems(list.map { it.toMediaItem() }, index, 0L); prepare(); play() }
                    }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(stream.art, 52.dp)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(stream.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stream.by, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
