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
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("Beranda", Icons.Rounded.Home),
    Library("Pustaka", Icons.Rounded.LibraryMusic),
    Search("Mencari", Icons.Rounded.Search),
}

private enum class Category(val label: String, val icon: ImageVector) {
    All("Semua Lagu", Icons.Rounded.MusicNote),
    Favorites("Favorit", Icons.Rounded.Favorite),
    Album("Album", Icons.Rounded.Album),
    Artist("Artis", Icons.Rounded.Person),
    Folder("Folder", Icons.Rounded.Folder),
    AlbumArtist("Artis Album", Icons.Rounded.Groups),
    Genre("Aliran", Icons.Rounded.Category),
    Year("Tahun", Icons.Rounded.CalendarMonth),
    Composer("Komposer", Icons.Rounded.Piano),
    History("Riwayat", Icons.Rounded.History),
    Playlist("Playlist", Icons.Rounded.QueueMusic),
    Tree("Hirarki Folder", Icons.Rounded.AccountTree),
}

@Composable
fun LibraryScreen(
    songs: List<Song>?,
    granted: Boolean,
    controller: MediaController?,
    onRequestPermission: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("amusic", Context.MODE_PRIVATE) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())!!.toSet()) }
    val toggleFavorite = { id: String ->
        favorites = if (id in favorites) favorites - id else favorites + id
        prefs.edit().putStringSet("favorites", favorites).apply()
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

    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var category by rememberSaveable { mutableStateOf<Category?>(null) }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    val haze = remember { HazeState() }
    var online by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    menuSong?.let { song ->
        SongMenu(song, group.takeIf { category == Category.Playlist }) { menuSong = null }
    }

    BackHandler(tab == Tab.Library && category != null) {
        if (group != null) group = null else category = null
    }

    val play = { list: List<Song>, index: Int ->
        controller?.run {
            setMediaItems(list.map { it.toMediaItem() }, index, 0L)
            prepare()
            play()
        }
        Unit
    }

    @Composable
    fun SongList(list: List<Song>, title: String, home: Boolean = false) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Header(title, "${list.size} lagu") }
                    if (home) IconButton(onClick = { settings = true }) { Icon(Icons.Rounded.Settings, "Pengaturan") }
                }
                if (home) GroupRow(Icons.Rounded.Public, "Streaming & Online") { online = true }
            }
            itemsIndexed(list, key = { _, s -> s.id }, contentType = { _, _ -> "song" }) { index, song ->
                val id = song.id.toString()
                SongRow(song, current?.mediaId == id, id in favorites, { toggleFavorite(id) }, { menuSong = song }) { play(list, index) }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().haze(haze)) {
            Backdrop(current?.mediaMetadata?.artworkUri)
            Box(Modifier.statusBarsPadding()) {
                when {
                    settings -> SettingsScreen { settings = false }
                    online -> OnlineScreen(controller) { online = false }
                    !granted -> Center { Button(onClick = onRequestPermission) { Text("Izinkan akses musik") } }
                    songs == null -> Center { CircularProgressIndicator() }
                    tab == Tab.Home -> SongList(songs, "aMusic", home = true)
                    tab == Tab.Search -> {
                        val found = remember(songs, query) {
                            songs.filter {
                                it.title.contains(query, true) || it.artist.contains(query, true) ||
                                    it.album.contains(query, true)
                            }
                        }
                        Column {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text("Cari lagu, artis, album") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                singleLine = true,
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                            )
                            SongList(found, "Hasil")
                        }
                    }
                    else -> {
                        val selected = category
                        val keyOf: (Song) -> String = when (selected) {
                            Category.Album -> Song::album
                            Category.Artist -> Song::artist
                            Category.AlbumArtist -> Song::albumArtist
                            Category.Genre -> Song::genre
                            Category.Year -> Song::year
                            Category.Composer -> Song::composer
                            else -> Song::folder
                        }
                        when {
                            selected == null -> LazyColumn(
                                contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                item { Header("Pustaka", "${songs.size} lagu") }
                                items(Category.entries) { c ->
                                    GroupRow(c.icon, c.label) { category = c; group = null }
                                }
                            }
                            selected == Category.All -> SongList(songs, selected.label)
                            selected == Category.Favorites ->
                                SongList(remember(songs, favorites) { songs.filter { it.id.toString() in favorites } }, selected.label)
                            selected == Category.History -> {
                                val history = remember(songs, current?.mediaId) {
                                    val byId = songs.associateBy { it.id.toString() }
                                    readHistory(context).mapNotNull { byId[it] }
                                }
                                SongList(history, selected.label)
                            }
                            selected == Category.Playlist -> {
                                val name = group
                                val ids = name?.let { Store.playlists[it] }
                                if (name == null || ids == null) {
                                    LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        item { Header("Playlist", "Buat dari menu titik tiga pada lagu") }
                                        items(Store.playlists.keys.toList()) { n ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(Modifier.weight(1f)) { GroupRow(selected.icon, n) { group = n } }
                                                IconButton(onClick = { Store.deletePlaylist(n) }) { Icon(Icons.Rounded.Delete, "Hapus playlist") }
                                            }
                                        }
                                    }
                                } else {
                                    val byId = remember(songs) { songs.associateBy { it.id.toString() } }
                                    SongList(ids.mapNotNull { byId[it] }, name)
                                }
                            }
                            selected == Category.Tree -> {
                                // group menyimpan jalur folder yang sedang dibuka
                                val here = group.orEmpty()
                                val prefix = if (here.isEmpty()) "" else "$here/"
                                val children = remember(songs, here) {
                                    songs.map { it.path }.filter { it.startsWith(prefix) && it != here }
                                        .map { it.removePrefix(prefix).substringBefore('/') }
                                        .filter { it.isNotEmpty() }.distinct().sorted()
                                }
                                val inside = remember(songs, here) { songs.filter { it.path == here } }
                                LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item { Header(here.substringAfterLast('/').ifEmpty { "Penyimpanan" }, "${inside.size} lagu") }
                                    if (here.isNotEmpty()) item {
                                        GroupRow(Icons.Rounded.ArrowUpward, "Naik satu folder") { group = here.substringBeforeLast('/', "") }
                                    }
                                    items(children) { child -> GroupRow(Icons.Rounded.Folder, child) { group = prefix + child } }
                                    itemsIndexed(inside) { index, song ->
                                        val id = song.id.toString()
                                        SongRow(song, current?.mediaId == id, id in favorites, { toggleFavorite(id) }, { menuSong = song }) {
                                            play(inside, index)
                                        }
                                    }
                                }
                            }
                            else -> {
                                val groups = remember(songs, selected) { songs.groupBy(keyOf).toSortedMap(String.CASE_INSENSITIVE_ORDER) }
                                val name = group
                                if (name == null) {
                                    val names = remember(groups) { groups.keys.toList() }
                                    LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        item { Header(selected.label, "${names.size}") }
                                        items(names) { n -> GroupRow(selected.icon, n) { group = n } }
                                    }
                                } else {
                                    SongList(remember(groups, name) { songs.filter { keyOf(it) == name } }, name)
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            current?.let { item -> MiniPlayer(item, playing, controller, haze) { showPlayer = true } }
            NavBar(tab, haze) { selected ->
                if (tab == selected) { category = null; group = null }
                online = false
                settings = false
                tab = selected
            }
        }

        val item = current
        AnimatedVisibility(
            showPlayer && item != null && controller != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            if (item != null && controller != null) {
                NowPlaying(item, playing, controller, item.mediaId in favorites, { toggleFavorite(item.mediaId) }) {
                    showPlayer = false
                }
            }
        }
    }
}

/** Ketuk untuk memilih, atau tahan dan geser gelembung kacanya ke tab lain. */
@Composable
private fun NavBar(tab: Tab, haze: HazeState, onSelect: (Tab) -> Unit) {
    val select by rememberUpdatedState(onSelect)
    val selected by rememberUpdatedState(tab)
    BoxWithConstraints(Modifier.fillMaxWidth().frosted(haze).padding(6.dp)) {
        val count = Tab.entries.size
        val cell = constraints.maxWidth / count.toFloat()
        var drag by remember { mutableStateOf<Float?>(null) }
        val position by animateFloatAsState(
            targetValue = drag ?: (tab.ordinal * cell),
            animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
            label = "tab",
        )
        val cellWidth = maxWidth / count
        Box(
            Modifier.offset { IntOffset(position.roundToInt(), 0) }
                .width(cellWidth).height(56.dp).glass(24.dp)
        )
        val hovered = drag?.let { (it / cell).roundToInt().coerceIn(0, count - 1) } ?: tab.ordinal
        Row(
            Modifier.fillMaxWidth().pointerInput(cell) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = selected.ordinal * cell },
                    onDragEnd = {
                        drag?.let {
                            val target = Tab.entries[(it / cell).roundToInt().coerceIn(0, count - 1)]
                            if (target != selected) select(target)
                        }
                        drag = null
                    },
                    onDragCancel = { drag = null },
                ) { change, amount ->
                    change.consume()
                    drag = ((drag ?: 0f) + amount).coerceIn(0f, cell * (count - 1))
                }
            }
        ) {
            Tab.entries.forEach { t ->
                val tint = if (t.ordinal == hovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                Column(
                    Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(24.dp)).clickable { select(t) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(t.icon, null, tint = tint)
                    Text(t.label, color = tint, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private val ListPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 200.dp)

@Composable
private fun Header(title: String, subtitle: String) {
    Column(Modifier.padding(horizontal = 6.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(subtitle, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun GroupRow(icon: ImageVector, name: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(name, Modifier.weight(1f).padding(horizontal = 14.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Rounded.ChevronRight, null)
    }
}

@Composable
private fun Center(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }

/** Cover selalu dimuat sesuai ukuran tampilnya, supaya scroll ringan. */
@Composable
fun Cover(data: Any?, size: Dp, modifier: Modifier = Modifier) {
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
private fun SongRow(
    song: Song,
    isCurrent: Boolean,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onMenu: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().glass().clickable(onClick = onClick).padding(start = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(song.art, 52.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                song.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (isCurrent) colors.primary else colors.onBackground,
            )
            Text(
                "${song.artist} • ${song.album}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
            )
        }
        IconButton(onClick = onFavorite) {
            Icon(
                if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorit",
                tint = if (favorite) colors.primary else colors.onSurfaceVariant,
            )
        }
        IconButton(onClick = onMenu) { Icon(Icons.Rounded.MoreVert, "Menu lagu") }
    }
}

@Composable
private fun PlayButton(playing: Boolean, controller: MediaController?, size: Dp = 44.dp) {
    FilledIconButton(
        onClick = { controller?.run { if (isPlaying) pause() else play() } },
        modifier = Modifier.size(size),
    ) {
        Icon(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Putar atau jeda",
            Modifier.size(size * 0.6f),
        )
    }
}

@Composable
private fun MiniPlayer(item: MediaItem, playing: Boolean, controller: MediaController?, haze: HazeState, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().frosted(haze).clickable(onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(item.mediaMetadata.artworkUri, 44.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(item.mediaMetadata.title?.toString().orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.mediaMetadata.artist?.toString().orEmpty(), maxLines = 1, style = MaterialTheme.typography.bodySmall)
        }
        PlayButton(playing, controller)
        IconButton(onClick = { controller?.seekToNext() }) { Icon(Icons.Rounded.SkipNext, "Berikutnya") }
    }
}

@Composable
private fun NowPlaying(
    item: MediaItem,
    playing: Boolean,
    controller: MediaController,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    var shuffle by remember { mutableStateOf(controller.shuffleModeEnabled) }
    var repeat by remember { mutableIntStateOf(controller.repeatMode) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("amusic", Context.MODE_PRIVATE) }
    var theme by remember {
        mutableStateOf(PlayerTheme.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: PlayerTheme.Glass)
    }
    var visualizer by remember {
        mutableStateOf(VisualizerStyle.entries.firstOrNull { it.name == prefs.getString("visualizer", null) } ?: VisualizerStyle.Bars)
    }
    var showLyrics by remember { mutableStateOf(false) }
    var showThemes by remember { mutableStateOf(false) }
    var showVisualizers by remember { mutableStateOf(false) }
    if (showThemes) PickerSheet("Tema pemutar", PlayerTheme.entries, theme, PlayerTheme::label, {
        theme = it
        prefs.edit().putString("theme", it.name).apply()
    }) { showThemes = false }
    if (showVisualizers) PickerSheet("Animasi visualizer", VisualizerStyle.entries, visualizer, VisualizerStyle::label, {
        visualizer = it
        prefs.edit().putString("visualizer", it.name).apply()
    }) { showVisualizers = false }
    if (showEqualizer) EqualizerSheet { showEqualizer = false }
    if (showTimer) SleepTimerSheet { showTimer = false }
    val accent = if (theme == PlayerTheme.Glass || theme == PlayerTheme.Vinyl) Store.accent else theme.accent
    val normal = MaterialTheme.colorScheme.onSurface
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = accent)) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Backdrop(item.mediaMetadata.artworkUri)
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().glass(30.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Tutup") }
                Text(
                    "DIPUTAR", Modifier.weight(1f), color = accent, maxLines = 1,
                    style = MaterialTheme.typography.labelMedium,
                )
                IconButton(onClick = { showLyrics = true }) { Icon(Icons.Rounded.Lyrics, "Lirik") }
                IconButton(onClick = { showThemes = true }) { Icon(Icons.Rounded.Palette, "Tema pemutar") }
                IconButton(onClick = { showVisualizers = true }) { Icon(Icons.Rounded.GraphicEq, "Visualizer") }
                IconButton(onClick = { showEqualizer = true }) { Icon(Icons.Rounded.Equalizer, "Equalizer") }
                IconButton(onClick = { showTimer = true }) { Icon(Icons.Rounded.Bedtime, "Timer tidur") }
            }
            ThemeArt(
                theme, item.mediaMetadata.artworkUri, item.mediaMetadata.title?.toString().orEmpty(), playing,
                Modifier.weight(1f).fillMaxWidth(),
            )
            BeatVisualizer(visualizer, playing, accent, Modifier.fillMaxWidth().height(64.dp).padding(bottom = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        item.mediaMetadata.title?.toString().orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    )
                    Text(item.mediaMetadata.artist?.toString().orEmpty(), maxLines = 1)
                }
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorit",
                        tint = if (favorite) accent else normal,
                    )
                }
            }
            SeekBar(controller)
            Row(
                Modifier.fillMaxWidth().glass(40.dp).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { shuffle = !shuffle; controller.shuffleModeEnabled = shuffle }) {
                    Icon(Icons.Rounded.Shuffle, "Acak", tint = if (shuffle) accent else normal)
                }
                IconButton(onClick = { controller.seekToPrevious() }) { Icon(Icons.Rounded.SkipPrevious, "Sebelumnya") }
                PlayButton(playing, controller, 68.dp)
                IconButton(onClick = { controller.seekToNext() }) { Icon(Icons.Rounded.SkipNext, "Berikutnya") }
                IconButton(onClick = { repeat = (repeat + 1) % 3; controller.repeatMode = repeat }) {
                    Icon(
                        if (repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Ulangi",
                        tint = if (repeat == Player.REPEAT_MODE_OFF) normal else accent,
                    )
                }
            }
        }
    }
    if (showLyrics) LyricsScreen(item, controller) { showLyrics = false }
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
