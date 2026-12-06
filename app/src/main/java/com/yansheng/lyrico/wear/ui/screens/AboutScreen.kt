package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import com.yansheng.lyrico.wear.BuildConfig
import com.yansheng.lyrico.wear.ui.theme.LyricoColors
import com.yansheng.lyrico.wear.ui.wearRotaryScroll

@Composable
fun AboutScreen() {
    val listState = rememberScalingLazyListState()

    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .wearRotaryScroll(listState),
            state = listState,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 36.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 1)
        ) {
            item {
                ListHeader { Text("关于") }
            }

            item {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Lyrico", maxLines = 1) },
                    secondaryLabel = { Text("v${BuildConfig.VERSION_NAME} · Wear OS", maxLines = 1) },
                    onClick = {}
                )
            }

            item {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("作者", maxLines = 1) },
                    secondaryLabel = { Text("yansheng", maxLines = 1, color = LyricoColors.Primary) },
                    onClick = {}
                )
            }

            item {
                TitleCard(
                    onClick = {},
                    title = { Text("项目", color = LyricoColors.Secondary) }
                ) {
                    Text(
                        text = "Wear OS 本地音乐标签、封面与逐字歌词补齐工具，支持 5 源聚合与离线落盘。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("开源仓库", maxLines = 1) },
                    secondaryLabel = { Text("yansheng1014/Lyrico-WearOS", maxLines = 1) },
                    onClick = {}
                )
            }

            item {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("致谢", maxLines = 1) },
                    secondaryLabel = { Text("Replica0110/Lyrico · MIT", maxLines = 1) },
                    onClick = {}
                )
            }
        }
    }
}
