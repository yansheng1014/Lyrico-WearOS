package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import com.yansheng.lyrico.wear.model.LocalTrack
import com.yansheng.lyrico.wear.ui.theme.LyricoColors
import com.yansheng.lyrico.wear.ui.wearRotaryScroll

@Composable
fun LibraryScreen(
    tracks: List<LocalTrack>,
    hasScannedOnce: Boolean,
    isScanning: Boolean,
    scannedCount: Int,
    onlyMissing: Boolean,
    excludeShortTracks: Boolean,
    onToggleFilter: () -> Unit,
    onRescan: () -> Unit,
    onOpenBatch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTrack: (LocalTrack) -> Unit
) {
    val listState = rememberScalingLazyListState()

    val filteredByDuration = remember(tracks, excludeShortTracks) {
        if (excludeShortTracks) tracks.filterNot { it.isShortTrack } else tracks
    }
    val excludedShortCount = remember(tracks, filteredByDuration) {
        (tracks.size - filteredByDuration.size).coerceAtLeast(0)
    }
    val missingCount = remember(filteredByDuration) {
        filteredByDuration.count { it.needsEnrichment }
    }
    val visibleTracks = remember(filteredByDuration, onlyMissing) {
        if (onlyMissing) filteredByDuration.filter { it.needsEnrichment } else filteredByDuration
    }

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
            item(key = "header", contentType = "header") {
                ListHeader {
                    Text(
                        when {
                            isScanning -> "扫描中 · $scannedCount"
                            filteredByDuration.isNotEmpty() -> "Lyrico · ${filteredByDuration.size}"
                            else -> "Lyrico"
                        }
                    )
                }
            }

            item(key = "actions", contentType = "actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onlyMissing) {
                        FilledIconButton(onClick = onToggleFilter) {
                            Icon(Icons.Rounded.FilterList, contentDescription = "筛选")
                        }
                    } else {
                        FilledTonalIconButton(onClick = onToggleFilter) {
                            Icon(Icons.Rounded.FilterList, contentDescription = "筛选")
                        }
                    }
                    if (!hasScannedOnce && !isScanning) {
                        FilledIconButton(onClick = onRescan) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "扫描")
                        }
                    } else {
                        FilledTonalIconButton(onClick = onRescan, enabled = !isScanning) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "扫描")
                            }
                        }
                    }
                    FilledTonalIconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "设置")
                    }
                }
            }

            if (isScanning) {
                item(key = "scanning_indicator", contentType = "loading") {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(48.dp),
                            strokeWidth = 4.dp
                        )
                        Text(
                            text = "$scannedCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (!hasScannedOnce && filteredByDuration.isEmpty() && !isScanning) {
                item(key = "scan_cta", contentType = "cta") {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("扫描本地曲库", maxLines = 1) },
                        secondaryLabel = {
                            Text(
                                text = if (excludeShortTracks) "按需扫描 · 过滤<1分钟" else "按需扫描 · 全部时长",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        onClick = onRescan
                    )
                }
                item(key = "scan_hint", contentType = "hint") {
                    TitleCard(
                        onClick = onRescan,
                        title = { Text("按需扫描模式", color = LyricoColors.Secondary) }
                    ) {
                        Text(
                            text = "启动不再自动扫描磁盘，点击上方按钮或刷新图标即可扫描本地音乐。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (filteredByDuration.isNotEmpty()) {
                item(key = "batch_cta", contentType = "cta") {
                    val batchSub = if (excludedShortCount > 0) {
                        "待补 $missingCount 首 · 已滤 $excludedShortCount 首"
                    } else {
                        "待补 $missingCount 首"
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("一键补齐", maxLines = 1) },
                        secondaryLabel = { Text(batchSub, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = onOpenBatch
                    )
                }
            }

            if (visibleTracks.isEmpty() && (hasScannedOnce || filteredByDuration.isNotEmpty()) && !isScanning) {
                item(key = "empty", contentType = "empty") {
                    Text(
                        text = if (filteredByDuration.isEmpty()) "未发现符合条件的歌曲" else "已全部补齐",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(
                    items = visibleTracks,
                    key = { it.filePath },
                    contentType = { "track" }
                ) { track ->
                    val sub = buildString {
                        val audioTag = track.compactAudioTag
                        if (track.missingBadges.isNotEmpty()) {
                            if (audioTag.isNotBlank()) {
                                append(audioTag)
                                append(" · ")
                            } else {
                                append(track.artist)
                                append(" · ")
                            }
                            append(track.missingBadges.first())
                        } else {
                            append(track.artist)
                            if (audioTag.isNotBlank()) {
                                append(" · ")
                                append(audioTag)
                            }
                        }
                    }
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                text = track.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = sub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (track.needsEnrichment) LyricoColors.Warning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = { onSelectTrack(track) }
                    )
                }
            }
        }
    }
}
