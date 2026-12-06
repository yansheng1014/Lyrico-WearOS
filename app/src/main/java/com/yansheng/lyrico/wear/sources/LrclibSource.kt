package com.yansheng.lyrico.wear.sources

import com.yansheng.lyrico.wear.core.LrcProcessor
import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToLong

class LrclibSource(
    private val http: HttpClientAdapter
) : MusicSource {

    override val id: SourceId = SourceId.LRCLIB

    companion object {
        private val HEADERS = mapOf(
            "Accept" to "application/json",
            "User-Agent" to "Lyrico-WearOS/1.0.0"
        )
        private val ID_RE = Regex("^[1-9][0-9]{0,14}$")

        fun parseSearchJson(body: String): List<SongCandidate> {
            val items = try { JSONArray(body) } catch (_: Throwable) { return emptyList() }
            val out = mutableListOf<SongCandidate>()
            val count = minOf(items.length(), 10)
            for (i in 0 until count) {
                val item = items.optJSONObject(i) ?: continue
                val rawId = item.optString("id", "").trim()
                if (!ID_RE.matches(rawId)) continue
                if (item.optBoolean("instrumental", false)) continue
                val synced = item.optString("syncedLyrics", "").takeIf { it != "null" }.orEmpty()
                val plain = item.optString("plainLyrics", "").takeIf { it != "null" }.orEmpty()
                val inlineLrc = synced.ifBlank { plain }
                val durSec = item.optDouble("duration", 0.0)

                out.add(
                    SongCandidate(
                        id = "lrc:$rawId",
                        rawId = rawId,
                        source = SourceId.LRCLIB,
                        title = item.optString("trackName", "").ifEmpty { item.optString("name", "未知曲目") }.take(80),
                        artist = item.optString("artistName", "").take(160),
                        album = item.optString("albumName", "").take(80),
                        date = item.optString("releaseDate", "").take(20),
                        durationMs = if (durSec > 0.0) (durSec * 1000.0).roundToLong() else 0L,
                        meta = if (inlineLrc.isNotBlank()) mapOf("inlineLrc" to inlineLrc) else emptyMap()
                    )
                )
            }
            return out
        }

        fun parseLyricJson(body: String, langMode: LangMode): String? {
            val root = try { JSONObject(body) } catch (_: Throwable) { return null }
            if (root.optBoolean("instrumental", false)) return null
            val synced = root.optString("syncedLyrics", "").takeIf { it != "null" }.orEmpty()
            val plain = root.optString("plainLyrics", "").takeIf { it != "null" }.orEmpty()
            return LrcProcessor.composeLyrics(synced.ifBlank { plain }, null, null, langMode)
        }
    }

    override suspend fun search(keyword: String, limit: Int, offset: Int): List<SongCandidate> {
        val url = "https://lrclib.net/api/search?q=${urlEncode(keyword)}"
        val resp = http.get(url, HEADERS, timeoutMs = 4_500L)
        if (resp.statusCode != 200) return emptyList()
        return parseSearchJson(resp.body)
    }

    override suspend fun fetchLyrics(candidate: SongCandidate, langMode: LangMode, wordSync: Boolean): String? {
        val inline = candidate.meta["inlineLrc"]
        if (!inline.isNullOrBlank()) {
            return LrcProcessor.composeLyrics(inline, null, null, langMode)
        }
        val rawId = candidate.rawId.removePrefix("lrc:")
        if (!ID_RE.matches(rawId)) return null
        val resp = http.get("https://lrclib.net/api/get/${urlEncode(rawId)}", HEADERS, timeoutMs = 4_500L)
        if (resp.statusCode != 200) return null
        return parseLyricJson(resp.body, langMode)
    }
}
