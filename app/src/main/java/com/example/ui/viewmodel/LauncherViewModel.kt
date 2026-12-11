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
import com.example.data.model.NetworkStatus
import com.example.data.model.TvInputSource
import com.example.data.model.WallpaperPluginInfo
import com.example.data.model.WallpaperSource
import com.example.data.repository.InstalledAppsRepository
import com.example.data.repository.LauncherPreferencesRepository
import com.example.data.repository.TvAndWallpaperRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    val networkStatus: NetworkStatus = NetworkStatus.WIFI,
    val isDefaultHome: Boolean = false,
    val tvInputs: List<TvInputSource> = emptyList(),
    val showInputsDialog: Boolean = false,
    val wallpaperPlugins: List<WallpaperPluginInfo> = emptyList(),
    val resolvedRemoteBackdropUrl: String? = null,
    val isResolvingWallpaper: Boolean = false,
    val wallpaperError: String? = null,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appsRepository = InstalledAppsRepository(application.applicationContext)
    private val prefsRepository = LauncherPreferencesRepository(application.applicationContext)
    private val tvWallpaperRepo = TvAndWallpaperRepository(application.applicationContext)

    private val rawInstalledApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val isLoading = MutableStateFlow(true)
    private val activeTab = MutableStateFlow(LauncherTab.HOME)
    private val searchQuery = MutableStateFlow("")
    private val actionMenuPackage = MutableStateFlow<String?>(null)
    private val isDefaultHome = MutableStateFlow(false)
    private val tvInputs = MutableStateFlow<List<TvInputSource>>(emptyList())
    private val showInputsDialog = MutableStateFlow(false)
    private val wallpaperPlugins = MutableStateFlow<List<WallpaperPluginInfo>>(emptyList())
    private val resolvedRemoteBackdropUrl = MutableStateFlow<String?>(null)
    private val isResolvingWallpaper = MutableStateFlow(false)
    private val wallpaperError = MutableStateFlow<String?>(null)

    private data class NavState(
        val tab: LauncherTab,
        val query: String,
        val menuPkg: String?,
        val inputsOpen: Boolean,
    )

    private data class WallpaperRuntimeState(
        val plugins: List<WallpaperPluginInfo>,
        val resolvedUrl: String?,
        val resolving: Boolean,
        val error: String?,
    )

    private val navFlow = combine(
        activeTab,
        searchQuery,
        actionMenuPackage,
        showInputsDialog,
    ) { tab, query, menu, inputsOpen -> NavState(tab, query, menu, inputsOpen) }

    private val wallpaperRuntimeFlow = combine(
        wallpaperPlugins,
        resolvedRemoteBackdropUrl,
        isResolvingWallpaper,
        wallpaperError,
    ) { plugins, url, resolving, err -> WallpaperRuntimeState(plugins, url, resolving, err) }

    val uiState: StateFlow<LauncherUiState> = combine(
        rawInstalledApps,
        isLoading,
        prefsRepository.preferencesFlow,
        appsRepository.networkStatusFlow(),
        navFlow,
        isDefaultHome,
        tvInputs,
        wallpaperRuntimeFlow,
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
        val wp = values[7] as WallpaperRuntimeState

        val byPackage = allApps.associateBy { it.packageName }

        val visibleAppsAZ = allApps
            .filter { it.packageName !in prefs.hiddenPackages }
            .sortedBy { it.label.lowercase() }

        val hiddenApps = allApps
            .filter { it.packageName in prefs.hiddenPackages }
            .sortedBy { it.label.lowercase() }

        val dockApps = prefs.dockPackages
            .mapNotNull { byPackage[it] }
            .filter { it.packageName !in prefs.hiddenPackages }
            .take(MAX_DOCK_CARDS)

        val dockPkgSet = dockApps.map { it.packageName }.toSet()
        val remainingAppsAZ = visibleAppsAZ.filter { it.packageName !in dockPkgSet }
        val menuApp = nav.menuPkg?.let { byPackage[it] }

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
            networkStatus = netStatus,
            isDefaultHome = defaultHome,
            tvInputs = inputs,
            showInputsDialog = nav.inputsOpen,
            wallpaperPlugins = wp.plugins,
            resolvedRemoteBackdropUrl = wp.resolvedUrl ?: prefs.remoteWallpaperUrl.takeIf { it.isNotBlank() },
            isResolvingWallpaper = wp.resolving,
            wallpaperError = wp.error,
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

    fun selectTab(tab: LauncherTab) {
        activeTab.value = tab
        if (tab == LauncherTab.CUSTOMIZE) {
            refreshWallpaperPlugins()
        }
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

    fun launchApp(packageName: String) {
        appsRepository.launchApp(packageName)
    }

    fun toggleDockPin(packageName: String) {
        viewModelScope.launch { prefsRepository.toggleDockPin(packageName) }
    }

    fun moveDockApp(packageName: String, delta: Int) {
        viewModelScope.launch { prefsRepository.moveDockApp(packageName, delta) }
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
        viewModelScope.launch { prefsRepository.setWallpaperSource(source) }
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
        }
    }

    fun openPluginSettings(plugin: WallpaperPluginInfo) {
        tvWallpaperRepo.openPluginSettings(plugin)
    }

    fun setBackdropDimming(dimming: Float) {
        viewModelScope.launch { prefsRepository.setBackdropDimming(dimming) }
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
