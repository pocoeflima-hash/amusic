package am.music.life

import android.content.ContentUris
import android.content.Context
import android.net.Uri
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
)

suspend fun loadSongs(context: Context): List<Song> = withContext(Dispatchers.IO) {
    val audio = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val albumArt = Uri.parse("content://media/external/audio/albumart")
    val columns = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.ALBUM,
        @Suppress("DEPRECATION") MediaStore.Audio.Media.DATA,
    )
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
                        artist = c.getString(2) ?: "Tidak diketahui",
                        uri = ContentUris.withAppendedId(audio, id),
                        art = ContentUris.withAppendedId(albumArt, c.getLong(3)),
                        album = c.getString(4) ?: "Tidak diketahui",
                        folder = c.getString(5)?.substringBeforeLast('/')?.substringAfterLast('/') ?: "Lainnya",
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
