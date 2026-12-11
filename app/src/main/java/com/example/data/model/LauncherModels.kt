package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.example.R

const val MIN_GRID_COLUMNS = 4
const val MAX_GRID_COLUMNS = 8
const val DEFAULT_GRID_COLUMNS = 6
const val MAX_DOCK_CARDS = MAX_GRID_COLUMNS

enum class BackdropTheme(
    val id: String,
    @StringRes val labelRes: Int,
    @DrawableRes val drawableRes: Int,
    val accentColor: Color,
) {
    AURORA("aurora", R.string.wallpaper_aurora, R.drawable.img_backdrop_aurora, Color(0xFF38BDF8)),
    CINEMA("cinema", R.string.wallpaper_cinema, R.drawable.img_backdrop_cinema, Color(0xFFF59E0B)),
    COSMOS("cosmos", R.string.wallpaper_cosmos, R.drawable.img_backdrop_cosmos, Color(0xFF818CF8)),
    PRISM("prism", R.string.wallpaper_prism, R.drawable.img_tv_banner, Color(0xFF22D3EE));

    companion object {
        fun fromId(id: String?): BackdropTheme = entries.firstOrNull { it.id == id } ?: AURORA
    }
}

enum class WallpaperSource(val id: String) {
    BUILTIN("builtin"),
    CUSTOM_IMAGE("custom_image"),
    REMOTE_URL("remote_url"),
    PLUGIN("plugin");

    companion object {
        fun fromId(id: String?): WallpaperSource = entries.firstOrNull { it.id == id } ?: BUILTIN
    }
}

enum class LauncherTab(@StringRes val labelRes: Int) {
    HOME(R.string.nav_home),
    SEARCH(R.string.nav_search),
    CUSTOMIZE(R.string.nav_customize),
}

enum class NetworkStatus {
    WIFI,
    ETHERNET,
    CELLULAR,
    OFFLINE,
}

data class InstalledApp(
    val packageName: String,
    val label: String,
    val isTvApp: Boolean,
    val isSystemApp: Boolean,
    val iconBitmap: ImageBitmap?,
    val bannerBitmap: ImageBitmap?,
    val accentColor: Color,
)

data class WallpaperPluginInfo(
    val packageName: String,
    val serviceName: String,
    val displayName: String,
    val settingsActivity: String?,
    val iconBitmap: ImageBitmap?,
    val action: String = "tv.projectivy.plugin.WALLPAPER_PROVIDER",
)

data class PluginWallpaperItem(
    val uri: String,
    val isVideo: Boolean,
)

data class TvInputSource(
    val id: String,
    val label: String,
    val typeLabel: String,
    val isConnected: Boolean,
)

data class WifiNetworkItem(
    val ssid: String,
    val bssid: String,
    val levelDbm: Int,
    val isSecured: Boolean,
    val isConnected: Boolean,
)

data class WeatherInfo(
    val temperatureCelsius: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val conditionLabel: String,
    val cityName: String,
    val updatedAtMillis: Long,
)

data class LauncherPreferences(
    val dockPackages: List<String> = emptyList(),
    val gridAppOrder: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val gridColumns: Int = DEFAULT_GRID_COLUMNS,
    val wallpaperSource: WallpaperSource = WallpaperSource.BUILTIN,
    val selectedBackdrop: BackdropTheme = BackdropTheme.AURORA,
    val customImagePath: String? = null,
    val remoteWallpaperUrl: String = "",
    val selectedPluginPackage: String? = null,
    val backdropDimming: Float = 0.35f,
    val use24HourClock: Boolean = false,
    val showAppLabels: Boolean = true,
    val compactTiles: Boolean = false,
    val hasInitializedDock: Boolean = false,
    val manualWeatherCity: String = "",
    val useFahrenheit: Boolean = false,
)
