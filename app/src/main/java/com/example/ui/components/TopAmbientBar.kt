package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LauncherTab
import com.example.data.model.NetworkStatus
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun QuickActionIconRow(
    activeTab: LauncherTab,
    networkStatus: NetworkStatus,
    onHomeClick: () -> Unit,
    onOpenInputs: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (wifiIcon, wifiTint) = when (networkStatus) {
        NetworkStatus.WIFI -> Icons.Rounded.Wifi to null
        NetworkStatus.ETHERNET -> Icons.Rounded.SettingsEthernet to MaterialTheme.colorScheme.primary
        NetworkStatus.CELLULAR -> Icons.Rounded.SignalCellularAlt to null
        NetworkStatus.OFFLINE -> Icons.Rounded.WifiOff to MaterialTheme.colorScheme.error
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuickActionCircleButton(
            icon = Icons.Rounded.Home,
            contentDescription = stringResource(R.string.nav_home),
            selected = activeTab == LauncherTab.HOME,
            onClick = onHomeClick,
            testTag = "top_home_button",
        )
        QuickActionCircleButton(
            icon = Icons.Rounded.Input,
            contentDescription = stringResource(R.string.inputs_title),
            selected = false,
            onClick = onOpenInputs,
            testTag = "top_inputs_button",
        )
        QuickActionCircleButton(
            icon = wifiIcon,
            contentDescription = stringResource(R.string.network_wifi),
            selected = false,
            iconTintOverride = wifiTint,
            onClick = onOpenWifi,
            testTag = "top_wifi_button",
        )
        QuickActionCircleButton(
            icon = Icons.Rounded.Palette,
            contentDescription = stringResource(R.string.nav_customize),
            selected = activeTab == LauncherTab.CUSTOMIZE,
            onClick = onOpenCustomize,
            testTag = "top_customize_button",
        )
        QuickActionCircleButton(
            icon = Icons.Rounded.Settings,
            contentDescription = stringResource(R.string.settings_system),
            selected = false,
            onClick = onOpenSystemSettings,
            testTag = "top_settings_button",
        )
    }
}

@Composable
private fun QuickActionCircleButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    iconTintOverride: Color? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isHighlighted = isFocused || isHovered

    val scale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "quickActionScale",
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            isHighlighted -> Color.White.copy(alpha = 0.94f)
            selected -> Color.White.copy(alpha = 0.24f)
            else -> Color(0xFF1A2233).copy(alpha = 0.62f)
        },
        label = "quickActionBg",
    )

    val iconTint = if (isHighlighted) {
        Color(0xFF090E1A)
    } else {
        iconTintOverride ?: Color.White.copy(alpha = if (selected) 1f else 0.90f)
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isHighlighted) 14.dp else 6.dp,
                shape = CircleShape,
                ambientColor = Color.Black,
                spotColor = Color.Black,
            )
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = if (isHighlighted || selected) 1.5.dp else 1.dp,
                color = when {
                    isHighlighted -> Color.White
                    selected -> Color.White.copy(alpha = 0.60f)
                    else -> Color.White.copy(alpha = 0.24f)
                },
                shape = CircleShape,
            )
            .hoverable(interactionSource = interactionSource)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
fun TopAmbientBar(
    activeTab: LauncherTab,
    networkStatus: NetworkStatus,
    use24HourClock: Boolean,
    isCompactWidth: Boolean,
    onHomeClick: () -> Unit,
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isCompactWidth) 16.dp else 44.dp,
                vertical = if (isCompactWidth) 12.dp else 16.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(activeTab.labelRes),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!isCompactWidth) {
                LiquidGlassClockPill(timeText = timeText, compact = false)
            }
            QuickActionIconRow(
                activeTab = activeTab,
                networkStatus = networkStatus,
                onHomeClick = onHomeClick,
                onOpenInputs = onOpenInputs,
                onOpenWifi = onOpenWifi,
                onOpenCustomize = onOpenCustomize,
                onOpenSystemSettings = onOpenSystemSettings,
            )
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
            .height(if (compact) 44.dp else 48.dp)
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
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.94f),
        )
    }
}
