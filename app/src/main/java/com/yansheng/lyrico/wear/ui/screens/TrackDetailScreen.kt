package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.TitleCard
import androidx.wear.compose.material.ToggleChip
import androidx.wear.compose.material.ToggleChipDefaults
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import com.yansheng.lyrico.wear.core.LrcProcessor
import com.yansheng.lyrico.wear.model.SongCandidate
import com.yansheng.lyrico.wear.model.WriteOptions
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

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(LyricoColors.Background)
                .wearRotaryScroll(listState),
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 1)
        ) {
            if (track == null) {
                item {
                    Text("未选择曲目", style = MaterialTheme.typography.body2, color = LyricoColors.OnSurfaceMuted)
                }
                return@ScalingLazyColumn
            }

            item {
                ListHeader {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.title3,
                        color = LyricoColors.OnBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                TitleCard(
                    onClick = { onManualSearch(state.searchQuery) },
                    title = { Text("关键词", style = MaterialTheme.typography.caption2, color = LyricoColors.Primary) }
                ) {
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.body2.copy(color = LyricoColors.OnBackground),
                        cursorBrush = SolidColor(LyricoColors.Primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (state.isSearching) "匹配中..." else "搜索匹配", maxLines = 1) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(ChipDefaults.IconSize)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    onClick = {
                        if (state.searchQuery.isBlank()) onAutoSearch() else onManualSearch(state.searchQuery)
                    }
                )
            }

            if (state.isSearching) {
                item { CircularProgressIndicator(modifier = Modifier.padding(vertical = 8.dp)) }
            }

            if (state.candidates.isNotEmpty()) {
                item {
                    ListHeader {
                        Text("候选", style = MaterialTheme.typography.caption1, color = LyricoColors.Primary)
                    }
                }
                items(state.candidates.take(5), key = { it.candidate.id }) { scored ->
                    val cand = scored.candidate
                    val selected = state.selectedCandidate?.id == cand.id
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        colors = if (selected) ChipDefaults.primaryChipColors() else ChipDefaults.secondaryChipColors(),
                        icon = {
                            Icon(
                                imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(ChipDefaults.IconSize)
                            )
                        },
                        label = { Text(cand.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = {
                            Text(
                                text = "${cand.source.label} · ${cand.artist}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        onClick = { onSelectCandidate(cand) }
                    )
                }
            }

            if (state.selectedCandidate != null) {
                item {
                    val fetched = state.fetchedLyric
                    val previewTitle = when {
                        state.isFetchingLyric -> "加载歌词..."
                        fetched?.hasWordSync == true -> "逐字歌词"
                        !fetched?.lrc.isNullOrBlank() -> "逐行歌词"
                        else -> "无歌词"
                    }
                    val previewLines = LrcProcessor.lyricsPreviewLines(fetched?.lrc, maxLines = 3)
                    TitleCard(
                        onClick = {},
                        title = {
                            Text(
                                text = previewTitle,
                                style = MaterialTheme.typography.caption2,
                                color = if (fetched?.hasWordSync == true) LyricoColors.Secondary else LyricoColors.Primary
                            )
                        }
                    ) {
                        Text(
                            text = if (previewLines.isEmpty()) "可继续写入标签与封面" else previewLines.joinToString("\n"),
                            style = MaterialTheme.typography.caption2,
                            color = LyricoColors.OnSurfaceMuted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                item {
                    ListHeader {
                        Text("写入项", style = MaterialTheme.typography.caption1, color = LyricoColors.Primary)
                    }
                }
                item {
                    NativeToggle("歌名/歌手/专辑", state.writeOptions.writeTags) { c ->
                        onUpdateWriteOptions { it.copy(writeTags = c) }
                    }
                }
                item {
                    NativeToggle("内嵌封面", state.writeOptions.writeCover) { c ->
                        onUpdateWriteOptions { it.copy(writeCover = c) }
                    }
                }
                item {
                    NativeToggle("内嵌歌词", state.writeOptions.writeEmbeddedLyrics) { c ->
                        onUpdateWriteOptions { it.copy(writeEmbeddedLyrics = c) }
                    }
                }
                item {
                    NativeToggle("同名 .lrc", state.writeOptions.writeSidecarLrc) { c ->
                        onUpdateWriteOptions { it.copy(writeSidecarLrc = c) }
                    }
                }
                item {
                    NativeToggle("覆盖已有", state.writeOptions.forceOverwrite) { c ->
                        onUpdateWriteOptions { it.copy(forceOverwrite = c) }
                    }
                }

                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isWriting && !state.isFetchingLyric,
                        label = { Text(if (state.isWriting) "写入中..." else "写入落盘", maxLines = 1) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(ChipDefaults.IconSize)
                            )
                        },
                        colors = ChipDefaults.primaryChipColors(),
                        onClick = onWriteNow
                    )
                }

                if (!state.writeStatus.isNullOrBlank()) {
                    item {
                        Text(
                            text = state.writeStatus,
                            style = MaterialTheme.typography.caption2,
                            color = if (state.writeStatus.startsWith("写入失败")) LyricoColors.Error else LyricoColors.Secondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NativeToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ToggleChip(
        modifier = Modifier.fillMaxWidth(),
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        toggleControl = {
            Icon(
                imageVector = ToggleChipDefaults.switchIcon(checked = checked),
                contentDescription = null
            )
        }
    )
}
