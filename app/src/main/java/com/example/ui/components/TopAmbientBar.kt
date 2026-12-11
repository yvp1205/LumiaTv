package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.focus.onFocusChanged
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

    val horizontalPadding = if (isCompactWidth) 24.dp else 44.dp
    val primaryTabs = remember { listOf(LauncherTab.HOME, LauncherTab.SEARCH) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left side: only Home and Search tabs (no Lumina TV brand label, Customize is an icon near Settings)
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            primaryTabs.forEach { tab ->
                val icon = when (tab) {
                    LauncherTab.HOME -> Icons.Rounded.Home
                    LauncherTab.SEARCH -> Icons.Rounded.Search
                    LauncherTab.CUSTOMIZE -> Icons.Rounded.Palette
                }
                TvTopTabPill(
                    label = stringResource(tab.labelRes),
                    icon = icon,
                    selected = tab == activeTab,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Right cluster: Inputs -> Clickable Wi-Fi -> Clock -> Customize -> Settings
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TopCircleIconButton(
                icon = Icons.Rounded.Input,
                contentDescription = stringResource(R.string.inputs_title),
                onClick = onOpenInputs,
                modifier = Modifier.testTag("top_inputs_button"),
            )

            val (wifiIcon, wifiTint, wifiLabelRes) = when (networkStatus) {
                NetworkStatus.WIFI -> Triple(
                    Icons.Rounded.Wifi,
                    Color.White.copy(alpha = 0.90f),
                    R.string.network_wifi,
                )
                NetworkStatus.ETHERNET -> Triple(
                    Icons.Rounded.SettingsEthernet,
                    MaterialTheme.colorScheme.primary,
                    R.string.network_ethernet,
                )
                NetworkStatus.CELLULAR -> Triple(
                    Icons.Rounded.SignalCellularAlt,
                    Color.White.copy(alpha = 0.90f),
                    R.string.network_cellular,
                )
                NetworkStatus.OFFLINE -> Triple(
                    Icons.Rounded.WifiOff,
                    MaterialTheme.colorScheme.error,
                    R.string.network_offline,
                )
            }

            TopCircleIconButton(
                icon = wifiIcon,
                contentDescription = stringResource(wifiLabelRes),
                onClick = onOpenWifi,
                tintOverride = wifiTint,
                modifier = Modifier.testTag("top_wifi_button"),
            )

            Text(
                text = timeText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            TopCircleIconButton(
                icon = Icons.Rounded.Palette,
                contentDescription = stringResource(R.string.nav_customize),
                selected = activeTab == LauncherTab.CUSTOMIZE,
                onClick = onOpenCustomize,
                modifier = Modifier.testTag("nav_tab_customize"),
            )

            TopCircleIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.settings_system),
                onClick = onOpenSystemSettings,
                modifier = Modifier.testTag("top_system_settings_button"),
            )
        }
    }
}

@Composable
private fun TvTopTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }

    val bgColor by animateColorAsState(
        targetValue = when {
            isFocused -> Color.White
            selected -> Color.White.copy(alpha = 0.16f)
            else -> Color.Transparent
        },
        label = "tvTabBg",
    )

    val contentColor by animateColorAsState(
        targetValue = when {
            isFocused -> Color(0xFF07090F)
            selected -> Color.White
            else -> Color.White.copy(alpha = 0.65f)
        },
        label = "tvTabFg",
    )

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        label = "tvTabScale",
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(40.dp)
            .clip(CircleShape)
            .background(bgColor)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
        )
    }
}

@Composable
private fun TopCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    tintOverride: Color? = null,
) {
    var isFocused by remember { mutableStateOf(false) }

    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(
                when {
                    isFocused -> Color.White
                    selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    else -> Color.White.copy(alpha = 0.1f)
                }
            )
            .border(
                width = if (isFocused || selected) 2.dp else 1.dp,
                color = when {
                    isFocused -> Color.White
                    selected -> MaterialTheme.colorScheme.primary
                    else -> Color.White.copy(alpha = 0.14f)
                },
                shape = CircleShape,
            )
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                isFocused -> Color(0xFF07090F)
                selected -> MaterialTheme.colorScheme.primary
                tintOverride != null -> tintOverride
                else -> Color.White.copy(alpha = 0.88f)
            },
            modifier = Modifier.size(20.dp),
        )
    }
}
