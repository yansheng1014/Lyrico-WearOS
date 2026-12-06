package com.yansheng.lyrico.wear.core

import com.yansheng.lyrico.wear.model.LangMode
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.Inflater
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

object LrcProcessor {

    private val KUGOU_KRC_KEY = intArrayOf(
        64, 71, 97, 119, 94, 50, 116, 71,
        81, 54, 49, 45, 206, 210, 110, 105
    )

    private val RICH_JSON_LINE_RE = Regex("^\\s*\\{\"t\"\\s*:")
    private val LRC_TAG_EXACT_RE = Regex("^\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]$")
    private val LRC_TAG_GLOBAL_RE = Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?\\]")
    private val LRC_LINE_WITH_TAGS_RE = Regex("^((?:\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?\\]\\s*)+)(.*)$")
    private val META_TAG_LINE_RE = Regex("^\\[[a-z]{2,6}:[^\\]]*\\]$", RegexOption.IGNORE_CASE)
    private val WORD_SYNC_TAG_RE = Regex("<\\d{1,3}:\\d{2}[.:]\\d{2,3}>")
    private val HAS_TIMESTAMP_CONTENT_RE = Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?\\].+")
    private val YRC_LINE_RE = Regex("^\\[(\\d+),(\\d+)\\](.*)$")
    private val YRC_TOKEN_RE = Regex("\\((\\d+),(\\d+),\\d+\\)([^(]*)")
    private val KRC_LANG_RE = Regex("^\\[language:([^\\]]+)\\]", RegexOption.MULTILINE)
    private val KRC_TOKEN_RE = Regex("<(\\d+),(\\d+),\\d+>([^<]*)")

    fun md5Hex(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format("%02x", b.toInt() and 0xff))
        }
        return sb.toString()
    }

    fun base64DecodeBytes(input: String?): ByteArray {
        if (input.isNullOrBlank()) return ByteArray(0)
        val clean = input.replace(Regex("[^A-Za-z0-9+/=]"), "")
        if (clean.isEmpty()) return ByteArray(0)
        return try {
            Base64.getDecoder().decode(clean)
        } catch (_: Throwable) {
            ByteArray(0)
        }
    }

    fun base64DecodeUtf8(input: String?): String {
        val bytes = base64DecodeBytes(input)
        if (bytes.isEmpty()) return ""
        val text = String(bytes, Charsets.UTF_8)
        return if (text.isNotEmpty() && text[0] == '\uFEFF') text.substring(1) else text
    }

    /**
     * Decode Kugou KRC payload: Base64 -> check "krc1" header -> 16-byte XOR -> zlib Inflater -> UTF-8 text.
     */
    fun decodeKugouKrc(base64Content: String?): String? {
        val raw = base64DecodeBytes(base64Content)
        if (raw.size < 10) return null
        if (raw[0].toInt() != 0x6b || raw[1].toInt() != 0x72 || raw[2].toInt() != 0x63 || raw[3].toInt() != 0x31) {
            return null
        }
        val xored = ByteArray(raw.size - 4)
        for (i in xored.indices) {
            xored[i] = ((raw[i + 4].toInt() and 0xff) xor KUGOU_KRC_KEY[i and 15]).toByte()
        }
        val inflated = inflateZlib(xored) ?: return null
        if (inflated.isEmpty()) return null
        var text = String(inflated, Charsets.UTF_8)
        if (text.isNotEmpty() && text[0] == '\uFEFF') text = text.substring(1)
        return text
    }

    fun inflateZlib(src: ByteArray): ByteArray? {
        if (src.size < 6) return null
        val inflater = Inflater()
        return try {
            inflater.setInput(src)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            val maxOut = 4 * 1024 * 1024
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count > 0) {
                    total += count
                    if (total > maxOut) return null
                    out.write(buf, 0, count)
                } else {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
            }
            out.toByteArray()
        } catch (_: Throwable) {
            null
        } finally {
            inflater.end()
        }
    }

    fun decodeHtmlEntities(text: String?): String {
        if (text.isNullOrEmpty()) return ""
        return text
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&#x27;", "'", ignoreCase = true)
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
    }

    fun formatLrcTime(ms: Long): String {
        val safe = max(0L, ms)
        val totalCs = safe / 10L
        val cs = totalCs % 100L
        val totalSec = totalCs / 100L
        val sec = totalSec % 60L
        val min = totalSec / 60L
        val mm = if (min < 10) "0$min" else min.toString()
        val ss = if (sec < 10) "0$sec" else sec.toString()
        val xx = if (cs < 10) "0$cs" else cs.toString()
        return "$mm:$ss.$xx"
    }

    fun cleanLrcText(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        var text = decodeHtmlEntities(raw).replace("\r\n", "\n").replace("\r", "\n")
        if (text.isNotEmpty() && text[0] == '\uFEFF') {
            text = text.substring(1)
        }
        return text
            .split("\n")
            .filterNot { RICH_JSON_LINE_RE.containsMatchIn(it) }
            .joinToString("\n")
            .trim()
    }

    fun parseLrcTagMs(tag: String): Long? {
        val match = LRC_TAG_EXACT_RE.matchEntire(tag) ?: return null
        val min = match.groupValues[1].toLongOrNull() ?: return null
        val sec = match.groupValues[2].toLongOrNull() ?: return null
        val frac = match.groupValues[3]
        val ms = when (frac.length) {
            1 -> (frac.toLongOrNull() ?: 0L) * 100L
            2 -> (frac.toLongOrNull() ?: 0L) * 10L
            3 -> frac.toLongOrNull() ?: 0L
            else -> 0L
        }
        return min * 60_000L + sec * 1_000L + ms
    }

    /**
     * Convert NetEase YRC ("[start,dur](wStart,wDur,0)word...") into Enhanced LRC
     * ("[mm:ss.xx]<mm:ss.xx>word<mm:ss.xx>").
     */
    fun convertYrcToEnhancedLrc(yrcRaw: String?): String? {
        val cleaned = cleanLrcText(yrcRaw)
        if (cleaned.isEmpty()) return null
        val out = mutableListOf<String>()
        for (rawLine in cleaned.split("\n")) {
            val line = rawLine.trim()
            val lm = YRC_LINE_RE.matchEntire(line) ?: continue
            val lineStart = lm.groupValues[1].toLongOrNull() ?: continue
            val lineDur = lm.groupValues[2].toLongOrNull() ?: continue
            val rest = lm.groupValues[3]
            if (rest.isEmpty()) continue

            val enhanced = StringBuilder()
            val plainText = StringBuilder()
            var lastEnd = lineStart
            var wordCount = 0

            for (m in YRC_TOKEN_RE.findAll(rest)) {
                val wStart = m.groupValues[1].toLongOrNull() ?: continue
                val wDur = m.groupValues[2].toLongOrNull() ?: 0L
                val text = m.groupValues[3]
                if (text.isEmpty()) continue
                enhanced.append('<').append(formatLrcTime(wStart)).append('>').append(text)
                plainText.append(text)
                lastEnd = max(lastEnd, wStart + wDur)
                wordCount++
            }

            if (wordCount == 0 || plainText.toString().trim().isEmpty()) continue
            val lineEnd = max(lastEnd, lineStart + lineDur)
            out.add("[${formatLrcTime(lineStart)}]$enhanced<${formatLrcTime(lineEnd)}>")
        }
        return if (out.size >= 2) out.joinToString("\n") else null
    }

    /**
     * Convert Kugou KRC ("[lineStart,lineDur]<wordOffset,wordDur,0>word...") + optional
     * "[language:<base64 json>]" bilingual/romanization track into Enhanced LRC.
     */
    fun convertKrcToEnhancedLrc(krcRaw: String?, langMode: LangMode = LangMode.BILINGUAL): String? {
        val cleaned = cleanLrcText(krcRaw)
        if (cleaned.isEmpty()) return null

        var transLines: List<String>? = null
        var romaLines: List<String>? = null
        val langMatch = KRC_LANG_RE.find(cleaned)
        if (langMatch != null) {
            try {
                val decoded = base64DecodeUtf8(langMatch.groupValues[1].trim())
                val langJson = JSONObject(decoded)
                val contents = langJson.optJSONArray("content")
                if (contents != null) {
                    for (i in 0 until contents.length()) {
                        val entry = contents.optJSONObject(i) ?: continue
                        val lyricContent = entry.optJSONArray("lyricContent") ?: continue
                        val parsed = List(lyricContent.length()) { idx ->
                            val parts = lyricContent.optJSONArray(idx)
                            if (parts != null) {
                                buildString {
                                    for (j in 0 until parts.length()) {
                                        append(parts.optString(j, ""))
                                    }
                                }.trim()
                            } else {
                                ""
                            }
                        }
                        val type = entry.optInt("type", -1)
                        if (type == 1 && transLines == null) {
                            transLines = parsed
                        } else if (type == 0 && romaLines == null) {
                            romaLines = parsed
                        }
                    }
                }
            } catch (_: Throwable) {
                // Ignore malformed language header
            }
        }

        val enhancedOut = mutableListOf<String>()
        val transOut = mutableListOf<String>()
        val romaOut = mutableListOf<String>()
        var lineIdx = 0

        for (rawLine in cleaned.split("\n")) {
            val line = rawLine.trim()
            val lm = YRC_LINE_RE.matchEntire(line) ?: continue
            val lineStart = lm.groupValues[1].toLongOrNull() ?: continue
            val lineDur = lm.groupValues[2].toLongOrNull() ?: continue
            val rest = lm.groupValues[3]
            val currentIdx = lineIdx++
            if (rest.isEmpty()) continue

            val enhanced = StringBuilder()
            val plainText = StringBuilder()
            var lastEnd = lineStart
            var wordCount = 0

            for (m in KRC_TOKEN_RE.findAll(rest)) {
                val wOffset = m.groupValues[1].toLongOrNull() ?: continue
                val wDur = m.groupValues[2].toLongOrNull() ?: 0L
                val text = m.groupValues[3]
                if (text.isEmpty()) continue
                val wStart = lineStart + wOffset
                enhanced.append('<').append(formatLrcTime(wStart)).append('>').append(text)
                plainText.append(text)
                lastEnd = max(lastEnd, wStart + wDur)
                wordCount++
            }

            if (wordCount == 0 || plainText.toString().trim().isEmpty()) continue
            val tag = "[${formatLrcTime(lineStart)}]"
            val lineEnd = max(lastEnd, lineStart + lineDur)
            enhancedOut.add("$tag$enhanced<${formatLrcTime(lineEnd)}>")

            if (transLines != null && currentIdx < transLines.size) {
                val t = transLines[currentIdx]
                if (t.isNotEmpty() && t != "//" && t != "/") {
                    transOut.add("$tag$t")
                }
            }
            if (romaLines != null && currentIdx < romaLines.size) {
                val r = romaLines[currentIdx]
                if (r.isNotEmpty() && r != "//" && r != "/") {
                    romaOut.add("$tag$r")
                }
            }
        }

        if (enhancedOut.size < 2) return null

        val parts = mutableListOf(enhancedOut.joinToString("\n"))
        if ((langMode == LangMode.BILINGUAL || langMode == LangMode.TRILINGUAL) && transOut.isNotEmpty()) {
            parts.add(transOut.joinToString("\n"))
        }
        if (langMode == LangMode.TRILINGUAL && romaOut.isNotEmpty()) {
            parts.add(romaOut.joinToString("\n"))
        }
        return parts.joinToString("\n")
    }

    fun hasWordSyncTags(lrc: String?): Boolean {
        return !lrc.isNullOrEmpty() && WORD_SYNC_TAG_RE.containsMatchIn(lrc)
    }

    fun alignTranslationTimestamps(lrc: String, translated: String): String {
        val lrcTags = mutableListOf<Pair<Long, String>>()
        for (rawLine in lrc.split(Regex("\\r?\\n"))) {
            val line = rawLine.trim()
            val m = LRC_LINE_WITH_TAGS_RE.matchEntire(line) ?: continue
            if (m.groupValues[2].trim().isEmpty()) continue
            for (tagMatch in LRC_TAG_GLOBAL_RE.findAll(m.groupValues[1])) {
                val tag = tagMatch.value
                val ms = parseLrcTagMs(tag)
                if (ms != null) lrcTags.add(ms to tag)
            }
        }
        if (lrcTags.isEmpty()) return translated
        val exactSet = lrcTags.map { it.first }.toHashSet()

        return translated.split(Regex("\\r?\\n")).mapNotNull { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || META_TAG_LINE_RE.matches(line)) return@mapNotNull null
            val m = LRC_LINE_WITH_TAGS_RE.matchEntire(line) ?: return@mapNotNull null
            val body = m.groupValues[2].trim()
            if (body.isEmpty() || body == "//" || body == "/") return@mapNotNull null

            val tags = LRC_TAG_GLOBAL_RE.findAll(m.groupValues[1]).map { tagMatch ->
                val tag = tagMatch.value
                val ms = parseLrcTagMs(tag)
                if (ms == null || ms in exactSet) {
                    tag
                } else {
                    var best: String? = null
                    var bestDiff = 201L
                    for ((candMs, candTag) in lrcTags) {
                        val diff = abs(candMs - ms)
                        if (diff < bestDiff) {
                            bestDiff = diff
                            best = candTag
                        }
                    }
                    best ?: tag
                }
            }.joinToString("")
            tags + body
        }.joinToString("\n")
    }

    fun hasTimestampedContent(lrc: String): Boolean {
        return HAS_TIMESTAMP_CONTENT_RE.containsMatchIn(lrc)
    }

    fun composeLyrics(
        originalRaw: String?,
        translatedRaw: String? = null,
        romanizedRaw: String? = null,
        langMode: LangMode = LangMode.BILINGUAL
    ): String? {
        val original = cleanLrcText(originalRaw)
        if (original.isEmpty()) return null
        if (!hasTimestampedContent(original)) {
            val lines = original.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size < 2) return null
        }

        val parts = mutableListOf(original)
        val translated = cleanLrcText(translatedRaw)
        val romanized = cleanLrcText(romanizedRaw)

        if (langMode == LangMode.BILINGUAL || langMode == LangMode.TRILINGUAL) {
            if (translated.isNotEmpty() && hasTimestampedContent(translated)) {
                val aligned = alignTranslationTimestamps(original, translated)
                if (aligned.isNotEmpty()) parts.add(aligned)
            }
        }
        if (langMode == LangMode.TRILINGUAL) {
            if (romanized.isNotEmpty() && hasTimestampedContent(romanized)) {
                val aligned = alignTranslationTimestamps(original, romanized)
                if (aligned.isNotEmpty()) parts.add(aligned)
            }
        }
        return parts.joinToString("\n").trim().ifEmpty { null }
    }

    fun lyricsPreviewLines(lrc: String?, maxLines: Int = 18): List<String> {
        val clean = cleanLrcText(lrc)
        if (clean.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        for (raw in clean.split("\n")) {
            val stripped = raw
                .replace(Regex("^\\s*(?:\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?\\]\\s*)+"), "")
                .replace(WORD_SYNC_TAG_RE, "")
                .replace(META_TAG_LINE_RE, "")
                .trim()
            if (stripped.isEmpty() || stripped == "//") continue
            lines.add(stripped.take(80))
            if (lines.size >= maxLines) break
        }
        return lines
    }
}
