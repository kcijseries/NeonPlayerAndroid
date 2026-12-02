package app.neonplayer.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Playlist(val name: String, val ids: List<Long>)

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("neonplayer", Context.MODE_PRIVATE)

    var listMode: Boolean
        get() = sp.getBoolean("list_mode", false)
        set(v) = sp.edit().putBoolean("list_mode", v).apply()

    var uiScale: Int
        get() = sp.getInt("ui_scale", 100)
        set(v) = sp.edit().putInt("ui_scale", v).apply()

    var resume: Boolean
        get() = sp.getBoolean("resume", true)
        set(v) = sp.edit().putBoolean("resume", v).apply()

    var favorites: Set<Long>
        get() = sp.getString("favorites", "")!!.split(',').mapNotNull { it.toLongOrNull() }.toSet()
        set(v) = sp.edit().putString("favorites", v.joinToString(",")).apply()

    var queueIds: List<Long>
        get() = sp.getString("queue", "")!!.split(',').mapNotNull { it.toLongOrNull() }
        set(v) = sp.edit().putString("queue", v.joinToString(",")).apply()

    var queueIndex: Int
        get() = sp.getInt("queue_index", 0)
        set(v) = sp.edit().putInt("queue_index", v).apply()

    var queuePos: Long
        get() = sp.getLong("queue_pos", 0L)
        set(v) = sp.edit().putLong("queue_pos", v).apply()

    var playlists: List<Playlist>
        get() = try {
            val arr = JSONArray(sp.getString("playlists", "[]"))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                val ids = o.getJSONArray("ids")
                Playlist(o.getString("name"), (0 until ids.length()).map { i -> ids.getLong(i) })
            }
        } catch (e: Exception) { emptyList() }
        set(v) {
            val arr = JSONArray()
            v.forEach { p ->
                arr.put(JSONObject().put("name", p.name).put("ids", JSONArray(p.ids)))
            }
            sp.edit().putString("playlists", arr.toString()).apply()
        }

    /** Crossfade length in seconds; 0 = off (gapless). */
    var crossfadeSec: Int
        get() = sp.getInt("crossfade", 0)
        set(v) = sp.edit().putInt("crossfade", v).apply()

    /** 0 = off, 1 = track gain, 2 = album gain. */
    var rgMode: Int
        get() = sp.getInt("rg_mode", 0)
        set(v) = sp.edit().putInt("rg_mode", v).apply()

    var eqEnabled: Boolean
        get() = sp.getBoolean("eq_enabled", false)
        set(v) = sp.edit().putBoolean("eq_enabled", v).apply()

    /** Equalizer band levels in millibels, comma separated. */
    var eqLevels: List<Int>
        get() = sp.getString("eq_levels", "")!!.split(',').mapNotNull { it.toIntOrNull() }
        set(v) = sp.edit().putString("eq_levels", v.joinToString(",")).apply()

    /** SAF tree uri of the folder holding .lrc files ("" = none). */
    var lyricsTree: String
        get() = sp.getString("lyrics_tree", "")!!
        set(v) = sp.edit().putString("lyrics_tree", v).apply()

    // Snapshot of the now-playing state, written by the service and read by widgets / the QS tile.
    fun writeWidget(trackId: Long, title: String, artist: String, playing: Boolean) =
        sp.edit().putLong("w_id", trackId).putString("w_title", title).putString("w_artist", artist)
            .putBoolean("w_playing", playing).apply()

    val widgetTrackId: Long get() = sp.getLong("w_id", -1L)
    val widgetTitle: String get() = sp.getString("w_title", "")!!
    val widgetArtist: String get() = sp.getString("w_artist", "")!!
    val widgetPlaying: Boolean get() = sp.getBoolean("w_playing", false)
}
