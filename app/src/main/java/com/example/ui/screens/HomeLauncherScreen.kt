package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.InstalledApp
import com.example.data.model.MAX_GRID_COLUMNS
import com.example.data.model.MIN_GRID_COLUMNS
import com.example.ui.components.EmptyDockSlotTile
import com.example.ui.components.PositionFocusedItemInLazyLayout
import com.example.ui.components.TvAppTile
import com.example.ui.viewmodel.LauncherUiState

@Composable
fun HomeLauncherScreen(
    uiState: LauncherUiState,
    isCompactWidth: Boolean,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val horizontalPadding = if (isCompactWidth) 24.dp else 44.dp
    val gridColumns = uiState.preferences.gridColumns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)

    val firstDockFocusRequester = remember { FocusRequester() }
    var requestedInitialFocus by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.dockApps.size, uiState.remainingAppsAZ.size) {
        if (!requestedInitialFocus && (uiState.dockApps.isNotEmpty() || uiState.remainingAppsAZ.isNotEmpty())) {
            requestedInitialFocus = true
            runCatching { firstDockFocusRequester.requestFocus() }
        }
    }

    if (uiState.isLoading && uiState.allVisibleAppsAZ.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    PositionFocusedItemInLazyLayout(
        parentFraction = if (isCompactWidth) 0.16f else 0.30f,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(gridColumns),
            modifier = modifier
                .fillMaxSize()
                .testTag("home_apps_grid"),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 8.dp,
                bottom = 48.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Top breathing space so the Apple TV dock starts lower (at the prior app-grid region),
            // leaving the ambient wallpaper unobstructed above it and shifting the A-Z grid below.
            item(
                key = "dock_top_offset",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                Spacer(modifier = Modifier.height(if (isCompactWidth) 56.dp else 148.dp))
            }

            // Apple TV-style Frosted Glass Dock using the configured cards-per-row (4..8)
            item(
                key = "apple_tv_dock",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                AppleTvDock(
                    dockApps = uiState.dockApps,
                    slotCount = gridColumns,
                    showLabels = uiState.preferences.showAppLabels,
                    compact = uiState.preferences.compactTiles,
                    firstItemFocusRequester = firstDockFocusRequester,
                    onLaunchApp = onLaunchApp,
                    onOpenMenu = onOpenMenu,
                )
            }

            // A–Z Section Header for remaining apps directly below the dock
            item(
                key = "az_section_header",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.section_all_apps_az),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                    Text(
                        text = "${uiState.remainingAppsAZ.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.5f),
                    )
                }
            }

            if (uiState.remainingAppsAZ.isEmpty()) {
                item(
                    key = "empty_remaining",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.empty_remaining_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                }
            } else {
                items(
                    items = uiState.remainingAppsAZ,
                    key = { it.packageName },
                ) { app ->
                    TvAppTile(
                        app = app,
                        showLabel = uiState.preferences.showAppLabels,
                        compact = uiState.preferences.compactTiles,
                        isDockCard = false,
                        onLaunch = { onLaunchApp(app.packageName) },
                        onOpenMenu = { onOpenMenu(app.packageName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleTvDock(
    dockApps: List<InstalledApp>,
    slotCount: Int,
    showLabels: Boolean,
    compact: Boolean,
    firstItemFocusRequester: FocusRequester,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
) {
    val dockShape = RoundedCornerShape(26.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(dockShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1D2638).copy(alpha = 0.72f),
                        Color(0xFF0E1420).copy(alpha = 0.64f),
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.06f),
                    )
                ),
                shape = dockShape,
            )
            .padding(horizontal = 18.dp, vertical = 18.dp)
            .testTag("apple_tv_dock"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            for (slotIndex in 0 until slotCount) {
                val app = dockApps.getOrNull(slotIndex)
                if (app != null) {
                    TvAppTile(
                        app = app,
                        showLabel = showLabels,
                        compact = compact,
                        isDockCard = true,
                        onLaunch = { onLaunchApp(app.packageName) },
                        onOpenMenu = { onOpenMenu(app.packageName) },
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (slotIndex == 0) Modifier.focusRequester(firstItemFocusRequester)
                                else Modifier
                            ),
                    )
                } else {
                    EmptyDockSlotTile(
                        showLabel = showLabels,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
