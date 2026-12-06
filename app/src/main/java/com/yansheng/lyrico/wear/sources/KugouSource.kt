package com.yansheng.lyrico.wear.sources

import com.yansheng.lyrico.wear.core.LrcProcessor
import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import org.json.JSONObject
import java.util.TreeMap

class KugouSource(
    private val http: HttpClientAdapter
) : MusicSource {

    override val id: SourceId = SourceId.KUGOU

    companion object {
        private const val SALT = "LnT6xpN3khm36zse0QzvmgTZ3waWdRSA"
        private const val UA = "Android14-1070-11070-201-0-SearchSong-wifi"
        private val HEADERS = mapOf("User-Agent" to UA)
        private val HASH_RE = Regex("^[A-Fa-f0-9]{16,64}$")
        private val KUGOU_HOST_RE = Regex("^https://(?:[a-z0-9-]+\\.)*kugou\\.com/")
        private val CACHED_MID by lazy { LrcProcessor.md5Hex("lyrico-wearos-device") }

        fun signParams(customParams: Map<String, String>, isLyric: Boolean): Map<String, String> {
            val params = TreeMap<String, String>()
            if (isLyric) {
                params["appid"] = "3116"
                params["clientver"] = "11070"
            } else {
                params["userid"] = "0"
                params["appid"] = "3116"
                params["token"] = ""
                params["clienttime"] = (System.currentTimeMillis() / 1000L).toString()
                params["iscorrection"] = "1"
                params["uuid"] = "-"
                params["mid"] = CACHED_MID
                params["dfid"] = "-"
                params["clientver"] = "11070"
                params["platform"] = "AndroidFilter"
            }
            params.putAll(customParams)
            val sorted = params.entries.joinToString("") { (k, v) -> "$k=$v" }
            params["signature"] = LrcProcessor.md5Hex(SALT + sorted + SALT)
            return params
        }

        fun buildQuery(params: Map<String, String>): String =
            params.entries.sortedBy { it.key }.joinToString("&") { (k, v) -> "${urlEncode(k)}=${urlEncode(v)}" }

        fun kugouArtwork(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val url = raw.replace("{size}", "480").replace(Regex("^http:"), "https:")
            return if (KUGOU_HOST_RE.containsMatchIn(url)) url else null
        }

        fun parseSearchJson(body: String): List<SongCandidate> {
            val root = try { JSONObject(body) } catch (_: Throwable) { return emptyList() }
            if (root.optInt("error_code", 0) != 0) return emptyList()
            val list = root.optJSONObject("data")?.optJSONArray("lists") ?: return emptyList()

            val out = mutableListOf<SongCandidate>()
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val hash = item.optString("FileHash", "").trim()
                if (!HASH_RE.matches(hash)) continue

                val singersArr = item.optJSONArray("Singers")
                val singers = mutableListOf<String>()
                if (singersArr != null && singersArr.length() > 0) {
                    for (j in 0 until singersArr.length()) {
                        val sObj = singersArr.optJSONObject(j) ?: continue
                        val name = sObj.optString("name", "").ifEmpty { sObj.optString("Name", "") }.trim()
                        if (name.isNotEmpty()) singers.add(name)
                    }
                } else {
                    val singerName = item.optString("SingerName", "")
                    if (singerName.isNotBlank()) {
                        singers.addAll(singerName.split("、").map { it.trim() }.filter { it.isNotEmpty() })
                    }
                }

                out.add(
                    SongCandidate(
                        id = "kg:$hash",
                        rawId = hash,
                        source = SourceId.KUGOU,
                        title = item.optString("SongName", "未知曲目").take(80),
                        artist = singers.joinToString(" / ").take(160),
                        album = item.optString("AlbumName", "").take(80),
                        date = item.optString("PublishDate", "").take(20),
                        durationMs = item.optLong("Duration", 0L) * 1000L,
                        artworkUrl = kugouArtwork(item.optString("Image", "")),
                        meta = mapOf(
                            "hash" to hash,
                            "albumAudioId" to item.optString("ID", "")
                        )
                    )
                )
            }
            return out
        }

        fun parseLyricCandidate(body: String): Pair<String, String>? {
            val root = try { JSONObject(body) } catch (_: Throwable) { return null }
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val first = candidates.optJSONObject(0) ?: return null
            val id = first.optString("id", "").trim()
            val accessKey = first.optString("accesskey", "").trim()
            if (id.isEmpty() || accessKey.isEmpty()) return null
            return id to accessKey
        }

        fun parseDownloadedLyric(body: String, isKrc: Boolean, langMode: LangMode): String? {
            val root = try { JSONObject(body) } catch (_: Throwable) { return null }
            val content = root.optString("content", "")
            if (content.isBlank()) return null
            return if (isKrc) {
                val krcText = LrcProcessor.decodeKugouKrc(content) ?: return null
                LrcProcessor.convertKrcToEnhancedLrc(krcText, langMode)
            } else {
                val decoded = LrcProcessor.base64DecodeUtf8(content)
                LrcProcessor.composeLyrics(decoded, null, null, langMode)
            }
        }
    }

    override suspend fun search(keyword: String, limit: Int, offset: Int): List<SongCandidate> {
        val page = (offset / maxOf(1, limit)) + 1
        val params = signParams(
            mapOf(
                "keyword" to keyword,
                "page" to page.toString(),
                "pagesize" to limit.toString()
            ),
            isLyric = false
        )
        val url = "https://complexsearch.kugou.com/v2/search/song?" + buildQuery(params)
        val resp = http.get(url, HEADERS)
        if (resp.statusCode != 200) return emptyList()
        return parseSearchJson(resp.body)
    }

    override suspend fun fetchLyrics(candidate: SongCandidate, langMode: LangMode, wordSync: Boolean): String? {
        val hash = (candidate.meta["hash"] ?: candidate.rawId).removePrefix("kg:")
        if (!HASH_RE.matches(hash)) return null

        val searchParams = signParams(
            mapOf(
                "album_audio_id" to (candidate.meta["albumAudioId"] ?: ""),
                "duration" to candidate.durationMs.toString(),
                "hash" to hash,
                "keyword" to listOf(candidate.artist, candidate.title).filter { it.isNotBlank() }.joinToString(" - "),
                "lrctxt" to "1",
                "man" to "no"
            ),
            isLyric = true
        )
        val searchUrl = "https://lyrics.kugou.com/v1/search?" + buildQuery(searchParams)
        val searchResp = http.get(searchUrl, HEADERS)
        if (searchResp.statusCode != 200) return null

        val (candId, accessKey) = parseLyricCandidate(searchResp.body) ?: return null

        // Try KRC first when wordSync is enabled; fall back to plain LRC on failure
        if (wordSync) {
            val krcParams = signParams(
                mapOf(
                    "accesskey" to accessKey,
                    "charset" to "utf8",
                    "client" to "mobi",
                    "fmt" to "krc",
                    "id" to candId,
                    "ver" to "1"
                ),
                isLyric = true
            )
            val krcResp = http.get("https://lyrics.kugou.com/download?" + buildQuery(krcParams), HEADERS)
            if (krcResp.statusCode == 200) {
                val enhanced = parseDownloadedLyric(krcResp.body, isKrc = true, langMode = langMode)
                if (enhanced != null) return enhanced
            }
        }

        val lrcParams = signParams(
            mapOf(
                "accesskey" to accessKey,
                "charset" to "utf8",
                "client" to "mobi",
                "fmt" to "lrc",
                "id" to candId,
                "ver" to "1"
            ),
            isLyric = true
        )
        val lrcResp = http.get("https://lyrics.kugou.com/download?" + buildQuery(lrcParams), HEADERS)
        if (lrcResp.statusCode != 200) return null
        return parseDownloadedLyric(lrcResp.body, isKrc = false, langMode = langMode)
    }
}
