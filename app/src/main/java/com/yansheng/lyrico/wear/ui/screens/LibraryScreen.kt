package com.yansheng.lyrico.wear.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MusicNote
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
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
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
                        text = if (isScanning) "扫描 $scannedCount" else "Lyrico · ${tracks.size}",
                        style = MaterialTheme.typography.title3,
                        color = LyricoColors.Primary
                    )
                }
            }

            // Native Wear OS circular icon action row
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onToggleFilter,
                        modifier = Modifier.size(ButtonDefaults.SmallButtonSize),
                        colors = if (onlyMissing) ButtonDefaults.primaryButtonColors() else ButtonDefaults.secondaryButtonColors()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = "筛选",
                            modifier = Modifier.size(ButtonDefaults.SmallIconSize)
                        )
                    }
                    Button(
                        onClick = onRescan,
                        modifier = Modifier.size(ButtonDefaults.SmallButtonSize),
                        colors = ButtonDefaults.secondaryButtonColors()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "扫描",
                            modifier = Modifier.size(ButtonDefaults.SmallIconSize)
                        )
                    }
                    Button(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(ButtonDefaults.SmallButtonSize),
                        colors = ButtonDefaults.secondaryButtonColors()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "设置",
                            modifier = Modifier.size(ButtonDefaults.SmallIconSize)
                        )
                    }
                }
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("一键补齐", maxLines = 1) },
                    secondaryLabel = { Text("待补 $missingCount 首", maxLines = 1) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(ChipDefaults.IconSize)
                        )
                    },
                    colors = ChipDefaults.primaryChipColors(),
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
                        style = MaterialTheme.typography.body2,
                        color = LyricoColors.OnSurfaceMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(visibleTracks, key = { it.filePath }) { track ->
                    val statusText = if (track.missingBadges.isNotEmpty()) {
                        "${track.artist} · ${track.missingBadges.first()}"
                    } else {
                        track.artist
                    }
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        colors = ChipDefaults.secondaryChipColors(),
                        icon = {
                            Icon(
                                imageVector = if (track.needsEnrichment) Icons.Rounded.MusicNote else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (track.needsEnrichment) LyricoColors.Warning else LyricoColors.Secondary,
                                modifier = Modifier.size(ChipDefaults.IconSize)
                            )
                        },
                        label = {
                            Text(
                                text = track.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = statusText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (track.needsEnrichment) LyricoColors.Warning else LyricoColors.OnSurfaceMuted
                            )
                        },
                        onClick = { onSelectTrack(track) }
                    )
                }
            }
        }
    }
}
