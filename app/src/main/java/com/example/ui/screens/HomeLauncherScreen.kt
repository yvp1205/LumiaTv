package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.MyLocation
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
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
import kotlinx.coroutines.launch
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
    onOpenInputs: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onLocationPermissionUpdated: () -> Unit,
    onRefreshWeather: () -> Unit,
    hasAutoPromptedLocation: Boolean = true,
    onMarkLocationAutoPrompted: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val gridColumns = uiState.preferences.gridColumns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val firstDockFocusRequester = remember { FocusRequester() }
    var requestedInitialFocus by remember { mutableStateOf(false) }
    var focusedDockPackage by remember { mutableStateOf<String?>(null) }

    val focusedDockApp = remember(focusedDockPackage, uiState.dockApps) {
        uiState.dockApps.firstOrNull { it.packageName == focusedDockPackage }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        onLocationPermissionUpdated()
    }

    LaunchedEffect(
        uiState.hasLocationPermission,
        uiState.preferences.manualWeatherCity,
        hasAutoPromptedLocation,
    ) {
        if (!hasAutoPromptedLocation &&
            !uiState.hasLocationPermission &&
            uiState.preferences.manualWeatherCity.isBlank()
        ) {
            onMarkLocationAutoPrompted()
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                )
            )
        }
    }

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
        val dockOuterWidth = rowWidth + dockInnerHorizontalPadding * 2

        // Maintain ~465 dp ambient stage above dock on TV screens
        val ambientStageHeight = if (isCompactWidth) {
            244.dp
        } else {
            minOf(465.dp, (maxHeight - cardMetrics.totalTileHeight - 40.dp).coerceAtLeast(248.dp))
        }

        val appRows = remember(uiState.remainingAppsAZ, gridColumns) {
            uiState.remainingAppsAZ.chunked(gridColumns)
        }

        PositionFocusedItemInLazyLayout(
            parentFraction = if (isCompactWidth) 0.18f else 0.56f,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_apps_grid"),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = if (isCompactWidth) 12.dp else 20.dp,
                    bottom = 48.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Upper Ambient Stage:
                // - Right Corner: Transparent Quick Action Icons (hover shows name below icon)
                // - Right End below icons: Weather widget (14 sp transparent) in front of 52 sp Clock + 14 sp Date
                // - Bottom of stage (above dock): Focused dock app name
                item(key = "home_ambient_stage") {
                    HomeAmbientStage(
                        uiState = uiState,
                        focusedDockAppLabel = focusedDockApp?.label,
                        dockOuterWidth = dockOuterWidth,
                        minStageHeight = ambientStageHeight,
                        isCompact = isCompactWidth,
                        onHomeClick = {
                            scope.launch {
                                listState.animateScrollToItem(0)
                                runCatching { firstDockFocusRequester.requestFocus() }
                            }
                        },
                        onOpenInputs = onOpenInputs,
                        onOpenWifi = onOpenWifi,
                        onOpenCustomize = onOpenCustomize,
                        onOpenSystemSettings = onOpenSystemSettings,
                        onRequestLocationPermission = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                )
                            )
                        },
                        onRefreshWeather = onRefreshWeather,
                    )
                }

                // Apple TV-style Frosted Glass Dock (labels hidden at rest; fade in on focus/hover with -6dp lift)
                item(key = "apple_tv_dock") {
                    AppleTvDock(
                        dockApps = uiState.dockApps,
                        slotCount = gridColumns,
                        metrics = cardMetrics,
                        firstItemFocusRequester = firstDockFocusRequester,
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
    onRequestLocationPermission: () -> Unit,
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
        // Right corner cluster: Icons at top -> Weather in front of Clock + Date right below
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = if (isCompact) Modifier.horizontalScroll(rememberScrollState()) else Modifier,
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

            if (isCompact) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RightClockAndDate(
                        clockDigits = clockDigits,
                        clockAmPm = clockAmPm,
                        dateText = dateText,
                    )
                    HomeWeatherWidget(
                        weatherInfo = uiState.weatherInfo,
                        useFahrenheit = uiState.preferences.useFahrenheit,
                        hasLocationPermission = uiState.hasLocationPermission,
                        manualCity = uiState.preferences.manualWeatherCity,
                        isLoading = uiState.isLoadingWeather,
                        error = uiState.weatherError,
                        onEnableLocation = onRequestLocationPermission,
                        onRefresh = onRefreshWeather,
                    )
                }
            } else {
                // Weather widget in front of Clock + Date at the right end of the screen
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    HomeWeatherWidget(
                        weatherInfo = uiState.weatherInfo,
                        useFahrenheit = uiState.preferences.useFahrenheit,
                        hasLocationPermission = uiState.hasLocationPermission,
                        manualCity = uiState.preferences.manualWeatherCity,
                        isLoading = uiState.isLoadingWeather,
                        error = uiState.weatherError,
                        onEnableLocation = onRequestLocationPermission,
                        onRefresh = onRefreshWeather,
                    )

                    RightClockAndDate(
                        clockDigits = clockDigits,
                        clockAmPm = clockAmPm,
                        dateText = dateText,
                    )
                }
            }
        }

        // App name label directly above the dock (updates smoothly as dock tiles are focused/hovered)
        Box(
            modifier = Modifier
                .width(dockOuterWidth)
                .padding(top = 12.dp, start = 4.dp),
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
private fun RightClockAndDate(
    clockDigits: String,
    clockAmPm: String,
    dateText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = clockDigits,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 52.sp,
                    lineHeight = 56.sp,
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
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 2f),
                            blurRadius = 8f,
                        ),
                    ),
                    color = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }

        Text(
            text = dateText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 18.sp,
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
    hasLocationPermission: Boolean,
    manualCity: String,
    isLoading: Boolean,
    error: String?,
    onEnableLocation: () -> Unit,
    onRefresh: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isHighlighted = isFocused || isHovered

    val needsLocationAccess = weatherInfo == null && !hasLocationPermission && manualCity.isBlank() && !isLoading

    val highlightColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            Color.White.copy(alpha = 0.18f)
        } else {
            Color.Transparent
        },
        label = "weatherHighlightBg",
    )

    // Matches Date font & size (14 sp Medium) with strong shadow & transparent background
    val dateLikeTextStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 14.sp,
        lineHeight = 18.sp,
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
            .clip(CircleShape)
            .background(
                brush = if (isHighlighted) {
                    Brush.horizontalGradient(listOf(highlightColor, highlightColor))
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.18f),
                            Color.Transparent,
                        )
                    )
                }
            )
            .then(
                if (isHighlighted) {
                    Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.80f),
                        shape = CircleShape,
                    )
                } else {
                    Modifier
                }
            )
            .hoverable(interactionSource = interactionSource)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable {
                if (needsLocationAccess) {
                    onEnableLocation()
                } else {
                    onRefresh()
                }
            }
            .padding(horizontal = 12.dp, vertical = 6.dp)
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
                Text(
                    text = "$displayTemp • ${weatherInfo.conditionLabel} • ${weatherInfo.cityName}",
                    style = dateLikeTextStyle,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            needsLocationAccess -> {
                ShadowedWeatherIcon(
                    icon = Icons.Rounded.MyLocation,
                    tint = MaterialTheme.colorScheme.primary,
                    contentDescription = null,
                )
                Text(
                    text = stringResource(R.string.weather_enable_location),
                    style = dateLikeTextStyle,
                    color = Color.White.copy(alpha = 0.92f),
                )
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
                .size(18.dp)
                .offset(x = 1.dp, y = 1.5.dp),
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp),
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
                        showLabel = false,
                        isDockCard = true,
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
                        reserveLabelSpace = true,
                    )
                }
            }
        }
    }
}
