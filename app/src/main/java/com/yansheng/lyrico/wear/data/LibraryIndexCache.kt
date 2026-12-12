package com.yansheng.lyrico.wear.data

import com.yansheng.lyrico.wear.audio.AudioTagRepository
import com.yansheng.lyrico.wear.model.LocalTrack
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CachedTrackEntry(
    val track: LocalTrack,
    val fileMtime: Long,
    val fileSize: Long,
    val lrcMtime: Long
)

/**
 * Lightweight incremental JSON index cache for scanned audio files.
 * Avoids re-parsing unchanged files with JAudioTagger on subsequent manual scans,
 * and allows instant UI hydration on launch without touching the filesystem.
 */
class LibraryIndexCache(private val cacheFile: File) {

    fun loadMap(): Map<String, CachedTrackEntry> {
        if (!cacheFile.isFile || cacheFile.length() <= 2L) return emptyMap()
        return try {
            val arr = JSONArray(cacheFile.readText(Charsets.UTF_8))
            val out = LinkedHashMap<String, CachedTrackEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val path = o.optString("filePath")
                if (path.isBlank()) continue
                val track = LocalTrack(
                    filePath = path,
                    fileName = o.optString("fileName"),
                    title = o.optString("title"),
                    artist = o.optString("artist"),
                    album = o.optString("album"),
                    durationMs = o.optLong("durationMs", 0L),
                    hasEmbeddedCover = o.optBoolean("hasEmbeddedCover", false),
                    hasEmbeddedLyrics = o.optBoolean("hasEmbeddedLyrics", false),
                    hasSidecarLrc = o.optBoolean("hasSidecarLrc", false),
                    isUnknownArtist = o.optBoolean("isUnknownArtist", true),
                    format = o.optString("format"),
                    bitrateKbps = o.optInt("bitrateKbps", 0),
                    isVbr = o.optBoolean("isVbr", false),
                    sampleRateHz = o.optInt("sampleRateHz", 0),
                    bitsPerSample = o.optInt("bitsPerSample", 0),
                    channels = o.optString("channels"),
                    fileSizeBytes = o.optLong("fileSizeBytes", 0L)
                )
                out[path] = CachedTrackEntry(
                    track = track,
                    fileMtime = o.optLong("fileMtime", 0L),
                    fileSize = o.optLong("fileSize", 0L),
                    lrcMtime = o.optLong("lrcMtime", 0L)
                )
            }
            out
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    fun loadTracks(): List<LocalTrack> {
        return loadMap().values
            .map { it.track }
            .sortedWith(
                compareByDescending<LocalTrack> { it.needsEnrichment }
                    .thenBy { it.title.lowercase() }
            )
    }

    fun saveEntries(entries: Collection<CachedTrackEntry>) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val arr = JSONArray()
            for (e in entries) {
                val t = e.track
                arr.put(
                    JSONObject().apply {
                        put("filePath", t.filePath)
                        put("fileName", t.fileName)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("album", t.album)
                        put("durationMs", t.durationMs)
                        put("hasEmbeddedCover", t.hasEmbeddedCover)
                        put("hasEmbeddedLyrics", t.hasEmbeddedLyrics)
                        put("hasSidecarLrc", t.hasSidecarLrc)
                        put("isUnknownArtist", t.isUnknownArtist)
                        put("format", t.format)
                        put("bitrateKbps", t.bitrateKbps)
                        put("isVbr", t.isVbr)
                        put("sampleRateHz", t.sampleRateHz)
                        put("bitsPerSample", t.bitsPerSample)
                        put("channels", t.channels)
                        put("fileSizeBytes", t.fileSizeBytes)
                        put("fileMtime", e.fileMtime)
                        put("fileSize", e.fileSize)
                        put("lrcMtime", e.lrcMtime)
                    }
                )
            }
            val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(cacheFile)) {
                cacheFile.writeText(arr.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    fun upsertTrack(track: LocalTrack) {
        val map = loadMap().toMutableMap()
        val f = File(track.filePath)
        val lrc = AudioTagRepository.sidecarLrcFile(f)
        map[track.filePath] = CachedTrackEntry(
            track = track,
            fileMtime = f.lastModified(),
            fileSize = f.length(),
            lrcMtime = if (lrc.isFile) lrc.lastModified() else 0L
        )
        saveEntries(map.values)
    }
}
