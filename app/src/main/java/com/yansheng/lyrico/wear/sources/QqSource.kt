package com.yansheng.lyrico.wear.sources

import com.yansheng.lyrico.wear.core.LrcProcessor
import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import org.json.JSONObject

class QqSource(
    private val http: HttpClientAdapter
) : MusicSource {

    override val id: SourceId = SourceId.QQ

    companion object {
        private val HEADERS = mapOf(
            "User-Agent" to "Mozilla/5.0",
            "Referer" to "https://y.qq.com/"
        )
        private val MID_RE = Regex("^[A-Za-z0-9]{4,40}$")
        private val LRC_TIME_RE = Regex("\\[\\d{1,3}:\\d{2}")
        private val BASE64_LIKE_RE = Regex("^[A-Za-z0-9+/=\\r\\n]+$")

        fun qqArtwork(albumMid: String?): String? {
            val mid = albumMid?.trim().orEmpty()
            if (!MID_RE.matches(mid)) return null
            return "https://y.gtimg.cn/music/photo_new/T002R500x500M000$mid.jpg"
        }

        fun maybeDecodeQqText(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            val trimmed = raw.trim()
            if (LRC_TIME_RE.containsMatchIn(trimmed) || trimmed.contains("\n")) {
                return trimmed
            }
            if (trimmed.length >= 16 && BASE64_LIKE_RE.matches(trimmed)) {
                val decoded = LrcProcessor.base64DecodeUtf8(trimmed)
                if (decoded.isNotEmpty() && (LRC_TIME_RE.containsMatchIn(decoded) || decoded.contains("\n"))) {
                    return decoded
                }
            }
            return trimmed
        }

        fun parseSearchJson(body: String): List<SongCandidate> {
            val root = try { JSONObject(body) } catch (_: Throwable) { return emptyList() }
            val list = root.optJSONObject("data")?.optJSONObject("song")?.optJSONArray("list")
                ?: root.optJSONObject("req_0")?.optJSONObject("data")?.optJSONObject("body")?.optJSONArray("item_song")
                ?: root.optJSONObject("req_0")?.optJSONObject("data")?.optJSONObject("body")?.optJSONObject("song")?.optJSONArray("list")
                ?: return emptyList()

            val out = mutableListOf<SongCandidate>()
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val songMid = item.optString("songmid", "").ifEmpty { item.optString("mid", "") }.trim()
                if (!MID_RE.matches(songMid)) continue

                val singersArr = item.optJSONArray("singer")
                val singers = mutableListOf<String>()
                if (singersArr != null) {
                    for (j in 0 until singersArr.length()) {
                        val name = singersArr.optJSONObject(j)?.optString("name", "")?.trim().orEmpty()
                        if (name.isNotEmpty()) singers.add(name)
                    }
                }
                val albumObj = item.optJSONObject("album")
                val albumName = item.optString("albumname", "").ifEmpty { albumObj?.optString("name", "").orEmpty() }
                val albumMid = item.optString("albummid", "").ifEmpty { albumObj?.optString("mid", "").orEmpty() }
                val title = item.optString("songname", "")
                    .ifEmpty { item.optString("title", "") }
                    .ifEmpty { item.optString("name", "未知曲目") }

                out.add(
                    SongCandidate(
                        id = "qq:$songMid",
                        rawId = songMid,
                        source = SourceId.QQ,
                        title = LrcProcessor.decodeHtmlEntities(title).take(80),
                        artist = LrcProcessor.decodeHtmlEntities(singers.joinToString(" / ")).take(160),
                        album = LrcProcessor.decodeHtmlEntities(albumName).take(80),
                        date = item.optString("time_public", "").take(20),
                        durationMs = item.optLong("interval", 0L) * 1000L,
                        artworkUrl = qqArtwork(albumMid)
                    )
                )
            }
            return out
        }

        fun parseLyricJson(body: String, langMode: LangMode): String? {
            val root = try { JSONObject(body) } catch (_: Throwable) { return null }
            if (root.has("retcode") && root.optInt("retcode", 0) != 0) return null
            val orig = maybeDecodeQqText(root.optString("lyric", ""))
            val trans = maybeDecodeQqText(root.optString("trans", ""))
            return LrcProcessor.composeLyrics(orig, trans, null, langMode)
        }
    }

    override suspend fun search(keyword: String, limit: Int, offset: Int): List<SongCandidate> {
        val pageNum = (offset / maxOf(1, limit)) + 1
        val url = "https://c.y.qq.com/soso/fcgi-bin/search_for_qq_cp?format=json&aggr=1&w=${urlEncode(keyword)}&n=$limit&p=$pageNum"
        val resp = http.get(url, HEADERS)
        if (resp.statusCode != 200) return emptyList()
        return parseSearchJson(resp.body)
    }

    override suspend fun fetchLyrics(candidate: SongCandidate, langMode: LangMode, wordSync: Boolean): String? {
        val songMid = candidate.rawId.removePrefix("qq:")
        if (!MID_RE.matches(songMid)) return null
        val url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=${urlEncode(songMid)}&format=json&nobase64=1&g_tk=5381"
        val resp = http.get(url, HEADERS)
        if (resp.statusCode != 200) return null
        return parseLyricJson(resp.body, langMode)
    }
}
