package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        QuickActionCircleButton(
            icon = Icons.Rounded.Home,
            label = stringResource(R.string.nav_home),
            selected = activeTab == LauncherTab.HOME,
            onClick = onHomeClick,
            testTag = "top_home_button",
        )
        QuickActionCircleButton(
            icon = Icons.Rounded.Input,
            label = stringResource(R.string.action_inputs_short),
            selected = false,
            onClick = onOpenInputs,
            testTag = "top_inputs_button",
        )
        QuickActionCircleButton(
            icon = wifiIcon,
            label = stringResource(R.string.network_wifi),
            selected = false,
            iconTintOverride = wifiTint,
            onClick = onOpenWifi,
            testTag = "top_wifi_button",
        )
        QuickActionCircleButton(
            icon = Icons.Rounded.Palette,
            label = stringResource(R.string.nav_customize),
            selected = activeTab == LauncherTab.CUSTOMIZE,
            onClick = onOpenCustomize,
            testTag = "top_customize_button",
        )
        QuickActionCircleButton(
            icon = Icons.Rounded.Settings,
            label = stringResource(R.string.action_settings_short),
            selected = false,
            onClick = onOpenSystemSettings,
            testTag = "top_settings_button",
        )
    }
}

@Composable
private fun QuickActionCircleButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    iconTintOverride: Color? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isHighlighted = isFocused || isHovered
    val density = LocalDensity.current

    val scale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "quickActionScale",
    )

    val labelAlpha by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        label = "quickActionLabelAlpha",
    )

    val labelShiftY by animateDpAsState(
        targetValue = if (isHighlighted) 0.dp else (-4).dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "quickActionLabelShiftY",
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            isHighlighted -> Color.White.copy(alpha = 0.22f)
            else -> Color.Transparent
        },
        label = "quickActionBg",
    )

    val iconTint = iconTintOverride ?: Color.White

    Column(
        modifier = Modifier.width(64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(
                    brush = if (isHighlighted) {
                        Brush.radialGradient(
                            colors = listOf(
                                bgColor,
                                bgColor,
                            )
                        )
                    } else {
                        // Edge-less subtle dark scrim so white icons stay readable over light or dark wallpapers
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.36f),
                                Color.Black.copy(alpha = 0.14f),
                                Color.Transparent,
                            )
                        )
                    }
                )
                .then(
                    if (isHighlighted || selected) {
                        Modifier.border(
                            width = if (isHighlighted) 1.5.dp else 1.dp,
                            color = if (isHighlighted) Color.White else Color.White.copy(alpha = 0.42f),
                            shape = CircleShape,
                        )
                    } else {
                        Modifier
                    }
                )
                .hoverable(interactionSource = interactionSource)
                .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
                .clickable(onClick = onClick)
                .testTag(testTag),
            contentAlignment = Alignment.Center,
        ) {
            // Crisp drop-shadow pass for high contrast independent of wallpaper brightness
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.78f),
                modifier = Modifier
                    .size(22.dp)
                    .offset(x = 1.dp, y = 1.5.dp),
            )
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }

        Spacer(modifier = Modifier.height(3.dp))

        Box(
            modifier = Modifier
                .width(64.dp)
                .height(18.dp)
                .graphicsLayer {
                    alpha = labelAlpha
                    translationY = with(density) { labelShiftY.toPx() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.90f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 6f,
                    ),
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(activeTab.labelRes),
            style = MaterialTheme.typography.headlineSmall.copy(
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    offset = Offset(0f, 2f),
                    blurRadius = 8f,
                ),
            ),
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.padding(top = 8.dp),
        )

        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!isCompactWidth) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 2f),
                            blurRadius = 8f,
                        ),
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(top = 13.dp),
                )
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
