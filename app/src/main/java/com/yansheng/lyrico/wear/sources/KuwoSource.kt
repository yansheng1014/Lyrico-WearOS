package com.yansheng.lyrico.wear.sources

import com.yansheng.lyrico.wear.core.LrcProcessor
import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToLong

class KuwoSource(
    private val http: HttpClientAdapter
) : MusicSource {

    override val id: SourceId = SourceId.KUWO

    companion object {
        private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36"
        private val SEARCH_HEADERS = mapOf("User-Agent" to UA)
        private val LYRIC_HEADERS = mapOf("Referer" to "https://kuwo.cn/", "User-Agent" to UA)
        private val RID_RE = Regex("^\\d{1,14}$")
        private val CJK_RE = Regex("[\\u4e00-\\u9fff]")
        private val FOREIGN_RE = Regex("[A-Za-z\\u3040-\\u30ff\\uac00-\\ud7af]")

        private fun extractField(objStr: String, field: String): String {
            val re = Regex("""['"]$field['"]\s*:\s*(['"])((?:\\.|(?!\1).)*)\1""")
            val m = re.find(objStr) ?: return ""
            val raw = m.groupValues[2]
                .replace("\\'", "'")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
            return LrcProcessor.decodeHtmlEntities(raw)
        }

        fun parseKuwoAbslist(rawBody: String): List<SongCandidate> {
            val listIdx = rawBody.indexOf("abslist")
            if (listIdx < 0) return emptyList()
            val arrStart = rawBody.indexOf('[', listIdx)
            if (arrStart < 0) return emptyList()

            val items = mutableListOf<String>()
            var depth = 0
            var inQuote = '\u0000'
            var escaped = false
            var objStart = -1

            for (i in (arrStart + 1) until rawBody.length) {
                val ch = rawBody[i]
                if (inQuote != '\u0000') {
                    if (escaped) {
                        escaped = false
                    } else if (ch == '\\') {
                        escaped = true
                    } else if (ch == inQuote) {
                        inQuote = '\u0000'
                    }
                    continue
                }
                if (ch == '\'' || ch == '"') {
                    inQuote = ch
                    continue
                }
                when (ch) {
                    '{' -> {
                        if (depth == 0) objStart = i
                        depth++
                    }
                    '}' -> {
                        depth--
                        if (depth == 0 && objStart >= 0) {
                            items.add(rawBody.substring(objStart, i + 1))
                            objStart = -1
                        }
                    }
                    ']' -> if (depth == 0) break
                }
            }

            val out = mutableListOf<SongCandidate>()
            for (chunk in items) {
                val rid = extractField(chunk, "MUSICRID").removePrefix("MUSIC_").trim()
                if (!RID_RE.matches(rid)) continue
                val title = extractField(chunk, "SONGNAME").ifEmpty { extractField(chunk, "NAME") }
                if (title.isEmpty()) continue
                val artist = extractField(chunk, "ARTIST").replace("&", " / ")
                val album = extractField(chunk, "ALBUM")
                val durSec = extractField(chunk, "DURATION").toDoubleOrNull() ?: 0.0
                val picShort = extractField(chunk, "web_albumpic_short")
                val artwork = when {
                    picShort.startsWith("http") -> picShort.replace(Regex("^http:"), "https:")
                    picShort.isNotEmpty() -> "https://img2.kuwo.cn/star/albumcover/$picShort"
                    else -> null
                }
                out.add(
                    SongCandidate(
                        id = "kw:$rid",
                        rawId = rid,
                        source = SourceId.KUWO,
                        title = title.take(80),
                        artist = artist.take(160),
                        album = album.take(80),
                        durationMs = if (durSec > 0.0) (durSec * 1000.0).roundToLong() else 0L,
                        artworkUrl = artwork
                    )
                )
            }
            return out
        }

        private val KANA_HANGUL_RE = Regex("[\\u3040-\\u30ff\\uac00-\\ud7af]")

        private fun isCjkOnly(s: String): Boolean {
            if (KANA_HANGUL_RE.containsMatchIn(s)) return false
            val cjk = CJK_RE.findAll(s).count()
            val foreign = FOREIGN_RE.findAll(s).count()
            return cjk >= 2 && cjk > foreign * 2
        }

        private fun isForeign(s: String): Boolean {
            if (KANA_HANGUL_RE.findAll(s).count() >= 2) return true
            val cjk = CJK_RE.findAll(s).count()
            val foreign = FOREIGN_RE.findAll(s).count()
            return foreign >= 3 && foreign > cjk * 2
        }

        fun parseLyricJson(body: String, langMode: LangMode): String? {
            val root = try { JSONObject(body) } catch (_: Throwable) { return null }
            val list = root.optJSONObject("data")?.optJSONArray("lrclist") ?: return null
            if (list.length() == 0) return null

            val items = mutableListOf<Pair<Long, String>>()
            for (i in 0 until list.length()) {
                val obj = list.optJSONObject(i) ?: continue
                val text = LrcProcessor.decodeHtmlEntities(obj.optString("lineLyric", "")).trim()
                val sec = obj.optString("time", "").toDoubleOrNull() ?: continue
                if (text.isEmpty() || sec < 0.0) continue
                items.add((sec * 1000.0).roundToLong() to text)
            }
            if (items.size < 2) return null

            // Detect Kuwo's shifted-bilingual pattern:
            //   [T0] Foreign original line 0
            //   [T1] Chinese translation 0   <-- erroneously stamped with T1 (next line's time)!
            //   [T1] Foreign original line 1
            var shiftedHits = 0
            for (i in 1 until (items.size - 1)) {
                if (abs(items[i].first - items[i + 1].first) <= 50L
                    && isCjkOnly(items[i].second)
                    && isForeign(items[i - 1].second)
                    && isForeign(items[i + 1].second)
                ) {
                    shiftedHits++
                }
            }

            if (shiftedHits >= 3) {
                val origLines = mutableListOf<String>()
                val transLines = mutableListOf<String>()
                for (i in items.indices) {
                    val cur = items[i]
                    val prev = if (i > 0) items[i - 1] else null
                    val next = if (i + 1 < items.size) items[i + 1] else null
                    val isShiftedTrans = prev != null && isCjkOnly(cur.second) && isForeign(prev.second) && (
                        (next != null && abs(cur.first - next.first) <= 50L && isForeign(next.second))
                            || (next == null && cur.first >= prev.first)
                    )
                    if (isShiftedTrans) {
                        transLines.add("[${LrcProcessor.formatLrcTime(prev!!.first)}]${cur.second}")
                    } else {
                        origLines.add("[${LrcProcessor.formatLrcTime(cur.first)}]${cur.second}")
                    }
                }
                return LrcProcessor.composeLyrics(
                    origLines.joinToString("\n"),
                    transLines.joinToString("\n"),
                    null,
                    langMode
                )
            }

            val lines = items.map { (ms, text) -> "[${LrcProcessor.formatLrcTime(ms)}]$text" }
            return LrcProcessor.composeLyrics(lines.joinToString("\n"), null, null, langMode)
        }
    }

    override suspend fun search(keyword: String, limit: Int, offset: Int): List<SongCandidate> {
        val pn = offset / maxOf(1, limit)
        val qs = listOf(
            "all=${urlEncode(keyword)}",
            "ft=music",
            "rformat=json",
            "encoding=utf8",
            "rn=$limit",
            "pn=$pn",
            "vipver=1"
        ).joinToString("&")
        val resp = http.get("https://search.kuwo.cn/r.s?$qs", SEARCH_HEADERS)
        if (resp.statusCode != 200) return emptyList()
        return parseKuwoAbslist(resp.body)
    }

    override suspend fun fetchLyrics(candidate: SongCandidate, langMode: LangMode, wordSync: Boolean): String? {
        val rid = candidate.rawId.removePrefix("kw:")
        if (!RID_RE.matches(rid)) return null
        val url = "https://kuwo.cn/openapi/v1/www/lyric/getlyric?musicId=${urlEncode(rid)}&httpsStatus=1"
        val resp = http.get(url, LYRIC_HEADERS)
        if (resp.statusCode != 200) return null
        return parseLyricJson(resp.body, langMode)
    }
}
