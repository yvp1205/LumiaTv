package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.example.ui.components.TvCardMetrics
import com.example.ui.viewmodel.LauncherUiState

@Composable
fun HomeLauncherScreen(
    uiState: LauncherUiState,
    isCompactWidth: Boolean,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val horizontalPadding = if (isCompactWidth) 16.dp else 44.dp
        val dockInnerHorizontalPadding = 16.dp
        val availableRowWidth = (maxWidth - horizontalPadding * 2 - dockInnerHorizontalPadding * 2)
            .coerceAtLeast(280.dp)

        val cardMetrics = remember(gridColumns, availableRowWidth, uiState.preferences.compactTiles) {
            TvCardMetrics.compute(
                columns = gridColumns,
                availableWidth = availableRowWidth,
                compact = uiState.preferences.compactTiles,
            )
        }

        val rowWidth = cardMetrics.cardWidth * gridColumns +
            cardMetrics.horizontalGap * (gridColumns - 1)

        // Gap between top menu and dock (~415 dp on standard TV density, scaled down cleanly on shorter screens)
        val topGap = if (isCompactWidth) {
            52.dp
        } else {
            minOf(415.dp, (maxHeight - cardMetrics.totalTileHeight - 72.dp).coerceAtLeast(96.dp))
        }

        val appRows = remember(uiState.remainingAppsAZ, gridColumns) {
            uiState.remainingAppsAZ.chunked(gridColumns)
        }

        PositionFocusedItemInLazyLayout(
            parentFraction = if (isCompactWidth) 0.18f else 0.56f,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_apps_grid"),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 0.dp,
                    bottom = 48.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "dock_top_offset") {
                    Spacer(modifier = Modifier.height(topGap))
                }

                // Apple TV-style Frosted Glass Dock with proportional 180x101 dp base cards
                item(key = "apple_tv_dock") {
                    AppleTvDock(
                        dockApps = uiState.dockApps,
                        slotCount = gridColumns,
                        metrics = cardMetrics,
                        showLabels = uiState.preferences.showAppLabels,
                        firstItemFocusRequester = firstDockFocusRequester,
                        onLaunchApp = onLaunchApp,
                        onOpenMenu = onOpenMenu,
                    )
                }

                // A–Z Section Header directly below the dock, aligned to the dock width
                item(key = "az_section_header") {
                    Row(
                        modifier = Modifier
                            .width(rowWidth)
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

                if (appRows.isEmpty()) {
                    item(key = "empty_remaining") {
                        Box(
                            modifier = Modifier
                                .width(rowWidth)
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
                    itemsIndexed(
                        items = appRows,
                        key = { _, row -> row.joinToString("|") { it.packageName } },
                    ) { _, rowApps ->
                        Row(
                            modifier = Modifier
                                .width(rowWidth)
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(cardMetrics.horizontalGap),
                            verticalAlignment = Alignment.Top,
                        ) {
                            rowApps.forEach { app ->
                                TvAppTile(
                                    app = app,
                                    metrics = cardMetrics,
                                    showLabel = uiState.preferences.showAppLabels,
                                    isDockCard = false,
                                    onLaunch = { onLaunchApp(app.packageName) },
                                    onOpenMenu = { onOpenMenu(app.packageName) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleTvDock(
    dockApps: List<InstalledApp>,
    slotCount: Int,
    metrics: TvCardMetrics,
    showLabels: Boolean,
    firstItemFocusRequester: FocusRequester,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
) {
    val dockShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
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
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("apple_tv_dock"),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(metrics.horizontalGap),
            verticalAlignment = Alignment.Top,
        ) {
            for (slotIndex in 0 until slotCount) {
                val app = dockApps.getOrNull(slotIndex)
                if (app != null) {
                    TvAppTile(
                        app = app,
                        metrics = metrics,
                        showLabel = showLabels,
                        isDockCard = true,
                        onLaunch = { onLaunchApp(app.packageName) },
                        onOpenMenu = { onOpenMenu(app.packageName) },
                        modifier = if (slotIndex == 0) {
                            Modifier.focusRequester(firstItemFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                } else {
                    EmptyDockSlotTile(
                        metrics = metrics,
                        showLabel = showLabels,
                    )
                }
            }
        }
    }
}
