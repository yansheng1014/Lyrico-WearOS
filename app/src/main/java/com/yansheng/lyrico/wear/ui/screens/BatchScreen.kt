package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.yansheng.lyrico.wear.model.BatchProgress
import com.yansheng.lyrico.wear.ui.theme.LyricoColors
import com.yansheng.lyrico.wear.ui.wearRotaryScroll

@Composable
fun BatchScreen(
    progress: BatchProgress,
    pendingCount: Int,
    forceOverwrite: Boolean,
    onStart: () -> Unit,
    onCancel: () -> Unit
) {
    val listState = rememberScalingLazyListState()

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
                        text = "一键批量补齐",
                        color = LyricoColors.Primary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (forceOverwrite) "强制覆盖模式 · 待处理 $pendingCount 首" else "仅补缺失 · 待处理 $pendingCount 首",
                        color = LyricoColors.OnSurfaceMuted,
                        fontSize = 10.sp
                    )
                }
            }

            if (progress.isRunning) {
                item {
                    val fraction = if (progress.total > 0) {
                        progress.processed.toFloat() / progress.total.toFloat()
                    } else 0f
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(progress = fraction)
                        Text(
                            text = "${progress.processed} / ${progress.total}",
                            color = LyricoColors.OnBackground,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        if (progress.currentTrackName.isNotBlank()) {
                            Text(
                                text = progress.currentTrackName,
                                color = LyricoColors.Primary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "成功 ${progress.succeeded} · 跳过 ${progress.skipped} · 失败 ${progress.failed}",
                    color = LyricoColors.Secondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }

            item {
                if (progress.isRunning) {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("中止批量补齐", fontSize = 12.sp) },
                        colors = ChipDefaults.chipColors(backgroundColor = LyricoColors.Error),
                        onClick = onCancel
                    )
                } else {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("开始批量补齐", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        colors = ChipDefaults.primaryChipColors(),
                        onClick = onStart
                    )
                }
            }

            if (progress.logs.isNotEmpty()) {
                items(progress.logs.take(12)) { line ->
                    Text(
                        text = line,
                        color = when {
                            line.startsWith("成功") -> LyricoColors.Secondary
                            line.startsWith("失败") -> LyricoColors.Error
                            else -> LyricoColors.OnSurfaceMuted
                        },
                        fontSize = 9.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
