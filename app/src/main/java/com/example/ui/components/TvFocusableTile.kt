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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.InstalledApp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvAppTile(
    app: InstalledApp,
    isPinned: Boolean,
    showLabel: Boolean,
    compact: Boolean,
    onLaunch: () -> Unit,
    onOpenMenu: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
    tileWidth: Dp? = null,
) {
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1f,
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
            Color.White.copy(alpha = 0.95f)
        } else {
            Color.White.copy(alpha = 0.12f)
        },
        label = "tvTileBorderColor",
    )

    val cardShape = RoundedCornerShape(if (compact) 12.dp else 14.dp)

    Column(
        modifier = modifier
            .then(if (tileWidth != null) Modifier.width(tileWidth) else Modifier.fillMaxWidth())
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .shadow(
                    elevation = if (isFocused) 22.dp else 4.dp,
                    shape = cardShape,
                    ambientColor = app.accentColor,
                    spotColor = if (isFocused) MaterialTheme.colorScheme.primary else Color.Black,
                )
                .clip(cardShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(width = borderWidth, color = borderColor, shape = cardShape)
                .onFocusChanged { state ->
                    val nowFocused = state.isFocused || state.hasFocus
                    if (nowFocused != isFocused) {
                        isFocused = nowFocused
                        if (nowFocused) onFocused()
                    }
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
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (isFocused) 0.18f else 0.35f),
                                )
                            )
                        )
                )
            } else {
                // Widescreen TV-style gradient card with centered app icon
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    app.accentColor.copy(alpha = if (isFocused) 0.52f else 0.34f),
                                    Color(0xFF0E1420),
                                    app.accentColor.copy(alpha = 0.18f),
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    app.accentColor.copy(alpha = if (isFocused) 0.36f else 0.16f),
                                    Color.Transparent,
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val iconSize = if (compact) 46.dp else 56.dp
                    if (app.iconBitmap != null) {
                        Image(
                            bitmap = app.iconBitmap,
                            contentDescription = "${app.label} icon",
                            modifier = Modifier
                                .size(iconSize)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = app.label,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }

            // Minimalist top-right favorite indicator only (no cluttered mobile buttons)
            if (isPinned) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(11.dp),
                        )
                    }
                }
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = app.label,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelLarge,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                color = if (isFocused) {
                    Color.White
                } else {
                    Color.White.copy(alpha = 0.68f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}
