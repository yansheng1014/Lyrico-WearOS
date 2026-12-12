package com.yansheng.lyrico.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.yansheng.lyrico.wear.ui.LyricoViewModel
import com.yansheng.lyrico.wear.ui.screens.AboutScreen
import com.yansheng.lyrico.wear.ui.screens.BatchScreen
import com.yansheng.lyrico.wear.ui.screens.DisclaimerScreen
import com.yansheng.lyrico.wear.ui.screens.LibraryScreen
import com.yansheng.lyrico.wear.ui.screens.PermissionScreen
import com.yansheng.lyrico.wear.ui.screens.SettingsScreen
import com.yansheng.lyrico.wear.ui.screens.TrackDetailScreen
import com.yansheng.lyrico.wear.ui.theme.LyricoWearTheme

private object Routes {
    const val LIBRARY = "library"
    const val DETAIL = "detail"
    const val BATCH = "batch"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val PERMISSION = "permission"
    const val DISCLAIMER = "disclaimer"
}

class MainActivity : ComponentActivity() {

    private val viewModel: LyricoViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        viewModel.refreshStoragePermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LyricoWearTheme {
                AppScaffold {
                    val hasAccess by viewModel.hasStorageAccess.collectAsState()
                    val settings by viewModel.settings.collectAsState()
                    val tracks by viewModel.tracks.collectAsState()
                    val hasScannedOnce by viewModel.hasScannedOnce.collectAsState()
                    val isScanning by viewModel.isScanning.collectAsState()
                    val scannedCount by viewModel.scannedCount.collectAsState()
                    val onlyMissing by viewModel.onlyMissingFilter.collectAsState()
                    val detailState by viewModel.detailState.collectAsState()
                    val batchProgress by viewModel.batchProgress.collectAsState()

                    var bypassedPermission by rememberSaveable { mutableStateOf(false) }

                    if (!settings.disclaimerAccepted) {
                        DisclaimerScreen(
                            readOnly = false,
                            onAccept = { viewModel.acceptDisclaimer() },
                            onDecline = { finish() }
                        )
                    } else if (!hasAccess && !bypassedPermission) {
                        PermissionScreen(
                            onRetryCheck = { viewModel.refreshStoragePermission() },
                            onContinueAnyway = { bypassedPermission = true }
                        )
                    } else {
                        val navController = rememberSwipeDismissableNavController()

                        SwipeDismissableNavHost(
                            navController = navController,
                            startDestination = Routes.LIBRARY
                        ) {
                            composable(Routes.LIBRARY) {
                                LibraryScreen(
                                    tracks = tracks,
                                    hasScannedOnce = hasScannedOnce,
                                    isScanning = isScanning,
                                    scannedCount = scannedCount,
                                    onlyMissing = onlyMissing,
                                    excludeShortTracks = settings.excludeShortTracks,
                                    onToggleFilter = { viewModel.toggleMissingFilter() },
                                    onRescan = { viewModel.scanLibrary() },
                                    onOpenBatch = { navController.navigate(Routes.BATCH) },
                                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                    onSelectTrack = { track ->
                                        viewModel.openTrack(track.filePath)
                                        navController.navigate(Routes.DETAIL)
                                    }
                                )
                            }
                            composable(Routes.DETAIL) {
                                TrackDetailScreen(
                                    state = detailState,
                                    onQueryChange = { viewModel.updateSearchQuery(it) },
                                    onAutoSearch = { viewModel.searchForCurrentTrack(manualKeyword = null) },
                                    onManualSearch = { q -> viewModel.searchForCurrentTrack(manualKeyword = q) },
                                    onSelectCandidate = { viewModel.selectCandidate(it) },
                                    onUpdateWriteOptions = { viewModel.updateDetailWriteOptions(it) },
                                    onWriteNow = { viewModel.writeSelectedCandidate() }
                                )
                            }
                            composable(Routes.BATCH) {
                                val eligible = if (settings.excludeShortTracks) {
                                    tracks.filterNot { it.isShortTrack }
                                } else {
                                    tracks
                                }
                                val pendingCount = if (settings.writeOptions.forceOverwrite) {
                                    eligible.size
                                } else {
                                    eligible.count { it.needsEnrichment }
                                }
                                BatchScreen(
                                    progress = batchProgress,
                                    pendingCount = pendingCount,
                                    forceOverwrite = settings.writeOptions.forceOverwrite,
                                    onStart = { viewModel.startBatchEnrichment() },
                                    onCancel = { viewModel.cancelBatchEnrichment() }
                                )
                            }
                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    hasStorageAccess = hasAccess,
                                    onUpdateSettings = { viewModel.updateSettings(it) },
                                    onPromoteSource = { viewModel.promoteSourceToTop(it) },
                                    onOpenPermissionGate = { navController.navigate(Routes.PERMISSION) },
                                    onOpenAbout = { navController.navigate(Routes.ABOUT) }
                                )
                            }
                            composable(Routes.ABOUT) {
                                AboutScreen(
                                    onOpenDisclaimer = { navController.navigate(Routes.DISCLAIMER) }
                                )
                            }
                            composable(Routes.DISCLAIMER) {
                                DisclaimerScreen(
                                    readOnly = true,
                                    onAccept = { navController.popBackStack() }
                                )
                            }
                            composable(Routes.PERMISSION) {
                                PermissionScreen(
                                    onRetryCheck = {
                                        viewModel.refreshStoragePermission()
                                        if (viewModel.checkStorageManager()) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onContinueAnyway = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
