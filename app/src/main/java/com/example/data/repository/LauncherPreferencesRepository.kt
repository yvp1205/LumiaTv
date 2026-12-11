package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BackdropTheme
import com.example.data.model.DEFAULT_GRID_COLUMNS
import com.example.data.model.LauncherPreferences
import com.example.data.model.MAX_DOCK_CARDS
import com.example.data.model.MAX_GRID_COLUMNS
import com.example.data.model.MIN_GRID_COLUMNS
import com.example.data.model.WallpaperSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.launcherDataStore by preferencesDataStore(name = "lumina_tv_preferences")

class LauncherPreferencesRepository(private val context: Context) {

    private object Keys {
        val DOCK_ORDERED = stringPreferencesKey("pinned_ordered")
        val GRID_ORDERED = stringPreferencesKey("grid_ordered")
        val HIDDEN_SET = stringSetPreferencesKey("hidden_set")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val WALLPAPER_SOURCE = stringPreferencesKey("wallpaper_source")
        val BACKDROP_ID = stringPreferencesKey("backdrop_id")
        val CUSTOM_IMAGE_PATH = stringPreferencesKey("custom_image_path")
        val REMOTE_WALLPAPER_URL = stringPreferencesKey("remote_wallpaper_url")
        val SELECTED_PLUGIN_PKG = stringPreferencesKey("selected_plugin_pkg")
        val BACKDROP_DIMMING = floatPreferencesKey("backdrop_dimming")
        val USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")
        val SHOW_APP_LABELS = booleanPreferencesKey("show_app_labels")
        val COMPACT_TILES = booleanPreferencesKey("compact_tiles")
        val HAS_INIT_DOCK = booleanPreferencesKey("has_init_pins")
        val MANUAL_WEATHER_CITY = stringPreferencesKey("manual_weather_city")
        val USE_FAHRENHEIT = booleanPreferencesKey("use_fahrenheit")
    }

    val preferencesFlow: Flow<LauncherPreferences> = context.launcherDataStore.data.map { prefs ->
        val gridCols = (prefs[Keys.GRID_COLUMNS] ?: DEFAULT_GRID_COLUMNS)
            .coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)
        LauncherPreferences(
            dockPackages = decodeOrderedList(prefs[Keys.DOCK_ORDERED]).take(MAX_DOCK_CARDS),
            gridAppOrder = decodeOrderedList(prefs[Keys.GRID_ORDERED]),
            hiddenPackages = prefs[Keys.HIDDEN_SET] ?: emptySet(),
            gridColumns = gridCols,
            wallpaperSource = WallpaperSource.fromId(prefs[Keys.WALLPAPER_SOURCE]),
            selectedBackdrop = BackdropTheme.fromId(prefs[Keys.BACKDROP_ID]),
            customImagePath = prefs[Keys.CUSTOM_IMAGE_PATH],
            remoteWallpaperUrl = prefs[Keys.REMOTE_WALLPAPER_URL] ?: "",
            selectedPluginPackage = prefs[Keys.SELECTED_PLUGIN_PKG],
            backdropDimming = (prefs[Keys.BACKDROP_DIMMING] ?: 0.35f).coerceIn(0f, 0.92f),
            use24HourClock = prefs[Keys.USE_24H_CLOCK] ?: false,
            showAppLabels = prefs[Keys.SHOW_APP_LABELS] ?: true,
            compactTiles = prefs[Keys.COMPACT_TILES] ?: false,
            hasInitializedDock = prefs[Keys.HAS_INIT_DOCK] ?: false,
            manualWeatherCity = prefs[Keys.MANUAL_WEATHER_CITY] ?: "",
            useFahrenheit = prefs[Keys.USE_FAHRENHEIT] ?: false,
        )
    }

    suspend fun initializeDefaultDockIfNeeded(defaultPackages: List<String>) {
        context.launcherDataStore.edit { prefs ->
            val initialized = prefs[Keys.HAS_INIT_DOCK] ?: false
            if (!initialized) {
                prefs[Keys.DOCK_ORDERED] = encodeOrderedList(defaultPackages.take(MAX_DOCK_CARDS))
                prefs[Keys.HAS_INIT_DOCK] = true
            }
        }
    }

    suspend fun toggleDockPin(packageName: String, activeDockSlots: Int) {
        val maxSlots = activeDockSlots.coerceIn(MIN_GRID_COLUMNS, MAX_DOCK_CARDS)
        context.launcherDataStore.edit { prefs ->
            val current = decodeOrderedList(prefs[Keys.DOCK_ORDERED]).toMutableList()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                if (current.size >= maxSlots) {
                    val removeAt = (maxSlots - 1).coerceAtMost(current.lastIndex)
                    current.removeAt(removeAt)
                }
                current.add(packageName)
            }
            prefs[Keys.DOCK_ORDERED] = encodeOrderedList(current.take(MAX_DOCK_CARDS))
            prefs[Keys.HAS_INIT_DOCK] = true
        }
    }

    suspend fun moveDockApp(packageName: String, delta: Int) {
        context.launcherDataStore.edit { prefs ->
            val current = decodeOrderedList(prefs[Keys.DOCK_ORDERED]).take(MAX_DOCK_CARDS).toMutableList()
            val index = current.indexOf(packageName)
            if (index == -1) return@edit
            val target = (index + delta).coerceIn(0, current.lastIndex)
            if (target != index) {
                current.removeAt(index)
                current.add(target, packageName)
                prefs[Keys.DOCK_ORDERED] = encodeOrderedList(current)
            }
        }
    }

    suspend fun moveGridApp(packageName: String, delta: Int, allVisiblePackages: List<String>) {
        context.launcherDataStore.edit { prefs ->
            val stored = decodeOrderedList(prefs[Keys.GRID_ORDERED]).toMutableList()
            val current = (stored + (allVisiblePackages - stored)).toMutableList()
            val index = current.indexOf(packageName)
            if (index == -1) return@edit
            val target = (index + delta).coerceIn(0, current.lastIndex)
            if (target != index) {
                current.removeAt(index)
                current.add(target, packageName)
                prefs[Keys.GRID_ORDERED] = encodeOrderedList(current)
            }
        }
    }

    suspend fun setHidden(packageName: String, hidden: Boolean) {
        context.launcherDataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_SET] ?: emptySet()).toMutableSet()
            if (hidden) {
                current.add(packageName)
                val dock = decodeOrderedList(prefs[Keys.DOCK_ORDERED]).toMutableList()
                if (dock.remove(packageName)) {
                    prefs[Keys.DOCK_ORDERED] = encodeOrderedList(dock)
                }
            } else {
                current.remove(packageName)
            }
            prefs[Keys.HIDDEN_SET] = current
        }
    }

    suspend fun setGridColumns(columns: Int) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.GRID_COLUMNS] = columns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)
        }
    }

    suspend fun setWallpaperSource(source: WallpaperSource) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_SOURCE] = source.id
        }
    }

    suspend fun setBackdrop(theme: BackdropTheme) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.BACKDROP_ID] = theme.id
            prefs[Keys.WALLPAPER_SOURCE] = WallpaperSource.BUILTIN.id
        }
    }

    suspend fun setCustomImagePath(path: String) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_IMAGE_PATH] = path
            prefs[Keys.WALLPAPER_SOURCE] = WallpaperSource.CUSTOM_IMAGE.id
        }
    }

    suspend fun setRemoteWallpaperUrl(url: String) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.REMOTE_WALLPAPER_URL] = url
            prefs[Keys.WALLPAPER_SOURCE] = WallpaperSource.REMOTE_URL.id
        }
    }

    suspend fun setSelectedPlugin(packageName: String) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.SELECTED_PLUGIN_PKG] = packageName
            prefs[Keys.WALLPAPER_SOURCE] = WallpaperSource.PLUGIN.id
        }
    }

    suspend fun setBackdropDimming(dimming: Float) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.BACKDROP_DIMMING] = dimming.coerceIn(0f, 0.92f)
        }
    }

    suspend fun setUse24HourClock(enabled: Boolean) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.USE_24H_CLOCK] = enabled }
    }

    suspend fun setShowAppLabels(enabled: Boolean) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.SHOW_APP_LABELS] = enabled }
    }

    suspend fun setCompactTiles(enabled: Boolean) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.COMPACT_TILES] = enabled }
    }

    suspend fun setManualWeatherCity(city: String) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.MANUAL_WEATHER_CITY] = city.trim() }
    }

    suspend fun setUseFahrenheit(enabled: Boolean) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.USE_FAHRENHEIT] = enabled }
    }

    private fun encodeOrderedList(list: List<String>): String =
        list.filter { it.isNotBlank() }.distinct().joinToString("|")

    private fun decodeOrderedList(raw: String?): List<String> =
        if (raw.isNullOrBlank()) emptyList() else raw.split("|").filter { it.isNotBlank() }.distinct()
}
