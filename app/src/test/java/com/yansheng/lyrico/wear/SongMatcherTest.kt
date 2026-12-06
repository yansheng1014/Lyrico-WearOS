package com.yansheng.lyrico.wear

import com.yansheng.lyrico.wear.core.CandidateEntry
import com.yansheng.lyrico.wear.core.SongMatcher
import com.yansheng.lyrico.wear.model.AppSettings
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import com.yansheng.lyrico.wear.sources.HttpClientAdapter
import com.yansheng.lyrico.wear.sources.HttpResponseData
import com.yansheng.lyrico.wear.sources.LyricAggregator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SongMatcherTest {

    @Test
    fun unknownArtistAndFilenameBidirectionalSplit_matchesAccurately() {
        assertTrue(SongMatcher.isUnknownArtist("未知歌手"))
        assertTrue(SongMatcher.isUnknownArtist("<unknown>"))
        assertTrue(SongMatcher.isUnknownArtist("群星"))

        val parsed = SongMatcher.parseMatchQuery(
            title = "许嵩 - 天龙八部之宿敌.mp3",
            artist = "未知歌手",
            durationMs = 262_000L
        )
        assertEquals("许嵩 天龙八部之宿敌", parsed.searchKeyword)
        assertEquals(3, parsed.variants.size)

        val studio = SongCandidate(
            id = "ne:1",
            rawId = "1",
            source = SourceId.NETEASE,
            title = "天龙八部之宿敌",
            artist = "许嵩",
            durationMs = 262_000L
        )
        val instrumental = SongCandidate(
            id = "ne:2",
            rawId = "2",
            source = SourceId.NETEASE,
            title = "天龙八部之宿敌 (伴奏)",
            artist = "许嵩",
            durationMs = 262_000L
        )
        val djRemix = SongCandidate(
            id = "ne:3",
            rawId = "3",
            source = SourceId.NETEASE,
            title = "天龙八部之宿敌 (DJ Remix)",
            artist = "许嵩",
            durationMs = 262_000L
        )

        val ranked = SongMatcher.rankCandidates(
            parsed,
            listOf(
                CandidateEntry(instrumental),
                CandidateEntry(djRemix),
                CandidateEntry(studio)
            )
        )
        assertTrue(ranked.isNotEmpty())
        assertEquals("ne:1", ranked.first().id)
        assertTrue(ranked.first().score >= 95)
        assertTrue(ranked.none { it.id == "ne:2" && it.score >= ranked.first().score })
    }

    @Test
    fun autoMatch_prefersWordSyncOverPlainLrcAndIsolatesLrclibFailure() = runTest {
        val fakeHttp = object : HttpClientAdapter {
            override suspend fun get(url: String, headers: Map<String, String>, timeoutMs: Long): HttpResponseData {
                return when {
                    url.contains("lrclib.net") -> throw RuntimeException("LRCLIB timeout")
                    url.contains("search_for_qq_cp") -> HttpResponseData(
                        200,
                        """{"data":{"song":{"list":[{"songmid":"00112233","songname":"晴天","singer":[{"name":"周杰伦"}],"albumname":"叶惠美","albummid":"000AAA11","interval":269}]}}}"""
                    )
                    url.contains("fcg_query_lyric_new") -> HttpResponseData(
                        200,
                        """{"retcode":0,"lyric":"[00:10.00]故事的小黄花\n[00:15.00]从出生那年就飘着"}"""
                    )
                    else -> HttpResponseData(404, "")
                }
            }

            override suspend fun postForm(
                url: String,
                form: Map<String, String>,
                headers: Map<String, String>,
                timeoutMs: Long
            ): HttpResponseData {
                return when {
                    url.contains("cloudsearch/pc") -> HttpResponseData(
                        200,
                        """{"code":200,"result":{"songs":[{"id":186016,"name":"晴天","dt":269000,"ar":[{"name":"周杰伦"}],"al":{"name":"叶惠美","picUrl":"https://p1.music.126.net/a/b.jpg"}}]}}"""
                    )
                    url.contains("song/lyric/v1") -> HttpResponseData(
                        200,
                        """{"code":200,"lrc":{"lyric":"[00:10.00]故事的小黄花\n[00:15.00]从出生那年就飘着"},"yrc":{"lyric":"[10000,2000](10000,500,0)故事(10500,1500,0)的小黄花\n[15000,2000](15000,1000,0)从出生(16000,1000,0)那年就飘着"}}"""
                    )
                    else -> HttpResponseData(404, "")
                }
            }

            override suspend fun downloadBytes(url: String, headers: Map<String, String>, timeoutMs: Long) = null
        }

        // Put QQ first in sourceOrder, yet with wordSync=true NetEase YRC should win!
        val agg = LyricAggregator(fakeHttp)
        val res = agg.autoMatchBest(
            title = "晴天",
            artist = "周杰伦",
            durationMs = 269_000L,
            settings = AppSettings(
                sourceOrder = listOf(SourceId.QQ, SourceId.NETEASE, SourceId.KUGOU, SourceId.KUWO, SourceId.LRCLIB),
                wordSync = true
            )
        )
        assertNotNull(res)
        assertEquals(SourceId.NETEASE, res!!.candidate.source)
        assertTrue(res.hasWordSync)
    }
}
