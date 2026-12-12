package com.yansheng.lyrico.wear

import com.yansheng.lyrico.wear.audio.AudioTagRepository
import com.yansheng.lyrico.wear.audio.LibraryScanner
import com.yansheng.lyrico.wear.audio.PassthroughCoverCompressor
import com.yansheng.lyrico.wear.data.LibraryIndexCache
import com.yansheng.lyrico.wear.model.LocalTrack
import com.yansheng.lyrico.wear.model.ScanMode
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import com.yansheng.lyrico.wear.model.WriteOptions
import kotlinx.coroutines.test.runTest
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File

class AudioTagReadWriteTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    /**
     * Minimal valid JPEG bytes (1x1 pixel) for artwork embedding tests without java.awt.
     */
    private val minimalJpegBytes = byteArrayOf(
        0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10,
        0x4A, 0x46, 0x49, 0x46, 0x00, 0x01, 0x01, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00,
        0xFF.toByte(), 0xDB.toByte(), 0x00, 0x43, 0x00,
        0x08, 0x06, 0x06, 0x07, 0x06, 0x05, 0x08, 0x07, 0x07, 0x07, 0x09, 0x09, 0x08, 0x0A, 0x0C, 0x14,
        0x0D, 0x0C, 0x0B, 0x0B, 0x0C, 0x19, 0x12, 0x13, 0x0F, 0x14, 0x1D, 0x1A, 0x1F, 0x1E, 0x1D, 0x1A,
        0x1C, 0x1C, 0x20, 0x24, 0x2E, 0x27, 0x20, 0x22, 0x2C, 0x23, 0x1C, 0x1C, 0x28, 0x37, 0x29, 0x2C,
        0x30, 0x31, 0x34, 0x34, 0x34, 0x1F, 0x27, 0x39, 0x3D, 0x38, 0x32, 0x3C, 0x2E, 0x33, 0x34, 0x32,
        0xFF.toByte(), 0xC0.toByte(), 0x00, 0x0B, 0x08, 0x00, 0x01, 0x00, 0x01, 0x01, 0x01, 0x11, 0x00,
        0xFF.toByte(), 0xC4.toByte(), 0x00, 0x14, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x08,
        0xFF.toByte(), 0xC4.toByte(), 0x00, 0x14, 0x10, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        0xFF.toByte(), 0xDA.toByte(), 0x00, 0x08, 0x01, 0x01, 0x00, 0x00, 0x3F, 0x00, 0x37,
        0xFF.toByte(), 0xD9.toByte()
    )

    /**
     * Builds a valid minimal MP3 file consisting of 6 MPEG-1 Layer III 128kbps 44.1kHz stereo frames (417 bytes each).
     */
    private fun createValidMp3(file: File) {
        val frameSize = 417
        val frame = ByteArray(frameSize)
        // Frame sync + MPEG1 + Layer III + no CRC: 0xFF 0xFB
        // Bitrate 128kbps (0x90) + 44.1kHz (0x00) + no padding: 0x90
        // Stereo: 0x00
        frame[0] = 0xFF.toByte()
        frame[1] = 0xFB.toByte()
        frame[2] = 0x90.toByte()
        frame[3] = 0x00.toByte()
        val out = ByteArrayOutputStream()
        repeat(6) { out.write(frame) }
        file.writeBytes(out.toByteArray())
    }

    /**
     * Builds a valid minimal FLAC file with fLaC magic + STREAMINFO block (isLast=true) + silent audio frame payload.
     */
    private fun createValidFlac(file: File) {
        val out = ByteArrayOutputStream()
        out.write("fLaC".toByteArray(Charsets.US_ASCII))
        // Metadata block header: isLast=1 (0x80) | type=0 STREAMINFO, length = 34 (0x000022)
        out.write(byteArrayOf(0x80.toByte(), 0x00, 0x00, 0x22))
        // 34-byte STREAMINFO:
        // min block size = 4096 (0x1000), max block size = 4096 (0x1000)
        // min frame size = 0 (3 bytes), max frame size = 0 (3 bytes)
        // sample rate = 44100 (20 bits: 0x0AC44), channels-1 = 1 (3 bits), bps-1 = 15 (5 bits), totalSamples = 44100 (36 bits)
        val streamInfo = ByteArray(34)
        streamInfo[0] = 0x10; streamInfo[1] = 0x00
        streamInfo[2] = 0x10; streamInfo[3] = 0x00
        // 44100 = 0x0AC44 -> bits [0..19]: 0x0A, 0xC4, 0x4...
        // channels-1 = 1 (001), bps-1 = 15 (01111) -> 0x42, 0xF0
        streamInfo[10] = 0x0A
        streamInfo[11] = 0xC4.toByte()
        streamInfo[12] = 0x42
        streamInfo[13] = 0xF0.toByte()
        streamInfo[16] = 0xAC.toByte()
        streamInfo[17] = 0x44
        out.write(streamInfo)
        // Append dummy audio frame bytes (>1KB total so scanner picks it up too)
        out.write(ByteArray(2048))
        file.writeBytes(out.toByteArray())
    }

    @Test
    fun mp3_writesTagsCoverEmbeddedLyricsSidecarLrcAndRespectsForceOverwrite() {
        val repo = AudioTagRepository(PassthroughCoverCompressor())
        val mp3 = File(tempFolder.root, "许嵩 - 天龙八部之宿敌.mp3")
        createValidMp3(mp3)

        val before = repo.readTrack(mp3)
        assertTrue(before.isUnknownArtist)
        assertFalse(before.hasEmbeddedCover)
        assertFalse(before.hasEmbeddedLyrics)
        assertFalse(before.hasSidecarLrc)

        val cand = SongCandidate(
            id = "ne:167876",
            rawId = "167876",
            source = SourceId.NETEASE,
            title = "天龙八部之宿敌",
            artist = "许嵩",
            album = "寻雾启示",
            date = "2010-01-06"
        )
        val lrcV1 = "[00:01.00]<00:01.00>香炉<00:01.80>里<00:02.20>\n[00:03.00]旧词"
        val res1 = repo.writeEnrichment(
            audioFile = mp3,
            candidate = cand,
            lyrics = lrcV1,
            rawCoverBytes = minimalJpegBytes,
            options = WriteOptions(forceOverwrite = false)
        )
        assertTrue(res1.success)
        assertTrue(res1.tagsWritten)
        assertTrue(res1.coverWritten)
        assertTrue(res1.embeddedLyricsWritten)
        assertTrue(res1.sidecarLrcWritten)

        val after1 = repo.readTrack(mp3)
        assertEquals("天龙八部之宿敌", after1.title)
        assertEquals("许嵩", after1.artist)
        assertEquals("寻雾启示", after1.album)
        assertTrue(after1.hasEmbeddedCover)
        assertTrue(after1.hasEmbeddedLyrics)
        assertTrue(after1.hasSidecarLrc)
        assertFalse(after1.isUnknownArtist)

        val af1 = AudioFileIO.read(mp3)
        assertEquals(lrcV1, af1.tag.getFirst(FieldKey.LYRICS))
        assertArrayEquals(minimalJpegBytes, af1.tag.firstArtwork.binaryData)
        assertEquals(lrcV1, AudioTagRepository.sidecarLrcFile(mp3).readText(Charsets.UTF_8))

        // Without forceOverwrite, writing new lyrics should skip
        val lrcV2 = "[00:01.00]强制覆盖后的新歌词\n[00:05.00]第二行"
        val resSkip = repo.writeEnrichment(
            audioFile = mp3,
            candidate = cand.copy(album = "新专辑"),
            lyrics = lrcV2,
            rawCoverBytes = minimalJpegBytes,
            options = WriteOptions(forceOverwrite = false)
        )
        assertTrue(resSkip.success)
        assertFalse(resSkip.embeddedLyricsWritten)
        assertFalse(resSkip.sidecarLrcWritten)
        assertEquals(lrcV1, AudioTagRepository.sidecarLrcFile(mp3).readText(Charsets.UTF_8))

        // With forceOverwrite=true, new lyrics and album must overwrite
        val resForce = repo.writeEnrichment(
            audioFile = mp3,
            candidate = cand.copy(album = "新专辑"),
            lyrics = lrcV2,
            rawCoverBytes = minimalJpegBytes,
            options = WriteOptions(forceOverwrite = true)
        )
        assertTrue(resForce.success)
        assertTrue(resForce.tagsWritten)
        assertTrue(resForce.embeddedLyricsWritten)
        assertTrue(resForce.sidecarLrcWritten)
        assertEquals("新专辑", repo.readTrack(mp3).album)
        assertEquals(lrcV2, AudioFileIO.read(mp3).tag.getFirst(FieldKey.LYRICS))
        assertEquals(lrcV2, AudioTagRepository.sidecarLrcFile(mp3).readText(Charsets.UTF_8))
    }

    @Test
    fun flac_writesTagsCoverEmbeddedLyricsAndSidecarLrc() {
        val repo = AudioTagRepository(PassthroughCoverCompressor())
        val flac = File(tempFolder.root, "晴天.flac")
        createValidFlac(flac)

        val before = repo.readTrack(flac)
        assertFalse(before.hasEmbeddedCover)
        assertFalse(before.hasEmbeddedLyrics)

        val cand = SongCandidate(
            id = "ne:186016",
            rawId = "186016",
            source = SourceId.NETEASE,
            title = "晴天",
            artist = "周杰伦",
            album = "叶惠美"
        )
        val lrc = "[00:10.00]故事的小黄花\n[00:15.00]从出生那年就飘着"
        val res = repo.writeEnrichment(
            audioFile = flac,
            candidate = cand,
            lyrics = lrc,
            rawCoverBytes = minimalJpegBytes,
            options = WriteOptions(forceOverwrite = true)
        )
        assertTrue("FLAC write failed: ${res.error}", res.success)
        assertTrue(res.tagsWritten)
        assertTrue(res.coverWritten)
        assertTrue(res.embeddedLyricsWritten)
        assertTrue(res.sidecarLrcWritten)

        val after = repo.readTrack(flac)
        assertEquals("晴天", after.title)
        assertEquals("周杰伦", after.artist)
        assertEquals("叶惠美", after.album)
        assertTrue(after.hasEmbeddedCover)
        assertTrue(after.hasEmbeddedLyrics)
        assertTrue(after.hasSidecarLrc)

        val af = AudioFileIO.read(flac)
        assertEquals(lrc, af.tag.getFirst(FieldKey.LYRICS))
        assertArrayEquals(minimalJpegBytes, af.tag.firstArtwork.binaryData)
    }

    @Test
    fun libraryScanner_scansAudioFilesAndExcludesAndroidData() = runTest {
        val repo = AudioTagRepository(PassthroughCoverCompressor())
        val scanner = LibraryScanner(repo)

        val musicDir = File(tempFolder.root, "Music").apply { mkdirs() }
        val excludedDir = File(tempFolder.root, "Android/data/com.foo").apply { mkdirs() }
        val hiddenDir = File(tempFolder.root, ".hidden").apply { mkdirs() }

        createValidMp3(File(musicDir, "song1.mp3"))
        createValidFlac(File(musicDir, "song2.flac"))
        createValidMp3(File(excludedDir, "ignored1.mp3"))
        createValidMp3(File(hiddenDir, "ignored2.mp3"))

        val tracks = scanner.scan(
            scanMode = ScanMode.FULL_STORAGE,
            storageRoot = tempFolder.root
        )
        assertEquals(2, tracks.size)
        assertTrue(tracks.any { it.fileName == "song1.mp3" })
        assertTrue(tracks.any { it.fileName == "song2.flac" })
    }

    @Test
    fun audioSpecs_andIncrementalCache_andShortTrackFilter_workAsExpected() = runTest {
        val repo = AudioTagRepository(PassthroughCoverCompressor())
        val cacheFile = File(tempFolder.root, "index_cache.json")
        val cache = LibraryIndexCache(cacheFile)
        val scanner = LibraryScanner(repo, cache)

        val musicDir = File(tempFolder.root, "Music").apply { mkdirs() }
        val flac = File(musicDir, "sample.flac")
        createValidFlac(flac)

        val firstScan = scanner.scan(
            scanMode = ScanMode.FULL_STORAGE,
            storageRoot = tempFolder.root
        )
        assertEquals(1, firstScan.size)
        val t = firstScan.first()
        assertEquals("FLAC", t.format)
        assertEquals(44100, t.sampleRateHz)
        assertEquals(16, t.bitsPerSample)
        assertTrue(t.fileSizeBytes > 1024L)
        assertTrue(cacheFile.isFile)

        // Hydrate from cache without scanning
        val cachedTracks = cache.loadTracks()
        assertEquals(1, cachedTracks.size)
        assertEquals("FLAC", cachedTracks.first().format)
        assertEquals(44100, cachedTracks.first().sampleRateHz)

        // Short track (< 60s) predicate checks
        val shortTrack = t.copy(durationMs = 45_000L)
        val exactMinuteTrack = t.copy(durationMs = 60_000L)
        val unknownDurationTrack = t.copy(durationMs = 0L)
        assertTrue(shortTrack.isShortTrack)
        assertFalse(exactMinuteTrack.isShortTrack)
        assertFalse(unknownDurationTrack.isShortTrack)
    }
}
