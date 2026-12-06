package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Switch
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.ToggleChip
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
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(LyricoColors.Background)
                .wearRotaryScroll(listState),
            state = listState,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 0)
        ) {
            if (track == null) {
                item {
                    Text("未加载曲目", color = LyricoColors.OnSurfaceMuted, fontSize = 12.sp)
                }
                return@ScalingLazyColumn
            }

            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = track.title,
                        color = LyricoColors.OnBackground,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${track.artist}${if (track.album.isNotBlank()) " · ${track.album}" else ""}",
                        color = LyricoColors.OnSurfaceMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val statusSummary = buildList {
                        add(if (track.hasEmbeddedCover) "有封面" else "缺封面")
                        add(if (track.hasEmbeddedLyrics) "有内嵌词" else "无内嵌词")
                        add(if (track.hasSidecarLrc) "有.lrc" else "无.lrc")
                    }.joinToString(" · ")
                    Text(
                        text = statusSummary,
                        color = if (track.needsEnrichment) LyricoColors.Warning else LyricoColors.Secondary,
                        fontSize = 9.sp
                    )
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LyricoColors.Surface, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(color = LyricoColors.OnBackground, fontSize = 11.sp),
                        cursorBrush = SolidColor(LyricoColors.Primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactChip(
                        label = { Text("手动搜索", fontSize = 10.sp) },
                        colors = ChipDefaults.primaryChipColors(),
                        onClick = { onManualSearch(state.searchQuery) }
                    )
                    CompactChip(
                        label = { Text("自动匹配", fontSize = 10.sp) },
                        colors = ChipDefaults.secondaryChipColors(),
                        onClick = onAutoSearch
                    )
                }
            }

            if (state.isSearching) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Text("正在聚合搜索 5 音源...", fontSize = 10.sp, color = LyricoColors.OnSurfaceMuted)
                    }
                }
            } else if (state.candidates.isEmpty()) {
                item {
                    Text("暂无候选结果，可修改关键词重试", fontSize = 10.sp, color = LyricoColors.OnSurfaceMuted)
                }
            } else {
                item {
                    Text(
                        text = "候选结果 (${state.candidates.size})",
                        color = LyricoColors.Primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(state.candidates.take(8), key = { it.id }) { cand ->
                    val selected = state.selectedCandidate?.id == cand.id
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        colors = if (selected) {
                            ChipDefaults.chipColors(backgroundColor = LyricoColors.PrimaryVariant.copy(alpha = 0.35f))
                        } else {
                            ChipDefaults.chipColors(backgroundColor = LyricoColors.Surface)
                        },
                        label = {
                            Text(
                                text = "[${cand.source.label}] ${cand.title}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 11.sp
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = "${cand.artist.ifBlank { "未知" }} · 匹配 ${cand.score}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 9.sp,
                                color = LyricoColors.OnSurfaceMuted
                            )
                        },
                        onClick = { onSelectCandidate(cand) }
                    )
                }
            }

            if (state.selectedCandidate != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LyricoColors.Surface, RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val fetched = state.fetchedLyric
                        Text(
                            text = when {
                                state.isFetchingLyric -> "歌词加载中..."
                                fetched?.lrc.isNullOrBlank() -> "该候选暂无歌词（仍可补齐标签/封面）"
                                fetched?.hasWordSync == true -> "歌词预览 · 逐字 Enhanced LRC"
                                else -> "歌词预览 · 逐行 LRC"
                            },
                            color = if (state.fetchedLyric?.hasWordSync == true) LyricoColors.Secondary else LyricoColors.Primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        val preview = LrcProcessor.lyricsPreviewLines(state.fetchedLyric?.lrc, maxLines = 6)
                        preview.forEach { line ->
                            Text(
                                text = line,
                                color = LyricoColors.OnBackground,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                item {
                    Text("写入选项", color = LyricoColors.Primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                item {
                    OptionToggle("基础标签", state.writeOptions.writeTags) { checked ->
                        onUpdateWriteOptions { it.copy(writeTags = checked) }
                    }
                }
                item {
                    OptionToggle("内嵌封面", state.writeOptions.writeCover) { checked ->
                        onUpdateWriteOptions { it.copy(writeCover = checked) }
                    }
                }
                item {
                    OptionToggle("内嵌歌词", state.writeOptions.writeEmbeddedLyrics) { checked ->
                        onUpdateWriteOptions { it.copy(writeEmbeddedLyrics = checked) }
                    }
                }
                item {
                    OptionToggle("同名 .lrc", state.writeOptions.writeSidecarLrc) { checked ->
                        onUpdateWriteOptions { it.copy(writeSidecarLrc = checked) }
                    }
                }
                item {
                    OptionToggle("强制覆盖已有", state.writeOptions.forceOverwrite) { checked ->
                        onUpdateWriteOptions { it.copy(forceOverwrite = checked) }
                    }
                }

                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isWriting && !state.isFetchingLyric,
                        label = {
                            Text(
                                text = if (state.isWriting) "正在写入..." else "一键写入落盘",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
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
                            color = if (state.writeStatus.startsWith("写入失败")) LyricoColors.Error else LyricoColors.Secondary,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ToggleChip(
        modifier = Modifier.fillMaxWidth(),
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = { Text(label, fontSize = 11.sp) },
        toggleControl = { Switch(checked = checked) }
    )
}
