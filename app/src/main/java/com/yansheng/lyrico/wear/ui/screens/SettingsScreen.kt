package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.ToggleChip
import androidx.wear.compose.material.ToggleChipDefaults
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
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
    onOpenPermissionGate: () -> Unit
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
                    Text("设置", style = MaterialTheme.typography.title3, color = LyricoColors.Primary)
                }
            }

            item {
                SettingToggle("逐字歌词", settings.wordSync) { c ->
                    onUpdateSettings { it.copy(wordSync = c) }
                }
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("双语", maxLines = 1) },
                    secondaryLabel = { Text(settings.langMode.label, maxLines = 1, color = LyricoColors.Primary) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(ChipDefaults.IconSize)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    onClick = { onUpdateSettings { it.copy(langMode = it.langMode.next()) } }
                )
            }

            item {
                SettingToggle("覆盖已有", settings.writeOptions.forceOverwrite) { c ->
                    onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(forceOverwrite = c)) }
                }
            }

            item {
                ListHeader {
                    Text("写入项", style = MaterialTheme.typography.caption1, color = LyricoColors.Primary)
                }
            }
            item {
                SettingToggle("歌名/歌手/专辑", settings.writeOptions.writeTags) { c ->
                    onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeTags = c)) }
                }
            }
            item {
                SettingToggle("内嵌封面", settings.writeOptions.writeCover) { c ->
                    onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeCover = c)) }
                }
            }
            item {
                SettingToggle("内嵌歌词", settings.writeOptions.writeEmbeddedLyrics) { c ->
                    onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeEmbeddedLyrics = c)) }
                }
            }
            item {
                SettingToggle("同名 .lrc", settings.writeOptions.writeSidecarLrc) { c ->
                    onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeSidecarLrc = c)) }
                }
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("扫描范围", maxLines = 1) },
                    secondaryLabel = { Text(settings.scanMode.label, maxLines = 1, color = LyricoColors.Primary) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(ChipDefaults.IconSize)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    onClick = { onUpdateSettings { it.copy(scanMode = it.scanMode.next()) } }
                )
            }

            item {
                ListHeader {
                    Text("音源顺序", style = MaterialTheme.typography.caption1, color = LyricoColors.Primary)
                }
            }
            itemsIndexed(settings.sourceOrder, key = { _, s -> s.id }) { idx, source ->
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("${idx + 1}. ${source.label}", maxLines = 1) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.VerticalAlignTop,
                            contentDescription = null,
                            modifier = Modifier.size(ChipDefaults.IconSize)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    onClick = { onPromoteSource(source) }
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("文件权限", maxLines = 1) },
                    secondaryLabel = {
                        Text(
                            text = if (hasStorageAccess) "已授权" else "未授权",
                            maxLines = 1,
                            color = if (hasStorageAccess) LyricoColors.Secondary else LyricoColors.Warning
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            modifier = Modifier.size(ChipDefaults.IconSize)
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(),
                    onClick = onOpenPermissionGate
                )
            }
        }
    }
}

@Composable
private fun SettingToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ToggleChip(
        modifier = Modifier.fillMaxWidth(),
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        toggleControl = {
            Icon(
                imageVector = ToggleChipDefaults.switchIcon(checked = checked),
                contentDescription = null
            )
        }
    )
}
