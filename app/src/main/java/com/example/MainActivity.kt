package com.example

import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import androidx.annotation.OptIn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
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
import com.example.ui.theme.LuminaTvTheme
import com.example.ui.viewmodel.LauncherUiState
import com.example.ui.viewmodel.LauncherViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch(Dispatchers.IO) {
            AerialMediaCache.prewarm(applicationContext)
        }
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

    var movingPackage by remember { mutableStateOf<String?>(null) }
    var videoPaused by remember { mutableStateOf(false) }
    var resumeVideoJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                // Video decode competes with the cards on this TV; pause while navigating.
                if (event.type == KeyEventType.KeyDown) {
                    resumeVideoJob?.cancel()
                    videoPaused = true
                    resumeVideoJob = scope.launch {
                        delay(1_200L)
                        videoPaused = false
                    }
                }
                false
            },
    ) {
        val isCompactWidth = maxWidth < 680.dp
        val prefs = uiState.preferences

        // Wallpaper layer: Built-in theme, device image, remote URL, or 3rd-party plugin (image/video)
        WallpaperBackdropLayer(
            uiState = uiState,
            videoPaused = videoPaused,
            onVideoError = viewModel::onWallpaperVideoError,
        )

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
                    onOpenWifi = viewModel::openSystemWifiPanel,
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
                        onMoveApp = viewModel::moveAppAcrossLayout,
                        movingPackage = movingPackage,
                        onMovingPackageChange = { movingPackage = it },
                        onToggleFullScreenApps = viewModel::toggleFullScreenAppsMode,
                        onExitFullScreenApps = viewModel::exitFullScreenAppsMode,
                        onOpenInputs = viewModel::openInputsDialog,
                        onOpenWifi = viewModel::openSystemWifiPanel,
                        onOpenCustomize = { viewModel.selectTab(LauncherTab.CUSTOMIZE) },
                        onOpenSystemSettings = { viewModel.openSystemSettings(Settings.ACTION_SETTINGS) },
                        onRefreshWeather = viewModel::refreshWeather,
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
                        onNextUnsplashWallpaper = viewModel::refreshUnsplashWallpaper,
                        onOpenPluginSettings = viewModel::openPluginSettings,
                        onRefreshPlugins = viewModel::refreshWallpaperPlugins,
                        onBackdropDimmingPreview = viewModel::setLiveBackdropDimming,
                        onBackdropDimmingCommit = viewModel::commitBackdropDimming,
                        onGridColumnsChange = viewModel::setGridColumns,
                        onToggle24HourClock = viewModel::setUse24HourClock,
                        onToggleShowLabels = viewModel::setShowAppLabels,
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
            AppActionDialog(
                app = menuApp,
                isInDock = activeDockList.any { it.packageName == menuApp.packageName },
                dockCount = activeDockList.size,
                onDismiss = viewModel::dismissActionMenu,
                onLaunch = { viewModel.launchApp(menuApp.packageName) },
                onMove = {
                    movingPackage = menuApp.packageName
                    viewModel.dismissActionMenu()
                },
                onToggleDockPin = { viewModel.toggleDockPin(menuApp.packageName) },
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
    }
}

@Composable
private fun WallpaperBackdropLayer(
    uiState: LauncherUiState,
    videoPaused: Boolean,
    onVideoError: (String) -> Unit,
) {
    val prefs = uiState.preferences

    // ExoPlayer + cache setup is heavy; do it after the cards have drawn so the launcher
    // is responsive immediately and the built-in image covers the wait.
    var videoReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(5_000L)
        videoReady = true
    }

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
        WallpaperSource.REMOTE_URL, WallpaperSource.UNSPLASH -> {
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
                if (pluginItem.isVideo && videoReady) {
                    PluginVideoBackdrop(
                        uriString = pluginItem.uri,
                        paused = videoPaused,
                        onVideoError = { onVideoError(pluginItem.uri) },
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

@UnstableApi
internal object AerialMediaCache {
    @Volatile
    private var cache: SimpleCache? = null

    /** Open the cache database off the main thread before the first frame needs it. */
    fun prewarm(context: Context) {
        dataSourceFactory(context)
    }

    fun dataSourceFactory(context: Context): CacheDataSource.Factory {
        val appContext = context.applicationContext
        val instance = cache ?: synchronized(this) {
            cache ?: SimpleCache(
                File(appContext.cacheDir, "aerial_media_cache"),
                LeastRecentlyUsedCacheEvictor(150L * 1024L * 1024L),
                StandaloneDatabaseProvider(appContext),
            ).also { cache = it }
        }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(8_000)
            .setUserAgent("LuminaTV/1.0")
        val upstreamFactory = DefaultDataSource.Factory(appContext, httpFactory)
        return CacheDataSource.Factory()
            .setCache(instance)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PluginVideoBackdrop(
    uriString: String,
    paused: Boolean,
    onVideoError: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val exoPlayer = remember(uriString) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                1_500, // minBufferMs
                10_000, // maxBufferMs
                250, // bufferForPlaybackMs - instant first-frame startup
                500, // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                // Cap at 1080p: smaller track starts faster and decodes lighter on TV hardware.
                .setMaxVideoSize(1920, 1080)
                .build()
        }

        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(AerialMediaCache.dataSourceFactory(context))

        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                playWhenReady = true
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        onVideoError()
                    }
                })
                setMediaItem(MediaItem.fromUri(Uri.parse(uriString)))
                prepare()
            }
    }

    LaunchedEffect(paused, exoPlayer) {
        if (paused) exoPlayer.pause() else exoPlayer.play()
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    key(uriString) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
        )
    }
}
