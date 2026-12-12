package com.yansheng.lyrico.wear.model

import java.util.Locale

enum class SourceId(val id: String, val label: String, val isDomestic: Boolean = true) {
    NETEASE("netease", "网易云", true),
    QQ("qq", "QQ音乐", true),
    KUGOU("kugou", "酷狗", true),
    KUWO("kuwo", "酷我", true),
    LRCLIB("lrclib", "LRCLIB", false);

    companion object {
        val DEFAULT_ORDER = listOf(NETEASE, QQ, KUGOU, KUWO, LRCLIB)

        fun fromId(id: String): SourceId? = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

enum class LangMode(val id: String, val label: String) {
    BILINGUAL("bilingual", "原文+译文"),
    ORIGINAL("original", "仅原文"),
    TRILINGUAL("trilingual", "三语");

    fun next(): LangMode = when (this) {
        BILINGUAL -> ORIGINAL
        ORIGINAL -> TRILINGUAL
        TRILINGUAL -> BILINGUAL
    }

    companion object {
        fun fromId(id: String?): LangMode = entries.firstOrNull { it.id == id } ?: BILINGUAL
    }
}

enum class ScanMode(val id: String, val label: String) {
    COMMON_DIRS("common", "常用目录"),
    FULL_STORAGE("full", "全盘扫描");

    fun next(): ScanMode = when (this) {
        COMMON_DIRS -> FULL_STORAGE
        FULL_STORAGE -> COMMON_DIRS
    }

    companion object {
        fun fromId(id: String?): ScanMode = entries.firstOrNull { it.id == id } ?: COMMON_DIRS
    }
}

data class WriteOptions(
    val writeTags: Boolean = true,
    val writeCover: Boolean = true,
    val writeEmbeddedLyrics: Boolean = true,
    val writeSidecarLrc: Boolean = true,
    val forceOverwrite: Boolean = false
)

data class AppSettings(
    val sourceOrder: List<SourceId> = SourceId.DEFAULT_ORDER,
    val wordSync: Boolean = true,
    val langMode: LangMode = LangMode.BILINGUAL,
    val writeOptions: WriteOptions = WriteOptions(),
    val scanMode: ScanMode = ScanMode.COMMON_DIRS,
    val customScanDirs: List<String> = emptyList(),
    val excludeShortTracks: Boolean = true,
    val disclaimerAccepted: Boolean = false
)

data class LocalTrack(
    val filePath: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val hasEmbeddedCover: Boolean,
    val hasEmbeddedLyrics: Boolean,
    val hasSidecarLrc: Boolean,
    val isUnknownArtist: Boolean,
    val format: String = "",
    val bitrateKbps: Int = 0,
    val isVbr: Boolean = false,
    val sampleRateHz: Int = 0,
    val bitsPerSample: Int = 0,
    val channels: String = "",
    val fileSizeBytes: Long = 0L
) {
    val hasAnyLyrics: Boolean get() = hasEmbeddedLyrics || hasSidecarLrc
    val needsEnrichment: Boolean get() = !hasAnyLyrics || !hasEmbeddedCover || isUnknownArtist || album.isBlank()
    val isShortTrack: Boolean get() = durationMs in 1L until 60_000L

    val missingBadges: List<String>
        get() = buildList {
            if (!hasAnyLyrics) add("缺歌词")
            if (!hasEmbeddedCover) add("缺封面")
            if (isUnknownArtist) add("未知歌手")
        }

    val formattedDuration: String
        get() {
            if (durationMs <= 0L) return "--:--"
            val totalSec = durationMs / 1000L
            val min = totalSec / 60L
            val sec = totalSec % 60L
            return String.format(Locale.US, "%02d:%02d", min, sec)
        }

    val formattedSampleRate: String
        get() = when {
            sampleRateHz <= 0 -> ""
            sampleRateHz % 1000 == 0 -> "${sampleRateHz / 1000} kHz"
            else -> String.format(Locale.US, "%.1f kHz", sampleRateHz / 1000.0)
        }

    val formattedFileSize: String
        get() = when {
            fileSizeBytes <= 0L -> ""
            fileSizeBytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", fileSizeBytes / (1024.0 * 1024.0))
            else -> "${(fileSizeBytes / 1024L).coerceAtLeast(1L)} KB"
        }

    val compactAudioTag: String
        get() = buildList {
            if (format.isNotBlank()) add(format)
            if (bitrateKbps > 0) add("${bitrateKbps}k")
        }.joinToString(" · ")
}

data class SongCandidate(
    val id: String,
    val rawId: String,
    val source: SourceId,
    val title: String,
    val artist: String,
    val album: String = "",
    val date: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val meta: Map<String, String> = emptyMap(),
    val score: Int = 0
)

data class LyricFetchResult(
    val candidate: SongCandidate,
    val lrc: String?,
    val hasWordSync: Boolean
)

data class WriteResult(
    val success: Boolean,
    val tagsWritten: Boolean = false,
    val coverWritten: Boolean = false,
    val embeddedLyricsWritten: Boolean = false,
    val sidecarLrcWritten: Boolean = false,
    val skippedReason: String? = null,
    val error: String? = null
)

data class BatchProgress(
    val isRunning: Boolean = false,
    val total: Int = 0,
    val processed: Int = 0,
    val succeeded: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val currentTrackName: String = "",
    val logs: List<String> = emptyList(),
    val finishedEventId: Long = 0L,
    val finishedSuccess: Boolean = true
)
