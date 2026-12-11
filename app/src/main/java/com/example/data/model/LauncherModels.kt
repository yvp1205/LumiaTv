package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

enum class AppCategory(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    STREAMING(R.string.category_streaming, Icons.Rounded.LiveTv),
    GAMES(R.string.category_games, Icons.Rounded.SportsEsports),
    MUSIC(R.string.category_music, Icons.Rounded.MusicNote),
    TOOLS(R.string.category_tools, Icons.Rounded.Build),
}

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

enum class LauncherTab(@StringRes val labelRes: Int) {
    HOME(R.string.nav_home),
    APPS(R.string.nav_apps),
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
    val category: AppCategory,
    val isTvApp: Boolean,
    val isSystemApp: Boolean,
    val iconBitmap: ImageBitmap?,
    val bannerBitmap: ImageBitmap?,
    val accentColor: Color,
)

data class LauncherPreferences(
    val pinnedPackages: List<String> = emptyList(),
    val recentPackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val customCategories: Map<String, AppCategory> = emptyMap(),
    val selectedBackdrop: BackdropTheme = BackdropTheme.AURORA,
    val backdropDimming: Float = 0.45f,
    val use24HourClock: Boolean = false,
    val showRecentRow: Boolean = true,
    val groupByCategory: Boolean = true,
    val showAppLabels: Boolean = true,
    val compactTiles: Boolean = false,
    val hasInitializedPins: Boolean = false,
)
