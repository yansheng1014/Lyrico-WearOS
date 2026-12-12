package com.yansheng.lyrico.wear.audio

import com.yansheng.lyrico.wear.data.CachedTrackEntry
import com.yansheng.lyrico.wear.data.LibraryIndexCache
import com.yansheng.lyrico.wear.model.LocalTrack
import com.yansheng.lyrico.wear.model.ScanMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

class LibraryScanner(
    private val tagRepo: AudioTagRepository,
    private val indexCache: LibraryIndexCache? = null
) {
    companion object {
        const val STORAGE_ROOT = "/storage/emulated/0"
        private const val SCAN_CONCURRENCY = 3

        val DEFAULT_COMMON_DIRS = listOf(
            "$STORAGE_ROOT/Music",
            "$STORAGE_ROOT/Download",
            "$STORAGE_ROOT/Downloads",
            "$STORAGE_ROOT/netease/cloudmusic/Music",
            "$STORAGE_ROOT/qqmusic/song",
            "$STORAGE_ROOT/kgmusic/download",
            "$STORAGE_ROOT/KuwoMusic/music"
        )

        private val EXCLUDED_SEGMENTS = setOf(
            "Android/data",
            "Android/obb",
            "Android/media",
            ".thumbnails",
            "Notifications",
            "Ringtones",
            "Alarms"
        )
    }

    suspend fun scan(
        scanMode: ScanMode = ScanMode.COMMON_DIRS,
        customDirs: List<String> = emptyList(),
        storageRoot: File = File(STORAGE_ROOT),
        onProgress: ((scannedFiles: Int) -> Unit)? = null
    ): List<LocalTrack> = withContext(Dispatchers.IO) {
        val roots = when {
            customDirs.isNotEmpty() -> customDirs.map { File(it) }
            scanMode == ScanMode.FULL_STORAGE -> listOf(storageRoot)
            else -> DEFAULT_COMMON_DIRS.map { File(it) }
        }.filter { it.exists() && it.isDirectory }

        val audioFiles = linkedSetOf<String>()
        for (dir in roots) {
            coroutineContext.ensureActive()
            collectAudioFiles(dir, audioFiles)
        }

        val sortedPaths = audioFiles.sorted()
        val total = sortedPaths.size
        val cachedMap = indexCache?.loadMap().orEmpty()
        val semaphore = Semaphore(SCAN_CONCURRENCY)
        val completed = AtomicInteger(0)

        val entries = coroutineScope {
            sortedPaths.map { path ->
                async {
                    semaphore.withPermit {
                        coroutineContext.ensureActive()
                        val file = File(path)
                        val mtime = file.lastModified()
                        val size = file.length()
                        val lrcFile = AudioTagRepository.sidecarLrcFile(file)
                        val lrcMtime = if (lrcFile.isFile) lrcFile.lastModified() else 0L

                        val hit = cachedMap[path]
                        val entry = if (
                            hit != null &&
                            hit.fileMtime == mtime &&
                            hit.fileSize == size &&
                            hit.lrcMtime == lrcMtime
                        ) {
                            hit
                        } else {
                            val track = tagRepo.readTrack(file)
                            CachedTrackEntry(
                                track = track,
                                fileMtime = mtime,
                                fileSize = size,
                                lrcMtime = lrcMtime
                            )
                        }
                        val done = completed.incrementAndGet()
                        if (done % 6 == 0 || done == total) {
                            onProgress?.invoke(done)
                        }
                        entry
                    }
                }
            }.awaitAll()
        }

        indexCache?.saveEntries(entries)

        entries.map { it.track }.sortedWith(
            compareByDescending<LocalTrack> { it.needsEnrichment }
                .thenBy { it.title.lowercase() }
        )
    }

    private fun collectAudioFiles(dir: File, out: MutableSet<String>, depth: Int = 0) {
        if (depth > 8) return
        val path = dir.absolutePath
        if (EXCLUDED_SEGMENTS.any { path.contains("/$it") }) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            val name = child.name
            if (name.startsWith(".")) continue
            if (child.isDirectory) {
                collectAudioFiles(child, out, depth + 1)
            } else if (child.isFile) {
                val ext = child.extension.lowercase()
                if (ext in AudioTagRepository.SUPPORTED_EXTENSIONS && child.length() > 1024L) {
                    out.add(child.absolutePath)
                }
            }
        }
    }
}
