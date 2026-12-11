package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BackdropTheme
import com.example.data.model.InstalledApp
import com.example.data.model.LauncherPreferences
import com.example.data.model.LauncherTab
import com.example.data.model.MAX_DOCK_CARDS
import com.example.data.model.MAX_GRID_COLUMNS
import com.example.data.model.MIN_GRID_COLUMNS
import com.example.data.model.NetworkStatus
import com.example.data.model.PluginWallpaperItem
import com.example.data.model.TvInputSource
import com.example.data.model.WallpaperPluginInfo
import com.example.data.model.WallpaperSource
import com.example.data.model.WeatherInfo
import com.example.data.model.WifiNetworkItem
import com.example.data.repository.InstalledAppsRepository
import com.example.data.repository.LauncherPreferencesRepository
import com.example.data.repository.TvAndWallpaperRepository
import com.example.data.repository.WeatherRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LauncherUiState(
    val isLoading: Boolean = true,
    val activeTab: LauncherTab = LauncherTab.HOME,
    val searchQuery: String = "",
    val dockApps: List<InstalledApp> = emptyList(),
    val remainingAppsAZ: List<InstalledApp> = emptyList(),
    val allVisibleAppsAZ: List<InstalledApp> = emptyList(),
    val hiddenApps: List<InstalledApp> = emptyList(),
    val actionMenuApp: InstalledApp? = null,
    val preferences: LauncherPreferences = LauncherPreferences(),
    val liveBackdropDimming: Float = 0.35f,
    val networkStatus: NetworkStatus = NetworkStatus.WIFI,
    val isDefaultHome: Boolean = false,
    val tvInputs: List<TvInputSource> = emptyList(),
    val showInputsDialog: Boolean = false,
    val showWifiDialog: Boolean = false,
    val wifiNetworks: List<WifiNetworkItem> = emptyList(),
    val connectedWifiSsid: String? = null,
    val hasWifiScanPermission: Boolean = false,
    val isScanningWifi: Boolean = false,
    val wifiStatusMessage: String? = null,
    val wallpaperPlugins: List<WallpaperPluginInfo> = emptyList(),
    val pluginWallpapers: List<PluginWallpaperItem> = emptyList(),
    val pluginWallpaperIndex: Int = 0,
    val activePluginWallpaper: PluginWallpaperItem? = null,
    val resolvedRemoteBackdropUrl: String? = null,
    val isResolvingWallpaper: Boolean = false,
    val wallpaperError: String? = null,
    val weatherInfo: WeatherInfo? = null,
    val hasLocationPermission: Boolean = false,
    val isLoadingWeather: Boolean = false,
    val weatherError: String? = null,
    val isFullScreenAppsMode: Boolean = false,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appsRepository = InstalledAppsRepository(application.applicationContext)
    private val prefsRepository = LauncherPreferencesRepository(application.applicationContext)
    private val tvWallpaperRepo = TvAndWallpaperRepository(application.applicationContext)
    private val weatherRepo = WeatherRepository(application.applicationContext)

    private val rawInstalledApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val isLoading = MutableStateFlow(true)
    private val activeTab = MutableStateFlow(LauncherTab.HOME)
    private val searchQuery = MutableStateFlow("")
    private val actionMenuPackage = MutableStateFlow<String?>(null)
    private val isDefaultHome = MutableStateFlow(false)
    private val tvInputs = MutableStateFlow<List<TvInputSource>>(emptyList())
    private val showInputsDialog = MutableStateFlow(false)

    private val showWifiDialog = MutableStateFlow(false)
    private val wifiNetworks = MutableStateFlow<List<WifiNetworkItem>>(emptyList())
    private val connectedWifiSsid = MutableStateFlow<String?>(null)
    private val hasWifiScanPermission = MutableStateFlow(false)
    private val isScanningWifi = MutableStateFlow(false)
    private val wifiStatusMessage = MutableStateFlow<String?>(null)

    private val wallpaperPlugins = MutableStateFlow<List<WallpaperPluginInfo>>(emptyList())
    private val pluginWallpapers = MutableStateFlow<List<PluginWallpaperItem>>(emptyList())
    private val pluginWallpaperIndex = MutableStateFlow(0)
    private val loadedPluginPackage = MutableStateFlow<String?>(null)
    private var activePluginLoadPkg: String? = null
    private val resolvedRemoteBackdropUrl = MutableStateFlow<String?>(null)
    private val isResolvingWallpaper = MutableStateFlow(false)
    private val wallpaperError = MutableStateFlow<String?>(null)
    private val backdropDimmingOverride = MutableStateFlow<Float?>(null)

    private val weatherInfo = MutableStateFlow<WeatherInfo?>(null)
    private val hasLocationPermission = MutableStateFlow(weatherRepo.hasLocationPermission())
    private val isLoadingWeather = MutableStateFlow(false)
    private val weatherError = MutableStateFlow<String?>(null)
    private val isFullScreenAppsMode = MutableStateFlow(false)
    var hasAutoPromptedLocation: Boolean = false
        private set

    fun markLocationAutoPrompted() {
        hasAutoPromptedLocation = true
    }

    private data class NavState(
        val tab: LauncherTab,
        val query: String,
        val menuPkg: String?,
        val inputsOpen: Boolean,
        val wifiOpen: Boolean,
        val fullScreenApps: Boolean,
    )

    private data class WifiRuntimeState(
        val networks: List<WifiNetworkItem>,
        val connectedSsid: String?,
        val hasPermission: Boolean,
        val isScanning: Boolean,
        val statusMessage: String?,
    )

    private data class WeatherRuntimeState(
        val info: WeatherInfo?,
        val hasPermission: Boolean,
        val loading: Boolean,
        val error: String?,
    )

    private data class WallpaperRuntimeState(
        val plugins: List<WallpaperPluginInfo>,
        val pluginItems: List<PluginWallpaperItem>,
        val pluginIndex: Int,
        val resolvedUrl: String?,
        val resolving: Boolean,
        val error: String?,
        val dimmingOverride: Float?,
    )

    private val navFlow = combine(
        combine(activeTab, searchQuery, actionMenuPackage) { tab, query, menu ->
            Triple(tab, query, menu)
        },
        combine(showInputsDialog, showWifiDialog, isFullScreenAppsMode) { inputsOpen, wifiOpen, fullScreen ->
            Triple(inputsOpen, wifiOpen, fullScreen)
        },
    ) { first, second ->
        NavState(
            tab = first.first,
            query = first.second,
            menuPkg = first.third,
            inputsOpen = second.first,
            wifiOpen = second.second,
            fullScreenApps = second.third,
        )
    }

    private val wifiRuntimeFlow = combine(
        wifiNetworks,
        connectedWifiSsid,
        hasWifiScanPermission,
        isScanningWifi,
        wifiStatusMessage,
    ) { nets, ssid, perm, scanning, msg ->
        WifiRuntimeState(nets, ssid, perm, scanning, msg)
    }

    private val weatherRuntimeFlow = combine(
        weatherInfo,
        hasLocationPermission,
        isLoadingWeather,
        weatherError,
    ) { info, perm, loading, err ->
        WeatherRuntimeState(info, perm, loading, err)
    }

    private val wallpaperRuntimeFlow = combine(
        combine(wallpaperPlugins, pluginWallpapers, pluginWallpaperIndex) { plugins, items, idx ->
            Triple(plugins, items, idx)
        },
        combine(resolvedRemoteBackdropUrl, isResolvingWallpaper, wallpaperError, backdropDimmingOverride) { url, res, err, dim ->
            listOf(url, res, err, dim)
        },
    ) { wpTriple, extra ->
        WallpaperRuntimeState(
            plugins = wpTriple.first,
            pluginItems = wpTriple.second,
            pluginIndex = wpTriple.third,
            resolvedUrl = extra[0] as String?,
            resolving = extra[1] as Boolean,
            error = extra[2] as String?,
            dimmingOverride = extra[3] as Float?,
        )
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        rawInstalledApps,
        isLoading,
        prefsRepository.preferencesFlow,
        appsRepository.networkStatusFlow(),
        navFlow,
        isDefaultHome,
        tvInputs,
        wifiRuntimeFlow,
        wallpaperRuntimeFlow,
        weatherRuntimeFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allApps = values[0] as List<InstalledApp>
        val loading = values[1] as Boolean
        val prefs = values[2] as LauncherPreferences
        val netStatus = values[3] as NetworkStatus
        val nav = values[4] as NavState
        val defaultHome = values[5] as Boolean
        @Suppress("UNCHECKED_CAST")
        val inputs = values[6] as List<TvInputSource>
        val wifi = values[7] as WifiRuntimeState
        val wp = values[8] as WallpaperRuntimeState
        val wx = values[9] as WeatherRuntimeState

        val byPackage = allApps.associateBy { it.packageName }

        val unhiddenApps = allApps.filter { it.packageName !in prefs.hiddenPackages }
        val alphaSorted = unhiddenApps.sortedBy { it.label.lowercase() }
        val orderMap = prefs.gridAppOrder.withIndex().associate { it.value to it.index }
        val visibleAppsAZ = unhiddenApps.sortedWith(
            compareBy<InstalledApp> { orderMap[it.packageName] ?: Int.MAX_VALUE }
                .thenBy { it.label.lowercase() }
        )

        val hiddenApps = allApps
            .filter { it.packageName in prefs.hiddenPackages }
            .sortedBy { it.label.lowercase() }

        val activeRowCount = prefs.gridColumns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)
        val dockApps = prefs.dockPackages
            .mapNotNull { byPackage[it] }
            .filter { it.packageName !in prefs.hiddenPackages }
            .take(activeRowCount)

        val dockPkgSet = dockApps.map { it.packageName }.toSet()
        val remainingAppsAZ = visibleAppsAZ.filter { it.packageName !in dockPkgSet }
        val menuApp = nav.menuPkg?.let { byPackage[it] }

        val safeIndex = if (wp.pluginItems.isNotEmpty()) {
            wp.pluginIndex.mod(wp.pluginItems.size)
        } else {
            0
        }
        val activePluginItem = wp.pluginItems.getOrNull(safeIndex)
        val effectiveDimming = (wp.dimmingOverride ?: prefs.backdropDimming).coerceIn(0f, 0.92f)

        LauncherUiState(
            isLoading = loading,
            activeTab = nav.tab,
            searchQuery = nav.query,
            dockApps = dockApps,
            remainingAppsAZ = remainingAppsAZ,
            allVisibleAppsAZ = visibleAppsAZ,
            hiddenApps = hiddenApps,
            actionMenuApp = menuApp,
            preferences = prefs,
            liveBackdropDimming = effectiveDimming,
            networkStatus = netStatus,
            isDefaultHome = defaultHome,
            tvInputs = inputs,
            showInputsDialog = nav.inputsOpen,
            showWifiDialog = nav.wifiOpen,
            wifiNetworks = wifi.networks,
            connectedWifiSsid = wifi.connectedSsid,
            hasWifiScanPermission = wifi.hasPermission,
            isScanningWifi = wifi.isScanning,
            wifiStatusMessage = wifi.statusMessage,
            wallpaperPlugins = wp.plugins,
            pluginWallpapers = wp.pluginItems,
            pluginWallpaperIndex = safeIndex,
            activePluginWallpaper = activePluginItem,
            resolvedRemoteBackdropUrl = wp.resolvedUrl ?: prefs.remoteWallpaperUrl.takeIf { it.isNotBlank() },
            isResolvingWallpaper = wp.resolving,
            wallpaperError = wp.error,
            weatherInfo = wx.info,
            hasLocationPermission = wx.hasPermission,
            isLoadingWeather = wx.loading,
            weatherError = wx.error,
            isFullScreenAppsMode = nav.fullScreenApps,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState(),
    )

    init {
        refreshApps()
        refreshDefaultHomeStatus()
        refreshTvInputs()
        refreshWallpaperPlugins()

        viewModelScope.launch {
            appsRepository.packageChangesFlow().collect {
                refreshApps()
                refreshWallpaperPlugins()
            }
        }

        // Immediately prime cached plugin wallpapers before package discovery finishes
        viewModelScope.launch {
            prefsRepository.preferencesFlow
                .map { it.wallpaperSource to it.selectedPluginPackage }
                .distinctUntilChanged()
                .collect { (source, pkg) ->
                    if (source == WallpaperSource.PLUGIN && !pkg.isNullOrBlank()) {
                        if (loadedPluginPackage.value != pkg || pluginWallpapers.value.isEmpty()) {
                            val cached = tvWallpaperRepo.getCachedPluginWallpapers(pkg)
                            if (cached.isNotEmpty()) {
                                loadedPluginPackage.value = pkg
                                pluginWallpapers.value = cached
                                pluginWallpaperIndex.value = 0
                            }
                        }
                    }
                }
        }

        viewModelScope.launch {
            combine(
                prefsRepository.preferencesFlow,
                wallpaperPlugins,
            ) { prefs, plugins ->
                Triple(prefs.wallpaperSource, prefs.selectedPluginPackage, plugins)
            }.distinctUntilChanged().collect { (source, pkg, plugins) ->
                if (source == WallpaperSource.PLUGIN && !pkg.isNullOrBlank()) {
                    val plugin = plugins.firstOrNull { it.packageName == pkg }
                    if (plugin != null &&
                        (loadedPluginPackage.value != pkg || pluginWallpapers.value.isEmpty())
                    ) {
                        loadPluginWallpapers(plugin)
                    }
                }
            }
        }

        // Automatically fetch weather when manual city changes or on startup if location granted
        viewModelScope.launch {
            prefsRepository.preferencesFlow
                .combine(hasLocationPermission) { prefs, hasPerm -> prefs.manualWeatherCity to hasPerm }
                .distinctUntilChanged()
                .collect { (city, hasPerm) ->
                    if (city.isNotBlank() || hasPerm) {
                        fetchWeatherForCity(city)
                    }
                }
        }

        // Periodically refresh local weather in the background every 30 minutes
        viewModelScope.launch {
            while (true) {
                delay(30 * 60_000L)
                refreshWeather()
            }
        }
    }

    fun refreshApps() {
        viewModelScope.launch {
            isLoading.value = true
            val apps = appsRepository.loadInstalledApps()
            rawInstalledApps.value = apps
            isLoading.value = false

            if (apps.isNotEmpty()) {
                val tvFirst = apps.sortedWith(
                    compareByDescending<InstalledApp> { it.isTvApp }.thenBy { it.label.lowercase() }
                )
                val initialDock = tvFirst.take(MAX_DOCK_CARDS).map { it.packageName }
                prefsRepository.initializeDefaultDockIfNeeded(initialDock)
            }
        }
    }

    fun refreshDefaultHomeStatus() {
        isDefaultHome.value = appsRepository.isDefaultHomeLauncher()
    }

    fun refreshTvInputs() {
        viewModelScope.launch {
            tvInputs.value = tvWallpaperRepo.loadTvInputs()
        }
    }

    fun refreshWallpaperPlugins() {
        viewModelScope.launch {
            wallpaperPlugins.value = tvWallpaperRepo.discoverWallpaperPlugins()
        }
    }

    fun onLocationPermissionUpdated() {
        hasLocationPermission.value = weatherRepo.hasLocationPermission()
        refreshWeather()
    }

    fun refreshWeather() {
        val manualCity = uiState.value.preferences.manualWeatherCity
        hasLocationPermission.value = weatherRepo.hasLocationPermission()
        if (manualCity.isNotBlank() || hasLocationPermission.value) {
            viewModelScope.launch { fetchWeatherForCity(manualCity) }
        }
    }

    private suspend fun fetchWeatherForCity(city: String) {
        isLoadingWeather.value = true
        weatherError.value = null
        val res = weatherRepo.fetchWeather(city)
        res.onSuccess { info ->
            weatherInfo.value = info
        }.onFailure { err ->
            weatherError.value = err.message ?: "Weather unavailable"
        }
        isLoadingWeather.value = false
    }

    fun setManualWeatherCity(city: String) {
        viewModelScope.launch {
            prefsRepository.setManualWeatherCity(city)
            fetchWeatherForCity(city)
        }
    }

    fun useDeviceLocationForWeather() {
        viewModelScope.launch {
            prefsRepository.setManualWeatherCity("")
            hasLocationPermission.value = weatherRepo.hasLocationPermission()
            if (hasLocationPermission.value) {
                fetchWeatherForCity("")
            }
        }
    }

    fun setUseFahrenheit(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setUseFahrenheit(enabled) }
    }

    fun selectTab(tab: LauncherTab) {
        activeTab.value = tab
        if (tab != LauncherTab.HOME) {
            isFullScreenAppsMode.value = false
        }
        if (tab == LauncherTab.CUSTOMIZE) {
            refreshWallpaperPlugins()
        }
    }

    fun toggleFullScreenAppsMode() {
        isFullScreenAppsMode.value = !isFullScreenAppsMode.value
    }

    fun exitFullScreenAppsMode() {
        isFullScreenAppsMode.value = false
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun openActionMenu(packageName: String) {
        actionMenuPackage.value = packageName
    }

    fun dismissActionMenu() {
        actionMenuPackage.value = null
    }

    fun openInputsDialog() {
        refreshTvInputs()
        showInputsDialog.value = true
    }

    fun dismissInputsDialog() {
        showInputsDialog.value = false
    }

    fun launchTvInput(inputId: String) {
        showInputsDialog.value = false
        tvWallpaperRepo.launchTvInput(inputId)
    }

    fun openWifiDialog() {
        wifiStatusMessage.value = null
        hasWifiScanPermission.value = tvWallpaperRepo.hasWifiScanPermission()
        connectedWifiSsid.value = tvWallpaperRepo.getCurrentWifiSsid()
        showWifiDialog.value = true
        scanWifiNetworks()
    }

    fun dismissWifiDialog() {
        showWifiDialog.value = false
    }

    fun onWifiPermissionUpdated() {
        hasWifiScanPermission.value = tvWallpaperRepo.hasWifiScanPermission()
        connectedWifiSsid.value = tvWallpaperRepo.getCurrentWifiSsid()
        scanWifiNetworks()
    }

    fun scanWifiNetworks() {
        viewModelScope.launch {
            isScanningWifi.value = true
            hasWifiScanPermission.value = tvWallpaperRepo.hasWifiScanPermission()
            connectedWifiSsid.value = tvWallpaperRepo.getCurrentWifiSsid()
            wifiNetworks.value = tvWallpaperRepo.scanWifiNetworks()
            isScanningWifi.value = false
        }
    }

    fun connectToWifi(ssid: String, password: String?, isSecured: Boolean) {
        viewModelScope.launch {
            isScanningWifi.value = true
            wifiStatusMessage.value = "Connecting to $ssid…"
            val result = tvWallpaperRepo.connectToWifi(ssid, password, isSecured)
            result.onSuccess { msg ->
                wifiStatusMessage.value = msg
            }.onFailure { err ->
                wifiStatusMessage.value = err.message ?: "Unable to connect to $ssid"
            }
            connectedWifiSsid.value = tvWallpaperRepo.getCurrentWifiSsid()
            wifiNetworks.value = tvWallpaperRepo.scanWifiNetworks()
            isScanningWifi.value = false
        }
    }

    fun openSystemWifiPanel() {
        tvWallpaperRepo.openWifiSettingsPanel()
    }

    fun launchApp(packageName: String) {
        appsRepository.launchApp(packageName)
    }

    fun toggleDockPin(packageName: String) {
        val activeSlots = uiState.value.preferences.gridColumns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)
        viewModelScope.launch { prefsRepository.toggleDockPin(packageName, activeSlots) }
    }

    fun moveDockApp(packageName: String, delta: Int) {
        viewModelScope.launch { prefsRepository.moveDockApp(packageName, delta) }
    }

    fun moveGridApp(packageName: String, delta: Int) {
        viewModelScope.launch {
            val allVisible = uiState.value.allVisibleAppsAZ.map { it.packageName }
            prefsRepository.moveGridApp(packageName, delta, allVisible)
        }
    }

    fun setHidden(packageName: String, hidden: Boolean) {
        viewModelScope.launch {
            prefsRepository.setHidden(packageName, hidden)
            if (hidden && actionMenuPackage.value == packageName) {
                actionMenuPackage.value = null
            }
        }
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch { prefsRepository.setGridColumns(columns) }
    }

    fun setWallpaperSource(source: WallpaperSource) {
        wallpaperError.value = null
        viewModelScope.launch {
            prefsRepository.setWallpaperSource(source)
            if (source == WallpaperSource.PLUGIN) {
                val plugins = tvWallpaperRepo.discoverWallpaperPlugins()
                wallpaperPlugins.value = plugins
                val currentPkg = uiState.value.preferences.selectedPluginPackage
                val target = plugins.firstOrNull { it.packageName == currentPkg } ?: plugins.firstOrNull()
                if (target != null) {
                    if (target.packageName != currentPkg) {
                        prefsRepository.setSelectedPlugin(target.packageName)
                    } else if (pluginWallpapers.value.isEmpty()) {
                        loadPluginWallpapers(target)
                    }
                }
            }
        }
    }

    fun selectBackdrop(theme: BackdropTheme) {
        wallpaperError.value = null
        viewModelScope.launch { prefsRepository.setBackdrop(theme) }
    }

    fun saveCustomLocalWallpaper(uri: Uri) {
        viewModelScope.launch {
            isResolvingWallpaper.value = true
            wallpaperError.value = null
            val savedPath = tvWallpaperRepo.copyPickedImageToInternalStorage(uri)
            if (savedPath != null) {
                prefsRepository.setCustomImagePath(savedPath)
            } else {
                wallpaperError.value = "Could not load selected image"
            }
            isResolvingWallpaper.value = false
        }
    }

    fun applyRemoteWallpaperUrl(url: String) {
        viewModelScope.launch {
            isResolvingWallpaper.value = true
            wallpaperError.value = null
            val result = tvWallpaperRepo.resolveRemoteWallpaperUrl(url)
            result.onSuccess { resolved ->
                resolvedRemoteBackdropUrl.value = resolved
                prefsRepository.setRemoteWallpaperUrl(url.trim())
            }.onFailure { err ->
                wallpaperError.value = err.message ?: "Failed to load wallpaper URL"
            }
            isResolvingWallpaper.value = false
        }
    }

    fun selectWallpaperPlugin(plugin: WallpaperPluginInfo) {
        wallpaperError.value = null
        viewModelScope.launch {
            prefsRepository.setSelectedPlugin(plugin.packageName)
            loadPluginWallpapers(plugin)
        }
    }

    fun nextPluginWallpaper() {
        val items = pluginWallpapers.value
        if (items.isNotEmpty()) {
            pluginWallpaperIndex.value = (pluginWallpaperIndex.value + 1) % items.size
        } else {
            val selectedPkg = uiState.value.preferences.selectedPluginPackage
            val plugin = wallpaperPlugins.value.firstOrNull { it.packageName == selectedPkg } ?: return
            viewModelScope.launch { loadPluginWallpapers(plugin) }
        }
    }

    private suspend fun loadPluginWallpapers(plugin: WallpaperPluginInfo) {
        if (activePluginLoadPkg == plugin.packageName) return
        activePluginLoadPkg = plugin.packageName
        wallpaperError.value = null

        val switchingPlugin = loadedPluginPackage.value != plugin.packageName
        loadedPluginPackage.value = plugin.packageName

        val cached = tvWallpaperRepo.getCachedPluginWallpapers(plugin.packageName)
        if (cached.isNotEmpty() && (switchingPlugin || pluginWallpapers.value.isEmpty())) {
            pluginWallpapers.value = cached
            pluginWallpaperIndex.value = 0
        } else if (pluginWallpapers.value.isEmpty() || switchingPlugin) {
            isResolvingWallpaper.value = true
        }

        try {
            val result = tvWallpaperRepo.fetchPluginWallpapers(plugin)
            result.onSuccess { items ->
                val currentActiveUri = if (!switchingPlugin) {
                    pluginWallpapers.value.getOrNull(pluginWallpaperIndex.value.coerceAtLeast(0))?.uri
                } else {
                    null
                }

                if (currentActiveUri != null) {
                    val keptIdx = items.indexOfFirst { it.uri == currentActiveUri }
                    if (keptIdx != -1) {
                        // Preserve currently playing/buffering video so ExoPlayer is never interrupted
                        pluginWallpapers.value = items
                        pluginWallpaperIndex.value = keptIdx
                        return@onSuccess
                    }
                }

                if (items != pluginWallpapers.value) {
                    pluginWallpapers.value = items
                    pluginWallpaperIndex.value = 0
                }
            }.onFailure { err ->
                if (pluginWallpapers.value.isEmpty()) {
                    wallpaperError.value = err.message ?: "Failed to connect to ${plugin.displayName}"
                }
            }
        } finally {
            if (activePluginLoadPkg == plugin.packageName) {
                activePluginLoadPkg = null
            }
            isResolvingWallpaper.value = false
        }
    }

    fun openPluginSettings(plugin: WallpaperPluginInfo) {
        tvWallpaperRepo.openPluginSettings(plugin)
    }

    fun setLiveBackdropDimming(dimming: Float) {
        backdropDimmingOverride.value = dimming.coerceIn(0f, 0.92f)
    }

    fun commitBackdropDimming(dimming: Float) {
        val clamped = dimming.coerceIn(0f, 0.92f)
        backdropDimmingOverride.value = clamped
        viewModelScope.launch {
            prefsRepository.setBackdropDimming(clamped)
            backdropDimmingOverride.value = null
        }
    }

    fun setUse24HourClock(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setUse24HourClock(enabled) }
    }

    fun setShowAppLabels(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setShowAppLabels(enabled) }
    }

    fun setCompactTiles(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setCompactTiles(enabled) }
    }

    fun openAppInfo(packageName: String) {
        actionMenuPackage.value = null
        appsRepository.openAppInfo(packageName)
    }

    fun requestUninstall(packageName: String) {
        actionMenuPackage.value = null
        appsRepository.requestUninstall(packageName)
    }

    fun openSystemSettings(action: String = Settings.ACTION_SETTINGS) {
        appsRepository.openSystemSettings(action)
    }
}
