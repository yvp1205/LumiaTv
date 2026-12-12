package com.example.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.InstalledApp
import com.example.data.model.LauncherTab
import com.example.data.model.MAX_GRID_COLUMNS
import com.example.data.model.MIN_GRID_COLUMNS
import com.example.data.model.WeatherInfo
import com.example.ui.components.EmptyDockSlotTile
import com.example.ui.components.PositionFocusedItemInLazyLayout
import com.example.ui.components.QuickActionIconRow
import com.example.ui.components.TvAppTile
import com.example.ui.components.TvCardMetrics
import com.example.ui.viewmodel.LauncherUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeLauncherScreen(
    uiState: LauncherUiState,
    isCompactWidth: Boolean,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onMoveApp: (String, Int) -> Unit,
    movingPackage: String?,
    onMovingPackageChange: (String?) -> Unit,
    onToggleFullScreenApps: () -> Unit,
    onExitFullScreenApps: () -> Unit,
    onOpenInputs: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onRefreshWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridColumns = uiState.preferences.gridColumns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)

    BackHandler(enabled = uiState.isFullScreenAppsMode) {
        onExitFullScreenApps()
    }

    val listState = rememberLazyListState()
    val firstDockFocusRequester = remember { FocusRequester() }
    var requestedInitialFocus by remember { mutableStateOf(false) }
    var focusedDockPackage by remember { mutableStateOf<String?>(null) }
    var moveModeStartedAt by remember { mutableLongStateOf(0L) }

    BackHandler(enabled = movingPackage != null) {
        onMovingPackageChange(null)
    }

    LaunchedEffect(movingPackage) {
        if (movingPackage != null) {
            moveModeStartedAt = SystemClock.uptimeMillis()
            val gridIndex = uiState.remainingAppsAZ.indexOfFirst { it.packageName == movingPackage }
            // Dock is item 1; A-Z rows start at item 3. Keep the moving card on screen.
            if (gridIndex >= 0) {
                listState.scrollToItem(3 + gridIndex / gridColumns)
            }
        }
    }

    val focusedDockApp = remember(focusedDockPackage, uiState.dockApps) {
        uiState.dockApps.firstOrNull { it.packageName == focusedDockPackage }
    }

    LaunchedEffect(uiState.dockApps.size, uiState.remainingAppsAZ.size, uiState.isFullScreenAppsMode) {
        if (!uiState.isFullScreenAppsMode &&
            !requestedInitialFocus &&
            (uiState.dockApps.isNotEmpty() || uiState.remainingAppsAZ.isNotEmpty())
        ) {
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                // Move keys are handled at the screen level so the card moves even when
                // focus is on another tile (the dialog dismissal often steals tile focus).
                val pkg = movingPackage ?: return@onPreviewKeyEvent false
                val key = keyEvent.key
                val isDown = keyEvent.type == KeyEventType.KeyDown
                when (key) {
                    Key.DirectionLeft -> {
                        if (isDown) onMoveApp(pkg, -1)
                        true
                    }
                    Key.DirectionRight -> {
                        if (isDown) onMoveApp(pkg, 1)
                        true
                    }
                    // Only forward/backward reorders dock cards; up/down would jump rows.
                    Key.DirectionUp, Key.DirectionDown -> true
                    Key.DirectionCenter,
                    Key.Enter,
                    Key.NumPadEnter,
                    Key.Spacebar,
                    Key.ButtonA -> {
                        // Ignore the OK press that selected Move from the menu.
                        if (isDown && keyEvent.nativeKeyEvent.repeatCount == 0 &&
                            SystemClock.uptimeMillis() - moveModeStartedAt >= 250L
                        ) {
                            onMovingPackageChange(null)
                        }
                        true
                    }
                    Key.Back, Key.Escape -> {
                        if (isDown) onMovingPackageChange(null)
                        true
                    }
                    else -> false
                }
            },
    ) {
        val horizontalPadding = if (isCompactWidth) 16.dp else 32.dp
        val dockInnerHorizontalPadding = 16.dp
        val availableRowWidth = (maxWidth - horizontalPadding * 2 - dockInnerHorizontalPadding * 2)
            .coerceAtLeast(280.dp)

        val cardMetrics = remember(gridColumns, availableRowWidth) {
            TvCardMetrics.compute(
                columns = gridColumns,
                availableWidth = availableRowWidth,
                compact = false,
            )
        }

        val rowWidth = cardMetrics.cardWidth * gridColumns +
            cardMetrics.horizontalGap * (gridColumns - 1)
        val dockOuterWidth = rowWidth + dockInnerHorizontalPadding * 2

        if (uiState.isFullScreenAppsMode) {
            FullScreenAllAppsView(
                uiState = uiState,
                gridColumns = gridColumns,
                cardMetrics = cardMetrics,
                rowWidth = rowWidth,
                horizontalPadding = horizontalPadding,
                isCompact = isCompactWidth,
                onExitFullScreen = onToggleFullScreenApps,
                onOpenInputs = onOpenInputs,
                onOpenWifi = onOpenWifi,
                onOpenCustomize = onOpenCustomize,
                onOpenSystemSettings = onOpenSystemSettings,
                onLaunchApp = onLaunchApp,
                onOpenMenu = onOpenMenu,
            )
            return@BoxWithConstraints
        }

        val topContentPadding = if (isCompactWidth) 10.dp else 18.dp
        val topRowPeekHeight = (cardMetrics.cardHeight * 0.25f).coerceIn(20.dp, 30.dp)
        val dockHeightEstimate = cardMetrics.cardHeight + 24.dp // 12dp top & bottom padding, zero label below dock
        val reservedBelowStage = 12.dp + dockHeightEstimate + 12.dp + 26.dp + 12.dp + 4.dp + topRowPeekHeight
        val ambientStageHeight = (maxHeight - topContentPadding - reservedBelowStage)
            .coerceIn(150.dp, 620.dp)

        val appRows = remember(uiState.remainingAppsAZ, gridColumns) {
            uiState.remainingAppsAZ.chunked(gridColumns)
        }

        PositionFocusedItemInLazyLayout(
            parentFraction = if (isCompactWidth) 0.18f else 0.52f,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_apps_grid"),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = topContentPadding,
                    bottom = 48.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Upper Ambient Stage:
                // - Left End: Weather widget (14sp transparent) in front of Clock (52sp) + Date (14sp)
                // - Right End: Transparent Quick Action Icons (hover shows name below icon)
                // - Bottom of stage (above dock): Focused dock app name
                item(key = "home_ambient_stage") {
                    HomeAmbientStage(
                        uiState = uiState,
                        focusedDockAppLabel = focusedDockApp?.label,
                        dockOuterWidth = dockOuterWidth,
                        minStageHeight = ambientStageHeight,
                        isCompact = isCompactWidth,
                        onHomeClick = onToggleFullScreenApps,
                        onOpenInputs = onOpenInputs,
                        onOpenWifi = onOpenWifi,
                        onOpenCustomize = onOpenCustomize,
                        onOpenSystemSettings = onOpenSystemSettings,
                        onRefreshWeather = onRefreshWeather,
                    )
                }

                // Apple TV-style Frosted Glass Dock (no labels below dock cards; compact dock height)
                item(key = "apple_tv_dock") {
                    AppleTvDock(
                        dockApps = uiState.dockApps,
                        slotCount = gridColumns,
                        metrics = cardMetrics,
                        firstItemFocusRequester = firstDockFocusRequester,
                        movingPackage = movingPackage,
                        onLaunchApp = onLaunchApp,
                        onOpenMenu = onOpenMenu,
                        onDockFocusOrHover = { pkg, highlighted ->
                            if (highlighted) {
                                focusedDockPackage = pkg
                            } else if (focusedDockPackage == pkg) {
                                focusedDockPackage = null
                            }
                        },
                    )
                }

                // A–Z Section Header directly below the dock, aligned to the dock width
                item(key = "az_section_header") {
                    Row(
                        modifier = Modifier
                            .width(rowWidth)
                            .padding(top = 2.dp),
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
                                val isMoving = movingPackage == app.packageName
                                TvAppTile(
                                    app = app,
                                    metrics = cardMetrics,
                                    showLabel = uiState.preferences.showAppLabels,
                                    isDockCard = false,
                                    isMoveMode = isMoving,
                                    onLaunch = { onLaunchApp(app.packageName) },
                                    onOpenMenu = { onOpenMenu(app.packageName) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (movingPackage != null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(
                    text = "Move: ◀ ▶ to reorder • OK drop • Back cancel • A–Z stays sorted",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun FullScreenAllAppsView(
    uiState: LauncherUiState,
    gridColumns: Int,
    cardMetrics: TvCardMetrics,
    rowWidth: Dp,
    horizontalPadding: Dp,
    isCompact: Boolean,
    onExitFullScreen: () -> Unit,
    onOpenInputs: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
) {
    val allRows = remember(uiState.allVisibleAppsAZ, gridColumns) {
        uiState.allVisibleAppsAZ.chunked(gridColumns)
    }
    val firstAppFocusRequester = remember { FocusRequester() }
    var requestedFocus by remember { mutableStateOf(false) }

    LaunchedEffect(allRows.size) {
        if (!requestedFocus && allRows.isNotEmpty()) {
            requestedFocus = true
            runCatching { firstAppFocusRequester.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07090F).copy(alpha = 0.36f))
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = if (isCompact) 12.dp else 18.dp,
            )
            .testTag("fullscreen_all_apps_view"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.section_all_apps_az),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 2f),
                            blurRadius = 8f,
                        ),
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                Text(
                    text = "(${uiState.allVisibleAppsAZ.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.68f),
                )
            }

            Box(
                modifier = if (isCompact) Modifier.horizontalScroll(rememberScrollState()) else Modifier,
                contentAlignment = Alignment.CenterEnd,
            ) {
                QuickActionIconRow(
                    activeTab = LauncherTab.HOME,
                    networkStatus = uiState.networkStatus,
                    onHomeClick = onExitFullScreen,
                    onOpenInputs = onOpenInputs,
                    onOpenWifi = onOpenWifi,
                    onOpenCustomize = onOpenCustomize,
                    onOpenSystemSettings = onOpenSystemSettings,
                )
            }
        }

        PositionFocusedItemInLazyLayout(
            parentFraction = 0.3f,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                itemsIndexed(
                    items = allRows,
                    key = { _, row -> row.joinToString("|") { it.packageName } },
                ) { rowIdx, rowApps ->
                    Row(
                        modifier = Modifier
                            .width(rowWidth)
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(cardMetrics.horizontalGap),
                        verticalAlignment = Alignment.Top,
                    ) {
                        rowApps.forEachIndexed { colIdx, app ->
                            TvAppTile(
                                app = app,
                                metrics = cardMetrics,
                                showLabel = uiState.preferences.showAppLabels,
                                isDockCard = false,
                                onLaunch = { onLaunchApp(app.packageName) },
                                onOpenMenu = { onOpenMenu(app.packageName) },
                                modifier = if (rowIdx == 0 && colIdx == 0) {
                                    Modifier.focusRequester(firstAppFocusRequester)
                                } else {
                                    Modifier
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeAmbientStage(
    uiState: LauncherUiState,
    focusedDockAppLabel: String?,
    dockOuterWidth: Dp,
    minStageHeight: Dp,
    isCompact: Boolean,
    onHomeClick: () -> Unit,
    onOpenInputs: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onRefreshWeather: () -> Unit,
) {
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val use24Hour = uiState.preferences.use24HourClock
    val clockDigits = remember(currentTimeMillis, use24Hour) {
        val pattern = if (use24Hour) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(currentTimeMillis))
    }
    val clockAmPm = remember(currentTimeMillis, use24Hour) {
        if (use24Hour) "" else SimpleDateFormat("a", Locale.getDefault()).format(Date(currentTimeMillis))
    }
    val dateText = remember(currentTimeMillis) {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(currentTimeMillis))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minStageHeight),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isCompact) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    QuickActionIconRow(
                        activeTab = LauncherTab.HOME,
                        networkStatus = uiState.networkStatus,
                        onHomeClick = onHomeClick,
                        onOpenInputs = onOpenInputs,
                        onOpenWifi = onOpenWifi,
                        onOpenCustomize = onOpenCustomize,
                        onOpenSystemSettings = onOpenSystemSettings,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LeftClockAndDate(
                        clockDigits = clockDigits,
                        clockAmPm = clockAmPm,
                        dateText = dateText,
                    )
                    HomeWeatherWidget(
                        weatherInfo = uiState.weatherInfo,
                        useFahrenheit = uiState.preferences.useFahrenheit,
                        isLoading = uiState.isLoadingWeather,
                        error = uiState.weatherError,
                        onRefresh = onRefreshWeather,
                    )
                }
            }
        } else {
            // Far left: Clock (47sp) & Date (12sp) with Weather (12sp) directly to the right | Far right: Compact Quick Action Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    LeftClockAndDate(
                        clockDigits = clockDigits,
                        clockAmPm = clockAmPm,
                        dateText = dateText,
                    )

                    HomeWeatherWidget(
                        weatherInfo = uiState.weatherInfo,
                        useFahrenheit = uiState.preferences.useFahrenheit,
                        isLoading = uiState.isLoadingWeather,
                        error = uiState.weatherError,
                        onRefresh = onRefreshWeather,
                    )
                }

                QuickActionIconRow(
                    activeTab = LauncherTab.HOME,
                    networkStatus = uiState.networkStatus,
                    onHomeClick = onHomeClick,
                    onOpenInputs = onOpenInputs,
                    onOpenWifi = onOpenWifi,
                    onOpenCustomize = onOpenCustomize,
                    onOpenSystemSettings = onOpenSystemSettings,
                )
            }
        }

        // App name label directly above the dock (updates smoothly as dock tiles are focused/hovered)
        Box(
            modifier = Modifier
                .width(dockOuterWidth)
                .padding(top = 8.dp, start = 4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val defaultDockTitle = stringResource(R.string.dock_section_default_label)
            val displayLabel = focusedDockAppLabel ?: defaultDockTitle
            val isHighlightedApp = focusedDockAppLabel != null

            AnimatedContent(
                targetState = displayLabel to isHighlightedApp,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "aboveDockTitleAnim",
            ) { (textValue, active) ->
                Text(
                    text = textValue,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = if (active) 22.sp else 16.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 2f),
                            blurRadius = 8f,
                        ),
                    ),
                    color = if (active) Color.White else Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("above_dock_app_label"),
                )
            }
        }
    }
}

@Composable
private fun LeftClockAndDate(
    clockDigits: String,
    clockAmPm: String,
    dateText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = clockDigits,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 47.sp,
                    lineHeight = 50.sp,
                    fontWeight = FontWeight.Light,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.85f),
                        offset = Offset(0f, 3f),
                        blurRadius = 12f,
                    ),
                ),
                color = Color.White,
                modifier = Modifier.testTag("home_clock_text"),
            )
            if (clockAmPm.isNotEmpty()) {
                Text(
                    text = clockAmPm,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 2f),
                            blurRadius = 8f,
                        ),
                    ),
                    color = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.padding(bottom = 7.dp),
                )
            }
        }

        Text(
            text = dateText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    offset = Offset(0f, 2f),
                    blurRadius = 8f,
                ),
            ),
            color = Color.White.copy(alpha = 0.90f),
            modifier = Modifier.testTag("home_date_text"),
        )
    }
}

@Composable
private fun HomeWeatherWidget(
    weatherInfo: WeatherInfo?,
    useFahrenheit: Boolean,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isHighlighted = isFocused || isHovered

    val highlightColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            Color.White.copy(alpha = 0.18f)
        } else {
            Color.Transparent
        },
        label = "weatherHighlightBg",
    )

    // Matches Date font & size (12 sp Medium) with strong shadow & transparent background
    val dateLikeTextStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        shadow = Shadow(
            color = Color.Black.copy(alpha = 0.88f),
            offset = Offset(0f, 2f),
            blurRadius = 8f,
        ),
    )

    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(highlightColor)
            .then(
                if (isHighlighted) {
                    Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(14.dp),
                    )
                } else {
                    Modifier
                }
            )
            .hoverable(interactionSource = interactionSource)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable { onRefresh() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("home_weather_widget"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            isLoading && weatherInfo == null -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.weather_loading),
                    style = dateLikeTextStyle,
                    color = Color.White.copy(alpha = 0.90f),
                )
            }

            weatherInfo != null -> {
                val displayTemp = if (useFahrenheit) {
                    "${((weatherInfo.temperatureCelsius * 9.0 / 5.0) + 32.0).roundToInt()}°F"
                } else {
                    "${weatherInfo.temperatureCelsius.roundToInt()}°C"
                }
                ShadowedWeatherIcon(
                    icon = weatherCodeToIcon(weatherInfo.weatherCode, weatherInfo.isDay),
                    tint = weatherIconTint(weatherInfo.weatherCode, weatherInfo.isDay),
                    contentDescription = weatherInfo.conditionLabel,
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = "$displayTemp • ${weatherInfo.conditionLabel}",
                        style = dateLikeTextStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.96f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = weatherInfo.cityName,
                        style = dateLikeTextStyle,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            else -> {
                ShadowedWeatherIcon(
                    icon = Icons.Rounded.Refresh,
                    tint = Color.White,
                    contentDescription = null,
                )
                Text(
                    text = error ?: stringResource(R.string.weather_tap_retry),
                    style = dateLikeTextStyle,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ShadowedWeatherIcon(
    icon: ImageVector,
    tint: Color,
    contentDescription: String?,
) {
    Box(contentAlignment = Alignment.Center) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.Black.copy(alpha = 0.78f),
            modifier = Modifier
                .size(16.dp)
                .offset(x = 1.dp, y = 1.5.dp),
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

private fun weatherCodeToIcon(code: Int, isDay: Boolean): ImageVector = when (code) {
    0 -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.Bedtime
    1, 2 -> if (isDay) Icons.Rounded.WbCloudy else Icons.Rounded.Cloud
    3, 45, 48 -> Icons.Rounded.Cloud
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.Grain
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.Cloud
}

private fun weatherIconTint(code: Int, isDay: Boolean): Color = when {
    code == 0 && isDay -> Color(0xFFFBBF24)
    code in listOf(1, 2) && isDay -> Color(0xFFFDE68A)
    code in listOf(95, 96, 99) -> Color(0xFFFCA5A5)
    code in listOf(71, 73, 75, 77, 85, 86) -> Color(0xFFBAE6FD)
    else -> Color(0xFF7DD3FC)
}

@Composable
private fun AppleTvDock(
    dockApps: List<InstalledApp>,
    slotCount: Int,
    metrics: TvCardMetrics,
    firstItemFocusRequester: FocusRequester,
    movingPackage: String?,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onDockFocusOrHover: (String, Boolean) -> Unit,
) {
    val dockShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .clip(dockShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.11f),
                        Color.White.copy(alpha = 0.03f),
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.34f),
                        Color.White.copy(alpha = 0.12f),
                    )
                ),
                shape = dockShape,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("apple_tv_dock"),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(metrics.horizontalGap),
            verticalAlignment = Alignment.Top,
        ) {
            for (slotIndex in 0 until slotCount) {
                val app = dockApps.getOrNull(slotIndex)
                if (app != null) {
                    val isMoving = movingPackage == app.packageName
                    TvAppTile(
                        app = app,
                        metrics = metrics,
                        showLabel = false,
                        isDockCard = true,
                        isMoveMode = isMoving,
                        onLaunch = { onLaunchApp(app.packageName) },
                        onOpenMenu = { onOpenMenu(app.packageName) },
                        onFocusOrHoverChange = { highlighted ->
                            onDockFocusOrHover(app.packageName, highlighted)
                        },
                        modifier = if (slotIndex == 0) {
                            Modifier.focusRequester(firstItemFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                } else {
                    EmptyDockSlotTile(
                        metrics = metrics,
                        reserveLabelSpace = false,
                    )
                }
            }
        }
    }
}
