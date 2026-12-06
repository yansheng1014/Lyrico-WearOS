package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.yansheng.lyrico.wear.model.LocalTrack
import com.yansheng.lyrico.wear.ui.theme.LyricoColors
import com.yansheng.lyrico.wear.ui.wearRotaryScroll

@Composable
fun LibraryScreen(
    tracks: List<LocalTrack>,
    isScanning: Boolean,
    scannedCount: Int,
    onlyMissing: Boolean,
    onToggleFilter: () -> Unit,
    onRescan: () -> Unit,
    onOpenBatch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTrack: (LocalTrack) -> Unit
) {
    val listState = rememberScalingLazyListState()
    val missingCount = tracks.count { it.needsEnrichment }
    val visibleTracks = if (onlyMissing) tracks.filter { it.needsEnrichment } else tracks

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
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Lyrico",
                        color = LyricoColors.Primary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isScanning) "扫描中... ($scannedCount)" else "共 ${tracks.size} 首 · 缺信息 $missingCount 首",
                        color = LyricoColors.OnSurfaceMuted,
                        fontSize = 11.sp
                    )
                }
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("一键批量补齐", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    secondaryLabel = { Text("自动匹配歌词、封面与标签", fontSize = 9.sp) },
                    colors = ChipDefaults.primaryChipColors(),
                    onClick = onOpenBatch
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    CompactChip(
                        label = { Text(if (onlyMissing) "仅缺信息" else "全部歌曲", fontSize = 10.sp) },
                        colors = ChipDefaults.secondaryChipColors(),
                        onClick = onToggleFilter
                    )
                    CompactChip(
                        label = { Text("扫描", fontSize = 10.sp) },
                        colors = ChipDefaults.secondaryChipColors(),
                        onClick = onRescan
                    )
                    CompactChip(
                        label = { Text("设置", fontSize = 10.sp) },
                        colors = ChipDefaults.secondaryChipColors(),
                        onClick = onOpenSettings
                    )
                }
            }

            if (isScanning && tracks.isEmpty()) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("正在扫描本地音乐...", fontSize = 11.sp, color = LyricoColors.OnSurfaceMuted)
                    }
                }
            } else if (visibleTracks.isEmpty()) {
                item {
                    Text(
                        text = if (tracks.isEmpty()) "未找到本地音频文件\n可在设置切换全盘扫描" else "当前筛选下暂无缺失歌曲",
                        color = LyricoColors.OnSurfaceMuted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp)
                    )
                }
            } else {
                items(visibleTracks, key = { it.filePath }) { track ->
                    TrackRowItem(track = track, onClick = { onSelectTrack(track) })
                }
            }
        }
    }
}

@Composable
private fun TrackRowItem(
    track: LocalTrack,
    onClick: () -> Unit
) {
    val badges = track.missingBadges
    Chip(
        modifier = Modifier.fillMaxWidth(),
        colors = ChipDefaults.chipColors(backgroundColor = LyricoColors.Surface),
        label = {
            Text(
                text = track.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = LyricoColors.OnBackground
            )
        },
        secondaryLabel = {
            Column {
                Text(
                    text = track.artist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 10.sp,
                    color = LyricoColors.OnSurfaceMuted
                )
                if (badges.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        badges.forEach { badge ->
                            Text(
                                text = badge,
                                fontSize = 8.sp,
                                color = LyricoColors.Warning,
                                modifier = Modifier
                                    .background(
                                        LyricoColors.Warning.copy(alpha = 0.16f),
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (track.hasSidecarLrc) "已完整 · 含.lrc" else "已完整",
                        fontSize = 8.sp,
                        color = LyricoColors.Secondary
                    )
                }
            }
        },
        onClick = onClick
    )
}
