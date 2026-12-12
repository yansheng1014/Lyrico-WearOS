package com.yansheng.lyrico.wear.sources

import com.yansheng.lyrico.wear.core.CandidateEntry
import com.yansheng.lyrico.wear.core.LrcProcessor
import com.yansheng.lyrico.wear.core.ParsedMatchQuery
import com.yansheng.lyrico.wear.core.SongMatcher
import com.yansheng.lyrico.wear.model.AppSettings
import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.model.LyricFetchResult
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

class LyricAggregator(
    private val http: HttpClientAdapter = OkHttpClientAdapter()
) {
    private val sources: Map<SourceId, MusicSource> = mapOf(
        SourceId.NETEASE to NeteaseSource(http),
        SourceId.QQ to QqSource(http),
        SourceId.KUGOU to KugouSource(http),
        SourceId.KUWO to KuwoSource(http),
        SourceId.LRCLIB to LrclibSource(http)
    )

    fun sourceOf(id: SourceId): MusicSource = sources.getValue(id)

    /**
     * Search across enabled sources with Tier-1 (domestic 4) isolated from Tier-2 (LRCLIB).
     * LRCLIB is only queried if Tier-1 finds no high-confidence match or when includeFallbackAlways=true.
     */
    suspend fun searchCandidates(
        title: String,
        artist: String = "",
        durationMs: Long = 0L,
        album: String = "",
        settings: AppSettings = AppSettings(),
        includeFallbackAlways: Boolean = false
    ): List<SongCandidate> = coroutineScope {
        val parsed = SongMatcher.parseMatchQuery(title, artist, durationMs, album)
        if (parsed.searchKeyword.isBlank()) return@coroutineScope emptyList()

        val ordered = settings.sourceOrder.ifEmpty { SourceId.DEFAULT_ORDER }
        val domesticSources = ordered.filter { it.isDomestic }
        val fallbackSources = ordered.filter { !it.isDomestic }

        val domesticResults = domesticSources.mapIndexed { idx, sourceId ->
            async {
                val bonus = (domesticSources.size - idx) // small tie-breaker favoring user order
                val list = withTimeoutOrNull(9_000L) {
                    try {
                        sourceOf(sourceId).search(parsed.searchKeyword, limit = 8)
                    } catch (_: Throwable) {
                        emptyList()
                    }
                }.orEmpty()
                list.map { CandidateEntry(it, sourceBonus = bonus) }
            }
        }.awaitAll().flatten()

        val rankedDomestic = SongMatcher.rankCandidates(parsed, domesticResults, strictMode = false)
        val hasStrongDomestic = rankedDomestic.any { it.score >= 78 }

        val allEntries = domesticResults.toMutableList()
        if (fallbackSources.isNotEmpty() && (!hasStrongDomestic || includeFallbackAlways)) {
            val fallbackResults = fallbackSources.map { sourceId ->
                async {
                    val list = withTimeoutOrNull(5_000L) {
                        try {
                            sourceOf(sourceId).search(parsed.searchKeyword, limit = 8)
                        } catch (_: Throwable) {
                            emptyList()
                        }
                    }.orEmpty()
                    list.map { CandidateEntry(it, sourceBonus = 0) }
                }
            }.awaitAll().flatten()
            allEntries.addAll(fallbackResults)
        }

        val ranked = SongMatcher.rankCandidates(parsed, allEntries, strictMode = false)
        if (ranked.isNotEmpty()) return@coroutineScope ranked

        // For manual browsing, still return top raw candidates scored even if below strict auto threshold
        allEntries
            .map { it.candidate.copy(score = SongMatcher.scoreCandidate(parsed, it.candidate, it.sourceBonus)) }
            .sortedByDescending { it.score }
            .take(16)
    }

    suspend fun fetchLyricsForCandidate(
        candidate: SongCandidate,
        langMode: LangMode,
        wordSync: Boolean
    ): LyricFetchResult {
        val lrc = withTimeoutOrNull(9_000L) {
            try {
                sourceOf(candidate.source).fetchLyrics(candidate, langMode, wordSync)
            } catch (_: Throwable) {
                null
            }
        }
        return LyricFetchResult(
            candidate = candidate,
            lrc = lrc,
            hasWordSync = LrcProcessor.hasWordSyncTags(lrc)
        )
    }

    /**
     * Auto-match best candidate + lyrics for a track.
     * When wordSync=true, among high-confidence candidates (within 10 pts of best score and >= 68),
     * prefer a source returning word-by-word `<mm:ss.xx>` lyrics (NetEase YRC / Kugou KRC).
     */
    suspend fun autoMatchBest(
        title: String,
        artist: String = "",
        durationMs: Long = 0L,
        album: String = "",
        settings: AppSettings = AppSettings()
    ): LyricFetchResult? {
        val parsed = SongMatcher.parseMatchQuery(title, artist, durationMs, album)
        val candidates = searchCandidates(title, artist, durationMs, album, settings, includeFallbackAlways = false)
        val valid = candidates.filter { it.score >= 62 }
        if (valid.isEmpty()) return null

        val topScore = valid.first().score
        // Deduplicate by source, taking best candidate per source within close range of topScore
        val shortlist = mutableListOf<SongCandidate>()
        val seenSources = mutableSetOf<SourceId>()
        for (c in valid) {
            if (c.source in seenSources) continue
            if (c.score >= maxOf(62, topScore - 12)) {
                shortlist.add(c)
                seenSources.add(c.source)
            }
            if (shortlist.size >= 4) break
        }

        // If wordSync is enabled, prioritize word-sync-capable sources (NetEase, Kugou) first among high-confidence shortlist
        val orderedToTry = if (settings.wordSync) {
            shortlist.sortedWith(
                compareByDescending<SongCandidate> {
                    it.score >= maxOf(68, topScore - 10) && (it.source == SourceId.NETEASE || it.source == SourceId.KUGOU)
                }.thenByDescending { it.score }
            )
        } else {
            shortlist
        }

        var fallbackWithLrc: LyricFetchResult? = null
        for (cand in orderedToTry) {
            val fetched = fetchLyricsForCandidate(cand, settings.langMode, settings.wordSync)
            if (!fetched.lrc.isNullOrBlank()) {
                if (!settings.wordSync || fetched.hasWordSync) {
                    return fillArtworkIfMissing(fetched, valid)
                }
                if (fallbackWithLrc == null) {
                    fallbackWithLrc = fetched
                }
            }
        }
        return fallbackWithLrc?.let { fillArtworkIfMissing(it, valid) }
            ?: LyricFetchResult(valid.first(), null, false)
    }

    private fun fillArtworkIfMissing(result: LyricFetchResult, allValid: List<SongCandidate>): LyricFetchResult {
        if (!result.candidate.artworkUrl.isNullOrBlank()) return result
        val altArt = allValid.firstOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl ?: return result
        return result.copy(candidate = result.candidate.copy(artworkUrl = altArt))
    }

    private val artworkCacheLock = Any()
    private val artworkByteCache = object : LinkedHashMap<String, ByteArray>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean {
            return size > 12 || totalCachedArtworkBytes() > 4 * 1024 * 1024
        }
    }

    private fun totalCachedArtworkBytes(): Long {
        var total = 0L
        for (v in artworkByteCache.values) total += v.size
        return total
    }

    suspend fun downloadArtworkBytes(url: String?): ByteArray? {
        if (url.isNullOrBlank()) return null
        synchronized(artworkCacheLock) {
            artworkByteCache[url]?.let { return it }
        }
        val headers = when {
            url.contains("gtimg.cn") -> mapOf("Referer" to "https://y.qq.com/", "User-Agent" to "Mozilla/5.0")
            url.contains("126.net") -> mapOf("Referer" to "https://music.163.com/", "User-Agent" to "Mozilla/5.0")
            else -> mapOf("User-Agent" to "Mozilla/5.0")
        }
        val bytes = http.downloadBytes(url, headers)
        if (bytes != null && bytes.isNotEmpty() && bytes.size <= 2 * 1024 * 1024) {
            synchronized(artworkCacheLock) {
                artworkByteCache[url] = bytes
            }
        }
        return bytes
    }
}
