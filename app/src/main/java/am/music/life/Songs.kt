package am.music.life

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class Song(
    val id: Long, val title: String, val artist: String, val uri: Uri, val art: Uri,
    val album: String, val folder: String,
    val albumArtist: String, val genre: String, val year: String, val composer: String,
    val path: String,
)

suspend fun loadSongs(context: Context): List<Song> = withContext(Dispatchers.IO) {
    val audio = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val albumArt = Uri.parse("content://media/external/audio/albumart")
    val modern = Build.VERSION.SDK_INT >= 30
    val columns = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.ALBUM,
        @Suppress("DEPRECATION") MediaStore.Audio.Media.DATA,
        MediaStore.Audio.Media.YEAR,
        MediaStore.Audio.Media.COMPOSER,
    ) + if (modern) arrayOf("album_artist", "genre") else emptyArray()
    buildList {
        context.contentResolver.query(
            audio, columns, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                add(
                    Song(
                        id = id,
                        title = c.getString(1) ?: "Tanpa judul",
                        artist = c.getString(2)?.takeIf { it != MediaStore.UNKNOWN_STRING } ?: "Tidak diketahui",
                        uri = ContentUris.withAppendedId(audio, id),
                        art = ContentUris.withAppendedId(albumArt, c.getLong(3)),
                        album = c.getString(4) ?: "Tidak diketahui",
                        folder = c.getString(5)?.substringBeforeLast('/')?.substringAfterLast('/') ?: "Lainnya",
                        year = c.getInt(6).takeIf { it > 0 }?.toString() ?: "Tidak diketahui",
                        composer = c.getString(7) ?: "Tidak diketahui",
                        path = c.getString(5)?.substringBeforeLast('/')?.removePrefix("/storage/emulated/0/") ?: "",
                        albumArtist = (if (modern) c.getString(8) else null) ?: c.getString(2) ?: "Tidak diketahui",
                        genre = (if (modern) c.getString(9) else null) ?: "Tidak diketahui",
                    )
                )
            }
        }
    }
}

fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setMediaMetadata(
        MediaMetadata.Builder().setTitle(title).setArtist(artist).setArtworkUri(art).build()
    )
    .build()
