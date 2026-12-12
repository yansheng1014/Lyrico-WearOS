package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.wear.compose.material3.ConfirmationDialogDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FailureConfirmationDialog
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SegmentedCircularProgressIndicator
import androidx.wear.compose.material3.SuccessConfirmationDialog
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.confirmationDialogCurvedText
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

    var showSuccessConfirm by remember { mutableStateOf(false) }
    var showFailureConfirm by remember { mutableStateOf(false) }
    var lastHandledFinish by remember { mutableStateOf(progress.finishedEventId) }

    LaunchedEffect(progress.finishedEventId) {
        if (progress.finishedEventId != 0L && progress.finishedEventId != lastHandledFinish) {
            lastHandledFinish = progress.finishedEventId
            if (progress.finishedSuccess) {
                showSuccessConfirm = true
            } else {
                showFailureConfirm = true
            }
        }
    }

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
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 36.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 1)
        ) {
            item(key = "header") {
                ListHeader {
                    Text(if (forceOverwrite) "覆盖补齐 · $pendingCount" else "补齐缺失 · $pendingCount")
                }
            }

            if (progress.isRunning) {
                item(key = "progress_ring") {
                    val fraction = if (progress.total > 0) {
                        (progress.processed.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Box(contentAlignment = Alignment.Center) {
                        if (progress.total in 2..12) {
                            SegmentedCircularProgressIndicator(
                                segmentCount = progress.total,
                                progress = { fraction },
                                modifier = Modifier.size(72.dp),
                                strokeWidth = 5.5.dp
                            )
                        } else if (progress.total > 12) {
                            SegmentedCircularProgressIndicator(
                                segmentCount = 12,
                                progress = { fraction },
                                modifier = Modifier.size(72.dp),
                                strokeWidth = 5.5.dp
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(64.dp),
                                strokeWidth = 5.dp
                            )
                        }
                        Text(
                            text = "${progress.processed}/${progress.total}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (progress.currentTrackName.isNotBlank()) {
                    item(key = "current_track") {
                        Text(
                            text = progress.currentTrackName,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item(key = "stats") {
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

    val curvedStyle = ConfirmationDialogDefaults.curvedTextStyle
    SuccessConfirmationDialog(
        visible = showSuccessConfirm,
        onDismissRequest = { showSuccessConfirm = false },
        curvedText = { confirmationDialogCurvedText(text = "补齐完成", style = curvedStyle) }
    )
    FailureConfirmationDialog(
        visible = showFailureConfirm,
        onDismissRequest = { showFailureConfirm = false },
        curvedText = { confirmationDialogCurvedText(text = "部分失败", style = curvedStyle) }
    )
}
