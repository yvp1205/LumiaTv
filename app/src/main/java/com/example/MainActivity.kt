package com.example

import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.model.LauncherTab
import com.example.data.model.WallpaperSource
import com.example.ui.components.AppActionDialog
import com.example.ui.components.TopAmbientBar
import com.example.ui.components.TvInputsDialog
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.HomeLauncherScreen
import com.example.ui.screens.SearchAppsScreen
import com.example.ui.theme.LuminaTvTheme
import com.example.ui.viewmodel.LauncherUiState
import com.example.ui.viewmodel.LauncherViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: LauncherViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshDefaultHomeStatus()
                        viewModel.refreshApps()
                        viewModel.refreshTvInputs()
                        viewModel.refreshWallpaperPlugins()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LuminaTvTheme(accentOverride = uiState.preferences.selectedBackdrop.accentColor) {
                LuminaLauncherRoot(
                    uiState = uiState,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun LuminaLauncherRoot(
    uiState: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    BackHandler(enabled = uiState.activeTab != LauncherTab.HOME) {
        viewModel.selectTab(LauncherTab.HOME)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val isCompactWidth = maxWidth < 680.dp
        val prefs = uiState.preferences

        // Background layer: Built-in theme, custom local image, or third-party remote URL
        Image(
            painter = painterResource(id = prefs.selectedBackdrop.drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        if (prefs.wallpaperSource == WallpaperSource.CUSTOM_IMAGE && !prefs.customImagePath.isNullOrBlank()) {
            AsyncImage(
                model = File(prefs.customImagePath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (prefs.wallpaperSource == WallpaperSource.REMOTE_URL && !uiState.resolvedRemoteBackdropUrl.isNullOrBlank()) {
            AsyncImage(
                model = uiState.resolvedRemoteBackdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF07090F).copy(alpha = prefs.backdropDimming),
                            Color(0xFF07090F).copy(
                                alpha = (prefs.backdropDimming + 0.25f).coerceAtMost(0.92f)
                            ),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            TopAmbientBar(
                activeTab = uiState.activeTab,
                networkStatus = uiState.networkStatus,
                use24HourClock = prefs.use24HourClock,
                isCompactWidth = isCompactWidth,
                onSelectTab = viewModel::selectTab,
                onOpenInputs = viewModel::openInputsDialog,
                onOpenSystemSettings = { viewModel.openSystemSettings(Settings.ACTION_SETTINGS) },
            )

            Crossfade(
                targetState = uiState.activeTab,
                modifier = Modifier.weight(1f),
                label = "tabCrossfade",
            ) { tab ->
                when (tab) {
                    LauncherTab.HOME -> HomeLauncherScreen(
                        uiState = uiState,
                        isCompactWidth = isCompactWidth,
                        onLaunchApp = viewModel::launchApp,
                        onOpenMenu = viewModel::openActionMenu,
                    )

                    LauncherTab.SEARCH -> SearchAppsScreen(
                        uiState = uiState,
                        isCompactWidth = isCompactWidth,
                        onQueryChange = viewModel::updateSearchQuery,
                        onLaunchApp = viewModel::launchApp,
                        onOpenMenu = viewModel::openActionMenu,
                    )

                    LauncherTab.CUSTOMIZE -> CustomizeScreen(
                        uiState = uiState,
                        isCompactWidth = isCompactWidth,
                        onSelectWallpaperSource = viewModel::setWallpaperSource,
                        onSelectBackdrop = viewModel::selectBackdrop,
                        onPickCustomImage = viewModel::saveCustomLocalWallpaper,
                        onApplyRemoteUrl = viewModel::applyRemoteWallpaperUrl,
                        onSelectPlugin = viewModel::selectWallpaperPlugin,
                        onOpenPluginSettings = viewModel::openPluginSettings,
                        onRefreshPlugins = viewModel::refreshWallpaperPlugins,
                        onBackdropDimmingChange = viewModel::setBackdropDimming,
                        onGridColumnsChange = viewModel::setGridColumns,
                        onToggle24HourClock = viewModel::setUse24HourClock,
                        onToggleShowLabels = viewModel::setShowAppLabels,
                        onToggleCompactTiles = viewModel::setCompactTiles,
                        onUnhideApp = { pkg -> viewModel.setHidden(pkg, hidden = false) },
                        onOpenSystemSettings = viewModel::openSystemSettings,
                    )
                }
            }
        }

        val menuApp = uiState.actionMenuApp
        if (menuApp != null) {
            val dockList = prefs.dockPackages
            val dockIndex = dockList.indexOf(menuApp.packageName)
            AppActionDialog(
                app = menuApp,
                isInDock = dockIndex != -1,
                dockIndex = dockIndex,
                dockCount = dockList.size,
                onDismiss = viewModel::dismissActionMenu,
                onLaunch = { viewModel.launchApp(menuApp.packageName) },
                onToggleDockPin = { viewModel.toggleDockPin(menuApp.packageName) },
                onMoveInDock = { delta -> viewModel.moveDockApp(menuApp.packageName, delta) },
                onHide = { viewModel.setHidden(menuApp.packageName, hidden = true) },
                onAppInfo = { viewModel.openAppInfo(menuApp.packageName) },
                onUninstall = { viewModel.requestUninstall(menuApp.packageName) },
            )
        }

        if (uiState.showInputsDialog) {
            TvInputsDialog(
                inputs = uiState.tvInputs,
                onDismiss = viewModel::dismissInputsDialog,
                onSelectInput = viewModel::launchTvInput,
                onRefreshInputs = viewModel::refreshTvInputs,
                onOpenSystemAction = viewModel::openSystemSettings,
            )
        }
    }
}
