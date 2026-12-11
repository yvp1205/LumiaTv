package com.example.ui.screens

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BackdropTheme
import com.example.data.model.InstalledApp
import com.example.ui.viewmodel.LauncherUiState
import kotlin.math.roundToInt

@Composable
fun CustomizeScreen(
    uiState: LauncherUiState,
    isCompactWidth: Boolean,
    onSelectBackdrop: (BackdropTheme) -> Unit,
    onBackdropDimmingChange: (Float) -> Unit,
    onToggle24HourClock: (Boolean) -> Unit,
    onToggleShowRecent: (Boolean) -> Unit,
    onToggleGroupByCategory: (Boolean) -> Unit,
    onToggleShowLabels: (Boolean) -> Unit,
    onToggleCompactTiles: (Boolean) -> Unit,
    onUnhideApp: (String) -> Unit,
    onOpenSystemSettings: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val horizontalPadding = if (isCompactWidth) 24.dp else 48.dp
    val prefs = uiState.preferences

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
        // Wallpaper Selector
        item(key = "wallpaper_section") {
            SectionContainer(
                title = stringResource(R.string.settings_wallpaper_title),
                icon = Icons.Rounded.Palette,
            ) {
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

                Spacer(modifier = Modifier.height(14.dp))

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.pref_backdrop_dim),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${(prefs.backdropDimming * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = prefs.backdropDimming,
                        onValueChange = onBackdropDimmingChange,
                        valueRange = 0.15f..0.85f,
                        modifier = Modifier.testTag("slider_backdrop_dimming"),
                    )
                }
            }
        }

        // Layout & Display Toggles
        item(key = "layout_prefs_section") {
            SectionContainer(
                title = stringResource(R.string.settings_layout_title),
                icon = Icons.Rounded.Tune,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PreferenceToggleRow(
                        label = stringResource(R.string.pref_24h_clock),
                        checked = prefs.use24HourClock,
                        onCheckedChange = onToggle24HourClock,
                        modifier = Modifier.testTag("toggle_24h_clock"),
                    )
                    PreferenceToggleRow(
                        label = stringResource(R.string.pref_show_recent),
                        checked = prefs.showRecentRow,
                        onCheckedChange = onToggleShowRecent,
                        modifier = Modifier.testTag("toggle_show_recent"),
                    )
                    PreferenceToggleRow(
                        label = stringResource(R.string.pref_show_categories),
                        checked = prefs.groupByCategory,
                        onCheckedChange = onToggleGroupByCategory,
                        modifier = Modifier.testTag("toggle_group_categories"),
                    )
                    PreferenceToggleRow(
                        label = stringResource(R.string.pref_show_labels),
                        checked = prefs.showAppLabels,
                        onCheckedChange = onToggleShowLabels,
                        modifier = Modifier.testTag("toggle_show_labels"),
                    )
                    PreferenceToggleRow(
                        label = stringResource(R.string.pref_compact_cards),
                        checked = prefs.compactTiles,
                        onCheckedChange = onToggleCompactTiles,
                        modifier = Modifier.testTag("toggle_compact_tiles"),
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

        // Hidden Apps Manager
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
private fun SectionContainer(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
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
