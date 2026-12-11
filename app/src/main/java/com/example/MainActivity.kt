package com.example

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Surface
import android.view.TextureView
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.example.ui.components.WifiNetworksDialog
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.HomeLauncherScreen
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
                        viewModel.refreshWeather()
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

        // Wallpaper layer: Built-in theme, device image, remote URL, or 3rd-party plugin (image/video)
        WallpaperBackdropLayer(uiState = uiState)

        // Uniform live dimming overlay controlled directly by Backdrop Dimming slider (0%..92%)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color(0xFF07090F).copy(
                        alpha = uiState.liveBackdropDimming.coerceIn(0f, 0.92f)
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            if (uiState.activeTab != LauncherTab.HOME) {
                TopAmbientBar(
                    activeTab = uiState.activeTab,
                    networkStatus = uiState.networkStatus,
                    use24HourClock = prefs.use24HourClock,
                    isCompactWidth = isCompactWidth,
                    onHomeClick = { viewModel.selectTab(LauncherTab.HOME) },
                    onOpenInputs = viewModel::openInputsDialog,
                    onOpenWifi = viewModel::openWifiDialog,
                    onOpenCustomize = { viewModel.selectTab(LauncherTab.HOME) },
                    onOpenSystemSettings = { viewModel.openSystemSettings(Settings.ACTION_SETTINGS) },
                )
            }

            Crossfade(
                targetState = uiState.activeTab,
                modifier = Modifier.weight(1f),
                label = "tabCrossfade",
            ) { tab ->
                when (tab) {
                    LauncherTab.HOME, LauncherTab.SEARCH -> HomeLauncherScreen(
                        uiState = uiState,
                        isCompactWidth = isCompactWidth,
                        onLaunchApp = viewModel::launchApp,
                        onOpenMenu = viewModel::openActionMenu,
                        onOpenInputs = viewModel::openInputsDialog,
                        onOpenWifi = viewModel::openWifiDialog,
                        onOpenCustomize = { viewModel.selectTab(LauncherTab.CUSTOMIZE) },
                        onOpenSystemSettings = { viewModel.openSystemSettings(Settings.ACTION_SETTINGS) },
                        onLocationPermissionUpdated = viewModel::onLocationPermissionUpdated,
                        onRefreshWeather = viewModel::refreshWeather,
                        hasAutoPromptedLocation = viewModel.hasAutoPromptedLocation,
                        onMarkLocationAutoPrompted = viewModel::markLocationAutoPrompted,
                    )

                    LauncherTab.CUSTOMIZE -> CustomizeScreen(
                        uiState = uiState,
                        isCompactWidth = isCompactWidth,
                        onSelectWallpaperSource = viewModel::setWallpaperSource,
                        onSelectBackdrop = viewModel::selectBackdrop,
                        onPickCustomImage = viewModel::saveCustomLocalWallpaper,
                        onApplyRemoteUrl = viewModel::applyRemoteWallpaperUrl,
                        onSelectPlugin = viewModel::selectWallpaperPlugin,
                        onNextPluginWallpaper = viewModel::nextPluginWallpaper,
                        onOpenPluginSettings = viewModel::openPluginSettings,
                        onRefreshPlugins = viewModel::refreshWallpaperPlugins,
                        onBackdropDimmingPreview = viewModel::setLiveBackdropDimming,
                        onBackdropDimmingCommit = viewModel::commitBackdropDimming,
                        onGridColumnsChange = viewModel::setGridColumns,
                        onToggle24HourClock = viewModel::setUse24HourClock,
                        onToggleShowLabels = viewModel::setShowAppLabels,
                        onToggleCompactTiles = viewModel::setCompactTiles,
                        onApplyManualWeatherCity = viewModel::setManualWeatherCity,
                        onUseDeviceLocationWeather = viewModel::useDeviceLocationForWeather,
                        onLocationPermissionUpdated = viewModel::onLocationPermissionUpdated,
                        onToggleFahrenheit = viewModel::setUseFahrenheit,
                        onUnhideApp = { pkg -> viewModel.setHidden(pkg, hidden = false) },
                        onOpenSystemSettings = viewModel::openSystemSettings,
                    )
                }
            }
        }

        val menuApp = uiState.actionMenuApp
        if (menuApp != null) {
            val activeDockList = uiState.dockApps
            val dockIndex = activeDockList.indexOfFirst { it.packageName == menuApp.packageName }
            AppActionDialog(
                app = menuApp,
                isInDock = dockIndex != -1,
                dockIndex = dockIndex,
                dockCount = activeDockList.size,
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
            )
        }

        if (uiState.showWifiDialog) {
            WifiNetworksDialog(
                networks = uiState.wifiNetworks,
                connectedSsid = uiState.connectedWifiSsid,
                hasPermission = uiState.hasWifiScanPermission,
                isScanning = uiState.isScanningWifi,
                statusMessage = uiState.wifiStatusMessage,
                onDismiss = viewModel::dismissWifiDialog,
                onPermissionResult = viewModel::onWifiPermissionUpdated,
                onScan = viewModel::scanWifiNetworks,
                onConnect = viewModel::connectToWifi,
                onOpenSystemWifi = viewModel::openSystemWifiPanel,
            )
        }
    }
}

@Composable
private fun WallpaperBackdropLayer(uiState: LauncherUiState) {
    val prefs = uiState.preferences

    // Built-in backdrop underneath so transitions/fallbacks never flash solid black
    Image(
        painter = painterResource(id = prefs.selectedBackdrop.drawableRes),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )

    when (prefs.wallpaperSource) {
        WallpaperSource.BUILTIN -> Unit
        WallpaperSource.CUSTOM_IMAGE -> {
            if (!prefs.customImagePath.isNullOrBlank()) {
                AsyncImage(
                    model = File(prefs.customImagePath),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        WallpaperSource.REMOTE_URL -> {
            if (!uiState.resolvedRemoteBackdropUrl.isNullOrBlank()) {
                AsyncImage(
                    model = uiState.resolvedRemoteBackdropUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        WallpaperSource.PLUGIN -> {
            val pluginItem = uiState.activePluginWallpaper
            if (pluginItem != null) {
                var videoFailed by remember(pluginItem.uri) { mutableStateOf(false) }
                if (pluginItem.isVideo && !videoFailed) {
                    PluginVideoBackdrop(
                        uriString = pluginItem.uri,
                        onVideoError = { videoFailed = true },
                    )
                } else {
                    AsyncImage(
                        model = pluginItem.uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PluginVideoBackdrop(
    uriString: String,
    onVideoError: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mediaPlayerRef by remember(uriString) { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember(uriString) { mutableStateOf<Surface?>(null) }

    DisposableEffect(lifecycleOwner, uriString) {
        val observer = LifecycleEventObserver { _, event ->
            val mp = mediaPlayerRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching { if (mp.isPlaying) mp.pause() }
                Lifecycle.Event.ON_RESUME -> runCatching { mp.start() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mediaPlayerRef?.let { mp ->
                runCatching { mp.stop() }
                runCatching { mp.release() }
            }
            mediaPlayerRef = null
            surfaceRef?.release()
            surfaceRef = null
        }
    }

    key(uriString) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            val player = MediaPlayer()
                            val surface = Surface(surfaceTexture)
                            mediaPlayerRef = player
                            surfaceRef = surface
                            runCatching {
                                player.setAudioAttributes(
                                    android.media.AudioAttributes.Builder()
                                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MOVIE)
                                        .build()
                                )
                                player.setSurface(surface)
                                player.setDataSource(context, Uri.parse(uriString))
                                player.isLooping = true
                                player.setVolume(0f, 0f)
                                player.setOnVideoSizeChangedListener { _, videoW, videoH ->
                                    if (videoW > 0 && videoH > 0 && this@apply.width > 0 && this@apply.height > 0) {
                                        val viewW = this@apply.width.toFloat()
                                        val viewH = this@apply.height.toFloat()
                                        val scaleX: Float
                                        val scaleY: Float
                                        val videoRatio = videoW.toFloat() / videoH.toFloat()
                                        val viewRatio = viewW / viewH
                                        if (videoRatio > viewRatio) {
                                            scaleX = videoRatio / viewRatio
                                            scaleY = 1f
                                        } else {
                                            scaleX = 1f
                                            scaleY = viewRatio / videoRatio
                                        }
                                        val matrix = Matrix()
                                        matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
                                        setTransform(matrix)
                                    }
                                }
                                player.setOnPreparedListener { mp ->
                                    mp.setVolume(0f, 0f)
                                    mp.isLooping = true
                                    mp.start()
                                }
                                player.setOnErrorListener { _, _, _ ->
                                    onVideoError()
                                    true
                                }
                                player.prepareAsync()
                            }.onFailure {
                                onVideoError()
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) = Unit

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            mediaPlayerRef?.let { mp ->
                                runCatching { mp.stop() }
                                runCatching { mp.release() }
                            }
                            mediaPlayerRef = null
                            surfaceRef?.release()
                            surfaceRef = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    }
                }
            },
        )
    }
}
