package app.neonplayer.lyrics

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import app.neonplayer.data.Prefs
import app.neonplayer.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class LyricLine(val timeMs: Long, val text: String)

class Lyrics(val lines: List<LyricLine>, val synced: Boolean) {
    /** Index of the last line whose timestamp is <= [posMs], or -1 before the first line. */
    fun activeIndex(posMs: Long): Int {
        var lo = 0; var hi = lines.size - 1; var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= posMs) { ans = mid; lo = mid + 1 } else hi = mid - 1
        }
        return ans
    }
}

object LyricsRepo {
    private val TS = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val TAG = Regex("^\\[[A-Za-z#]+:[^\\]]*]\\s*$")
    private val OFFSET = Regex("\\[offset:\\s*(-?\\d+)\\s*]", RegexOption.IGNORE_CASE)

    fun parse(raw: String): Lyrics? {
        val text = raw.removePrefix("\uFEFF")
        val offset = OFFSET.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val timed = ArrayList<LyricLine>()
        val plain = ArrayList<LyricLine>()
        for (line in text.lines()) {
            val stamps = TS.findAll(line).toList()
            if (stamps.isNotEmpty()) {
                val content = line.replace(TS, "").trim()
                for (m in stamps) {
                    val frac = m.groupValues[3]
                    val fracMs = when (frac.length) { 0 -> 0L; 1 -> frac.toLong() * 100; 2 -> frac.toLong() * 10; else -> frac.take(3).toLong() }
                    val ms = m.groupValues[1].toLong() * 60_000 + m.groupValues[2].toLong() * 1000 + fracMs - offset
                    timed.add(LyricLine(ms.coerceAtLeast(0), content))
                }
            } else if (!TAG.matches(line.trim())) {
                plain.add(LyricLine(-1, line.trim()))
            }
        }
        if (timed.size >= 2) return Lyrics(timed.sortedBy { it.timeMs }.filter { it.text.isNotBlank() }, true)
        val trimmed = plain.dropWhile { it.text.isBlank() }.dropLastWhile { it.text.isBlank() }
        return if (trimmed.isEmpty()) null else Lyrics(trimmed, false)
    }

    // ------------------------------------------------------------------ storage

    private fun dir(ctx: Context) = File(ctx.filesDir, "lyrics").apply { mkdirs() }

    /** Copies a user-picked .lrc / .txt into app storage as the lyrics of [trackId]. */
    fun importFile(ctx: Context, trackId: Long, uri: Uri): Boolean = try {
        val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        if (text == null) false else { File(dir(ctx), "$trackId.lrc").writeText(text); true }
    } catch (e: Exception) { false }

    suspend fun load(ctx: Context, t: Track, embedded: String?): Lyrics? = withContext(Dispatchers.IO) {
        val own = File(dir(ctx), "${t.id}.lrc")
        if (own.exists()) parse(own.readText())?.let { return@withContext it }
        treeLyrics(ctx, t)?.let { parse(it) }?.let { return@withContext it }
        embedded?.let { parse(it) }
    }

    // ------------------------------------------------------------------ lyrics folder (SAF tree)

    @Volatile private var indexKey = ""
    @Volatile private var index: Map<String, Uri> = emptyMap()

    fun invalidate() { indexKey = "" }

    private fun treeLyrics(ctx: Context, t: Track): String? {
        val treeStr = Prefs(ctx).lyricsTree
        if (treeStr.isEmpty()) return null
        val tree = Uri.parse(treeStr)
        if (indexKey != treeStr) {
            val out = HashMap<String, Uri>()
            try { walk(ctx, tree, DocumentsContract.getTreeDocumentId(tree), 0, out) } catch (_: Exception) {}
            index = out
            indexKey = treeStr
        }
        val base = t.fileName.substringBeforeLast('.').lowercase()
        val alt = "${t.artist} - ${t.title}".lowercase()
        val uri = index[base] ?: index[alt] ?: return null
        return try {
            ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (e: Exception) { null }
    }

    private fun walk(ctx: Context, tree: Uri, docId: String, depth: Int, out: MutableMap<String, Uri>) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val proj = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        ctx.contentResolver.query(children, proj, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val name = c.getString(1) ?: continue
                val mime = c.getString(2)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (depth < 4) walk(ctx, tree, id, depth + 1, out)
                } else if (name.endsWith(".lrc", ignoreCase = true)) {
                    out[name.substringBeforeLast('.').lowercase()] = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                }
            }
        }
    }
}
