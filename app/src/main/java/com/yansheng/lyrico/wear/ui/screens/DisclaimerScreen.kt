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
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import com.yansheng.lyrico.wear.ui.theme.LyricoColors
import com.yansheng.lyrico.wear.ui.wearRotaryScroll

@Composable
fun DisclaimerScreen(
    readOnly: Boolean = false,
    onAccept: () -> Unit,
    onDecline: () -> Unit = {}
) {
    val listState = rememberScalingLazyListState()

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            if (!readOnly) {
                EdgeButton(onClick = onAccept) {
                    Text("同意并继续")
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
                bottom = if (readOnly) 36.dp else 56.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 1)
        ) {
            item(key = "header") {
                ListHeader {
                    Text(if (readOnly) "免责与隐私" else "使用前须知")
                }
            }

            item(key = "disclaimer") {
                TitleCard(
                    onClick = {},
                    title = { Text("免责声明", color = LyricoColors.Primary) }
                ) {
                    Text(
                        text = "本应用为开源工具，仅供个人学习与本地曲库元数据整理使用。歌词与封面均来自第三方公开接口，版权归原作者及版权方所有，请勿用于商业用途。写入标签与封面会修改本地文件，建议提前备份重要音频。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "privacy") {
                TitleCard(
                    onClick = {},
                    title = { Text("隐私声明", color = LyricoColors.Secondary) }
                ) {
                    Text(
                        text = "本应用纯本地运行，无账号、无广告、无数据统计与追踪，不收集或上传任何个人身份信息。存储权限仅用于读取与写入您设备上的本地音频及 .lrc 文件；网络仅在您主动搜索或批量补齐时向所选音源发送歌名/歌手关键词。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!readOnly) {
                item(key = "decline") {
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("不同意并退出", maxLines = 1, color = LyricoColors.Error) },
                        onClick = onDecline
                    )
                }
            }
        }
    }
}
