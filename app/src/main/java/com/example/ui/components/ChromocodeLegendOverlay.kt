package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderPreferences
import com.example.ui.theme.ChispaSpark
import kotlin.math.roundToInt

/**
 * Floating, movable, edge-resizable, pinnable, minimizable, and hidable "Chave das letras"
 * legend card rendered above the scrollable reader stage so it stays fixed in place while scrolling.
 */
@Composable
fun ChromocodeLegendOverlay(
    mode: ReaderChromocodeMode,
    palette: ReaderPalette,
    containerWidth: Dp,
    containerHeight: Dp,
    pinned: Boolean,
    minimized: Boolean,
    savedWidthDp: Float,
    savedOffsetXFraction: Float,
    savedOffsetYFraction: Float,
    onSetPinned: (Boolean) -> Unit,
    onSetMinimized: (Boolean) -> Unit,
    onDockInsidePage: () -> Unit,
    onGeometryCommit: (widthDp: Float, offsetXFraction: Float, offsetYFraction: Float) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val marginDp = 8.dp
    val maxAllowedWidthDp = (containerWidth - marginDp * 2)
        .value
        .coerceIn(ReaderPreferences.MIN_LEGEND_WIDTH_DP, ReaderPreferences.MAX_LEGEND_WIDTH_DP)
    val minAllowedWidthDp = ReaderPreferences.MIN_LEGEND_WIDTH_DP.coerceAtMost(maxAllowedWidthDp)

    var adjustMode by remember { mutableStateOf(false) }
    var currentWidthDp by remember {
        mutableFloatStateOf(savedWidthDp.coerceIn(minAllowedWidthDp, maxAllowedWidthDp))
    }
    var cardHeightPx by remember { mutableIntStateOf(with(density) { 260.dp.roundToPx() }) }
    var cardWidthPx by remember { mutableIntStateOf(with(density) { currentWidthDp.dp.roundToPx() }) }

    val containerWidthPx = with(density) { containerWidth.toPx() }.coerceAtLeast(1f)
    val containerHeightPx = with(density) { containerHeight.toPx() }.coerceAtLeast(1f)
    val marginPx = with(density) { marginDp.toPx() }

    val maxX = (containerWidthPx - cardWidthPx - marginPx).coerceAtLeast(marginPx)
    val maxY = (containerHeightPx - cardHeightPx - marginPx).coerceAtLeast(marginPx)

    var offsetX by remember {
        mutableFloatStateOf((savedOffsetXFraction.coerceIn(0f, 1f) * maxX).coerceIn(marginPx, maxX))
    }
    var offsetY by remember {
        mutableFloatStateOf((savedOffsetYFraction.coerceIn(0f, 1f) * maxY).coerceIn(marginPx, maxY))
    }

    // Keep local geometry synced when persisted values arrive asynchronously on launch.
    LaunchedEffect(savedWidthDp, minAllowedWidthDp, maxAllowedWidthDp) {
        if (!adjustMode) {
            currentWidthDp = savedWidthDp.coerceIn(minAllowedWidthDp, maxAllowedWidthDp)
        }
    }

    val clampedX = offsetX.coerceIn(marginPx, maxX)
    val clampedY = offsetY.coerceIn(marginPx, maxY)

    val latestMinX by rememberUpdatedState(marginPx)
    val latestMaxX by rememberUpdatedState(maxX)
    val latestMinY by rememberUpdatedState(marginPx)
    val latestMaxY by rememberUpdatedState(maxY)
    val latestMinW by rememberUpdatedState(minAllowedWidthDp)
    val latestMaxW by rememberUpdatedState(maxAllowedWidthDp)
    val latestDensity by rememberUpdatedState(density)
    val latestCommit by rememberUpdatedState(onGeometryCommit)

    val commitGeometry: () -> Unit = {
        val xFrac = if (latestMaxX > latestMinX) {
            ((offsetX - latestMinX) / (latestMaxX - latestMinX)).coerceIn(0f, 1f)
        } else {
            0f
        }
        val yFrac = if (latestMaxY > latestMinY) {
            ((offsetY - latestMinY) / (latestMaxY - latestMinY)).coerceIn(0f, 1f)
        } else {
            0f
        }
        latestCommit(currentWidthDp.coerceIn(latestMinW, latestMaxW), xFrac, yFrac)
    }

    val canDragMove = adjustMode || !pinned
    val latestCanDragMove by rememberUpdatedState(canDragMove)
    val latestCommitGeometry by rememberUpdatedState(commitGeometry)

    val cardBg = if (palette.isDark) Color(0xFF0E0E10).copy(alpha = 0.96f) else palette.pageBg.copy(alpha = 0.97f)
    val cardBorder = if (adjustMode) {
        ChispaSpark
    } else if (palette.isDark) {
        Color(0xFF3A3D45)
    } else {
        palette.border
    }
    val legendScale = (currentWidthDp / ReaderPreferences.DEFAULT_LEGEND_WIDTH_DP).coerceIn(0.75f, 1.45f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        shadowElevation = if (adjustMode) 10.dp else 6.dp,
        border = BorderStroke(if (adjustMode) 2.dp else 1.dp, cardBorder),
        modifier = modifier
            .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
            .then(
                if (minimized) {
                    Modifier
                } else {
                    Modifier.width(currentWidthDp.dp)
                },
            )
            .onSizeChanged { size ->
                cardWidthPx = size.width
                cardHeightPx = size.height
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        if (latestCanDragMove) latestCommitGeometry()
                    },
                    onDragCancel = {
                        if (latestCanDragMove) latestCommitGeometry()
                    },
                    onDrag = { change, dragAmount ->
                        if (latestCanDragMove) {
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(latestMinX, latestMaxX)
                            offsetY = (offsetY + dragAmount.y).coerceIn(latestMinY, latestMaxY)
                        }
                    },
                )
            }
            .testTag("chromocode_legend_overlay"),
    ) {
        Box {
            Column(
                modifier = Modifier
                    .padding(horizontal = if (minimized) 6.dp else 8.dp, vertical = 2.dp),
            ) {
                // Header / control strip: compact, accessible, and supports moving, adjust mode, pin, minimize, and hide.
                Row(
                    modifier = if (minimized) Modifier else Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (minimized) {
                        Text(
                            text = "Chave",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = palette.ink,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp, end = 2.dp),
                        )
                    } else {
                        IconButton(
                            onClick = { adjustMode = !adjustMode },
                            modifier = Modifier.testTag("chromocode_legend_adjust_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenWith,
                                contentDescription = if (adjustMode) {
                                    "Desativar modo de ajuste da legenda"
                                } else {
                                    "Ativar modo de ajuste para mover e redimensionar a legenda"
                                },
                                tint = if (adjustMode) ChispaSpark else palette.muted,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                val nextPinned = !pinned
                                onSetPinned(nextPinned)
                                if (nextPinned) {
                                    adjustMode = false
                                    commitGeometry()
                                }
                            },
                            modifier = Modifier.testTag("chromocode_legend_pin_toggle"),
                        ) {
                            Icon(
                                imageVector = if (pinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (pinned) {
                                    "Desafixar legenda"
                                } else {
                                    "Fixar legenda na tela"
                                },
                                tint = if (pinned) ChispaSpark else palette.muted,
                                modifier = Modifier
                                    .size(19.dp)
                                    .rotate(if (pinned) 0f else 35f),
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                adjustMode = false
                                onDockInsidePage()
                            },
                            modifier = Modifier.testTag("chromocode_legend_dock_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerticalAlignTop,
                                contentDescription = "Encaixar chave de cores no topo da página",
                                tint = palette.ink,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                val nextMin = !minimized
                                if (nextMin) adjustMode = false
                                onSetMinimized(nextMin)
                            },
                            modifier = Modifier.testTag("chromocode_legend_minimize_toggle"),
                        ) {
                            Icon(
                                imageVector = if (minimized) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                contentDescription = if (minimized) "Expandir legenda" else "Minimizar legenda",
                                tint = palette.ink,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                adjustMode = false
                                onHide()
                            },
                            modifier = Modifier.testTag("chromocode_legend_hide_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Ocultar legenda",
                                tint = palette.muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !minimized,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .padding(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Chave das letras",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = palette.ink,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (12.5f * legendScale).coerceIn(11f, 16f).sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (adjustMode) {
                                Text(
                                    text = "Ajustando",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = ChispaSpark,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    ),
                                )
                            } else if (pinned) {
                                Text(
                                    text = "Fixada",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = palette.muted,
                                        fontSize = 10.sp,
                                    ),
                                )
                            }
                        }
                        ChromocodeLegendCard(
                            mode = mode,
                            palette = palette,
                            showContainerChrome = false,
                            responsiveTiles = true,
                            legendScale = legendScale,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Visible resize handles when adjust mode is ON and card is expanded.
            if (adjustMode && !minimized) {
                // Right border handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(width = 20.dp, height = 56.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { latestCommitGeometry() },
                                onDragCancel = { latestCommitGeometry() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val deltaDp = with(latestDensity) { dragAmount.x.toDp().value }
                                    currentWidthDp = (currentWidthDp + deltaDp).coerceIn(latestMinW, latestMaxW)
                                },
                            )
                        }
                        .testTag("chromocode_legend_resize_edge_right"),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .size(width = 4.dp, height = 28.dp)
                            .background(ChispaSpark.copy(alpha = 0.85f), CircleShape),
                    )
                }

                // Bottom border handle
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(width = 56.dp, height = 18.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { latestCommitGeometry() },
                                onDragCancel = { latestCommitGeometry() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val deltaDp = with(latestDensity) { dragAmount.y.toDp().value }
                                    currentWidthDp = (currentWidthDp + deltaDp).coerceIn(latestMinW, latestMaxW)
                                },
                            )
                        }
                        .testTag("chromocode_legend_resize_edge_bottom"),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 2.dp)
                            .size(width = 28.dp, height = 4.dp)
                            .background(ChispaSpark.copy(alpha = 0.85f), CircleShape),
                    )
                }

                // Bottom-right corner resize grip
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(30.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { latestCommitGeometry() },
                                onDragCancel = { latestCommitGeometry() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val deltaPx = (dragAmount.x + dragAmount.y) * 0.65f
                                    val deltaDp = with(latestDensity) { deltaPx.toDp().value }
                                    currentWidthDp = (currentWidthDp + deltaDp).coerceIn(latestMinW, latestMaxW)
                                },
                            )
                        }
                        .testTag("chromocode_legend_resize_corner"),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    Canvas(
                        modifier = Modifier
                            .padding(4.dp)
                            .size(14.dp),
                    ) {
                        drawLine(
                            color = ChispaSpark,
                            start = Offset(size.width * 0.3f, size.height),
                            end = Offset(size.width, size.height * 0.3f),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = ChispaSpark,
                            start = Offset(size.width * 0.65f, size.height),
                            end = Offset(size.width, size.height * 0.65f),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact docked "Chave das letras" bar embedded directly inside the reading page card
 * (fixed above the page header in both Vertical and Paged modes so it stays visible while scrolling).
 */
@Composable
fun ChromocodeLegendDockedBar(
    mode: ReaderChromocodeMode,
    palette: ReaderPalette,
    minimized: Boolean,
    onSetMinimized: (Boolean) -> Unit,
    onUndockToFloating: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardBg = if (palette.isDark) Color(0xFF0E0E10) else palette.stageBg
    val cardBorder = if (palette.isDark) Color(0xFF343740) else palette.border

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("chromocode_legend_docked_bar"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "Chave das letras",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = palette.ink,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Encaixada",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = palette.muted,
                            fontSize = 10.sp,
                        ),
                        maxLines = 1,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onUndockToFloating,
                        modifier = Modifier.testTag("chromocode_legend_undock_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = "Soltar chave de cores flutuante",
                            tint = ChispaSpark,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { onSetMinimized(!minimized) },
                        modifier = Modifier.testTag("chromocode_legend_docked_minimize_toggle"),
                    ) {
                        Icon(
                            imageVector = if (minimized) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                            contentDescription = if (minimized) "Expandir legenda" else "Minimizar legenda",
                            tint = palette.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onHide,
                        modifier = Modifier.testTag("chromocode_legend_docked_hide_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Ocultar legenda",
                            tint = palette.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !minimized,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    ChromocodeLegendCard(
                        mode = mode,
                        palette = palette,
                        showContainerChrome = false,
                        responsiveTiles = true,
                        legendScale = 0.88f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

