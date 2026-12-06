package com.yansheng.lyrico.wear.sources

import com.yansheng.lyrico.wear.core.LrcProcessor
import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class NeteaseSource(
    private val http: HttpClientAdapter
) : MusicSource {

    override val id: SourceId = SourceId.NETEASE

    companion object {
        private const val SEARCH_URL = "https://music.163.com/api/cloudsearch/pc"
        private const val LYRIC_URL = "https://music.163.com/api/song/lyric/v1"
        private val HEADERS = mapOf(
            "Referer" to "https://music.163.com/",
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 Chrome/91.0.4472.164 Safari/537.36"
        )
        private val ID_RE = Regex("^[1-9][0-9]{0,14}$")
        private val NETEASE_HOST_RE = Regex("^https://(?:[a-z0-9-]+\\.)*126\\.net/")

        fun neteaseArtwork(raw: String?, size: Int = 512): String? {
            if (raw.isNullOrBlank()) return null
            val url = raw.replace(Regex("^http:"), "https:")
            return if (NETEASE_HOST_RE.containsMatchIn(url)) {
                url.substringBefore("?") + "?param=${size}y${size}"
            } else null
        }

        private fun formatPublishDate(millis: Long): String {
            if (millis <= 0L) return ""
            return try {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                fmt.format(Date(millis))
            } catch (_: Throwable) {
                ""
            }
        }

        fun parseSearchJson(body: String): List<SongCandidate> {
            val root = try { JSONObject(body) } catch (_: Throwable) { return emptyList() }
            if (root.optInt("code", -1) != 200) return emptyList()
            val songs = root.optJSONObject("result")?.optJSONArray("songs") ?: return emptyList()
            val out = mutableListOf<SongCandidate>()
            for (i in 0 until songs.length()) {
                val song = songs.optJSONObject(i) ?: continue
                val rawId = song.optString("id", "").trim()
                if (!ID_RE.matches(rawId)) continue

                val artistsArr = song.optJSONArray("ar") ?: song.optJSONArray("artists")
                val artists = mutableListOf<String>()
                if (artistsArr != null) {
                    for (j in 0 until artistsArr.length()) {
                        val name = artistsArr.optJSONObject(j)?.optString("name", "")?.trim().orEmpty()
                        if (name.isNotEmpty()) artists.add(name)
                    }
                }
                val albumObj = song.optJSONObject("al") ?: song.optJSONObject("album")
                val artwork = neteaseArtwork(albumObj?.optString("picUrl")?.ifEmpty { null } ?: song.optString("picUrl"))
                val publishTime = song.optLong("publishTime", 0L).takeIf { it > 0L }
                    ?: albumObj?.optLong("publishTime", 0L) ?: 0L
                val durationMs = song.optLong("dt", 0L).takeIf { it > 0L }
                    ?: song.optLong("duration", 0L)

                out.add(
                    SongCandidate(
                        id = "ne:$rawId",
                        rawId = rawId,
                        source = SourceId.NETEASE,
                        title = song.optString("name", "未知曲目").take(80),
                        artist = artists.joinToString(" / ").take(160),
                        album = albumObj?.optString("name", "").orEmpty().take(80),
                        date = formatPublishDate(publishTime),
                        durationMs = durationMs,
                        artworkUrl = artwork
                    )
                )
            }
            return out
        }

        fun parseLyricJson(body: String, langMode: LangMode, wordSync: Boolean): String? {
            val root = try { JSONObject(body) } catch (_: Throwable) { return null }
            if (root.optInt("code", -1) != 200) return null
            val lineLrc = LrcProcessor.composeLyrics(
                root.optJSONObject("lrc")?.optString("lyric"),
                root.optJSONObject("tlyric")?.optString("lyric"),
                root.optJSONObject("romalrc")?.optString("lyric"),
                langMode
            )
            if (wordSync) {
                val yrcRaw = root.optJSONObject("yrc")?.optString("lyric")
                if (!yrcRaw.isNullOrBlank()) {
                    val enhancedBase = LrcProcessor.convertYrcToEnhancedLrc(yrcRaw)
                    if (enhancedBase != null) {
                        val trans = root.optJSONObject("ytlrc")?.optString("lyric").takeIf { !it.isNullOrBlank() }
                            ?: root.optJSONObject("tlyric")?.optString("lyric")
                        val roma = root.optJSONObject("yromalrc")?.optString("lyric").takeIf { !it.isNullOrBlank() }
                            ?: root.optJSONObject("romalrc")?.optString("lyric")
                        val enhancedFull = LrcProcessor.composeLyrics(enhancedBase, trans, roma, langMode)
                        if (enhancedFull != null) return enhancedFull
                    }
                }
            }
            return lineLrc ?: LrcProcessor.cleanLrcText(root.optJSONObject("lrc")?.optString("lyric")).ifEmpty { null }
        }
    }

    override suspend fun search(keyword: String, limit: Int, offset: Int): List<SongCandidate> {
        val resp = http.postForm(
            url = SEARCH_URL,
            form = mapOf(
                "s" to keyword,
                "type" to "1",
                "limit" to limit.toString(),
                "offset" to offset.toString()
            ),
            headers = HEADERS
        )
        if (resp.statusCode != 200) return emptyList()
        return parseSearchJson(resp.body)
    }

    override suspend fun fetchLyrics(candidate: SongCandidate, langMode: LangMode, wordSync: Boolean): String? {
        val rawId = candidate.rawId.removePrefix("ne:")
        if (!ID_RE.matches(rawId)) return null
        val resp = http.postForm(
            url = LYRIC_URL,
            form = mapOf(
                "id" to rawId,
                "lv" to "-1",
                "tv" to "-1",
                "rv" to "-1",
                "yv" to "-1",
                "ytv" to "-1",
                "yrv" to "-1",
                "cp" to "false"
            ),
            headers = HEADERS
        )
        if (resp.statusCode != 200) return null
        return parseLyricJson(resp.body, langMode, wordSync)
    }
}
