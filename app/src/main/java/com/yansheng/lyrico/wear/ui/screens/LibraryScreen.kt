package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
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
import com.yansheng.lyrico.wear.model.LocalTrack
import com.yansheng.lyrico.wear.ui.theme.LyricoColors
import com.yansheng.lyrico.wear.ui.wearRotaryScroll

@Composable
fun LibraryScreen(
    tracks: List<LocalTrack>,
    isScanning: Boolean,
    scannedCount: Int,
    onlyMissing: Boolean,
    onToggleFilter: () -> Unit,
    onRescan: () -> Unit,
    onOpenBatch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTrack: (LocalTrack) -> Unit
) {
    val listState = rememberScalingLazyListState()
    val missingCount = tracks.count { it.needsEnrichment }
    val visibleTracks = if (onlyMissing) tracks.filter { it.needsEnrichment } else tracks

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
                ListHeader {
                    Text(if (isScanning) "扫描 $scannedCount" else "Lyrico · ${tracks.size}")
                }
            }

            item {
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
                    FilledTonalIconButton(onClick = onRescan) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "扫描")
                    }
                    FilledTonalIconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "设置")
                    }
                }
            }

            item {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("一键补齐", maxLines = 1) },
                    secondaryLabel = { Text("待补 $missingCount 首", maxLines = 1) },
                    onClick = onOpenBatch
                )
            }

            if (isScanning && tracks.isEmpty()) {
                item {
                    CircularProgressIndicator(modifier = Modifier.padding(vertical = 12.dp))
                }
            } else if (visibleTracks.isEmpty()) {
                item {
                    Text(
                        text = if (tracks.isEmpty()) "暂无歌曲" else "已全部补齐",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(visibleTracks, key = { it.filePath }) { track ->
                    val sub = if (track.missingBadges.isNotEmpty()) {
                        "${track.artist} · ${track.missingBadges.first()}"
                    } else {
                        track.artist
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
