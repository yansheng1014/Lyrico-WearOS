package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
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
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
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

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(onClick = if (progress.isRunning) onCancel else onStart) {
                Text(if (progress.isRunning) "停止" else "开始补齐")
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
            item {
                ListHeader {
                    Text(if (forceOverwrite) "覆盖补齐 · $pendingCount" else "补齐缺失 · $pendingCount")
                }
            }

            if (progress.isRunning) {
                item {
                    val fraction = if (progress.total > 0) {
                        progress.processed.toFloat() / progress.total.toFloat()
                    } else 0f
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.size(64.dp),
                            strokeWidth = 5.dp
                        )
                        Text(
                            text = "${progress.processed}/${progress.total}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (progress.currentTrackName.isNotBlank()) {
                    item {
                        Text(
                            text = progress.currentTrackName,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item {
                Text(
                    text = "成 ${progress.succeeded} · 跳 ${progress.skipped} · 败 ${progress.failed}",
                    color = LyricoColors.Secondary,
                    textAlign = TextAlign.Center
                )
            }

            if (progress.logs.isNotEmpty()) {
                items(progress.logs.take(8)) { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            line.startsWith("成功") -> LyricoColors.Secondary
                            line.startsWith("失败") -> LyricoColors.Error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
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
