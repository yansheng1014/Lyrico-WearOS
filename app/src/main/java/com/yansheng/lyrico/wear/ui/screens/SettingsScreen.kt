package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import com.yansheng.lyrico.wear.model.AppSettings
import com.yansheng.lyrico.wear.model.SourceId
import com.yansheng.lyrico.wear.ui.theme.LyricoColors
import com.yansheng.lyrico.wear.ui.wearRotaryScroll

@Composable
fun SettingsScreen(
    settings: AppSettings,
    hasStorageAccess: Boolean,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onPromoteSource: (SourceId) -> Unit,
    onOpenPermissionGate: () -> Unit,
    onOpenAbout: () -> Unit
) {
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
            item(key = "header") {
                ListHeader { Text("设置") }
            }

            item(key = "exclude_short") {
                SwitchButton(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.excludeShortTracks,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(excludeShortTracks = c) } },
                    label = { Text("剔除 1 分钟以下", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = {
                        Text(
                            text = if (settings.excludeShortTracks) "过滤 < 60 秒音频" else "保留全部时长",
                            maxLines = 1
                        )
                    }
                )
            }

            item(key = "scan_mode") {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("扫描范围", maxLines = 1) },
                    secondaryLabel = { Text(settings.scanMode.label, maxLines = 1) },
                    onClick = { onUpdateSettings { it.copy(scanMode = it.scanMode.next()) } }
                )
            }

            item(key = "word_sync") {
                SwitchButton(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.wordSync,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(wordSync = c) } },
                    label = { Text("逐字歌词", maxLines = 1) },
                    secondaryLabel = { Text(if (settings.wordSync) "开启" else "关闭", maxLines = 1) }
                )
            }

            item(key = "lang_mode") {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("歌词语言", maxLines = 1) },
                    secondaryLabel = { Text(settings.langMode.label, maxLines = 1) },
                    onClick = { onUpdateSettings { it.copy(langMode = it.langMode.next()) } }
                )
            }

            item(key = "force_overwrite") {
                SwitchButton(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.forceOverwrite,
                    onCheckedChange = { c ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(forceOverwrite = c)) }
                    },
                    label = { Text("覆盖已有", maxLines = 1) },
                    secondaryLabel = { Text(if (settings.writeOptions.forceOverwrite) "含歌名/词/封面" else "仅补缺失", maxLines = 1) }
                )
            }

            item(key = "write_header") { ListHeader { Text("写入项") } }

            item(key = "write_tags") {
                SwitchButton(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.writeTags,
                    onCheckedChange = { c ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeTags = c)) }
                    },
                    label = { Text("歌名/歌手/专辑", maxLines = 1) }
                )
            }
            item(key = "write_cover") {
                SwitchButton(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.writeCover,
                    onCheckedChange = { c ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeCover = c)) }
                    },
                    label = { Text("内嵌封面", maxLines = 1) }
                )
            }
            item(key = "write_emb_lrc") {
                SwitchButton(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.writeEmbeddedLyrics,
                    onCheckedChange = { c ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeEmbeddedLyrics = c)) }
                    },
                    label = { Text("内嵌歌词", maxLines = 1) }
                )
            }
            item(key = "write_sidecar") {
                SwitchButton(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.writeSidecarLrc,
                    onCheckedChange = { c ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeSidecarLrc = c)) }
                    },
                    label = { Text("同名 .lrc", maxLines = 1) }
                )
            }

            item(key = "source_header") { ListHeader { Text("音源顺序") } }
            itemsIndexed(settings.sourceOrder, key = { _, s -> s.id }) { idx, source ->
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("${idx + 1}. ${source.label}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { onPromoteSource(source) }
                )
            }

            item(key = "perm") {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("文件权限", maxLines = 1) },
                    secondaryLabel = {
                        Text(
                            text = if (hasStorageAccess) "已授权" else "未授权",
                            maxLines = 1,
                            color = if (hasStorageAccess) LyricoColors.Secondary else LyricoColors.Warning
                        )
                    },
                    onClick = onOpenPermissionGate
                )
            }

            item(key = "about") {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("关于", maxLines = 1) },
                    secondaryLabel = { Text("yansheng · Lyrico", maxLines = 1) },
                    onClick = onOpenAbout
                )
            }
        }
    }
}
