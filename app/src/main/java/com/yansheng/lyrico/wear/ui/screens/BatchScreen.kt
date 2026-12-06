package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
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
            item {
                ListHeader {
                    Text(
                        text = if (forceOverwrite) "覆盖补齐 · $pendingCount" else "补齐缺失 · $pendingCount",
                        style = MaterialTheme.typography.title3,
                        color = LyricoColors.Primary
                    )
                }
            }

            if (progress.isRunning) {
                item {
                    val fraction = if (progress.total > 0) {
                        progress.processed.toFloat() / progress.total.toFloat()
                    } else 0f
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = fraction,
                            modifier = Modifier.size(64.dp),
                            strokeWidth = 5.dp
                        )
                        Text(
                            text = "${progress.processed}/${progress.total}",
                            style = MaterialTheme.typography.caption1,
                            color = LyricoColors.OnBackground
                        )
                    }
                }
                if (progress.currentTrackName.isNotBlank()) {
                    item {
                        Text(
                            text = progress.currentTrackName,
                            style = MaterialTheme.typography.caption2,
                            color = LyricoColors.Primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item {
                Text(
                    text = "成 ${progress.succeeded} · 跳 ${progress.skipped} · 败 ${progress.failed}",
                    style = MaterialTheme.typography.caption1,
                    color = LyricoColors.Secondary,
                    textAlign = TextAlign.Center
                )
            }

            item {
                if (progress.isRunning) {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("停止", maxLines = 1) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(ChipDefaults.IconSize)
                            )
                        },
                        colors = ChipDefaults.chipColors(
                            backgroundColor = LyricoColors.Error,
                            contentColor = LyricoColors.OnError
                        ),
                        onClick = onCancel
                    )
                } else {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("开始补齐", maxLines = 1) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(ChipDefaults.IconSize)
                            )
                        },
                        colors = ChipDefaults.primaryChipColors(),
                        onClick = onStart
                    )
                }
            }

            if (progress.logs.isNotEmpty()) {
                items(progress.logs.take(8)) { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.caption3,
                        color = when {
                            line.startsWith("成功") -> LyricoColors.Secondary
                            line.startsWith("失败") -> LyricoColors.Error
                            else -> LyricoColors.OnSurfaceMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
