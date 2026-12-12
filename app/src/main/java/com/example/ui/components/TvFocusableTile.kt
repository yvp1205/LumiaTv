package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.InstalledApp
import com.example.data.model.MAX_GRID_COLUMNS
import com.example.data.model.MIN_GRID_COLUMNS
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class TvCardMetrics(
    val cardWidth: Dp,
    val cardHeight: Dp,
    val iconSize: Dp,
    val labelGap: Dp,
    val labelHeight: Dp,
    val horizontalGap: Dp,
) {
    val totalTileHeight: Dp
        get() = cardHeight + labelGap + labelHeight

    companion object {
        /**
         * Base spec at 6 cards per row:
         * - Card: 180 x 101 dp (~16:9, ratio 1.78)
         * - Grid label below card: 180 x 22 dp positioned 108 dp from top (101 + 7 dp gap)
         * - Icon inside card: 48 x 48 dp
         * Scales proportionally when dock/grid columns are set between 4 and 8,
         * while capping to availableWidth so tiles never overflow narrower viewports.
         */
        fun compute(
            columns: Int,
            availableWidth: Dp,
            compact: Boolean = false,
        ): TvCardMetrics {
            val safeCols = columns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)
            val gap = if (compact) 12.dp else 16.dp
            val countRatio = 6f / safeCols.toFloat()
            val densityScale = if (compact) 0.90f else 1f
            val desiredWidth = 180.dp * countRatio * densityScale
            val maxFitWidth = ((availableWidth - gap * (safeCols - 1)) / safeCols).coerceAtLeast(88.dp)
            val cardWidth = minOf(desiredWidth, maxFitWidth)
            val scale = cardWidth / 180.dp

            return TvCardMetrics(
                cardWidth = cardWidth,
                cardHeight = 101.dp * scale,
                iconSize = (48.dp * scale).coerceIn(28.dp, 72.dp),
                labelGap = (7.dp * scale).coerceIn(4.dp, 10.dp),
                labelHeight = (22.dp * scale).coerceIn(18.dp, 28.dp),
                horizontalGap = gap,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvAppTile(
    app: InstalledApp,
    metrics: TvCardMetrics,
    showLabel: Boolean,
    isDockCard: Boolean = false,
    isMoveMode: Boolean = false,
    onLaunch: () -> Unit,
    onOpenMenu: () -> Unit,
    onFocusOrHoverChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isHighlighted = isFocused || isHovered

    val scope = rememberCoroutineScope()
    val currentOnOpenMenu by rememberUpdatedState(onOpenMenu)
    val currentOnLaunch by rememberUpdatedState(onLaunch)
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    var keyDownActive by remember { mutableStateOf(false) }
    var keyDownStartUptime by remember { mutableLongStateOf(0L) }
    var keyLongPressFired by remember { mutableStateOf(false) }

    val baseViewConfig = LocalViewConfiguration.current
    val tileViewConfig = remember(baseViewConfig) {
        object : ViewConfiguration by baseViewConfig {
            override val longPressTimeoutMillis: Long get() = 360L
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            longPressJob?.cancel()
            longPressJob = null
            keyDownActive = false
            keyLongPressFired = false
        }
    }

    LaunchedEffect(isHighlighted) {
        onFocusOrHoverChange(isHighlighted)
        if (!isHighlighted) {
            longPressJob?.cancel()
            longPressJob = null
            keyDownActive = false
            keyLongPressFired = false
        }
    }

    val scale by animateFloatAsState(
        targetValue = when {
            isMoveMode -> 1.12f
            isHighlighted -> if (isDockCard) 1.08f else 1.06f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tvTileScale",
    )

    val borderWidth by animateDpAsState(
        targetValue = when {
            isMoveMode -> 3.dp
            isHighlighted -> 2.5.dp
            else -> 1.dp
        },
        label = "tvTileBorderWidth",
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            isMoveMode -> MaterialTheme.colorScheme.primary
            isHighlighted -> Color.White.copy(alpha = 0.96f)
            else -> Color.White.copy(alpha = if (isDockCard) 0.24f else 0.12f)
        },
        label = "tvTileBorderColor",
    )

    val cardScaleRatio = metrics.cardWidth / 180.dp
    val cardShape = RoundedCornerShape(
        if (isDockCard) 16.dp else 14.dp
    )

    CompositionLocalProvider(LocalViewConfiguration provides tileViewConfig) {
        Column(
            modifier = modifier
                .width(metrics.cardWidth)
                // Only focused/moving tiles need their own render layer; idle tiles stay cheap.
                .then(
                    if (isHighlighted || isMoveMode) {
                        Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                    } else {
                        Modifier
                    }
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(width = metrics.cardWidth, height = metrics.cardHeight)
                    .shadow(
                        elevation = if (isHighlighted || isMoveMode) 16.dp else 0.dp,
                        shape = cardShape,
                        ambientColor = app.accentColor,
                        spotColor = if (isHighlighted) Color.White else app.accentColor,
                    )
                    .clip(cardShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(width = borderWidth, color = borderColor, shape = cardShape)
                    .onFocusChanged { state ->
                        isFocused = state.isFocused || state.hasFocus
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        val key = keyEvent.key
                        when {
                            keyEvent.type == KeyEventType.KeyDown &&
                                (key == Key.Menu || key == Key.Info || key == Key.ButtonY) -> {
                                longPressJob?.cancel()
                                longPressJob = null
                                keyDownActive = false
                                keyLongPressFired = false
                                currentOnOpenMenu()
                                true
                            }

                            key == Key.DirectionCenter ||
                                key == Key.Enter ||
                                key == Key.NumPadEnter ||
                                key == Key.Spacebar ||
                                key == Key.ButtonA -> {
                                val native = keyEvent.nativeKeyEvent
                                if (keyEvent.type == KeyEventType.KeyDown) {
                                    if (native.repeatCount == 0 && !keyDownActive) {
                                        keyDownActive = true
                                        keyLongPressFired = false
                                        keyDownStartUptime = native.downTime
                                            .takeIf { it > 0L }
                                            ?: SystemClock.uptimeMillis()
                                        longPressJob?.cancel()
                                        longPressJob = scope.launch {
                                            delay(360L)
                                            if (keyDownActive && !keyLongPressFired) {
                                                keyLongPressFired = true
                                                currentOnOpenMenu()
                                            }
                                        }
                                    } else if (keyDownActive && !keyLongPressFired) {
                                        val now = native.eventTime
                                            .takeIf { it > 0L }
                                            ?: SystemClock.uptimeMillis()
                                        val heldMs = (now - keyDownStartUptime).coerceAtLeast(0L)
                                        if (native.isLongPress || native.repeatCount >= 2 || heldMs >= 360L) {
                                            longPressJob?.cancel()
                                            longPressJob = null
                                            keyLongPressFired = true
                                            currentOnOpenMenu()
                                        }
                                    }
                                    // Consume every D-pad click keyDown so combinedClickable never launches on release
                                    true
                                } else if (keyEvent.type == KeyEventType.KeyUp) {
                                    longPressJob?.cancel()
                                    longPressJob = null
                                    val now = native.eventTime
                                        .takeIf { it > 0L }
                                        ?: SystemClock.uptimeMillis()
                                    val heldMs = (now - keyDownStartUptime).coerceAtLeast(0L)
                                    val wasDown = keyDownActive
                                    val opened = keyLongPressFired
                                    keyDownActive = false
                                    keyLongPressFired = false
                                    if (wasDown && !opened) {
                                        if (native.isLongPress || heldMs >= 360L) {
                                            currentOnOpenMenu()
                                        } else {
                                            currentOnLaunch()
                                        }
                                    }
                                    true
                                } else {
                                    false
                                }
                            }

                            else -> false
                        }
                    }
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = {
                            if (!keyLongPressFired && !keyDownActive) {
                                currentOnLaunch()
                            }
                        },
                        onLongClick = {
                            longPressJob?.cancel()
                            longPressJob = null
                            keyDownActive = false
                            if (!keyLongPressFired) {
                                currentOnOpenMenu()
                            }
                            keyLongPressFired = false
                        },
                        onClickLabel = "Launch ${app.label}",
                        onLongClickLabel = "Options for ${app.label}",
                    )
                    .testTag("app_tile_${app.packageName}"),
            ) {
            if (app.bannerBitmap != null) {
                Image(
                    bitmap = app.bannerBitmap,
                    contentDescription = "${app.label} banner",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDockCard) 0.08f else 0.02f),
                                    Color.Black.copy(alpha = if (isHighlighted) 0.12f else 0.30f),
                                )
                            )
                        )
                )
            } else {
                // Apple TV-style rich gradient glass card with crisp centered icon
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    app.accentColor.copy(alpha = if (isHighlighted) 0.56f else 0.38f),
                                    Color(0xFF0E1524),
                                    app.accentColor.copy(alpha = 0.22f),
                                )
                            )
                        )
                )

                // Top specular glass sheen for Apple TV card depth
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isHighlighted) 0.18f else 0.09f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.24f),
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (app.iconBitmap != null) {
                        Image(
                            bitmap = app.iconBitmap,
                            contentDescription = "${app.label} icon",
                            modifier = Modifier
                                .size(metrics.iconSize)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = app.label,
                            tint = Color.White,
                            modifier = Modifier.size(metrics.iconSize * 0.72f),
                        )
                    }
                }
            }
        }

        // Only non-dock cards show name labels underneath; dock cards show their name above the dock
        if (!isDockCard && showLabel) {
            Spacer(modifier = Modifier.height(metrics.labelGap))
            Box(
                modifier = Modifier
                    .size(width = metrics.cardWidth, height = metrics.labelHeight),
                contentAlignment = Alignment.Center,
            ) {
                val scaledFontSp = (14f * cardScaleRatio).coerceIn(10f, 18f)
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = scaledFontSp.sp,
                    ),
                    fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                    color = if (isHighlighted) Color.White else Color.White.copy(alpha = 0.80f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                )
            }
        }
    }
    }
}

@Composable
fun EmptyDockSlotTile(
    metrics: TvCardMetrics,
    reserveLabelSpace: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier.width(metrics.cardWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = metrics.cardWidth, height = metrics.cardHeight)
                .clip(cardShape)
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), cardShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Empty dock slot",
                tint = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.size(metrics.iconSize * 0.5f),
            )
        }
        if (reserveLabelSpace) {
            Spacer(modifier = Modifier.height(metrics.labelGap))
            Spacer(modifier = Modifier.height(metrics.labelHeight))
        }
    }
}
