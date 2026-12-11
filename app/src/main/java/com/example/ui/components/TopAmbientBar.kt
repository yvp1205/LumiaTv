package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LauncherTab
import com.example.data.model.NetworkStatus
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class LiquidMenuItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val selected: Boolean,
    val iconTintOverride: Color? = null,
    val onClick: () -> Unit,
)

private data class PillBounds(
    val xPx: Float,
    val widthPx: Int,
)

@Composable
fun TopAmbientBar(
    activeTab: LauncherTab,
    networkStatus: NetworkStatus,
    use24HourClock: Boolean,
    isCompactWidth: Boolean,
    onSelectTab: (LauncherTab) -> Unit,
    onOpenInputs: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val timePattern = if (use24HourClock) "HH:mm" else "h:mm a"
    val timeText = remember(currentTimeMillis, timePattern) {
        SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(currentTimeMillis))
    }

    val (wifiIcon, wifiTint) = when (networkStatus) {
        NetworkStatus.WIFI -> Icons.Rounded.Wifi to null
        NetworkStatus.ETHERNET -> Icons.Rounded.SettingsEthernet to MaterialTheme.colorScheme.primary
        NetworkStatus.CELLULAR -> Icons.Rounded.SignalCellularAlt to null
        NetworkStatus.OFFLINE -> Icons.Rounded.WifiOff to MaterialTheme.colorScheme.error
    }

    val searchLabel = stringResource(R.string.nav_search)
    val homeLabel = stringResource(R.string.nav_home)
    val inputsLabel = stringResource(R.string.inputs_title).replace("Physical TV ", "")
    val wifiLabel = stringResource(R.string.network_wifi)
    val customizeLabel = stringResource(R.string.nav_customize)
    val settingsLabel = "Settings"

    val items = listOf(
        LiquidMenuItem(
            id = "search",
            label = searchLabel,
            icon = Icons.Rounded.Search,
            testTag = "nav_tab_search",
            selected = activeTab == LauncherTab.SEARCH,
            onClick = { onSelectTab(LauncherTab.SEARCH) },
        ),
        LiquidMenuItem(
            id = "home",
            label = homeLabel,
            icon = Icons.Rounded.Home,
            testTag = "nav_tab_home",
            selected = activeTab == LauncherTab.HOME,
            onClick = { onSelectTab(LauncherTab.HOME) },
        ),
        LiquidMenuItem(
            id = "inputs",
            label = inputsLabel,
            icon = Icons.Rounded.Input,
            testTag = "top_inputs_button",
            selected = false,
            onClick = onOpenInputs,
        ),
        LiquidMenuItem(
            id = "wifi",
            label = wifiLabel,
            icon = wifiIcon,
            testTag = "top_wifi_button",
            selected = false,
            iconTintOverride = wifiTint,
            onClick = onOpenWifi,
        ),
        LiquidMenuItem(
            id = "customize",
            label = customizeLabel,
            icon = Icons.Rounded.Palette,
            testTag = "nav_tab_customize",
            selected = activeTab == LauncherTab.CUSTOMIZE,
            onClick = onOpenCustomize,
        ),
        LiquidMenuItem(
            id = "settings",
            label = settingsLabel,
            icon = Icons.Rounded.Settings,
            testTag = "top_system_settings_button",
            selected = false,
            onClick = onOpenSystemSettings,
        ),
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isCompactWidth) 16.dp else 44.dp,
                vertical = if (isCompactWidth) 14.dp else 18.dp,
            ),
    ) {
        if (isCompactWidth || maxWidth < 820.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                ) {
                    LiquidGlassFloatingTabBar(items = items, compact = isCompactWidth)
                }
                LiquidGlassClockPill(timeText = timeText, compact = isCompactWidth)
            }
        } else {
            // tvOS / tvHome style: Centered Floating Liquid Glass Tab Bar + Right-aligned Clock pill
            LiquidGlassFloatingTabBar(
                items = items,
                compact = false,
                modifier = Modifier.align(Alignment.Center),
            )

            LiquidGlassClockPill(
                timeText = timeText,
                compact = false,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun LiquidGlassFloatingTabBar(
    items: List<LiquidMenuItem>,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val itemBounds = remember { mutableStateMapOf<Int, PillBounds>() }
    var focusedIndex by remember { mutableIntStateOf(-1) }

    val selectedIndex = items.indexOfFirst { it.selected }.takeIf { it >= 0 } ?: 1
    val targetIndex = if (focusedIndex in items.indices) focusedIndex else selectedIndex
    val hasFocusedItem = focusedIndex in items.indices
    val targetBounds = itemBounds[targetIndex]

    val animatedXPx by animateDpAsState(
        targetValue = with(density) { (targetBounds?.xPx ?: 0f).toDp() },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "liquidPillX",
    )

    val animatedWidthDp by animateDpAsState(
        targetValue = with(density) { (targetBounds?.widthPx ?: 0).toDp() },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "liquidPillWidth",
    )

    val pillColor by animateColorAsState(
        targetValue = if (hasFocusedItem) {
            Color.White.copy(alpha = 0.94f)
        } else {
            Color.White.copy(alpha = 0.18f)
        },
        label = "liquidPillBg",
    )

    val pillHeight = if (compact) 38.dp else 44.dp

    Box(
        modifier = modifier
            .shadow(
                elevation = 18.dp,
                shape = CircleShape,
                ambientColor = Color.Black,
                spotColor = Color.Black,
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF212B3F).copy(alpha = 0.66f),
                        Color(0xFF101624).copy(alpha = 0.56f),
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.36f),
                        Color.White.copy(alpha = 0.08f),
                    )
                ),
                shape = CircleShape,
            )
            .padding(5.dp),
    ) {
        if (targetBounds != null && targetBounds.widthPx > 0) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = with(density) { animatedXPx.toPx().roundToInt() },
                            y = 0,
                        )
                    }
                    .width(animatedWidthDp)
                    .height(pillHeight)
                    .clip(CircleShape)
                    .background(pillColor)
                    .border(
                        width = 0.8.dp,
                        color = if (hasFocusedItem) Color.White else Color.White.copy(alpha = 0.28f),
                        shape = CircleShape,
                    ),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
        ) {
            items.forEachIndexed { index, item ->
                val isItemFocused = focusedIndex == index
                val isActive = item.selected && !hasFocusedItem

                val fgColor by animateColorAsState(
                    targetValue = when {
                        isItemFocused -> Color(0xFF090E1A)
                        isActive -> Color.White
                        else -> Color.White.copy(alpha = 0.78f)
                    },
                    label = "liquidItemFg",
                )

                Row(
                    modifier = Modifier
                        .height(pillHeight)
                        .clip(CircleShape)
                        .onGloballyPositioned { coords ->
                            itemBounds[index] = PillBounds(
                                xPx = coords.positionInParent().x,
                                widthPx = coords.size.width,
                            )
                        }
                        .onFocusChanged { state ->
                            val focused = state.isFocused || state.hasFocus
                            if (focused) {
                                focusedIndex = index
                            } else if (focusedIndex == index) {
                                focusedIndex = -1
                            }
                        }
                        .clickable(onClick = item.onClick)
                        .padding(horizontal = if (compact) 12.dp else 16.dp)
                        .testTag(item.testTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (isItemFocused) Color(0xFF090E1A) else (item.iconTintOverride ?: fgColor),
                        modifier = Modifier.size(if (compact) 17.dp else 18.dp),
                    )
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isItemFocused || item.selected) FontWeight.Bold else FontWeight.Medium,
                        color = fgColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassClockPill(
    timeText: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(if (compact) 48.dp else 54.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF212B3F).copy(alpha = 0.58f),
                        Color(0xFF101624).copy(alpha = 0.48f),
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.30f),
                        Color.White.copy(alpha = 0.08f),
                    )
                ),
                shape = CircleShape,
            )
            .padding(horizontal = if (compact) 14.dp else 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = timeText,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.94f),
        )
    }
}
