package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BackdropTheme
import com.example.data.model.InstalledApp
import com.example.data.model.MAX_GRID_COLUMNS
import com.example.data.model.MIN_GRID_COLUMNS
import com.example.data.model.WallpaperPluginInfo
import com.example.data.model.WallpaperSource
import com.example.ui.viewmodel.LauncherUiState
import java.io.File
import kotlin.math.roundToInt

@Composable
fun CustomizeScreen(
    uiState: LauncherUiState,
    isCompactWidth: Boolean,
    onSelectWallpaperSource: (WallpaperSource) -> Unit,
    onSelectBackdrop: (BackdropTheme) -> Unit,
    onPickCustomImage: (Uri) -> Unit,
    onApplyRemoteUrl: (String) -> Unit,
    onSelectPlugin: (WallpaperPluginInfo) -> Unit,
    onNextPluginWallpaper: () -> Unit,
    onNextUnsplashWallpaper: () -> Unit,
    onOpenPluginSettings: (WallpaperPluginInfo) -> Unit,
    onRefreshPlugins: () -> Unit,
    onBackdropDimmingPreview: (Float) -> Unit,
    onBackdropDimmingCommit: (Float) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onToggle24HourClock: (Boolean) -> Unit,
    onToggleShowLabels: (Boolean) -> Unit,
    onApplyManualWeatherCity: (String) -> Unit,
    onUseDeviceLocationWeather: () -> Unit,
    onLocationPermissionUpdated: () -> Unit,
    onToggleFahrenheit: (Boolean) -> Unit,
    onUnhideApp: (String) -> Unit,
    onOpenSystemSettings: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val horizontalPadding = if (isCompactWidth) 24.dp else 44.dp
    val prefs = uiState.preferences

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                onPickCustomImage(uri)
            }
        },
    )

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = {
            onLocationPermissionUpdated()
            onUseDeviceLocationWeather()
        },
    )

    var remoteUrlDraft by remember(prefs.remoteWallpaperUrl) {
        mutableStateOf(prefs.remoteWallpaperUrl)
    }

    var manualCityDraft by remember(prefs.manualWeatherCity) {
        mutableStateOf(prefs.manualWeatherCity)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = 12.dp,
            bottom = 48.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Wallpaper & Third-Party Plugins Section
        item(key = "wallpaper_section") {
            SectionContainer(
                title = stringResource(R.string.settings_wallpaper_title),
                icon = Icons.Rounded.Palette,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WallpaperSourceChip(
                        label = stringResource(R.string.wallpaper_source_builtin),
                        icon = Icons.Rounded.Palette,
                        selected = prefs.wallpaperSource == WallpaperSource.BUILTIN,
                        onClick = { onSelectWallpaperSource(WallpaperSource.BUILTIN) },
                        modifier = Modifier.testTag("wp_source_builtin"),
                    )
                    WallpaperSourceChip(
                        label = stringResource(R.string.wallpaper_source_custom_image),
                        icon = Icons.Rounded.Image,
                        selected = prefs.wallpaperSource == WallpaperSource.CUSTOM_IMAGE,
                        onClick = { onSelectWallpaperSource(WallpaperSource.CUSTOM_IMAGE) },
                        modifier = Modifier.testTag("wp_source_custom"),
                    )
                    WallpaperSourceChip(
                        label = stringResource(R.string.wallpaper_source_remote_url),
                        icon = Icons.Rounded.CloudDownload,
                        selected = prefs.wallpaperSource == WallpaperSource.REMOTE_URL,
                        onClick = { onSelectWallpaperSource(WallpaperSource.REMOTE_URL) },
                        modifier = Modifier.testTag("wp_source_remote"),
                    )
                    WallpaperSourceChip(
                        label = stringResource(R.string.wallpaper_source_plugin),
                        icon = Icons.Rounded.Extension,
                        selected = prefs.wallpaperSource == WallpaperSource.PLUGIN,
                        onClick = {
                            onRefreshPlugins()
                            onSelectWallpaperSource(WallpaperSource.PLUGIN)
                        },
                        modifier = Modifier.testTag("wp_source_plugin"),
                    )
                    WallpaperSourceChip(
                        label = stringResource(R.string.wallpaper_source_unsplash),
                        icon = Icons.Rounded.Image,
                        selected = prefs.wallpaperSource == WallpaperSource.UNSPLASH,
                        onClick = { onSelectWallpaperSource(WallpaperSource.UNSPLASH) },
                        modifier = Modifier.testTag("wp_source_unsplash"),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                when (prefs.wallpaperSource) {
                    WallpaperSource.BUILTIN -> {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(vertical = 6.dp),
                        ) {
                            items(BackdropTheme.entries, key = { it.id }) { theme ->
                                BackdropPreviewCard(
                                    theme = theme,
                                    selected = prefs.selectedBackdrop == theme,
                                    onClick = { onSelectBackdrop(theme) },
                                )
                            }
                        }
                    }

                    WallpaperSource.CUSTOM_IMAGE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            if (!prefs.customImagePath.isNullOrBlank()) {
                                AsyncImage(
                                    model = File(prefs.customImagePath),
                                    contentDescription = "Selected custom wallpaper",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(160.dp)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(12.dp),
                                        ),
                                )
                            }
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pick_custom_wallpaper_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.wallpaper_pick_image))
                            }
                        }
                    }

                    WallpaperSource.REMOTE_URL -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = remoteUrlDraft,
                                onValueChange = { remoteUrlDraft = it },
                                singleLine = true,
                                label = { Text(stringResource(R.string.wallpaper_url_hint)) },
                                placeholder = { Text("http://192.168.1.50:8080/api/backdrop") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("remote_wallpaper_url_input"),
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = { onApplyRemoteUrl(remoteUrlDraft) },
                                    enabled = remoteUrlDraft.isNotBlank() && !uiState.isResolvingWallpaper,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("apply_remote_wallpaper_button"),
                                ) {
                                    if (uiState.isResolvingWallpaper) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.wallpaper_url_apply))
                                }

                                if (prefs.remoteWallpaperUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onApplyRemoteUrl(prefs.remoteWallpaperUrl) },
                                        enabled = !uiState.isResolvingWallpaper,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("refresh_remote_wallpaper_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.wallpaper_url_refresh))
                                    }
                                }
                            }

                            if (!uiState.wallpaperError.isNullOrBlank()) {
                                Text(
                                    text = uiState.wallpaperError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    WallpaperSource.UNSPLASH -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = stringResource(R.string.wallpaper_unsplash_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = onNextUnsplashWallpaper,
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("unsplash_next_wallpaper_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.wallpaper_unsplash_next))
                            }
                            if (uiState.isResolvingWallpaper) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Text(
                                        text = "Loading Unsplash photo…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            uiState.wallpaperError?.let { error ->
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    WallpaperSource.PLUGIN -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Projectivy Wallpaper Provider Plugins",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (uiState.pluginWallpapers.size > 1) {
                                        OutlinedButton(
                                            onClick = onNextPluginWallpaper,
                                            modifier = Modifier
                                                .height(44.dp)
                                                .testTag("plugin_next_wallpaper_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SkipNext,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.wallpaper_plugin_next))
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onRefreshPlugins,
                                        modifier = Modifier
                                            .height(44.dp)
                                            .testTag("scan_plugins_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Scan")
                                    }
                                }
                            }

                            if (uiState.isResolvingWallpaper) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Text(
                                        text = "Loading plugin wallpapers…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (uiState.pluginWallpapers.isNotEmpty()) {
                                val current = uiState.activePluginWallpaper
                                val typeLabel = if (current?.isVideo == true) "Video" else "Image"
                                Text(
                                    text = "Loaded ${uiState.pluginWallpapers.size} items • Active #${uiState.pluginWallpaperIndex + 1} ($typeLabel)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }

                            if (!uiState.wallpaperError.isNullOrBlank()) {
                                Text(
                                    text = uiState.wallpaperError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            if (uiState.wallpaperPlugins.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(R.string.wallpaper_plugin_none),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                            } else {
                                uiState.wallpaperPlugins.forEach { plugin ->
                                    WallpaperPluginRow(
                                        plugin = plugin,
                                        isSelected = prefs.selectedPluginPackage == plugin.packageName,
                                        onSelect = { onSelectPlugin(plugin) },
                                        onOpenSettings = { onOpenPluginSettings(plugin) },
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.pref_backdrop_dim),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${(uiState.liveBackdropDimming * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    // TV D-pad focusable quick presets + -5% / +5% step buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DimmingStepChip(
                            label = "−5%",
                            selected = false,
                            onClick = {
                                val next = (uiState.liveBackdropDimming - 0.05f).coerceIn(0f, 0.92f)
                                onBackdropDimmingCommit(next)
                            },
                            modifier = Modifier.testTag("dimming_minus_5"),
                        )

                        val presets = listOf(0f, 0.20f, 0.35f, 0.50f, 0.70f, 0.85f)
                        presets.forEach { preset ->
                            val pct = (preset * 100).roundToInt()
                            val isClose = kotlin.math.abs(uiState.liveBackdropDimming - preset) < 0.03f
                            DimmingStepChip(
                                label = "$pct%",
                                selected = isClose,
                                onClick = { onBackdropDimmingCommit(preset) },
                                modifier = Modifier.testTag("dimming_preset_$pct"),
                            )
                        }

                        DimmingStepChip(
                            label = "+5%",
                            selected = false,
                            onClick = {
                                val next = (uiState.liveBackdropDimming + 0.05f).coerceIn(0f, 0.92f)
                                onBackdropDimmingCommit(next)
                            },
                            modifier = Modifier.testTag("dimming_plus_5"),
                        )
                    }

                    Slider(
                        value = uiState.liveBackdropDimming,
                        onValueChange = onBackdropDimmingPreview,
                        onValueChangeFinished = {
                            onBackdropDimmingCommit(uiState.liveBackdropDimming)
                        },
                        valueRange = 0f..0.92f,
                        modifier = Modifier
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown) {
                                    when (event.key) {
                                        Key.DirectionLeft -> {
                                            val next = (uiState.liveBackdropDimming - 0.05f).coerceIn(0f, 0.92f)
                                            onBackdropDimmingCommit(next)
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            val next = (uiState.liveBackdropDimming + 0.05f).coerceIn(0f, 0.92f)
                                            onBackdropDimmingCommit(next)
                                            true
                                        }
                                        else -> false
                                    }
                                } else {
                                    false
                                }
                            }
                            .testTag("slider_backdrop_dimming"),
                    )
                }
            }
        }

        // Dock & Grid Layout (4-8 cards per row applies to both dock and app grid)
        item(key = "layout_prefs_section") {
            SectionContainer(
                title = stringResource(R.string.settings_layout_title),
                icon = Icons.Rounded.Tune,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ViewColumn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.pref_grid_columns),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            for (count in MIN_GRID_COLUMNS..MAX_GRID_COLUMNS) {
                                GridColumnCountChip(
                                    count = count,
                                    selected = prefs.gridColumns == count,
                                    onClick = { onGridColumnsChange(count) },
                                )
                            }
                        }
                    }

                    PreferenceToggleRow(
                        label = stringResource(R.string.pref_24h_clock),
                        checked = prefs.use24HourClock,
                        onCheckedChange = onToggle24HourClock,
                        modifier = Modifier.testTag("toggle_24h_clock"),
                    )
                    PreferenceToggleRow(
                        label = stringResource(R.string.pref_show_labels),
                        checked = prefs.showAppLabels,
                        onCheckedChange = onToggleShowLabels,
                        modifier = Modifier.testTag("toggle_show_labels"),
                    )
                }
            }
        }

        // Weather & Location Settings
        item(key = "weather_location_section") {
            SectionContainer(
                title = stringResource(R.string.weather_section_title),
                icon = Icons.Rounded.WbSunny,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = manualCityDraft,
                        onValueChange = { manualCityDraft = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.weather_manual_city_hint)) },
                        placeholder = { Text("e.g. London, New York, Tokyo") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weather_manual_city_input"),
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { onApplyManualWeatherCity(manualCityDraft) },
                            enabled = manualCityDraft.isNotBlank() && !uiState.isLoadingWeather,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("weather_apply_city_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.weather_apply_city))
                        }

                        OutlinedButton(
                            onClick = {
                                if (uiState.hasLocationPermission) {
                                    onUseDeviceLocationWeather()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                        )
                                    )
                                }
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("weather_use_device_location_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.weather_use_device_location))
                        }
                    }

                    val weatherStatusText = when {
                        uiState.weatherInfo != null -> {
                            val wx = uiState.weatherInfo
                            val unit = if (prefs.useFahrenheit) {
                                "${((wx.temperatureCelsius * 9.0 / 5.0) + 32.0).roundToInt()}°F"
                            } else {
                                "${wx.temperatureCelsius.roundToInt()}°C"
                            }
                            "Active: ${wx.cityName} • $unit (${wx.conditionLabel})"
                        }
                        !uiState.weatherError.isNullOrBlank() -> uiState.weatherError
                        uiState.hasLocationPermission -> "Device location permission granted"
                        else -> "Using device location requires granting location access, or enter any city above."
                    }

                    Text(
                        text = weatherStatusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (!uiState.weatherError.isNullOrBlank() && uiState.weatherInfo == null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )

                    PreferenceToggleRow(
                        label = stringResource(R.string.weather_unit_fahrenheit),
                        checked = prefs.useFahrenheit,
                        onCheckedChange = onToggleFahrenheit,
                        modifier = Modifier.testTag("toggle_weather_fahrenheit"),
                    )
                }
            }
        }

        // System Shortcuts
        item(key = "system_shortcuts_section") {
            SectionContainer(
                title = stringResource(R.string.settings_system),
                icon = Icons.Rounded.Settings,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SystemShortcutRow(
                        icon = Icons.Rounded.Home,
                        title = stringResource(R.string.settings_default_home),
                        subtitle = stringResource(
                            if (uiState.isDefaultHome) R.string.status_default_launcher
                            else R.string.status_set_default_launcher
                        ),
                        onClick = { onOpenSystemSettings(Settings.ACTION_HOME_SETTINGS) },
                        modifier = Modifier.testTag("shortcut_default_home"),
                    )
                    SystemShortcutRow(
                        icon = Icons.Rounded.Wifi,
                        title = stringResource(R.string.settings_wifi),
                        subtitle = "Configure Wi-Fi & network connections",
                        onClick = { onOpenSystemSettings(Settings.ACTION_WIFI_SETTINGS) },
                        modifier = Modifier.testTag("shortcut_wifi"),
                    )
                    SystemShortcutRow(
                        icon = Icons.Rounded.DisplaySettings,
                        title = stringResource(R.string.settings_display),
                        subtitle = "Resolution, brightness & screen sleep",
                        onClick = { onOpenSystemSettings(Settings.ACTION_DISPLAY_SETTINGS) },
                        modifier = Modifier.testTag("shortcut_display"),
                    )
                    SystemShortcutRow(
                        icon = Icons.Rounded.Settings,
                        title = stringResource(R.string.settings_system),
                        subtitle = "Open full Android device settings",
                        onClick = { onOpenSystemSettings(Settings.ACTION_SETTINGS) },
                        modifier = Modifier.testTag("shortcut_system_settings"),
                    )
                }
            }
        }

        // Hidden Apps
        if (uiState.hiddenApps.isNotEmpty()) {
            item(key = "hidden_apps_section") {
                SectionContainer(
                    title = stringResource(R.string.settings_hidden_title),
                    icon = Icons.Rounded.VisibilityOff,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.hiddenApps.forEach { app ->
                            HiddenAppRow(
                                app = app,
                                onUnhide = { onUnhideApp(app.packageName) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperSourceChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        shape = CircleShape,
        color = when {
            isFocused -> Color.White
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        },
        border = BorderStroke(
            width = if (isFocused || selected) 1.5.dp else 1.dp,
            color = when {
                isFocused -> Color.White
                selected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier
            .height(44.dp)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            val fg = when {
                isFocused -> Color(0xFF07090F)
                selected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
            )
        }
    }
}

@Composable
private fun GridColumnCountChip(
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isFocused -> Color.White
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isFocused || selected) 2.dp else 1.dp,
            color = when {
                isFocused -> Color.White
                selected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier
            .size(width = 62.dp, height = 48.dp)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .testTag("grid_columns_$count"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val fg = when {
                isFocused -> Color(0xFF07090F)
                selected -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurface
            }
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fg,
            )
        }
    }
}

@Composable
private fun WallpaperPluginRow(
    plugin: WallpaperPluginInfo,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp),
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (plugin.iconBitmap != null) {
            Image(
                bitmap = plugin.iconBitmap,
                contentDescription = plugin.displayName,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Fit,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Extension,
                contentDescription = plugin.displayName,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = plugin.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = plugin.packageName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.height(48.dp),
        ) {
            Text(stringResource(R.string.wallpaper_plugin_open_settings))
        }

        Button(
            onClick = onSelect,
            modifier = Modifier.height(48.dp),
        ) {
            Text(
                stringResource(
                    if (isSelected) R.string.wallpaper_plugin_active
                    else R.string.wallpaper_plugin_use
                )
            )
        }
    }
}

@Composable
private fun DimmingStepChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isFocused -> Color.White
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        },
        border = BorderStroke(
            width = if (isFocused || selected) 2.dp else 1.dp,
            color = when {
                isFocused -> Color.White
                selected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier
            .height(44.dp)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            val fg = when {
                isFocused -> Color(0xFF07090F)
                selected -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurface
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
                color = fg,
            )
        }
    }
}

@Composable
private fun SectionContainer(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.48f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun BackdropPreviewCard(
    theme: BackdropTheme,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.width(180.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (isFocused || selected) 2.5.dp else 1.dp,
                    color = when {
                        isFocused -> MaterialTheme.colorScheme.primary
                        selected -> theme.accentColor
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = RoundedCornerShape(14.dp),
                )
                .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
                .clickable(onClick = onClick)
                .testTag("wallpaper_${theme.id}"),
        ) {
            Image(
                painter = painterResource(id = theme.drawableRes),
                contentDescription = stringResource(theme.labelRes),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.4f))
                        )
                    ),
            )
            if (selected) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = theme.accentColor,
                        modifier = Modifier
                            .padding(3.dp)
                            .size(18.dp),
                    )
                }
            }
        }
        Text(
            text = stringResource(theme.labelRes),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PreferenceToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isFocused) MaterialTheme.colorScheme.surfaceContainerHigh
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
            .then(
                if (isFocused) {
                    Modifier.border(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(14.dp),
                    )
                } else {
                    Modifier
                }
            )
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun SystemShortcutRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isFocused) MaterialTheme.colorScheme.surfaceContainerHigh
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
            .then(
                if (isFocused) {
                    Modifier.border(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(14.dp),
                    )
                } else {
                    Modifier
                }
            )
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HiddenAppRow(
    app: InstalledApp,
    onUnhide: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (app.iconBitmap != null) {
            Image(
                bitmap = app.iconBitmap,
                contentDescription = app.label,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Fit,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = app.label,
                modifier = Modifier.size(32.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(
            onClick = onUnhide,
            modifier = Modifier
                .height(48.dp)
                .testTag("unhide_${app.packageName}"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Visibility,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_unhide))
        }
    }
}
