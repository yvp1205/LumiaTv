package com.example.ui.viewmodel

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppCategory
import com.example.data.model.BackdropTheme
import com.example.data.model.InstalledApp
import com.example.data.model.LauncherPreferences
import com.example.data.model.LauncherTab
import com.example.data.model.NetworkStatus
import com.example.data.repository.InstalledAppsRepository
import com.example.data.repository.LauncherPreferencesRepository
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
    val selectedCategoryFilter: AppCategory? = null,
    val allApps: List<InstalledApp> = emptyList(),
    val visibleApps: List<InstalledApp> = emptyList(),
    val pinnedApps: List<InstalledApp> = emptyList(),
    val recentApps: List<InstalledApp> = emptyList(),
    val hiddenApps: List<InstalledApp> = emptyList(),
    val categorizedApps: Map<AppCategory, List<InstalledApp>> = emptyMap(),
    val focusedApp: InstalledApp? = null,
    val actionMenuApp: InstalledApp? = null,
    val preferences: LauncherPreferences = LauncherPreferences(),
    val networkStatus: NetworkStatus = NetworkStatus.WIFI,
    val isDefaultHome: Boolean = false,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appsRepository = InstalledAppsRepository(application.applicationContext)
    private val prefsRepository = LauncherPreferencesRepository(application.applicationContext)

    private val rawInstalledApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val isLoading = MutableStateFlow(true)
    private val activeTab = MutableStateFlow(LauncherTab.HOME)
    private val searchQuery = MutableStateFlow("")
    private val selectedCategoryFilter = MutableStateFlow<AppCategory?>(null)
    private val focusedPackage = MutableStateFlow<String?>(null)
    private val actionMenuPackage = MutableStateFlow<String?>(null)
    private val isDefaultHome = MutableStateFlow(false)

    private data class NavigationFilterState(
        val tab: LauncherTab,
        val query: String,
        val category: AppCategory?,
        val focusedPkg: String?,
        val menuPkg: String?,
    )

    private val navFilterFlow = combine(
        activeTab,
        searchQuery,
        selectedCategoryFilter,
        focusedPackage,
        actionMenuPackage,
    ) { tab, query, category, focused, menu ->
        NavigationFilterState(tab, query, category, focused, menu)
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        rawInstalledApps,
        isLoading,
        prefsRepository.preferencesFlow,
        appsRepository.networkStatusFlow(),
        navFilterFlow,
        isDefaultHome,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val rawApps = values[0] as List<InstalledApp>
        val loading = values[1] as Boolean
        val prefs = values[2] as LauncherPreferences
        val netStatus = values[3] as NetworkStatus
        val nav = values[4] as NavigationFilterState
        val defaultHome = values[5] as Boolean

        val resolvedApps = rawApps.map { app ->
            val overrideCategory = prefs.customCategories[app.packageName]
            if (overrideCategory != null) app.copy(category = overrideCategory) else app
        }
        val byPackage = resolvedApps.associateBy { it.packageName }

        val visibleApps = resolvedApps.filter { it.packageName !in prefs.hiddenPackages }
        val hiddenApps = resolvedApps.filter { it.packageName in prefs.hiddenPackages }

        val pinnedApps = prefs.pinnedPackages.mapNotNull { byPackage[it] }
            .filter { it.packageName !in prefs.hiddenPackages }

        val recentApps = prefs.recentPackages.mapNotNull { byPackage[it] }
            .filter { it.packageName !in prefs.hiddenPackages }

        val categorized = AppCategory.entries.associateWith { cat ->
            visibleApps.filter { it.category == cat }
        }.filterValues { it.isNotEmpty() }

        val focusedApp = nav.focusedPkg?.let { byPackage[it] }
            ?: pinnedApps.firstOrNull()
            ?: recentApps.firstOrNull()
            ?: visibleApps.firstOrNull()

        val menuApp = nav.menuPkg?.let { byPackage[it] }

        LauncherUiState(
            isLoading = loading,
            activeTab = nav.tab,
            searchQuery = nav.query,
            selectedCategoryFilter = nav.category,
            allApps = resolvedApps,
            visibleApps = visibleApps,
            pinnedApps = pinnedApps,
            recentApps = recentApps,
            hiddenApps = hiddenApps,
            categorizedApps = categorized,
            focusedApp = focusedApp,
            actionMenuApp = menuApp,
            preferences = prefs,
            networkStatus = netStatus,
            isDefaultHome = defaultHome,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState(),
    )

    init {
        refreshApps()
        refreshDefaultHomeStatus()
        viewModelScope.launch {
            appsRepository.packageChangesFlow().collect {
                refreshApps()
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
                val initialPins = apps.take(5).map { it.packageName }
                prefsRepository.initializeDefaultPinsIfNeeded(initialPins)
            }
        }
    }

    fun refreshDefaultHomeStatus() {
        isDefaultHome.value = appsRepository.isDefaultHomeLauncher()
    }

    fun selectTab(tab: LauncherTab) {
        activeTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectCategoryFilter(category: AppCategory?) {
        selectedCategoryFilter.value = category
    }

    fun onAppFocused(packageName: String) {
        focusedPackage.value = packageName
    }

    fun openActionMenu(packageName: String) {
        actionMenuPackage.value = packageName
    }

    fun dismissActionMenu() {
        actionMenuPackage.value = null
    }

    fun launchApp(packageName: String) {
        val launched = appsRepository.launchApp(packageName)
        if (launched) {
            viewModelScope.launch {
                prefsRepository.recordLaunch(packageName)
            }
        }
    }

    fun togglePin(packageName: String) {
        viewModelScope.launch { prefsRepository.togglePin(packageName) }
    }

    fun movePinned(packageName: String, delta: Int) {
        viewModelScope.launch { prefsRepository.movePinned(packageName, delta) }
    }

    fun setHidden(packageName: String, hidden: Boolean) {
        viewModelScope.launch {
            prefsRepository.setHidden(packageName, hidden)
            if (hidden && actionMenuPackage.value == packageName) {
                actionMenuPackage.value = null
            }
        }
    }

    fun setAppCategory(packageName: String, category: AppCategory?) {
        viewModelScope.launch { prefsRepository.setAppCategory(packageName, category) }
    }

    fun selectBackdrop(theme: BackdropTheme) {
        viewModelScope.launch { prefsRepository.setBackdrop(theme) }
    }

    fun setBackdropDimming(dimming: Float) {
        viewModelScope.launch { prefsRepository.setBackdropDimming(dimming) }
    }

    fun setUse24HourClock(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setUse24HourClock(enabled) }
    }

    fun setShowRecentRow(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setShowRecentRow(enabled) }
    }

    fun setGroupByCategory(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setGroupByCategory(enabled) }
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
