package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InstalledApp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvAppTile(
    app: InstalledApp,
    showLabel: Boolean,
    compact: Boolean,
    isDockCard: Boolean = false,
    onLaunch: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) (if (isDockCard) 1.09f else 1.07f) else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tvTileScale",
    )

    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 2.5.dp else 1.dp,
        label = "tvTileBorderWidth",
    )

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            Color.White.copy(alpha = 0.96f)
        } else {
            Color.White.copy(alpha = if (isDockCard) 0.18f else 0.10f)
        },
        label = "tvTileBorderColor",
    )

    val cardShape = RoundedCornerShape(
        when {
            isDockCard -> 16.dp
            compact -> 12.dp
            else -> 14.dp
        }
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .shadow(
                    elevation = if (isFocused) 24.dp else if (isDockCard) 10.dp else 4.dp,
                    shape = cardShape,
                    ambientColor = app.accentColor,
                    spotColor = if (isFocused) Color.White else app.accentColor,
                )
                .clip(cardShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(width = borderWidth, color = borderColor, shape = cardShape)
                .onFocusChanged { state ->
                    isFocused = state.isFocused || state.hasFocus
                }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown &&
                        (keyEvent.key == Key.Menu || keyEvent.key == Key.Info || keyEvent.key == Key.ButtonY)
                    ) {
                        onOpenMenu()
                        true
                    } else {
                        false
                    }
                }
                .combinedClickable(
                    onClick = onLaunch,
                    onLongClick = onOpenMenu,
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
                                    Color.Black.copy(alpha = if (isFocused) 0.12f else 0.30f),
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
                                    app.accentColor.copy(alpha = if (isFocused) 0.56f else 0.38f),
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
                                    Color.White.copy(alpha = if (isFocused) 0.18f else 0.09f),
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
                    val iconSize = when {
                        isDockCard && !compact -> 52.dp
                        compact -> 42.dp
                        else -> 48.dp
                    }
                    if (app.iconBitmap != null) {
                        Image(
                            bitmap = app.iconBitmap,
                            contentDescription = "${app.label} icon",
                            modifier = Modifier
                                .size(iconSize)
                                .clip(RoundedCornerShape(13.dp)),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = app.label,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = app.label,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelLarge,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                color = if (isFocused) Color.White else Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
fun EmptyDockSlotTile(
    showLabel: Boolean,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(cardShape)
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), cardShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Empty dock slot",
                tint = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.size(24.dp),
            )
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = "",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
