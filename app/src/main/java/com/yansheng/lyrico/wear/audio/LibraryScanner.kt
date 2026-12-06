package com.yansheng.lyrico.wear.audio

import com.yansheng.lyrico.wear.model.LocalTrack
import com.yansheng.lyrico.wear.model.ScanMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

class LibraryScanner(
    private val tagRepo: AudioTagRepository
) {
    companion object {
        const val STORAGE_ROOT = "/storage/emulated/0"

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
            collectAudioFiles(dir, audioFiles)
        }

        val tracks = mutableListOf<LocalTrack>()
        audioFiles.sorted().forEachIndexed { idx, path ->
            coroutineContext.ensureActive()
            tracks.add(tagRepo.readTrack(File(path)))
            if ((idx + 1) % 5 == 0 || idx + 1 == audioFiles.size) {
                onProgress?.invoke(idx + 1)
            }
        }
        tracks.sortedWith(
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
