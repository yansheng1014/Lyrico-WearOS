package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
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
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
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

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            if (state.selectedCandidate != null) {
                EdgeButton(
                    enabled = !state.isWriting && !state.isFetchingLyric,
                    onClick = onWriteNow
                ) {
                    Text(if (state.isWriting) "写入中..." else "写入落盘")
                }
            }
        }
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .wearRotaryScroll(listState),
            state = listState,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 36.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 1)
        ) {
            if (track == null) {
                item { Text("未选择曲目") }
                return@ScalingLazyColumn
            }

            item {
                ListHeader {
                    Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            item {
                TitleCard(
                    onClick = { onManualSearch(state.searchQuery) },
                    title = { Text("关键词") }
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

            item {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (state.isSearching) "匹配中..." else "搜索匹配", maxLines = 1) },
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
                    ListHeader { Text("候选") }
                }
                items(state.candidates.take(5), key = { it.candidate.id }) { scored ->
                    val cand = scored.candidate
                    val selected = state.selectedCandidate?.id == cand.id
                    if (selected) {
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(cand.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            secondaryLabel = { Text("${cand.source.label} · ${cand.artist}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = { onSelectCandidate(cand) }
                        )
                    } else {
                        FilledTonalButton(
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(cand.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            secondaryLabel = { Text("${cand.source.label} · ${cand.artist}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = { onSelectCandidate(cand) }
                        )
                    }
                }
            }

            if (state.selectedCandidate != null) {
                item {
                    val fetched = state.fetchedLyric
                    val title = when {
                        state.isFetchingLyric -> "加载歌词..."
                        fetched?.hasWordSync == true -> "逐字歌词"
                        !fetched?.lrc.isNullOrBlank() -> "逐行歌词"
                        else -> "无歌词"
                    }
                    val lines = LrcProcessor.lyricsPreviewLines(fetched?.lrc, maxLines = 3)
                    TitleCard(
                        onClick = {},
                        title = {
                            Text(
                                text = title,
                                color = if (fetched?.hasWordSync == true) LyricoColors.Secondary else MaterialTheme.colorScheme.primary
                            )
                        }
                    ) {
                        Text(
                            text = if (lines.isEmpty()) "可写入标签与封面" else lines.joinToString("\n"),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                item { ListHeader { Text("写入项") } }
                item {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.writeTags,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(writeTags = c) } },
                        label = { Text("歌名/歌手/专辑", maxLines = 1) }
                    )
                }
                item {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.writeCover,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(writeCover = c) } },
                        label = { Text("内嵌封面", maxLines = 1) }
                    )
                }
                item {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.writeEmbeddedLyrics,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(writeEmbeddedLyrics = c) } },
                        label = { Text("内嵌歌词", maxLines = 1) }
                    )
                }
                item {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.writeSidecarLrc,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(writeSidecarLrc = c) } },
                        label = { Text("同名 .lrc", maxLines = 1) }
                    )
                }
                item {
                    SwitchButton(
                        modifier = Modifier.fillMaxWidth(),
                        checked = state.writeOptions.forceOverwrite,
                        onCheckedChange = { c -> onUpdateWriteOptions { it.copy(forceOverwrite = c) } },
                        label = { Text("覆盖已有", maxLines = 1) }
                    )
                }

                if (!state.writeStatus.isNullOrBlank()) {
                    item {
                        Text(
                            text = state.writeStatus,
                            color = if (state.writeStatus.startsWith("写入失败")) LyricoColors.Error else LyricoColors.Secondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
