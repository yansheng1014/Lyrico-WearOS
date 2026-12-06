package com.yansheng.lyrico.wear

import com.yansheng.lyrico.wear.core.LrcProcessor
import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import com.yansheng.lyrico.wear.sources.HttpClientAdapter
import com.yansheng.lyrico.wear.sources.HttpResponseData
import com.yansheng.lyrico.wear.sources.KugouSource
import com.yansheng.lyrico.wear.sources.KuwoSource
import com.yansheng.lyrico.wear.sources.LrclibSource
import com.yansheng.lyrico.wear.sources.NeteaseSource
import com.yansheng.lyrico.wear.sources.QqSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater

class LrcAndSourcesTest {

    private fun encodeKugouKrc(plainKrc: String): String {
        val key = intArrayOf(64, 71, 97, 119, 94, 50, 116, 71, 81, 54, 49, 45, 206, 210, 110, 105)
        val utf8 = plainKrc.toByteArray(Charsets.UTF_8)
        val deflater = Deflater()
        deflater.setInput(utf8)
        deflater.finish()
        val deflated = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            if (n > 0) deflated.write(buf, 0, n)
        }
        deflater.end()
        val z = deflated.toByteArray()
        val out = ByteArray(4 + z.size)
        out[0] = 'k'.code.toByte()
        out[1] = 'r'.code.toByte()
        out[2] = 'c'.code.toByte()
        out[3] = '1'.code.toByte()
        for (i in z.indices) {
            out[4 + i] = ((z[i].toInt() and 0xff) xor key[i and 15]).toByte()
        }
        return Base64.getEncoder().encodeToString(out)
    }

    @Test
    fun netease_parsesSearchYrcAndStripsRichJsonLines() {
        val searchJson = """
            {
              "code": 200,
              "result": {
                "songs": [
                  {
                    "id": 186016,
                    "name": "晴天",
                    "dt": 269000,
                    "publishTime": 1059609600000,
                    "ar": [{"name": "周杰伦"}],
                    "al": {"name": "叶惠美", "picUrl": "http://p1.music.126.net/abc/123.jpg"}
                  }
                ]
              }
            }
        """.trimIndent()
        val list = NeteaseSource.parseSearchJson(searchJson)
        assertEquals(1, list.size)
        assertEquals("晴天", list[0].title)
        assertEquals("周杰伦", list[0].artist)
        assertEquals("https://p1.music.126.net/abc/123.jpg?param=512y512", list[0].artworkUrl)

        val lyricJson = """
            {
              "code": 200,
              "lrc": {"lyric": "{\"t\":0,\"c\":[{\"tx\":\"作词 : 周杰伦\"}]}\n[00:10.00]故事的小黄花\n[00:15.00]从出生那年就飘着"},
              "yrc": {"lyric": "{\"t\":0,\"c\":[{\"tx\":\"作词\"}]}\n[10000,2000](10000,500,0)故事(10500,1500,0)的小黄花\n[15000,2500](15000,1000,0)从出生(16000,1500,0)那年就飘着"},
              "tlyric": {"lyric": "[00:10.05]Little yellow flower\n[00:15.00]Floating since birth"}
            }
        """.trimIndent()
        val enhanced = NeteaseSource.parseLyricJson(lyricJson, LangMode.BILINGUAL, wordSync = true)
        assertNotNull(enhanced)
        assertFalse(enhanced!!.contains("\"t\":0"))
        assertTrue(LrcProcessor.hasWordSyncTags(enhanced))
        assertTrue(enhanced.contains("[00:10.00]<00:10.00>故事<00:10.50>的小黄花<00:12.00>"))
        // Translation within 50ms snaps to [00:10.00]
        assertTrue(enhanced.contains("[00:10.00]Little yellow flower"))
    }

    @Test
    fun qq_parsesSearchArtworkAndLyric() {
        val searchJson = """
            {
              "data": {
                "song": {
                  "list": [
                    {
                      "songmid": "0039MnYb0qxYhV",
                      "songname": "晴天",
                      "singer": [{"name": "周杰伦"}],
                      "albumname": "叶惠美",
                      "albummid": "000MkMni19ClKG",
                      "interval": 269
                    }
                  ]
                }
              }
            }
        """.trimIndent()
        val list = QqSource.parseSearchJson(searchJson)
        assertEquals(1, list.size)
        assertEquals(
            "https://y.gtimg.cn/music/photo_new/T002R500x500M000000MkMni19ClKG.jpg",
            list[0].artworkUrl
        )

        val rawLrc = "[00:01.00]Hello\n[00:04.00]World"
        val b64Lrc = Base64.getEncoder().encodeToString(rawLrc.toByteArray(Charsets.UTF_8))
        val lyricJson = """{"retcode":0,"lyric":"$b64Lrc","trans":"[00:01.00]你好\n[00:04.00]世界"}"""
        val parsed = QqSource.parseLyricJson(lyricJson, LangMode.BILINGUAL)
        assertNotNull(parsed)
        assertTrue(parsed!!.contains("[00:01.00]Hello"))
        assertTrue(parsed.contains("[00:01.00]你好"))
    }

    @Test
    fun kugou_decodesKrcWithBilingualLanguageAndFallsBackToLrc() = runTest {
        val langJson = """{"content":[{"type":1,"lyricContent":[["你好世界"],["晚安世界"]]}]}"""
        val langB64 = Base64.getEncoder().encodeToString(langJson.toByteArray(Charsets.UTF_8))
        val rawKrc = """
            [language:$langB64]
            [1000,2000]<0,1000,0>Hello <1000,1000,0>World
            [4000,2000]<0,1000,0>Good <1000,1000,0>Night
        """.trimIndent()
        val encoded = encodeKugouKrc(rawKrc)

        val decoded = LrcProcessor.decodeKugouKrc(encoded)
        assertNotNull(decoded)
        val enhanced = LrcProcessor.convertKrcToEnhancedLrc(decoded, LangMode.BILINGUAL)
        assertNotNull(enhanced)
        assertTrue(LrcProcessor.hasWordSyncTags(enhanced))
        assertTrue(enhanced!!.contains("[00:01.00]<00:01.00>Hello <00:02.00>World<00:03.00>"))
        assertTrue(enhanced.contains("[00:01.00]你好世界"))
        assertTrue(enhanced.contains("[00:04.00]晚安世界"))

        // Verify fallback to fmt=lrc when fmt=krc returns invalid content
        val fallbackLrcB64 = Base64.getEncoder()
            .encodeToString("[00:01.00]Line 1\n[00:04.00]Line 2".toByteArray(Charsets.UTF_8))
        val fakeHttp = object : HttpClientAdapter {
            override suspend fun get(url: String, headers: Map<String, String>, timeoutMs: Long): HttpResponseData {
                return when {
                    url.contains("lyrics.kugou.com/v1/search") ->
                        HttpResponseData(200, """{"candidates":[{"id":"123","accesskey":"ABC"}]}""")
                    url.contains("fmt=krc") ->
                        HttpResponseData(200, """{"content":"invalid_krc"}""")
                    url.contains("fmt=lrc") ->
                        HttpResponseData(200, """{"content":"$fallbackLrcB64"}""")
                    else -> HttpResponseData(404, "")
                }
            }
            override suspend fun postForm(url: String, form: Map<String, String>, headers: Map<String, String>, timeoutMs: Long) =
                HttpResponseData(404, "")
            override suspend fun downloadBytes(url: String, headers: Map<String, String>, timeoutMs: Long) = null
        }

        val kugou = KugouSource(fakeHttp)
        val cand = SongCandidate(
            id = "kg:0123456789ABCDEF0123456789ABCDEF",
            rawId = "0123456789ABCDEF0123456789ABCDEF",
            source = SourceId.KUGOU,
            title = "Test",
            artist = "Tester"
        )
        val lrc = kugou.fetchLyrics(cand, LangMode.BILINGUAL, wordSync = true)
        assertNotNull(lrc)
        assertTrue(lrc!!.contains("[00:01.00]Line 1"))
    }

    @Test
    fun kuwo_parsesSingleQuoteAbslistAndFixesShiftedBilingualTimestamps() {
        val rawSearch = """{'abslist':[{'MUSICRID':'MUSIC_123456','SONGNAME':'Lemon','ARTIST':'米津玄師','ALBUM':'Lemon','DURATION':'255'}]}"""
        val parsed = KuwoSource.parseKuwoAbslist(rawSearch)
        assertEquals(1, parsed.size)
        assertEquals("123456", parsed[0].rawId)
        assertEquals("Lemon", parsed[0].title)
        assertEquals(255_000L, parsed[0].durationMs)

        // Shifted bilingual pattern: Chinese translation stamped with NEXT line's timestamp!
        val shiftedLyricJson = """
            {
              "data": {
                "lrclist": [
                  {"time": "10.00", "lineLyric": "夢ならばどれほどよかったでしょう"},
                  {"time": "15.00", "lineLyric": "如果这是一场梦该有多好"},
                  {"time": "15.00", "lineLyric": "未だにあなたのことを夢にみる"},
                  {"time": "20.00", "lineLyric": "至今仍会梦见你的身影"},
                  {"time": "20.00", "lineLyric": "忘れた物を取りに帰るように"},
                  {"time": "25.00", "lineLyric": "就像回家取回遗忘之物"},
                  {"time": "25.00", "lineLyric": "古びた思い出の埃を払う"},
                  {"time": "30.00", "lineLyric": "拂去陈旧回忆上的尘埃"}
                ]
              }
            }
        """.trimIndent()
        val fixed = KuwoSource.parseLyricJson(shiftedLyricJson, LangMode.BILINGUAL)
        assertNotNull(fixed)
        val lines = fixed!!.split("\n")
        // Original lines come first, translations re-anchored to true original timestamps come second
        assertEquals("[00:10.00]夢ならばどれほどよかったでしょう", lines[0])
        assertEquals("[00:15.00]未だにあなたのことを夢にみる", lines[1])
        assertTrue(lines.contains("[00:10.00]如果这是一场梦该有多好"))
        assertTrue(lines.contains("[00:15.00]至今仍会梦见你的身影"))
        assertTrue(lines.contains("[00:25.00]拂去陈旧回忆上的尘埃"))
        assertTrue(lines.indexOf("[00:10.00]夢ならばどれほどよかったでしょう") < lines.indexOf("[00:10.00]如果这是一场梦该有多好"))
    }

    @Test
    fun lrclib_parsesSearchAndSkipsInstrumental() {
        val searchJson = """
            [
              {"id": 1001, "trackName": "Inst", "artistName": "A", "instrumental": true, "duration": 200},
              {"id": 1002, "trackName": "Yellow", "artistName": "Coldplay", "albumName": "Parachutes", "duration": 269, "syncedLyrics": "[00:35.00]Look at the stars\n[00:40.00]Look how they shine for you"}
            ]
        """.trimIndent()
        val list = LrclibSource.parseSearchJson(searchJson)
        assertEquals(1, list.size)
        assertEquals("Yellow", list[0].title)
        assertTrue(list[0].meta["inlineLrc"]!!.contains("Look at the stars"))
    }
}
