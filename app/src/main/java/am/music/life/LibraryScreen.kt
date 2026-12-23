package am.music.life

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay

@Composable
fun LibraryScreen(
    songs: List<Song>?,
    granted: Boolean,
    controller: MediaController?,
    onRequestPermission: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(songs, query) {
        songs.orEmpty().filter {
            it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true)
        }
    }

    var current by remember { mutableStateOf<MediaItem?>(null) }
    var playing by remember { mutableStateOf(false) }
    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                current = player.currentMediaItem
                playing = player.isPlaying
            }
        }
        current = controller?.currentMediaItem
        playing = controller?.isPlaying == true
        controller?.addListener(listener)
        onDispose { controller?.removeListener(listener) }
    }
    var showPlayer by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            current?.let { item ->
                MiniPlayer(item, playing, controller) { showPlayer = true }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari lagu atau artis") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            when {
                !granted -> Center { Button(onClick = onRequestPermission) { Text("Izinkan akses musik") } }
                songs == null -> Center { CircularProgressIndicator() }
                shown.isEmpty() -> Center { Text("Tidak ada lagu") }
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(shown, key = { _, s -> s.id }, contentType = { _, _ -> "song" }) { index, song ->
                        SongRow(song, isCurrent = current?.mediaId == song.id.toString()) {
                            controller?.run {
                                setMediaItems(shown.map { it.toMediaItem() }, index, 0L)
                                prepare()
                                play()
                            }
                        }
                    }
                }
            }
        }
    }

    val item = current
    if (showPlayer && item != null && controller != null) {
        PlayerSheet(item, playing, controller) { showPlayer = false }
    }
}

@Composable
private fun Center(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }

/** Cover selalu dimuat sesuai ukuran tampilnya, supaya scroll ringan. */
@Composable
private fun Cover(data: Any?, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val request = remember(data, px) { ImageRequest.Builder(context).data(data).size(px).build() }
    val fallback = painterResource(R.drawable.default_album_art)
    AsyncImage(
        model = request,
        contentDescription = null,
        placeholder = fallback,
        error = fallback,
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(RoundedCornerShape(12.dp)),
    )
}

@Composable
private fun SongRow(song: Song, isCurrent: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .background(if (isCurrent) colors.surfaceContainer else colors.background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(song.art, 52.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                song.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (isCurrent) colors.primary else colors.onBackground,
            )
            Text(
                song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
            )
        }
        if (isCurrent) Icon(Icons.Rounded.GraphicEq, "Sedang diputar", tint = colors.primary)
    }
}

@Composable
private fun PlayButton(playing: Boolean, controller: MediaController?) {
    FilledIconButton(onClick = { controller?.run { if (isPlaying) pause() else play() } }) {
        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Putar atau jeda")
    }
}

@Composable
private fun MiniPlayer(item: MediaItem, playing: Boolean, controller: MediaController?, onOpen: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpen).navigationBarsPadding().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(item.mediaMetadata.artworkUri, 44.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(item.mediaMetadata.title?.toString().orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    item.mediaMetadata.artist?.toString().orEmpty(), maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            PlayButton(playing, controller)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSheet(item: MediaItem, playing: Boolean, controller: MediaController, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(true)) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Cover(item.mediaMetadata.artworkUri, 280.dp)
            Spacer(Modifier.height(24.dp))
            Text(
                item.mediaMetadata.title?.toString().orEmpty(), maxLines = 2,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(item.mediaMetadata.artist?.toString().orEmpty(), maxLines = 1)
            SeekBar(controller)
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { controller.seekToPrevious() }) { Icon(Icons.Rounded.SkipPrevious, "Sebelumnya") }
                PlayButton(playing, controller)
                IconButton(onClick = { controller.seekToNext() }) { Icon(Icons.Rounded.SkipNext, "Berikutnya") }
            }
        }
    }
}

/** Posisi lagu hanya dibaca di sini, jadi daftar lagu tidak ikut digambar ulang. */
@Composable
private fun SeekBar(controller: MediaController) {
    var position by remember { mutableLongStateOf(controller.currentPosition) }
    var drag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(controller) {
        while (true) {
            position = controller.currentPosition
            delay(500)
        }
    }
    val duration = controller.duration.coerceAtLeast(1L)
    Slider(
        value = drag ?: (position.toFloat() / duration).coerceIn(0f, 1f),
        onValueChange = { drag = it },
        onValueChangeFinished = {
            drag?.let { controller.seekTo((it * duration).toLong()); position = controller.currentPosition }
            drag = null
        },
    )
}
