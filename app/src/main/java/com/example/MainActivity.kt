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
import com.example.data.model.LauncherTab
import com.example.ui.components.AppActionDialog
import com.example.ui.components.TopAmbientBar
import com.example.ui.screens.AllAppsScreen
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.HomeLauncherScreen
import com.example.ui.screens.SearchAppsScreen
import com.example.ui.theme.LuminaTvTheme
import com.example.ui.viewmodel.LauncherUiState
import com.example.ui.viewmodel.LauncherViewModel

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

        // Full-bleed ambient cinema backdrop with smooth crossfade
        Crossfade(
            targetState = uiState.preferences.selectedBackdrop,
            label = "backdropCrossfade",
        ) { backdrop ->
            Image(
                painter = painterResource(id = backdrop.drawableRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Configurable Google TV-style cinema scrim for crisp 10-foot contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF07090F).copy(
                                alpha = (uiState.preferences.backdropDimming + 0.35f).coerceAtMost(0.92f)
                            ),
                            Color(0xFF07090F).copy(alpha = uiState.preferences.backdropDimming),
                            Color(0xFF07090F).copy(
                                alpha = (uiState.preferences.backdropDimming - 0.1f).coerceAtLeast(0.15f)
                            ),
                        )
                    )
                )
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.25f),
                            Color.Transparent,
                            Color(0xFF07090F).copy(alpha = 0.72f),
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
                use24HourClock = uiState.preferences.use24HourClock,
                isCompactWidth = isCompactWidth,
                onSelectTab = viewModel::selectTab,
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
                        onAppFocused = viewModel::onAppFocused,
                        onBrowseAllApps = { viewModel.selectTab(LauncherTab.APPS) },
                        onSetDefaultHome = {
                            viewModel.openSystemSettings(Settings.ACTION_HOME_SETTINGS)
                        },
                    )

                    LauncherTab.APPS -> AllAppsScreen(
                        uiState = uiState,
                        isCompactWidth = isCompactWidth,
                        onSelectCategory = viewModel::selectCategoryFilter,
                        onRefreshApps = viewModel::refreshApps,
                        onLaunchApp = viewModel::launchApp,
                        onOpenMenu = viewModel::openActionMenu,
                        onAppFocused = viewModel::onAppFocused,
                    )

                    LauncherTab.SEARCH -> SearchAppsScreen(
                        uiState = uiState,
                        isCompactWidth = isCompactWidth,
                        onQueryChange = viewModel::updateSearchQuery,
                        onLaunchApp = viewModel::launchApp,
                        onOpenMenu = viewModel::openActionMenu,
                        onAppFocused = viewModel::onAppFocused,
                    )

                    LauncherTab.CUSTOMIZE -> CustomizeScreen(
                        uiState = uiState,
                        isCompactWidth = isCompactWidth,
                        onSelectBackdrop = viewModel::selectBackdrop,
                        onBackdropDimmingChange = viewModel::setBackdropDimming,
                        onToggle24HourClock = viewModel::setUse24HourClock,
                        onToggleShowRecent = viewModel::setShowRecentRow,
                        onToggleGroupByCategory = viewModel::setGroupByCategory,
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
            val pinnedList = uiState.preferences.pinnedPackages
            val pinnedIndex = pinnedList.indexOf(menuApp.packageName)
            AppActionDialog(
                app = menuApp,
                isPinned = pinnedIndex != -1,
                pinnedIndex = pinnedIndex,
                pinnedCount = pinnedList.size,
                onDismiss = viewModel::dismissActionMenu,
                onLaunch = { viewModel.launchApp(menuApp.packageName) },
                onTogglePin = { viewModel.togglePin(menuApp.packageName) },
                onMovePinned = { delta -> viewModel.movePinned(menuApp.packageName, delta) },
                onSetCategory = { category -> viewModel.setAppCategory(menuApp.packageName, category) },
                onHide = { viewModel.setHidden(menuApp.packageName, hidden = true) },
                onAppInfo = { viewModel.openAppInfo(menuApp.packageName) },
                onUninstall = { viewModel.requestUninstall(menuApp.packageName) },
            )
        }
    }
}
