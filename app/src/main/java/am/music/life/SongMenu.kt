package am.music.life

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Menu lagu: tambah atau keluarkan dari playlist, dan ubah tag. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongMenu(song: Song, openPlaylist: String?, onClose: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())) {
            Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
            if (editing) {
                var title by remember { mutableStateOf(song.title) }
                var artist by remember { mutableStateOf(song.artist) }
                var album by remember { mutableStateOf(song.album) }
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Judul") })
                OutlinedTextField(artist, { artist = it }, Modifier.fillMaxWidth(), label = { Text("Artis") })
                OutlinedTextField(album, { album = it }, Modifier.fillMaxWidth(), label = { Text("Album") })
                Button(onClick = { Store.saveTags(song.id, title, artist, album); onClose() }) { Text("Simpan") }
                Text("Hanya berlaku di aplikasi ini, file asli tidak diubah.", style = MaterialTheme.typography.bodySmall)
            } else {
                TextButton(onClick = { editing = true }) { Text("Edit tag lagu") }
                if (openPlaylist != null) {
                    TextButton(onClick = { Store.removeFromPlaylist(openPlaylist, song.id.toString()); onClose() }) {
                        Text("Keluarkan dari $openPlaylist")
                    }
                }
                Store.playlists.keys.forEach { name ->
                    TextButton(onClick = { Store.addToPlaylist(name, song.id.toString()); onClose() }) {
                        Text("Tambah ke $name")
                    }
                }
                OutlinedTextField(newName, { newName = it }, Modifier.fillMaxWidth(), label = { Text("Nama playlist baru") })
                Button(
                    enabled = newName.isNotBlank(),
                    onClick = { Store.addToPlaylist(newName.trim(), song.id.toString()); onClose() },
                ) { Text("Buat dan tambahkan") }
            }
        }
    }
}
