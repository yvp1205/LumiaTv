package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.InstalledApp
import com.example.data.model.MAX_DOCK_CARDS

@Composable
fun AppActionDialog(
    app: InstalledApp,
    isInDock: Boolean,
    dockIndex: Int,
    dockCount: Int,
    gridColumns: Int = 6,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onToggleDockPin: () -> Unit,
    onMoveInDock: (Int) -> Unit,
    onMoveInGrid: (Int) -> Unit = {},
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val dialogOpenedAt = remember(app.packageName) { SystemClock.uptimeMillis() }
    var sawFreshKeyDown by remember(app.packageName) { mutableStateOf(false) }

    val launchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { launchFocusRequester.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    MaterialTheme.shapes.large,
                )
                .onPreviewKeyEvent { keyEvent ->
                    val key = keyEvent.key
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        val elapsed = SystemClock.uptimeMillis() - dialogOpenedAt
                        if (elapsed < 220L) {
                            return@onPreviewKeyEvent true
                        }
                        if (isInDock) {
                            if (key == Key.DirectionLeft) {
                                onMoveInDock(-1)
                                return@onPreviewKeyEvent true
                            } else if (key == Key.DirectionRight) {
                                onMoveInDock(1)
                                return@onPreviewKeyEvent true
                            }
                        } else {
                            when (key) {
                                Key.DirectionLeft -> {
                                    onMoveInGrid(-1)
                                    return@onPreviewKeyEvent true
                                }
                                Key.DirectionRight -> {
                                    onMoveInGrid(1)
                                    return@onPreviewKeyEvent true
                                }
                                Key.DirectionUp -> {
                                    onMoveInGrid(-gridColumns)
                                    return@onPreviewKeyEvent true
                                }
                                Key.DirectionDown -> {
                                    onMoveInGrid(gridColumns)
                                    return@onPreviewKeyEvent true
                                }
                                else -> Unit
                            }
                        }
                    }

                    val isClickKey = key == Key.DirectionCenter ||
                        key == Key.Enter ||
                        key == Key.NumPadEnter ||
                        key == Key.Spacebar ||
                        key == Key.ButtonA
                    if (!isClickKey) return@onPreviewKeyEvent false

                    when (keyEvent.type) {
                        KeyEventType.KeyDown -> {
                            val elapsed = SystemClock.uptimeMillis() - dialogOpenedAt
                            if (keyEvent.nativeKeyEvent.repeatCount > 0 || elapsed < 220L) {
                                true
                            } else {
                                sawFreshKeyDown = true
                                false
                            }
                        }
                        KeyEventType.KeyUp -> {
                            if (!sawFreshKeyDown) {
                                true
                            } else {
                                sawFreshKeyDown = false
                                false
                            }
                        }
                        else -> false
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (app.iconBitmap != null) {
                                Image(
                                    bitmap = app.iconBitmap,
                                    contentDescription = app.label,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Fit,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("action_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onLaunch()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .focusRequester(launchFocusRequester)
                            .testTag("action_launch"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(stringResource(R.string.action_launch))
                    }

                    OutlinedButton(
                        onClick = onToggleDockPin,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("action_toggle_pin"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isInDock) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                    ) {
                        Icon(
                            imageVector = if (isInDock) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(
                                when {
                                    isInDock -> R.string.action_unpin
                                    dockCount >= MAX_DOCK_CARDS -> R.string.action_replace_dock
                                    else -> R.string.action_pin
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (isInDock && dockCount > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onMoveInDock(-1) },
                            enabled = dockIndex > 0,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("action_move_left"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.action_move_left))
                        }
                        OutlinedButton(
                            onClick = { onMoveInDock(1) },
                            enabled = dockIndex in 0 until (dockCount - 1),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("action_move_right"),
                        ) {
                            Text(stringResource(R.string.action_move_right))
                            Spacer(modifier = Modifier.size(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else if (!isInDock) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onMoveInGrid(-1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("action_grid_move_left"),
                            ) {
                                Text("Move Left")
                            }
                            OutlinedButton(
                                onClick = { onMoveInGrid(1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("action_grid_move_right"),
                            ) {
                                Text("Move Right")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onMoveInGrid(-gridColumns) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("action_grid_move_up"),
                            ) {
                                Text("Move Up")
                            }
                            OutlinedButton(
                                onClick = { onMoveInGrid(gridColumns) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("action_grid_move_down"),
                            ) {
                                Text("Move Down")
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                ActionMenuRow(
                    icon = Icons.Rounded.Info,
                    label = stringResource(R.string.action_app_info),
                    onClick = onAppInfo,
                    modifier = Modifier.testTag("action_app_info"),
                )
                ActionMenuRow(
                    icon = Icons.Rounded.VisibilityOff,
                    label = stringResource(R.string.action_hide),
                    onClick = onHide,
                    modifier = Modifier.testTag("action_hide_app"),
                )
                if (!app.isSystemApp) {
                    ActionMenuRow(
                        icon = Icons.Rounded.DeleteOutline,
                        label = stringResource(R.string.action_uninstall),
                        isDestructive = true,
                        onClick = onUninstall,
                        modifier = Modifier.testTag("action_uninstall"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionMenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val contentColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isFocused) MaterialTheme.colorScheme.surfaceContainerHigh
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
            .then(
                if (isFocused) {
                    Modifier.border(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(12.dp),
                    )
                } else {
                    Modifier
                }
            )
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = contentColor,
        )
    }
}
