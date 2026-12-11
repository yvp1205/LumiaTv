package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.InstalledApp
import com.example.ui.components.PositionFocusedItemInLazyLayout
import com.example.ui.components.TvAppTile
import com.example.ui.viewmodel.LauncherUiState

@Composable
fun HomeLauncherScreen(
    uiState: LauncherUiState,
    isCompactWidth: Boolean,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onAppFocused: (String) -> Unit,
    onBrowseAllApps: () -> Unit,
    onSetDefaultHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val horizontalPadding = if (isCompactWidth) 24.dp else 48.dp
    val tileWidth: Dp = when {
        uiState.preferences.compactTiles && isCompactWidth -> 158.dp
        uiState.preferences.compactTiles -> 182.dp
        isCompactWidth -> 186.dp
        else -> 216.dp
    }

    val firstShelfFocusRequester = remember { FocusRequester() }
    var requestedInitialFocus by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.pinnedApps.size, uiState.visibleApps.size) {
        if (!requestedInitialFocus && (uiState.pinnedApps.isNotEmpty() || uiState.visibleApps.isNotEmpty())) {
            requestedInitialFocus = true
            runCatching { firstShelfFocusRequester.requestFocus() }
        }
    }

    if (uiState.isLoading && uiState.visibleApps.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    PositionFocusedItemInLazyLayout(parentFraction = 0.08f) {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            // Borderless 10-foot TV Spotlight Hero directly over ambient cinema backdrop
            item(key = "tv_hero_showcase") {
                TvHeroShowcase(
                    focusedApp = uiState.focusedApp,
                    totalAppsCount = uiState.visibleApps.size,
                    horizontalPadding = horizontalPadding,
                    onLaunchApp = onLaunchApp,
                    onOpenMenu = onOpenMenu,
                    onBrowseAllApps = onBrowseAllApps,
                )
            }

            // Your Apps (Pinned Favorites) Shelf
            item(key = "favorites_shelf") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShelfHeader(
                        title = stringResource(R.string.section_favorites),
                        icon = Icons.Rounded.Star,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        horizontalPadding = horizontalPadding,
                    )

                    if (uiState.pinnedApps.isEmpty()) {
                        EmptyShelfBanner(
                            title = stringResource(R.string.empty_favorites_title),
                            subtitle = stringResource(R.string.empty_favorites_hint),
                            modifier = Modifier.padding(horizontal = horizontalPadding),
                        )
                    } else {
                        AppShelfRow(
                            apps = uiState.pinnedApps,
                            pinnedSet = uiState.preferences.pinnedPackages.toSet(),
                            showLabels = uiState.preferences.showAppLabels,
                            compact = uiState.preferences.compactTiles,
                            tileWidth = tileWidth,
                            horizontalPadding = horizontalPadding,
                            firstItemFocusRequester = firstShelfFocusRequester,
                            onLaunchApp = onLaunchApp,
                            onOpenMenu = onOpenMenu,
                            onAppFocused = onAppFocused,
                        )
                    }
                }
            }

            // Continue & Recent Shelf
            if (uiState.preferences.showRecentRow && uiState.recentApps.isNotEmpty()) {
                item(key = "recent_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShelfHeader(
                            title = stringResource(R.string.section_recent),
                            icon = Icons.Rounded.History,
                            iconTint = MaterialTheme.colorScheme.primary,
                            horizontalPadding = horizontalPadding,
                        )

                        AppShelfRow(
                            apps = uiState.recentApps,
                            pinnedSet = uiState.preferences.pinnedPackages.toSet(),
                            showLabels = uiState.preferences.showAppLabels,
                            compact = uiState.preferences.compactTiles,
                            tileWidth = tileWidth,
                            horizontalPadding = horizontalPadding,
                            firstItemFocusRequester = null,
                            onLaunchApp = onLaunchApp,
                            onOpenMenu = onOpenMenu,
                            onAppFocused = onAppFocused,
                        )
                    }
                }
            }

            // Categorized TV Shelves or Single Installed Row
            if (uiState.preferences.groupByCategory) {
                uiState.categorizedApps.forEach { (category, apps) ->
                    item(key = "category_${category.name}") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ShelfHeader(
                                title = stringResource(category.labelRes),
                                icon = category.icon,
                                iconTint = Color.White.copy(alpha = 0.78f),
                                horizontalPadding = horizontalPadding,
                            )
                            AppShelfRow(
                                apps = apps,
                                pinnedSet = uiState.preferences.pinnedPackages.toSet(),
                                showLabels = uiState.preferences.showAppLabels,
                                compact = uiState.preferences.compactTiles,
                                tileWidth = tileWidth,
                                horizontalPadding = horizontalPadding,
                                firstItemFocusRequester = if (uiState.pinnedApps.isEmpty()) firstShelfFocusRequester else null,
                                onLaunchApp = onLaunchApp,
                                onOpenMenu = onOpenMenu,
                                onAppFocused = onAppFocused,
                            )
                        }
                    }
                }
            } else {
                item(key = "all_apps_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShelfHeader(
                            title = stringResource(R.string.section_all_apps),
                            icon = Icons.Rounded.Apps,
                            iconTint = Color.White.copy(alpha = 0.78f),
                            horizontalPadding = horizontalPadding,
                        )
                        AppShelfRow(
                            apps = uiState.visibleApps,
                            pinnedSet = uiState.preferences.pinnedPackages.toSet(),
                            showLabels = uiState.preferences.showAppLabels,
                            compact = uiState.preferences.compactTiles,
                            tileWidth = tileWidth,
                            horizontalPadding = horizontalPadding,
                            firstItemFocusRequester = if (uiState.pinnedApps.isEmpty()) firstShelfFocusRequester else null,
                            onLaunchApp = onLaunchApp,
                            onOpenMenu = onOpenMenu,
                            onAppFocused = onAppFocused,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvHeroShowcase(
    focusedApp: InstalledApp?,
    totalAppsCount: Int,
    horizontalPadding: Dp,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onBrowseAllApps: () -> Unit,
) {
    val accent = focusedApp?.accentColor ?: MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedContent(
                    targetState = focusedApp,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "heroAppTransition",
                ) { app ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (app != null) {
                                    stringResource(app.category.labelRes).uppercase()
                                } else {
                                    stringResource(R.string.spotlight_badge)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.4f),
                            )
                            Text(
                                text = if (app?.isTvApp == true) "ANDROID TV" else "$totalAppsCount APPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.6f),
                            )
                        }

                        Text(
                            text = app?.label ?: stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.spotlight_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.64f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (focusedApp != null) {
                        TvActionPill(
                            label = stringResource(R.string.action_launch),
                            icon = Icons.Rounded.PlayArrow,
                            primary = true,
                            onClick = { onLaunchApp(focusedApp.packageName) },
                            modifier = Modifier.testTag("hero_launch_button"),
                        )
                        TvActionPill(
                            label = "Options",
                            icon = Icons.Rounded.Tune,
                            primary = false,
                            onClick = { onOpenMenu(focusedApp.packageName) },
                            modifier = Modifier.testTag("hero_options_button"),
                        )
                    } else {
                        TvActionPill(
                            label = stringResource(R.string.nav_apps),
                            icon = Icons.Rounded.Apps,
                            primary = true,
                            onClick = onBrowseAllApps,
                        )
                    }
                }
            }

            if (focusedApp != null) {
                Spacer(modifier = Modifier.width(32.dp))
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.42f),
                                    Color.Black.copy(alpha = 0.35f),
                                )
                            )
                        )
                        .border(
                            1.5.dp,
                            Color.White.copy(alpha = 0.18f),
                            RoundedCornerShape(24.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (focusedApp.iconBitmap != null) {
                        Image(
                            bitmap = focusedApp.iconBitmap,
                            contentDescription = focusedApp.label,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(18.dp)),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = focusedApp.label,
                            tint = Color.White,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvActionPill(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }

    val bgColor = when {
        isFocused -> Color.White
        primary -> Color.White.copy(alpha = 0.18f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val fgColor = if (isFocused) Color(0xFF07090F) else Color.White

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) Color.White else Color.White.copy(alpha = 0.22f),
                shape = CircleShape,
            )
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = fgColor,
        )
    }
}

@Composable
private fun ShelfHeader(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    horizontalPadding: Dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.92f),
        )
    }
}

@Composable
private fun AppShelfRow(
    apps: List<InstalledApp>,
    pinnedSet: Set<String>,
    showLabels: Boolean,
    compact: Boolean,
    tileWidth: Dp,
    horizontalPadding: Dp,
    firstItemFocusRequester: FocusRequester?,
    onLaunchApp: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onAppFocused: (String) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        itemsIndexed(
            items = apps,
            key = { _, app -> app.packageName },
        ) { index, app ->
            val tileModifier = if (index == 0 && firstItemFocusRequester != null) {
                Modifier.focusRequester(firstItemFocusRequester)
            } else {
                Modifier
            }
            TvAppTile(
                app = app,
                isPinned = app.packageName in pinnedSet,
                showLabel = showLabels,
                compact = compact,
                tileWidth = tileWidth,
                onLaunch = { onLaunchApp(app.packageName) },
                onOpenMenu = { onOpenMenu(app.packageName) },
                onFocused = { onAppFocused(app.packageName) },
                modifier = tileModifier,
            )
        }
    }
}

@Composable
private fun EmptyShelfBanner(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = Color.White.copy(alpha = 0.06f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(24.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        }
    }
}
