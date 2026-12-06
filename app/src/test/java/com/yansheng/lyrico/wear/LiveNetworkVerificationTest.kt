package com.yansheng.lyrico.wear

import com.yansheng.lyrico.wear.model.AppSettings
import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.sources.LyricAggregator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test

/**
 * Real-network integration verification against live music sources.
 */
class LiveNetworkVerificationTest {

    @Test
    fun liveAutoMatch_fetchesRealLyricsAndCover() = runTest {
        Assume.assumeTrue("Skip geo-restricted live China music APIs in CI unless RUN_LIVE_TESTS=1", System.getenv("RUN_LIVE_TESTS") == "1")
        val aggregator = LyricAggregator()
        val result = aggregator.autoMatchBest(
            title = "许嵩 - 天龙八部之宿敌",
            artist = "未知歌手",
            durationMs = 262_000L,
            settings = AppSettings(wordSync = true, langMode = LangMode.BILINGUAL)
        )
        assertNotNull("Expected live autoMatchBest to find a match", result)
        assertTrue("Expected title to contain 宿敌, got ${result!!.candidate.title}", result.candidate.title.contains("宿敌"))
        assertNotNull("Expected non-null live lyrics", result.lrc)
        assertTrue("Expected timestamped lyrics", result.lrc!!.contains("[0"))
        println(
            "LIVE MATCH: source=${result.candidate.source.label}, title=${result.candidate.title}, " +
                "artist=${result.candidate.artist}, wordSync=${result.hasWordSync}, " +
                "artwork=${result.candidate.artworkUrl}, lrcLen=${result.lrc?.length}"
        )
    }
}
