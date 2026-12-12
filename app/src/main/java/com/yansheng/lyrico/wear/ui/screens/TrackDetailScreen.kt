package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.ConfirmationDialogDefaults
import androidx.wear.compose.material3.Dialog
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FailureConfirmationDialog
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SuccessConfirmationDialog
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.confirmationDialogCurvedText
import com.yansheng.lyrico.wear.core.LrcProcessor
import com.yansheng.lyrico.wear.model.LocalTrack
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.WriteOptions
import com.yansheng.lyrico.wear.ui.CoverPreviewData
import com.yansheng.lyrico.wear.ui.TrackDetailUiState
import com.yansheng.lyrico.wear.ui.theme.LyricoColors
import com.yansheng.lyrico.wear.ui.wearRotaryScroll

@Composable
fun TrackDetailScreen(
    state: TrackDetailUiState,
    onQueryChange: (String) -> Unit,
    onAutoSearch: () -> Unit,
    onManualSearch: (String) -> Unit,
    onSelectCandidate: (SongCandidate) -> Unit,
    onUpdateWriteOptions: ((WriteOptions) -> WriteOptions) -> Unit,
    onWriteNow: () -> Unit
) {
    val listState = rememberScalingLazyListState()
    val track = state.track

    var showCoverDialog by remember { mutableStateOf(false) }
    var dialogShowCandidate by remember { mutableStateOf(true) }

    var showSuccessConfirm by remember { mutableStateOf(false) }
    var showFailureConfirm by remember { mutableStateOf(false) }
    var lastHandledWriteEvent by remember { mutableStateOf(state.writeEventId) }

    LaunchedEffect(state.writeEventId) {
        if (state.writeEventId != 0L && state.writeEventId != lastHandledWriteEvent) {
            lastHandledWriteEvent = state.writeEventId
            if (state.writeEventSuccess) {
                showSuccessConfirm = true
            } else {
                showFailureConfirm = true
            }
        }
    }

    val activeCover: CoverPreviewData? = state.candidateCover ?: state.localCover
    val showingCandidateCover = state.selectedCandidate != null &&
        (state.candidateCover != null || state.isLoadingCandidateCover)

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            if (state.selectedCandidate != null) {
                EdgeButton(
                    enabled = !state.isWriting && !state.isFetchingLyric,
                    onClick = onWriteNow
                ) {
                    if (state.isWriting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text("写入落盘")
                    }
                }
            }
        }
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .wearRotaryScroll(listState),
            state = listState,
            contentPadding = PaddingValues(
                start = 10.dp,
                end = 10.dp,
                top = 36.dp,
                bottom = if (state.selectedCandidate != null) 56.dp else 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 1)
        ) {
            if (track == null) {
                item(key = "none") { Text("未选择曲目") }
                return@ScalingLazyColumn
            }

            item(key = "title") {
                ListHeader {
                    Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Cover Preview Card (Local or Selected Candidate)
            item(key = "cover_preview") {
                CoverPreviewCard(
                    track = track,
                    selectedCandidate = state.selectedCandidate,
                    localCover = state.localCover,
                    candidateCover = state.candidateCover,
                    isLoading = if (showingCandidateCover) state.isLoadingCandidateCover else state.isLoadingLocalAssets,
                    showingCandidate = showingCandidateCover,
                    onClick = {
                        if (activeCover != null) {
                            dialogShowCandidate = state.candidateCover != null
                            showCoverDialog = true
                        }
                    }
                )
            }

            // Audio Specs Card (Format, Bitrate, Bit Depth, Sample Rate, Channels, Duration, Size)
            item(key = "audio_specs") {
                AudioSpecsCard(track = track)
            }

            // Local Lyrics Partial Preview (before searching, if local lyrics exist)
            if (!state.hasSearched && !state.localLyrics.isNullOrBlank()) {
                item(key = "local_lyrics") {
                    val localLines = remember(state.localLyrics) {
                        LrcProcessor.lyricsPreviewLines(state.localLyrics, maxLines = 3)
                    }
                    if (localLines.isNotEmpty()) {
                        TitleCard(
                            onClick = {},
                            title = {
                                Text(
                                    text = if (LrcProcessor.hasWordSyncTags(state.localLyrics)) "本地逐字歌词" else "本地歌词",
                                    color = LyricoColors.Secondary
                                )
                            }
                        ) {
                            Text(
                                text = localLines.joinToString("\n"),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Search Keyword Card
            item(key = "keyword") {
                TitleCard(
                    onClick = { onManualSearch(state.searchQuery) },
                    title = { Text("搜索关键词") }
                ) {
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Manual Search Trigger Button (NO automatic search on track open)
            item(key = "search_btn") {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isSearching,
                    icon = {
                        if (state.isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = "搜索")
                        }
                    },
                    label = {
                        Text(
                            text = if (state.hasSearched) "重新搜索" else "搜索歌词与封面",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    onClick = {
                        val trimmed = state.searchQuery.trim()
                        val defaultKey = if (track.isUnknownArtist) track.title else "${track.title} ${track.artist}".trim()
                        if (trimmed.isBlank() || trimmed == defaultKey) {
                            onAutoSearch()
                        } else {
                            onManualSearch(trimmed)
                        }
                    }
                )
            }

            if (state.isSearching) {
                item(key = "searching_spinner") {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .size(36.dp),
                        strokeWidth = 3.5.dp
                    )
                }
            } else if (state.hasSearched && state.candidates.isEmpty()) {
                item(key = "no_candidates") {
                    Text(
                        text = "未找到匹配结果，可改关键词重试",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            } else if (state.candidates.isNotEmpty()) {
                item(key = "candidates_header") {
                    ListHeader { Text("匹配候选 · ${state.candidates.size}") }
                }
                items(
                    items = state.candidates.take(6),
                    key = { it.id }
                ) { cand ->
                    val isSelected = state.selectedCandidate?.id == cand.id
                    val subtitle = "${cand.source.label} · ${cand.artist}"
                    if (isSelected) {
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(cand.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            secondaryLabel = { Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = { onSelectCandidate(cand) }
                        )
                    } else {
                        FilledTonalButton(
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(cand.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            secondaryLabel = { Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = { onSelectCandidate(cand) }
                        )
                    }
                }
            }

            if (state.selectedCandidate != null) {
                item(key = "lyric_preview") {
                    val fetched = state.fetchedLyric
                    val title = when {
                        state.isFetchingLyric -> "加载歌词"
                        fetched?.hasWordSync == true -> "逐字歌词"
                        !fetched?.lrc.isNullOrBlank() -> "逐行歌词"
                        else -> "无歌词"
                    }
                    val lines = remember(fetched?.lrc) {
                        LrcProcessor.lyricsPreviewLines(fetched?.lrc, maxLines = 3)
                    }
                    TitleCard(
                        onClick = {},
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = title,
                                    color = if (fetched?.hasWordSync == true) LyricoColors.Secondary else MaterialTheme.colorScheme.primary
                                )
                                if (state.isFetchingLyric) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                        }
                    ) {
                        Text(
                            text = when {
                                state.isFetchingLyric -> "正在拉取歌词预览..."
                                lines.isEmpty() -> "可写入标签与封面"
                                else -> lines.joinToString("\n")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                item(key = "write_header") { ListHeader { Text("写入项") } }
                item(key = "opt_tags") {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.writeTags,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(writeTags = c) } },
                        label = { Text("歌名/歌手/专辑", maxLines = 1) }
                    )
                }
                item(key = "opt_cover") {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.writeCover,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(writeCover = c) } },
                        label = { Text("内嵌封面", maxLines = 1) }
                    )
                }
                item(key = "opt_emb_lrc") {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.writeEmbeddedLyrics,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(writeEmbeddedLyrics = c) } },
                        label = { Text("内嵌歌词", maxLines = 1) }
                    )
                }
                item(key = "opt_sidecar") {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.writeSidecarLrc,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(writeSidecarLrc = c) } },
                        label = { Text("同名 .lrc", maxLines = 1) }
                    )
                }
                item(key = "opt_overwrite") {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.forceOverwrite,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(forceOverwrite = c) } },
                        label = { Text("覆盖已有", maxLines = 1) }
                    )
                }

                if (!state.writeStatus.isNullOrBlank()) {
                    item(key = "write_status") {
                        Text(
                            text = state.writeStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.writeStatus.startsWith("写入失败")) LyricoColors.Error else LyricoColors.Secondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    // Native Wear M3 Fullscreen Cover Preview & Compare Dialog
    Dialog(
        visible = showCoverDialog && activeCover != null,
        onDismissRequest = { showCoverDialog = false }
    ) {
        val hasBoth = state.candidateCover != null && state.localCover != null
        val displayCover = when {
            hasBoth -> if (dialogShowCandidate) state.candidateCover else state.localCover
            state.candidateCover != null -> state.candidateCover
            else -> state.localCover
        }
        val label = when {
            displayCover == state.candidateCover && state.selectedCandidate != null ->
                "${state.selectedCandidate.source.label} · ${displayCover?.width}×${displayCover?.height}"
            displayCover != null ->
                "本地封面 · ${displayCover.width}×${displayCover.height}"
            else -> "封面预览"
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LyricoColors.Background)
                .clickable { showCoverDialog = false },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (displayCover != null) {
                    Image(
                        bitmap = displayCover.image,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(132.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                }
                if (hasBoth) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (dialogShowCandidate) {
                            Button(
                                onClick = { dialogShowCandidate = true },
                                label = { Text("候选", maxLines = 1) }
                            )
                            FilledTonalButton(
                                onClick = { dialogShowCandidate = false },
                                label = { Text("本地", maxLines = 1) }
                            )
                        } else {
                            FilledTonalButton(
                                onClick = { dialogShowCandidate = true },
                                label = { Text("候选", maxLines = 1) }
                            )
                            Button(
                                onClick = { dialogShowCandidate = false },
                                label = { Text("本地", maxLines = 1) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Native Wear M3 Success & Failure Confirmation Dialogs
    val curvedStyle = ConfirmationDialogDefaults.curvedTextStyle
    SuccessConfirmationDialog(
        visible = showSuccessConfirm,
        onDismissRequest = { showSuccessConfirm = false },
        curvedText = { confirmationDialogCurvedText(text = "已写入", style = curvedStyle) }
    )
    FailureConfirmationDialog(
        visible = showFailureConfirm,
        onDismissRequest = { showFailureConfirm = false },
        curvedText = { confirmationDialogCurvedText(text = "写入失败", style = curvedStyle) }
    )
}

@Composable
private fun CoverPreviewCard(
    track: LocalTrack,
    selectedCandidate: SongCandidate?,
    localCover: CoverPreviewData?,
    candidateCover: CoverPreviewData?,
    isLoading: Boolean,
    showingCandidate: Boolean,
    onClick: () -> Unit
) {
    val cover = if (showingCandidate) candidateCover ?: localCover else localCover
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LyricoColors.SurfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp
                    )
                    cover != null -> Image(
                        bitmap = cover.image,
                        contentDescription = "专辑封面",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = "无封面",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                val heading = when {
                    showingCandidate && selectedCandidate != null -> "${selectedCandidate.source.label} · 新封面"
                    cover != null -> "本地封面"
                    else -> "无内嵌封面"
                }
                val detail = when {
                    isLoading -> "加载封面中..."
                    cover != null -> "${cover.width}×${cover.height}"
                    else -> track.artist
                }
                val hint = when {
                    candidateCover != null && localCover != null -> "点击放大/对比"
                    cover != null -> "点击放大预览"
                    else -> "搜索可补齐封面"
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (showingCandidate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (cover != null) LyricoColors.Secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AudioSpecsCard(track: LocalTrack) {
    val line1 = remember(track) {
        buildList {
            if (track.format.isNotBlank()) add(track.format)
            if (track.bitrateKbps > 0) {
                add(if (track.isVbr) "${track.bitrateKbps} kbps VBR" else "${track.bitrateKbps} kbps")
            }
            if (track.bitsPerSample > 0) add("${track.bitsPerSample}-bit")
        }.joinToString(" · ")
    }
    val line2 = remember(track) {
        buildList {
            if (track.formattedSampleRate.isNotBlank()) add(track.formattedSampleRate)
            if (track.channels.isNotBlank()) add(track.channels)
            add(track.formattedDuration)
        }.joinToString(" · ")
    }
    val line3 = remember(track) {
        buildList {
            if (track.formattedFileSize.isNotBlank()) add(track.formattedFileSize)
            add(if (track.hasEmbeddedLyrics) "内嵌词✓" else "无内嵌词")
            add(if (track.hasSidecarLrc) ".lrc✓" else "无.lrc")
        }.joinToString(" · ")
    }

    TitleCard(
        onClick = {},
        title = { Text("音频信息", color = MaterialTheme.colorScheme.primary) }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.artist + if (track.album.isNotBlank()) " · ${track.album}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (line1.isNotBlank()) {
                Text(
                    text = line1,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = line2,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = line3,
                style = MaterialTheme.typography.labelSmall,
                color = if (track.hasAnyLyrics) LyricoColors.Secondary else LyricoColors.Warning,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
