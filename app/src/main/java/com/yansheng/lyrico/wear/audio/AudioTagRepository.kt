package com.yansheng.lyrico.wear.audio

import com.yansheng.lyrico.wear.core.SongMatcher
import com.yansheng.lyrico.wear.model.LocalTrack
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.WriteOptions
import com.yansheng.lyrico.wear.model.WriteResult
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.flac.FlacTag
import org.jaudiotagger.tag.images.AndroidArtwork
import org.jaudiotagger.tag.reference.ID3V2Version
import org.jaudiotagger.tag.reference.PictureTypes
import java.io.File
import java.util.logging.Level
import java.util.logging.Logger

class AudioTagRepository(
    private val coverCompressor: CoverCompressor = AndroidCoverCompressor()
) {
    init {
        configureJAudioTagger()
    }

    companion object {
        val SUPPORTED_EXTENSIONS = setOf("mp3", "flac", "m4a", "ogg", "opus")

        fun configureJAudioTagger() {
            val opts = TagOptionSingleton.getInstance()
            opts.isAndroid = true
            opts.setID3V2Version(ID3V2Version.ID3_V23)
            opts.isPadNumbers = false
            Logger.getLogger("org.jaudiotagger").level = Level.OFF
        }

        fun sidecarLrcFile(audioFile: File): File {
            val parent = audioFile.parentFile ?: File(".")
            return File(parent, "${audioFile.nameWithoutExtension}.lrc")
        }
    }

    fun readTrack(file: File): LocalTrack {
        val lrcFile = sidecarLrcFile(file)
        val hasSidecar = lrcFile.isFile && lrcFile.length() > 8L
        val fileSize = file.length().coerceAtLeast(0L)
        val extFormat = file.extension.uppercase()

        return try {
            val audioFile = AudioFileIO.read(file)
            val tag = audioFile.tag
            val header = audioFile.audioHeader

            val rawTitle = tag?.getFirst(FieldKey.TITLE)?.trim().orEmpty()
            val rawArtist = tag?.getFirst(FieldKey.ARTIST)?.trim().orEmpty()
            val rawAlbum = tag?.getFirst(FieldKey.ALBUM)?.trim().orEmpty()
            val rawLyrics = tag?.getFirst(FieldKey.LYRICS)?.trim().orEmpty()
            // Zero-copy artwork presence check during library scan
            val hasCover = runCatching { tag?.artworkList?.isNotEmpty() == true }.getOrDefault(false)
            val durationMs = ((header?.trackLength ?: 0) * 1000L).coerceAtLeast(0L)

            val bitrateKbps = runCatching { header?.bitRateAsNumber?.toInt()?.coerceAtLeast(0) ?: 0 }.getOrDefault(0)
            val isVbr = runCatching { header?.isVariableBitRate == true }.getOrDefault(false)
            val sampleRateHz = runCatching { header?.sampleRateAsNumber?.coerceAtLeast(0) ?: 0 }.getOrDefault(0)
            val bitsPerSample = runCatching { header?.bitsPerSample?.takeIf { it > 0 } ?: 0 }.getOrDefault(0)
            val channels = formatChannels(runCatching { header?.channels }.getOrNull())
            val format = normalizeFormat(extFormat, runCatching { header?.format }.getOrNull())

            val displayTitle = rawTitle.ifBlank { SongMatcher.cleanRawTitle(file.nameWithoutExtension) }
            val unknownArtist = SongMatcher.isUnknownArtist(rawArtist)

            LocalTrack(
                filePath = file.absolutePath,
                fileName = file.name,
                title = displayTitle,
                artist = if (unknownArtist) "未知歌手" else rawArtist,
                album = rawAlbum,
                durationMs = durationMs,
                hasEmbeddedCover = hasCover,
                hasEmbeddedLyrics = rawLyrics.length >= 8,
                hasSidecarLrc = hasSidecar,
                isUnknownArtist = unknownArtist,
                format = format,
                bitrateKbps = bitrateKbps,
                isVbr = isVbr,
                sampleRateHz = sampleRateHz,
                bitsPerSample = bitsPerSample,
                channels = channels,
                fileSizeBytes = fileSize
            )
        } catch (_: Throwable) {
            // Fallback when file has no readable tag or unsupported variant
            LocalTrack(
                filePath = file.absolutePath,
                fileName = file.name,
                title = SongMatcher.cleanRawTitle(file.nameWithoutExtension),
                artist = "未知歌手",
                album = "",
                durationMs = 0L,
                hasEmbeddedCover = false,
                hasEmbeddedLyrics = false,
                hasSidecarLrc = hasSidecar,
                isUnknownArtist = true,
                format = extFormat,
                fileSizeBytes = fileSize
            )
        }
    }

    /**
     * Lazily read embedded artwork bytes only when user opens a track detail screen.
     */
    fun readEmbeddedCoverBytes(file: File): ByteArray? {
        return try {
            val af = AudioFileIO.read(file)
            af.tag?.firstArtwork?.binaryData?.takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Lazily read existing local lyrics (embedded tag preferred, then sidecar .lrc) for preview.
     */
    fun readLocalLyrics(file: File): String? {
        val embedded = runCatching {
            AudioFileIO.read(file).tag?.getFirst(FieldKey.LYRICS)?.trim()
        }.getOrNull()
        if (!embedded.isNullOrBlank() && embedded.length >= 8) return embedded

        val sidecar = sidecarLrcFile(file)
        if (sidecar.isFile && sidecar.length() > 8L) {
            return runCatching { sidecar.readText(Charsets.UTF_8).trim() }
                .getOrNull()
                ?.takeIf { it.length >= 8 }
        }
        return null
    }

    private fun normalizeFormat(ext: String, headerFormat: String?): String {
        if (ext.isNotBlank()) return ext
        val raw = headerFormat?.trim().orEmpty()
        return when {
            raw.contains("FLAC", ignoreCase = true) -> "FLAC"
            raw.contains("MPEG", ignoreCase = true) || raw.contains("MP3", ignoreCase = true) -> "MP3"
            raw.contains("AAC", ignoreCase = true) || raw.contains("MP4", ignoreCase = true) -> "M4A"
            raw.contains("OPUS", ignoreCase = true) -> "OPUS"
            raw.contains("OGG", ignoreCase = true) || raw.contains("VORBIS", ignoreCase = true) -> "OGG"
            else -> raw.take(6).uppercase()
        }
    }

    private fun formatChannels(raw: String?): String {
        val v = raw?.trim().orEmpty().lowercase()
        return when {
            v.isBlank() -> ""
            v == "1" || v.contains("mono") -> "单声道"
            v == "2" || v.contains("stereo") -> "立体声"
            v.toIntOrNull() != null -> "${v}声道"
            else -> raw?.trim().orEmpty()
        }
    }

    fun writeEnrichment(
        audioFile: File,
        candidate: SongCandidate,
        lyrics: String?,
        rawCoverBytes: ByteArray?,
        options: WriteOptions
    ): WriteResult {
        if (!audioFile.isFile || !audioFile.canWrite()) {
            return WriteResult(success = false, error = "文件不可写: ${audioFile.name}")
        }

        var tagsWritten = false
        var coverWritten = false
        var embeddedLyricsWritten = false
        var sidecarLrcWritten = false
        var tagError: String? = null

        val needAudioTagTouch = options.writeTags || options.writeCover || options.writeEmbeddedLyrics
        if (needAudioTagTouch) {
            try {
                val af = AudioFileIO.read(audioFile)
                val tag = af.tagOrCreateAndSetDefault
                var dirty = false

                if (options.writeTags) {
                    val curTitle = tag.getFirst(FieldKey.TITLE).trim()
                    val curArtist = tag.getFirst(FieldKey.ARTIST).trim()
                    val curAlbum = tag.getFirst(FieldKey.ALBUM).trim()
                    val looksLikeFilenameTitle = curTitle.contains(" - ") && SongMatcher.isUnknownArtist(curArtist)

                    // Overwrite song title (歌名) when forceOverwrite is enabled, or when missing / raw "artist - title" filename
                    if (candidate.title.isNotBlank() && (options.forceOverwrite || curTitle.isBlank() || looksLikeFilenameTitle)) {
                        tag.setField(FieldKey.TITLE, candidate.title)
                        tagsWritten = true
                        dirty = true
                    }
                    if (candidate.artist.isNotBlank() && (options.forceOverwrite || SongMatcher.isUnknownArtist(curArtist))) {
                        tag.setField(FieldKey.ARTIST, candidate.artist)
                        tagsWritten = true
                        dirty = true
                    }
                    if (candidate.album.isNotBlank() && (options.forceOverwrite || curAlbum.isBlank())) {
                        tag.setField(FieldKey.ALBUM, candidate.album)
                        tagsWritten = true
                        dirty = true
                    }
                    if (candidate.date.length >= 4) {
                        val curYear = tag.getFirst(FieldKey.YEAR).trim()
                        if (options.forceOverwrite || curYear.isBlank()) {
                            runCatching {
                                tag.setField(FieldKey.YEAR, candidate.date.take(4))
                                dirty = true
                            }
                        }
                    }
                }

                if (options.writeEmbeddedLyrics && !lyrics.isNullOrBlank()) {
                    val curLyrics = tag.getFirst(FieldKey.LYRICS).trim()
                    if (options.forceOverwrite || curLyrics.length < 8) {
                        tag.setField(FieldKey.LYRICS, lyrics)
                        embeddedLyricsWritten = true
                        dirty = true
                    }
                }

                if (options.writeCover && rawCoverBytes != null && rawCoverBytes.isNotEmpty()) {
                    val hasExistingCover = (tag.firstArtwork?.binaryData?.isNotEmpty() == true)
                    if (options.forceOverwrite || !hasExistingCover) {
                        val compressed = coverCompressor.compressToJpeg(rawCoverBytes, maxDimension = 500, quality = 85)
                        if (compressed != null && compressed.jpegBytes.isNotEmpty()) {
                            tag.deleteArtworkField()
                            if (tag is FlacTag) {
                                tag.setField(
                                    tag.createArtworkField(
                                        compressed.jpegBytes,
                                        PictureTypes.DEFAULT_ID,
                                        compressed.mimeType,
                                        "",
                                        compressed.width,
                                        compressed.height,
                                        24,
                                        0
                                    )
                                )
                            } else {
                                val artwork = AndroidArtwork().apply {
                                    binaryData = compressed.jpegBytes
                                    mimeType = compressed.mimeType
                                    description = ""
                                    pictureType = PictureTypes.DEFAULT_ID
                                    isLinked = false
                                    width = compressed.width
                                    height = compressed.height
                                }
                                tag.setField(artwork)
                            }
                            coverWritten = true
                            dirty = true
                        }
                    }
                }

                if (dirty) {
                    af.commit()
                }
            } catch (t: Throwable) {
                tagError = t.message ?: t.javaClass.simpleName
            }
        }

        if (options.writeSidecarLrc && !lyrics.isNullOrBlank()) {
            try {
                val lrcFile = sidecarLrcFile(audioFile)
                val exists = lrcFile.isFile && lrcFile.length() > 8L
                if (options.forceOverwrite || !exists) {
                    lrcFile.writeText(lyrics, Charsets.UTF_8)
                    sidecarLrcWritten = true
                }
            } catch (t: Throwable) {
                if (tagError == null) tagError = "写入 .lrc 失败: ${t.message}"
            }
        }

        val anythingWritten = tagsWritten || coverWritten || embeddedLyricsWritten || sidecarLrcWritten
        return when {
            tagError != null && !anythingWritten -> WriteResult(success = false, error = tagError)
            !anythingWritten -> WriteResult(
                success = true,
                skippedReason = "已有完整信息（未开启强制覆盖）"
            )
            else -> WriteResult(
                success = true,
                tagsWritten = tagsWritten,
                coverWritten = coverWritten,
                embeddedLyricsWritten = embeddedLyricsWritten,
                sidecarLrcWritten = sidecarLrcWritten,
                error = tagError
            )
        }
    }
}
