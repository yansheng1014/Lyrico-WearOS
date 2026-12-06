package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Switch
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.ToggleChip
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
                Text(
                    text = "设置",
                    color = LyricoColors.Primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.wordSync,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(wordSync = checked) } },
                    label = { Text("逐字歌词 (YRC/KRC)", fontSize = 11.sp) },
                    toggleControl = { Switch(checked = settings.wordSync) }
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("双语模式", fontSize = 11.sp) },
                    secondaryLabel = { Text(settings.langMode.label, fontSize = 10.sp, color = LyricoColors.Primary) },
                    colors = ChipDefaults.secondaryChipColors(),
                    onClick = { onUpdateSettings { it.copy(langMode = it.langMode.next()) } }
                )
            }

            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.forceOverwrite,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(forceOverwrite = checked)) }
                    },
                    label = { Text("强制覆盖已有内容", fontSize = 11.sp) },
                    secondaryLabel = {
                        Text(if (settings.writeOptions.forceOverwrite) "覆盖已有标签/词/封面" else "仅补齐缺失项", fontSize = 9.sp)
                    },
                    toggleControl = { Switch(checked = settings.writeOptions.forceOverwrite) }
                )
            }

            item {
                Text("默认写入项", color = LyricoColors.Primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.writeTags,
                    onCheckedChange = { c ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeTags = c)) }
                    },
                    label = { Text("基础标签 (歌名/歌手/专辑)", fontSize = 10.sp) },
                    toggleControl = { Switch(checked = settings.writeOptions.writeTags) }
                )
            }
            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.writeCover,
                    onCheckedChange = { c ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeCover = c)) }
                    },
                    label = { Text("内嵌封面 (<=500px JPEG)", fontSize = 10.sp) },
                    toggleControl = { Switch(checked = settings.writeOptions.writeCover) }
                )
            }
            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.writeEmbeddedLyrics,
                    onCheckedChange = { c ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeEmbeddedLyrics = c)) }
                    },
                    label = { Text("内嵌歌词 (USLT/LYRICS)", fontSize = 10.sp) },
                    toggleControl = { Switch(checked = settings.writeOptions.writeEmbeddedLyrics) }
                )
            }
            item {
                ToggleChip(
                    modifier = Modifier.fillMaxWidth(),
                    checked = settings.writeOptions.writeSidecarLrc,
                    onCheckedChange = { c ->
                        onUpdateSettings { it.copy(writeOptions = it.writeOptions.copy(writeSidecarLrc = c)) }
                    },
                    label = { Text("同名 .lrc 旁挂文件", fontSize = 10.sp) },
                    toggleControl = { Switch(checked = settings.writeOptions.writeSidecarLrc) }
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("扫描范围", fontSize = 11.sp) },
                    secondaryLabel = { Text(settings.scanMode.label, fontSize = 10.sp, color = LyricoColors.Primary) },
                    colors = ChipDefaults.secondaryChipColors(),
                    onClick = { onUpdateSettings { it.copy(scanMode = it.scanMode.next()) } }
                )
            }

            item {
                Text("音源优先级（点击置顶）", color = LyricoColors.Primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            itemsIndexed(settings.sourceOrder, key = { _, s -> s.id }) { idx, source ->
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("${idx + 1}. ${source.label}", fontSize = 11.sp) },
                    secondaryLabel = {
                        Text(if (source.isDomestic) "国内第一梯队" else "第二梯队兜底", fontSize = 9.sp)
                    },
                    colors = ChipDefaults.chipColors(backgroundColor = LyricoColors.Surface),
                    onClick = { onPromoteSource(source) }
                )
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("存储权限状态", fontSize = 11.sp) },
                    secondaryLabel = {
                        Text(
                            text = if (hasStorageAccess) "已授权 MANAGE_EXTERNAL_STORAGE" else "未授权（点此查看引导）",
                            fontSize = 9.sp,
                            color = if (hasStorageAccess) LyricoColors.Secondary else LyricoColors.Warning
                        )
                    },
                    colors = ChipDefaults.chipColors(backgroundColor = LyricoColors.Surface),
                    onClick = onOpenPermissionGate
                )
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LyricoColors.Surface, RoundedCornerShape(10.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = ADB_APPOPS_COMMAND,
                        color = LyricoColors.OnSurfaceMuted,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 11.sp
                    )
                }
            }
        }
    }
}
