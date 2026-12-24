package am.music.life

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/** Pengaturan, playlist, dan suntingan tag. Disimpan di HP, langsung memperbarui tampilan. */
object Store {
    private lateinit var prefs: SharedPreferences

    var accent by mutableStateOf(Color(0xFFFF2D55)); private set
    var background by mutableStateOf("art"); private set
    var customImage by mutableStateOf<String?>(null); private set
    var baseColor by mutableStateOf(Color(0xFF0B0D12)); private set
    var lyricsSize by mutableIntStateOf(20); private set
    var vinylSpeed by mutableFloatStateOf(33f); private set
    var floating by mutableStateOf(false); private set
    var fadeSeconds by mutableIntStateOf(0); private set
    var normalize by mutableStateOf(false); private set
    var floatingOpacity by mutableFloatStateOf(0.9f); private set
    var floatingSkip by mutableStateOf(true); private set
    var widgetStyle by mutableStateOf("glass"); private set
    var playlists by mutableStateOf<Map<String, List<String>>>(emptyMap()); private set
    /** Naik setiap tag diubah, supaya daftar lagu dimuat ulang. */
    var libraryVersion by mutableIntStateOf(0); private set

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        accent = Color(prefs.getInt("accent", 0xFFFF2D55.toInt()))
        baseColor = Color(prefs.getInt("base", 0xFF0B0D12.toInt()))
        background = prefs.getString("background", "art")!!
        customImage = prefs.getString("image", null)
        lyricsSize = prefs.getInt("lyricsSize", 20)
        vinylSpeed = prefs.getFloat("vinyl", 33f)
        floating = prefs.getBoolean("floating", false)
        fadeSeconds = prefs.getInt("fade", 0)
        normalize = prefs.getBoolean("normalize", false)
        floatingOpacity = prefs.getFloat("floatingOpacity", 0.9f)
        floatingSkip = prefs.getBoolean("floatingSkip", true)
        widgetStyle = prefs.getString("widgetStyle", "glass")!!
        val json = JSONObject(prefs.getString("playlists", "{}")!!)
        playlists = json.keys().asSequence().associateWith { name ->
            val ids = json.getJSONArray(name)
            List(ids.length()) { ids.getString(it) }
        }
    }

    private fun save(block: SharedPreferences.Editor.() -> Unit) = prefs.edit().apply(block).apply()

    fun chooseAccent(color: Long) { accent = Color(color); save { putInt("accent", color.toInt()) } }
    fun chooseBase(color: Long) { baseColor = Color(color); save { putInt("base", color.toInt()) } }
    fun chooseBackground(value: String) { background = value; save { putString("background", value) } }
    fun chooseImage(uri: String) { customImage = uri; save { putString("image", uri) }; chooseBackground("image") }
    fun chooseLyricsSize(value: Int) { lyricsSize = value; save { putInt("lyricsSize", value) } }
    fun chooseVinyl(value: Float) { vinylSpeed = value; save { putFloat("vinyl", value) } }
    fun chooseFloating(value: Boolean) { floating = value; save { putBoolean("floating", value) } }
    fun chooseFade(value: Int) { fadeSeconds = value; save { putInt("fade", value) } }

    fun chooseNormalize(value: Boolean) { normalize = value; save { putBoolean("normalize", value) } }
    fun chooseFloatingOpacity(value: Float) { floatingOpacity = value; save { putFloat("floatingOpacity", value) } }
    fun chooseFloatingSkip(value: Boolean) { floatingSkip = value; save { putBoolean("floatingSkip", value) } }
    fun chooseWidgetStyle(value: String) { widgetStyle = value; save { putString("widgetStyle", value) } }

    private fun writePlaylists(value: Map<String, List<String>>) {
        playlists = value
        val json = JSONObject()
        value.forEach { (name, ids) -> json.put(name, JSONArray(ids)) }
        save { putString("playlists", json.toString()) }
    }

    fun addToPlaylist(name: String, id: String) =
        writePlaylists(playlists + (name to (playlists[name].orEmpty() - id + id)))
    fun removeFromPlaylist(name: String, id: String) =
        writePlaylists(playlists + (name to (playlists[name].orEmpty() - id)))
    fun deletePlaylist(name: String) = writePlaylists(playlists - name)

    fun applyTags(song: Song): Song {
        val raw = prefs.getString("tag${song.id}", null) ?: return song
        val tag = JSONObject(raw)
        return song.copy(title = tag.getString("title"), artist = tag.getString("artist"), album = tag.getString("album"))
    }

    fun saveTags(id: Long, title: String, artist: String, album: String) {
        save { putString("tag$id", JSONObject().put("title", title).put("artist", artist).put("album", album).toString()) }
        libraryVersion++
    }

    fun rescan() { libraryVersion++ }
}
