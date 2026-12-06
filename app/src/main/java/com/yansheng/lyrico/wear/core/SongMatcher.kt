package com.yansheng.lyrico.wear.core

import com.yansheng.lyrico.wear.model.SongCandidate
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class MatchQueryVariant(
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
    val album: String = ""
)

data class ParsedMatchQuery(
    val rawTitle: String,
    val cleanArtist: String,
    val durationMs: Long,
    val album: String,
    val searchKeyword: String,
    val variants: List<MatchQueryVariant>
)

data class CandidateEntry(
    val candidate: SongCandidate,
    val sourceBonus: Int = 0
)

object SongMatcher {

    private val WHITESPACE_RE = Regex("\\s+")
    private val COMPACT_STRIP_RE = Regex("[\\s·•・\\-_/.,!?'\"()（）【】\\[\\]《》<>:：;；]+")
    private val UNKNOWN_ARTIST_RE = Regex(
        "^(?:<unknown>|unknown(?:\\s+artist)?|various(?:\\s+artists)?|v\\.?a\\.?|未知歌手|未知艺术家|未知|群星|无|none|null)$",
        RegexOption.IGNORE_CASE
    )
    private val AUDIO_EXT_RE = Regex(
        "\\.(?:mp3|flac|m4a|aac|wav|ogg|opus|wma|ape|alac|ncm|qmc0|qmcflac)$",
        RegexOption.IGNORE_CASE
    )
    private val LEADING_TRACK_NO_RE = Regex("^\\d{1,3}\\s*[.、)\\]]\\s*")
    private val DASH_SPLIT_1 = Regex("^(.+?)\\s*(?:\\s[-–—－]\\s|[–—－]|_)\\s*(.+)$")
    private val DASH_SPLIT_2 = Regex("^([^-\\s][^ -]{0,20})-([^-\\s].+)$")

    private val QUALIFIER_PATTERNS: List<Pair<String, Regex>> = listOf(
        "instrumental" to Regex("\\b(instrumental|inst\\.?|off vocal|karaoke|minus one)\\b|伴奏|纯音乐|消音", RegexOption.IGNORE_CASE),
        "live" to Regex("\\blive\\b|现场|演唱会|concert", RegexOption.IGNORE_CASE),
        "remix" to Regex("\\b(remix|dj|mix|mashup|edit|bootleg)\\b|电音|串烧", RegexOption.IGNORE_CASE),
        "acoustic" to Regex("\\b(acoustic|unplugged|piano ver|guitar ver)\\b|木吉他|钢琴版|不插电", RegexOption.IGNORE_CASE),
        "cover" to Regex("\\bcover\\b|翻唱", RegexOption.IGNORE_CASE),
        "sped" to Regex("\\b(sped up|nightcore|slowed|reverb)\\b|加速|降调", RegexOption.IGNORE_CASE)
    )

    private val STRIP_BRACKETS_RE = Regex(
        "\\s*[(\\[（【][^)\\]）】]*(?:feat\\.?|ft\\.?|live|remix|dj|ver\\.?|version|remaster|single|edit|inst|explicit|clean|original|deluxe|bonus|extended|radio|ost|from\\b|伴奏|现场|翻唱|电视剧|电影|主题曲|片尾曲|插曲|prod\\.?)[^)\\]）】]*[)\\]）】]",
        RegexOption.IGNORE_CASE
    )
    private val STRIP_DASH_QUAL_RE = Regex(
        "\\s*[-–—]\\s*(?:live|remix|remastered|instrumental|acoustic|single|radio edit|explicit|clean|from\\b|伴奏|现场).*$",
        RegexOption.IGNORE_CASE
    )
    private val STRIP_FEAT_RE = Regex("\\s+(?:feat\\.?|ft\\.?)\\s+.+$", RegexOption.IGNORE_CASE)
    private val ARTIST_FEAT_SEP_RE = Regex("\\b(?:feat\\.?|ft\\.?|featuring|with|x|vs\\.?)\\b", RegexOption.IGNORE_CASE)
    private val ARTIST_SPLIT_RE = Regex("[/、,&+;|×]+")
    private val TOKEN_SPLIT_RE = Regex("[\\s\\-_/.,!?'\"()（）【】\\[\\]]+")

    fun normalizeKey(value: String?): String {
        if (value.isNullOrEmpty()) return ""
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
            .trim()
            .lowercase()
            .replace(WHITESPACE_RE, " ")
    }

    fun compactKey(value: String?): String {
        return normalizeKey(value).replace(COMPACT_STRIP_RE, "")
    }

    fun isUnknownArtist(artist: String?): Boolean {
        val s = normalizeKey(artist)
        return s.isEmpty() || UNKNOWN_ARTIST_RE.matches(s)
    }

    fun cleanRawTitle(title: String?): String {
        if (title.isNullOrEmpty()) return ""
        var s = Normalizer.normalize(title, Normalizer.Form.NFKC).trim()
        s = s.replace(AUDIO_EXT_RE, "")
        s = s.replace(LEADING_TRACK_NO_RE, "")
        return s.trim()
    }

    /**
     * Normalize incoming query and expand filename-style titles like
     * "许嵩 - 天龙八部之宿敌" (with artist="未知歌手") into clean search keyword
     * plus bidirectional candidate scoring variants.
     */
    fun parseMatchQuery(
        title: String?,
        artist: String? = null,
        durationMs: Long = 0L,
        album: String? = null
    ): ParsedMatchQuery {
        val rawTitle = cleanRawTitle(title)
        val rawArtist = Normalizer.normalize(artist ?: "", Normalizer.Form.NFKC).trim()
        val cleanArtist = if (isUnknownArtist(rawArtist)) "" else rawArtist
        val cleanAlbum = (album ?: "").trim()

        val variants = mutableListOf(
            MatchQueryVariant(rawTitle, cleanArtist, durationMs, cleanAlbum)
        )
        var searchKeyword = listOf(rawTitle, cleanArtist).filter { it.isNotEmpty() }.joinToString(" ").trim()

        if (cleanArtist.isEmpty() && rawTitle.isNotEmpty()) {
            val dashMatch = DASH_SPLIT_1.matchEntire(rawTitle) ?: DASH_SPLIT_2.matchEntire(rawTitle)
            if (dashMatch != null) {
                val left = dashMatch.groupValues[1].trim()
                val right = dashMatch.groupValues[2].trim()
                if (left.isNotEmpty() && right.isNotEmpty()) {
                    // Common Chinese local filename format: "歌手 - 歌名"
                    variants.add(MatchQueryVariant(title = right, artist = left, durationMs = durationMs, album = cleanAlbum))
                    // Alternative format: "歌名 - 歌手"
                    variants.add(MatchQueryVariant(title = left, artist = right, durationMs = durationMs, album = cleanAlbum))
                    searchKeyword = "$left $right"
                }
            }
        }

        return ParsedMatchQuery(
            rawTitle = rawTitle,
            cleanArtist = cleanArtist,
            durationMs = durationMs,
            album = cleanAlbum,
            searchKeyword = searchKeyword,
            variants = variants
        )
    }

    fun extractQualifiers(text: String?): Set<String> {
        val s = normalizeKey(text)
        val found = mutableSetOf<String>()
        for ((tag, re) in QUALIFIER_PATTERNS) {
            if (re.containsMatchIn(s)) found.add(tag)
        }
        return found
    }

    fun stripTitleBrackets(title: String?): String {
        var s = normalizeKey(title).replace(Regex("[’‘`´]"), "'")
        s = s.replace(STRIP_BRACKETS_RE, " ")
        s = s.replace(STRIP_DASH_QUAL_RE, " ")
        s = s.replace(STRIP_FEAT_RE, " ")
        return s.replace(WHITESPACE_RE, " ").trim()
    }

    fun splitArtists(artistStr: String?): List<String> {
        if (isUnknownArtist(artistStr)) return emptyList()
        val raw = normalizeKey(artistStr)
        return raw
            .replace(ARTIST_FEAT_SEP_RE, "/")
            .split(ARTIST_SPLIT_RE)
            .map { compactKey(it) }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun tokenOverlapRatio(a: String?, b: String?): Double {
        val ta = normalizeKey(a).split(TOKEN_SPLIT_RE).filter { it.isNotEmpty() }.toSet()
        val tb = normalizeKey(b).split(TOKEN_SPLIT_RE).filter { it.isNotEmpty() }.toSet()
        if (ta.isEmpty() || tb.isEmpty()) return 0.0
        val hit = ta.count { it in tb }
        return (2.0 * hit) / (ta.size + tb.size)
    }

    fun scoreSingleVariant(query: MatchQueryVariant, candidate: SongCandidate, sourceBonus: Int = 0): Int {
        val qTitleFull = normalizeKey(query.title)
        val cTitleFull = normalizeKey(candidate.title)
        if (qTitleFull.isEmpty() || cTitleFull.isEmpty()) return -100

        val qBase = stripTitleBrackets(qTitleFull)
        val cBase = stripTitleBrackets(cTitleFull)
        val qCompact = compactKey(qBase.ifEmpty { qTitleFull })
        val cCompact = compactKey(cBase.ifEmpty { cTitleFull })

        // 1. Title score (0..45)
        val titleScore = when {
            compactKey(qTitleFull) == compactKey(cTitleFull) -> 45
            qCompact.isNotEmpty() && qCompact == cCompact -> 42
            qCompact.isNotEmpty() && cCompact.isNotEmpty() && (cCompact.contains(qCompact) || qCompact.contains(cCompact)) -> {
                val ratio = min(qCompact.length, cCompact.length).toDouble() / max(qCompact.length, cCompact.length)
                (24.0 + 14.0 * ratio).roundToInt()
            }
            else -> {
                val overlap = tokenOverlapRatio(qBase.ifEmpty { qTitleFull }, cBase.ifEmpty { cTitleFull })
                (overlap * 30.0).roundToInt()
            }
        }
        if (titleScore < 15) return -50

        // 2. Artist score (0..35)
        val qArtists = splitArtists(query.artist)
        val cArtists = splitArtists(candidate.artist)
        val artistScore = when {
            qArtists.isEmpty() -> 20
            cArtists.isEmpty() -> 0
            else -> {
                val matched = qArtists.count { qa ->
                    cArtists.any { ca -> ca == qa || ca.contains(qa) || qa.contains(ca) }
                }
                when {
                    matched == qArtists.size && matched == cArtists.size -> 35
                    matched > 0 -> {
                        val recall = matched.toDouble() / qArtists.size
                        val precision = matched.toDouble() / cArtists.size
                        (14.0 + 19.0 * ((2.0 * recall * precision) / (recall + precision))).roundToInt()
                    }
                    else -> -20
                }
            }
        }

        // 3. Version qualifier consistency (-22..+10)
        val qQuals = extractQualifiers(query.title)
        val cQuals = extractQualifiers(candidate.title)
        var qualScore = 10
        for (tag in cQuals) {
            if (tag !in qQuals) {
                qualScore -= if (tag == "instrumental" || tag == "remix" || tag == "sped") 28 else 16
            }
        }
        for (tag in qQuals) {
            if (tag !in cQuals) qualScore -= 12
        }

        // 4. Duration proximity (-15..+10)
        var durationScore = 0
        val qDur = query.durationMs
        val cDur = candidate.durationMs
        if (qDur > 5000L && cDur > 5000L) {
            val diffSec = abs(qDur - cDur) / 1000.0
            durationScore = when {
                diffSec <= 2.5 -> 10
                diffSec <= 6.0 -> 5
                diffSec <= 12.0 -> 0
                else -> -15
            }
        }

        return titleScore + artistScore + qualScore + durationScore + sourceBonus
    }

    fun scoreCandidate(parsedQuery: ParsedMatchQuery, candidate: SongCandidate, sourceBonus: Int = 0): Int {
        var best = Int.MIN_VALUE
        for (variant in parsedQuery.variants) {
            val score = scoreSingleVariant(variant, candidate, sourceBonus)
            if (score > best) best = score
        }
        return best
    }

    fun rankCandidates(
        parsedQuery: ParsedMatchQuery,
        entries: List<CandidateEntry>,
        strictMode: Boolean = false
    ): List<SongCandidate> {
        val threshold = if (strictMode) 78 else 62
        return entries
            .mapNotNull { entry ->
                val score = scoreCandidate(parsedQuery, entry.candidate, entry.sourceBonus)
                if (score >= threshold) entry.candidate.copy(score = score) else null
            }
            .sortedByDescending { it.score }
    }

    fun pickBestCandidate(
        parsedQuery: ParsedMatchQuery,
        entries: List<CandidateEntry>,
        strictMode: Boolean = false
    ): SongCandidate? = rankCandidates(parsedQuery, entries, strictMode).firstOrNull()
}
