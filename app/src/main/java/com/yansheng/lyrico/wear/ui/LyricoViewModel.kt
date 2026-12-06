package com.yansheng.lyrico.wear.ui

import android.app.Application
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yansheng.lyrico.wear.audio.AudioTagRepository
import com.yansheng.lyrico.wear.audio.LibraryScanner
import com.yansheng.lyrico.wear.data.SettingsStore
import com.yansheng.lyrico.wear.model.AppSettings
import com.yansheng.lyrico.wear.model.BatchProgress
import com.yansheng.lyrico.wear.model.LocalTrack
import com.yansheng.lyrico.wear.model.LyricFetchResult
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.SourceId
import com.yansheng.lyrico.wear.model.WriteOptions
import com.yansheng.lyrico.wear.model.WriteResult
import com.yansheng.lyrico.wear.sources.LyricAggregator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class TrackDetailUiState(
    val track: LocalTrack? = null,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val candidates: List<SongCandidate> = emptyList(),
    val selectedCandidate: SongCandidate? = null,
    val isFetchingLyric: Boolean = false,
    val fetchedLyric: LyricFetchResult? = null,
    val writeOptions: WriteOptions = WriteOptions(),
    val isWriting: Boolean = false,
    val writeStatus: String? = null
)

class LyricoViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val tagRepo = AudioTagRepository()
    private val scanner = LibraryScanner(tagRepo)
    private val aggregator = LyricAggregator()

    private val _hasStorageAccess = MutableStateFlow(checkStorageManager())
    val hasStorageAccess: StateFlow<Boolean> = _hasStorageAccess.asStateFlow()

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _tracks = MutableStateFlow<List<LocalTrack>>(emptyList())
    val tracks: StateFlow<List<LocalTrack>> = _tracks.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _scannedCount = MutableStateFlow(0)
    val scannedCount: StateFlow<Int> = _scannedCount.asStateFlow()

    private val _onlyMissingFilter = MutableStateFlow(false)
    val onlyMissingFilter: StateFlow<Boolean> = _onlyMissingFilter.asStateFlow()

    private val _detailState = MutableStateFlow(TrackDetailUiState())
    val detailState: StateFlow<TrackDetailUiState> = _detailState.asStateFlow()

    private val _batchProgress = MutableStateFlow(BatchProgress())
    val batchProgress: StateFlow<BatchProgress> = _batchProgress.asStateFlow()

    private var scanJob: Job? = null
    private var batchJob: Job? = null

    fun checkStorageManager(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun refreshStoragePermission() {
        val granted = checkStorageManager()
        _hasStorageAccess.value = granted
        if (granted && _tracks.value.isEmpty() && !_isScanning.value) {
            scanLibrary()
        }
    }

    fun toggleMissingFilter() {
        _onlyMissingFilter.value = !_onlyMissingFilter.value
    }

    fun scanLibrary() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _isScanning.value = true
            _scannedCount.value = 0
            try {
                val cfg = _settings.value
                val result = scanner.scan(
                    scanMode = cfg.scanMode,
                    customDirs = cfg.customScanDirs
                ) { count ->
                    _scannedCount.value = count
                }
                _tracks.value = result
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun openTrack(filePath: String) {
        val track = _tracks.value.firstOrNull { it.filePath == filePath }
            ?: File(filePath).takeIf { it.isFile }?.let { tagRepo.readTrack(it) }
            ?: return
        val initialKeyword = if (track.isUnknownArtist) track.title else "${track.title} ${track.artist}".trim()
        _detailState.value = TrackDetailUiState(
            track = track,
            searchQuery = initialKeyword,
            writeOptions = _settings.value.writeOptions
        )
        searchForCurrentTrack(manualKeyword = null)
    }

    fun updateSearchQuery(query: String) {
        _detailState.update { it.copy(searchQuery = query) }
    }

    fun updateDetailWriteOptions(transform: (WriteOptions) -> WriteOptions) {
        _detailState.update { it.copy(writeOptions = transform(it.writeOptions)) }
    }

    fun searchForCurrentTrack(manualKeyword: String?) {
        val state = _detailState.value
        val track = state.track ?: return
        viewModelScope.launch {
            _detailState.update {
                it.copy(
                    isSearching = true,
                    writeStatus = null,
                    candidates = emptyList(),
                    selectedCandidate = null,
                    fetchedLyric = null
                )
            }
            val cfg = _settings.value
            val candidates = if (!manualKeyword.isNullOrBlank()) {
                aggregator.searchCandidates(
                    title = manualKeyword.trim(),
                    artist = "",
                    durationMs = track.durationMs,
                    settings = cfg,
                    includeFallbackAlways = true
                )
            } else {
                aggregator.searchCandidates(
                    title = track.title,
                    artist = if (track.isUnknownArtist) "" else track.artist,
                    durationMs = track.durationMs,
                    album = track.album,
                    settings = cfg,
                    includeFallbackAlways = false
                )
            }
            _detailState.update {
                it.copy(
                    isSearching = false,
                    candidates = candidates
                )
            }
            if (candidates.isNotEmpty()) {
                selectCandidate(candidates.first())
            }
        }
    }

    fun selectCandidate(candidate: SongCandidate) {
        viewModelScope.launch {
            _detailState.update {
                it.copy(
                    selectedCandidate = candidate,
                    isFetchingLyric = true,
                    fetchedLyric = null,
                    writeStatus = null
                )
            }
            val cfg = _settings.value
            val fetched = aggregator.fetchLyricsForCandidate(candidate, cfg.langMode, cfg.wordSync)
            _detailState.update {
                if (it.selectedCandidate?.id == candidate.id) {
                    it.copy(isFetchingLyric = false, fetchedLyric = fetched)
                } else it
            }
        }
    }

    fun writeSelectedCandidate() {
        val state = _detailState.value
        val track = state.track ?: return
        val candidate = state.selectedCandidate ?: return
        viewModelScope.launch {
            _detailState.update { it.copy(isWriting = true, writeStatus = "正在写入...") }
            val result = withContext(Dispatchers.IO) {
                val coverBytes = if (state.writeOptions.writeCover && !candidate.artworkUrl.isNullOrBlank()) {
                    aggregator.downloadArtworkBytes(candidate.artworkUrl)
                } else null
                tagRepo.writeEnrichment(
                    audioFile = File(track.filePath),
                    candidate = candidate,
                    lyrics = state.fetchedLyric?.lrc,
                    rawCoverBytes = coverBytes,
                    options = state.writeOptions
                )
            }
            notifyMediaScanner(track.filePath)
            val refreshed = withContext(Dispatchers.IO) { tagRepo.readTrack(File(track.filePath)) }
            _tracks.update { list -> list.map { if (it.filePath == refreshed.filePath) refreshed else it } }
            _detailState.update {
                it.copy(
                    track = refreshed,
                    isWriting = false,
                    writeStatus = formatWriteStatus(result)
                )
            }
        }
    }

    fun startBatchEnrichment() {
        if (_batchProgress.value.isRunning) return
        val cfg = _settings.value
        val targets = if (cfg.writeOptions.forceOverwrite) {
            _tracks.value
        } else {
            _tracks.value.filter { it.needsEnrichment }
        }
        if (targets.isEmpty()) {
            _batchProgress.value = BatchProgress(
                isRunning = false,
                total = 0,
                logs = listOf("没有需要补齐的歌曲")
            )
            return
        }

        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            _batchProgress.value = BatchProgress(
                isRunning = true,
                total = targets.size,
                logs = listOf("开始批量补齐 ${targets.size} 首歌曲...")
            )
            var processed = 0
            var succeeded = 0
            var skipped = 0
            var failed = 0
            val logs = mutableListOf<String>()

            try {
                for (track in targets) {
                    _batchProgress.update { it.copy(currentTrackName = track.title) }
                    val best = aggregator.autoMatchBest(
                        title = track.title,
                        artist = if (track.isUnknownArtist) "" else track.artist,
                        durationMs = track.durationMs,
                        album = track.album,
                        settings = cfg
                    )
                    if (best == null) {
                        skipped++
                        logs.add(0, "跳过(无匹配): ${track.title}")
                    } else {
                        val coverBytes = if (cfg.writeOptions.writeCover && !best.candidate.artworkUrl.isNullOrBlank()) {
                            aggregator.downloadArtworkBytes(best.candidate.artworkUrl)
                        } else null
                        val res = withContext(Dispatchers.IO) {
                            tagRepo.writeEnrichment(
                                audioFile = File(track.filePath),
                                candidate = best.candidate,
                                lyrics = best.lrc,
                                rawCoverBytes = coverBytes,
                                options = cfg.writeOptions
                            )
                        }
                        if (res.success && res.skippedReason == null) {
                            succeeded++
                            notifyMediaScanner(track.filePath)
                            val updated = withContext(Dispatchers.IO) { tagRepo.readTrack(File(track.filePath)) }
                            _tracks.update { list -> list.map { if (it.filePath == updated.filePath) updated else it } }
                            logs.add(0, "成功(${best.candidate.source.label}): ${track.title}")
                        } else if (res.success) {
                            skipped++
                            logs.add(0, "跳过: ${track.title}")
                        } else {
                            failed++
                            logs.add(0, "失败: ${track.title} (${res.error ?: "写入错误"})")
                        }
                    }
                    processed++
                    if (logs.size > 20) logs.removeAt(logs.lastIndex)
                    _batchProgress.update {
                        it.copy(
                            processed = processed,
                            succeeded = succeeded,
                            skipped = skipped,
                            failed = failed,
                            logs = logs.toList()
                        )
                    }
                }
            } catch (_: CancellationException) {
                logs.add(0, "已手动中止")
            } finally {
                _batchProgress.update {
                    it.copy(
                        isRunning = false,
                        currentTrackName = "",
                        logs = logs.toList()
                    )
                }
            }
        }
    }

    fun cancelBatchEnrichment() {
        batchJob?.cancel()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        settingsStore.save(next)
    }

    fun promoteSourceToTop(sourceId: SourceId) {
        updateSettings { cur ->
            val rest = cur.sourceOrder.filter { it != sourceId }
            cur.copy(sourceOrder = listOf(sourceId) + rest)
        }
    }

    private fun notifyMediaScanner(filePath: String) {
        try {
            val lrcPath = AudioTagRepository.sidecarLrcFile(File(filePath)).absolutePath
            MediaScannerConnection.scanFile(
                getApplication(),
                arrayOf(filePath, lrcPath),
                null,
                null
            )
        } catch (_: Throwable) {
            // Best-effort refresh
        }
    }

    private fun formatWriteStatus(result: WriteResult): String {
        if (!result.success) return "写入失败: ${result.error ?: "未知错误"}"
        if (result.skippedReason != null) return result.skippedReason
        val parts = buildList {
            if (result.tagsWritten) add("标签")
            if (result.coverWritten) add("封面")
            if (result.embeddedLyricsWritten) add("内嵌歌词")
            if (result.sidecarLrcWritten) add(".lrc")
        }
        return "已写入: ${parts.joinToString(" + ")}"
    }
}
