package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppCategory
import com.example.ui.components.TvAppTile
import com.example.ui.viewmodel.LauncherUiState

@Composable
fun AllAppsScreen(
    uiState: LauncherUiState,
    isCompactWidth: Boolean,
    onSelectCategory: (AppCategory?) -> Unit,
    onRefreshApps: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onAppFocused: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val horizontalPadding = if (isCompactWidth) 24.dp else 48.dp
    val filteredApps = remember(uiState.visibleApps, uiState.selectedCategoryFilter) {
        val filter = uiState.selectedCategoryFilter
        if (filter == null) uiState.visibleApps else uiState.visibleApps.filter { it.category == filter }
    }
    val pinnedSet = remember(uiState.preferences.pinnedPackages) {
        uiState.preferences.pinnedPackages.toSet()
    }
    val minTileSize = when {
        uiState.preferences.compactTiles && isCompactWidth -> 150.dp
        uiState.preferences.compactTiles -> 178.dp
        isCompactWidth -> 170.dp
        else -> 210.dp
    }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        // Filter Chips + Refresh Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterPill(
                    label = stringResource(R.string.category_all),
                    icon = Icons.Rounded.Apps,
                    selected = uiState.selectedCategoryFilter == null,
                    onClick = { onSelectCategory(null) },
                    modifier = Modifier.testTag("filter_cat_all"),
                )
                AppCategory.entries.forEach { category ->
                    FilterPill(
                        label = stringResource(category.labelRes),
                        icon = category.icon,
                        selected = uiState.selectedCategoryFilter == category,
                        onClick = { onSelectCategory(category) },
                        modifier = Modifier.testTag("filter_cat_${category.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            OutlinedButton(
                onClick = onRefreshApps,
                modifier = Modifier
                    .height(44.dp)
                    .testTag("refresh_apps_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.refresh_apps),
                    modifier = Modifier.size(18.dp),
                )
                if (!isCompactWidth) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.refresh_apps))
                }
            }
        }

        if (filteredApps.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp),
                    )
                    Text(
                        text = stringResource(R.string.empty_search_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = minTileSize),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 12.dp,
                    bottom = 48.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    items = filteredApps,
                    key = { it.packageName },
                ) { app ->
                    TvAppTile(
                        app = app,
                        isPinned = app.packageName in pinnedSet,
                        showLabel = uiState.preferences.showAppLabels,
                        compact = uiState.preferences.compactTiles,
                        onLaunch = { onLaunchApp(app.packageName) },
                        onOpenMenu = { onOpenMenu(app.packageName) },
                        onFocused = { onAppFocused(app.packageName) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun FilterPill(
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
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            isFocused -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            width = if (isFocused || selected) 1.5.dp else 1.dp,
            color = when {
                isFocused -> MaterialTheme.colorScheme.primary
                selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
