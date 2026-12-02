package app.neonplayer.playback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.Metadata
import androidx.media3.common.Tracks
import androidx.media3.extractor.metadata.id3.CommentFrame
import androidx.media3.extractor.metadata.id3.InternalFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment

/** Tags ExoPlayer extracted from the current file: ReplayGain values and embedded lyrics. */
class TagInfo {
    var trackGain: Float? = null
    var albumGain: Float? = null
    var trackPeak: Float? = null
    var albumPeak: Float? = null
    var lyrics: String? = null
}

object TagReader {
    private val NUM = Regex("-?\\d+(?:[.,]\\d+)?")

    private fun num(s: String?): Float? = s?.let { NUM.find(it)?.value?.replace(',', '.')?.toFloatOrNull() }

    fun read(tracks: Tracks): TagInfo {
        val info = TagInfo()
        for (g in tracks.groups) {
            if (g.type != C.TRACK_TYPE_AUDIO) continue
            for (i in 0 until g.length) g.getTrackFormat(i).metadata?.let { scan(it, info) }
        }
        return info
    }

    private fun put(key: String, value: String?, info: TagInfo) {
        if (value.isNullOrBlank()) return
        when (key.uppercase()) {
            "REPLAYGAIN_TRACK_GAIN" -> info.trackGain = num(value)
            "REPLAYGAIN_ALBUM_GAIN" -> info.albumGain = num(value)
            "REPLAYGAIN_TRACK_PEAK" -> info.trackPeak = num(value)
            "REPLAYGAIN_ALBUM_PEAK" -> info.albumPeak = num(value)
            "LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS", "LYRICS-ENG" -> if (info.lyrics == null) info.lyrics = value
        }
    }

    private fun scan(md: Metadata, info: TagInfo) {
        for (i in 0 until md.length()) {
            when (val e = md.get(i)) {
                is VorbisComment -> put(e.key, e.value, info)
                is TextInformationFrame -> if (e.id == "TXXX") put(e.description ?: "", e.values.firstOrNull(), info)
                is InternalFrame -> put(e.description, e.text, info)
                is CommentFrame -> {
                    // ID3 COMM and USLT both decode to CommentFrame; long / multi-line text is lyrics.
                    val t = e.text
                    if (info.lyrics == null && (t.length > 200 || t.contains('\n'))) info.lyrics = t
                }
            }
        }
    }
}

/** Observable snapshot for the UI (lyrics panel). */
object NowMeta {
    var embeddedLyrics by mutableStateOf<String?>(null)
        private set
    var embeddedFor by mutableStateOf<String?>(null)
        private set

    fun update(mediaId: String?, info: TagInfo?) {
        embeddedFor = mediaId
        embeddedLyrics = info?.lyrics
    }
}
