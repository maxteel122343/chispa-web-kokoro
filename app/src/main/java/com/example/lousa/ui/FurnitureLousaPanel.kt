package com.example.lousa.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lousa.data.FurnitureLousaStore
import com.example.lousa.data.FurnitureTapOutcome
import com.example.lousa.model.AUTO_RECOVER_FADE_MS
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.WORLD_BOARD_SCALE
import com.example.lousa.model.formatLousaDuration
import kotlinx.coroutines.delay
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private val BoardBg = Color(0xFF0A111D)
private val MeshBlack = Color(0xFF04060A)
private val TealAccent = Color(0xFF14B8A6)
private val MintAccent = Color(0xFF34D399)
private val CoralAccent = Color(0xFFF87171)
private val AmberAccent = Color(0xFFF59E0B)
private val SlateBorder = Color(0xFF1E2E45)

private enum class BoardGestureMode {
    UNDECIDED,
    SCRUB,
    PAN,
    MOVE_FURNITURE,
}

/**
 * Lousa 2D (4x área visível, multi-lousas, SEM desenho livre):
 * - Área limpa NÃO se apaga sozinha por padrão (configurável no ícone Config da lousa).
 * - Gestos distintos: movimentos curtos de esfregar (scrub) limpam a malha;
 *   arraste longo contínuo (pan) ou 2 dedos deslocam a câmera pela lousa 4x.
 * - Apenas móveis marcados como concluídos (V) permanecem visíveis mesmo se a malha fechar.
 * - Botão "Finalizar Lousa" / "Reabrir", navegação Anterior / Próxima / Nova lousa
 *   com tarefas pendentes aleatórias.
 */
@Composable
fun FurnitureLousaPanel(
    store: FurnitureLousaStore,
    onAiGuidanceSpeak: ((String) -> Unit)? = null,
    isFullscreen: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val state by store.state.collectAsStateWithLifecycle()
    val coherence by store.coherence.collectAsStateWithLifecycle()
    val banner by store.statusBanner.collectAsStateWithLifecycle()

    val board = state.activeBoard
    val items = board?.items.orEmpty()
    val settings = state.settings
    val boardBgColor = remember(settings.boardBackgroundColorArgb) { Color(settings.boardBackgroundColorArgb) }
    val meshColor = remember(settings.meshColorArgb) { Color(settings.meshColorArgb) }
    val isLightBoard = remember(boardBgColor) {
        (0.299f * boardBgColor.red + 0.587f * boardBgColor.green + 0.114f * boardBgColor.blue) > 0.55f
    }
    val isLightMesh = remember(meshColor) {
        (0.299f * meshColor.red + 0.587f * meshColor.green + 0.114f * meshColor.blue) > 0.55f
    }
    val visibleIndices = remember(state) { store.visibleBoardIndices(state) }
    val visibleCount = visibleIndices.size.coerceAtLeast(1)
    val boardCount = state.boards.size.coerceAtLeast(1)
    val boardIndex = state.currentBoardIndex.coerceIn(0, boardCount - 1)
    val visiblePos = visibleIndices.indexOf(boardIndex).coerceAtLeast(0)
    val isLastVisible = visiblePos >= visibleCount - 1
    val isDailyActive = state.dailyMode.enabled

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedTaskId by remember(board?.boardId) { mutableStateOf<String?>(null) }
    var taskConfigId by remember(board?.boardId) { mutableStateOf<String?>(null) }
    var showBoardConfig by remember { mutableStateOf(false) }
    var showDeleteBoardConfirm by remember(board?.boardId) { mutableStateOf(false) }

    var activeScrubScreenPos by remember { mutableStateOf<Offset?>(null) }
    var isPanningActive by remember { mutableStateOf(false) }

    // Atualiza cronômetros e (somente se ativado) fecha gradualmente trechos expirados da malha
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMs = now
            store.tickAutoRecover(now)
            delay(1000L)
        }
    }

    LaunchedEffect(banner) {
        if (banner != null) {
            delay(2400L)
            store.clearBanner()
        }
    }

    val selectedTask = remember(items, selectedTaskId) {
        items.firstOrNull { it.taskId == selectedTaskId }
    }
    val taskConfigTarget = remember(items, taskConfigId) {
        items.firstOrNull { it.taskId == taskConfigId }
    }
    val guidanceTask = remember(items, board?.activeGuidanceTaskId) {
        items.firstOrNull { it.taskId == board?.activeGuidanceTaskId }
    }

    val latestItems by rememberUpdatedState(items)
    val latestPanX by rememberUpdatedState(board?.panX ?: 0.25f)
    val latestPanY by rememberUpdatedState(board?.panY ?: 0.25f)
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isFullscreen) 2.dp else 6.dp, vertical = if (isFullscreen) 2.dp else 5.dp),
            verticalArrangement = Arrangement.spacedBy(if (isFullscreen) 4.dp else 5.dp),
        ) {
            // Barra superior compacta: navegação entre lousas + Finalizar/Reabrir + Config da lousa
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0F1929),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // Anterior
                    CompactToolbarIcon(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Lousa anterior",
                        tint = if (visiblePos > 0) Color.White else Color(0xFF475569),
                        enabled = visiblePos > 0,
                        onClick = { store.goToPreviousBoard() },
                        testTag = "lousa_prev_board",
                    )

                    // Indicador compacto da lousa atual
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    board?.isCompleted == true -> Color(0xFF064E3B)
                                    board?.isDailyBoard == true -> Color(0xFF1E2A44)
                                    else -> Color(0xFF162338)
                                },
                            )
                            .border(
                                1.dp,
                                when {
                                    board?.isCompleted == true -> MintAccent.copy(alpha = 0.65f)
                                    board?.isDailyBoard == true -> TealAccent.copy(alpha = 0.7f)
                                    else -> SlateBorder
                                },
                                RoundedCornerShape(8.dp),
                            )
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (board?.isCompleted == true) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Lousa concluída",
                                    tint = MintAccent,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            if (board?.isDailyBoard == true || isDailyActive) {
                                Text(
                                    text = "DIÁRIO",
                                    color = TealAccent,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            Text(
                                text = "${visiblePos + 1}/$visibleCount",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${((board?.clearedRatio ?: 0f) * 100f).roundToInt()}%",
                                color = MintAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    // Próxima (ou cria nova se for a última; no Modo Diário atualiza lousa do dia)
                    CompactToolbarIcon(
                        icon = if (isLastVisible) {
                            if (isDailyActive) Icons.Default.Refresh else Icons.Default.Add
                        } else {
                            Icons.AutoMirrored.Filled.KeyboardArrowRight
                        },
                        contentDescription = when {
                            isLastVisible && isDailyActive -> "Atualizar lousa diária"
                            isLastVisible -> "Criar nova lousa"
                            else -> "Próxima lousa"
                        },
                        tint = TealAccent,
                        enabled = true,
                        onClick = { store.goToNextBoard() },
                        testTag = "lousa_next_board",
                    )

                    // Botão compacto Finalizar / Reabrir Lousa
                    val isDone = board?.isCompleted == true
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isDone) AmberAccent.copy(alpha = 0.16f) else MintAccent.copy(alpha = 0.16f))
                            .border(
                                1.dp,
                                if (isDone) AmberAccent.copy(alpha = 0.55f) else MintAccent.copy(alpha = 0.55f),
                                RoundedCornerShape(8.dp),
                            )
                            .clickable {
                                if (isDone) store.reopenCurrentBoard() else store.finishCurrentBoard()
                            }
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                            .testTag("lousa_finish_or_reopen"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = if (isDone) Icons.Default.Refresh else Icons.Default.DoneAll,
                                contentDescription = if (isDone) "Reabrir lousa" else "Finalizar lousa",
                                tint = if (isDone) AmberAccent else MintAccent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (isDone) "Reabrir" else "Finalizar",
                                color = if (isDone) AmberAccent else MintAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }

                    // Ícone Tela inteira (diretamente ao lado do botão Finalizar / Reabrir)
                    if (onToggleFullscreen != null) {
                        CompactToolbarIcon(
                            icon = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = if (isFullscreen) "Sair da tela inteira" else "Lousa em tela inteira",
                            tint = if (isFullscreen) AmberAccent else Color(0xFF38BDF8),
                            enabled = true,
                            onClick = onToggleFullscreen,
                            testTag = "lousa_fullscreen_button",
                        )
                    }

                    // Ícone Config da Lousa (tamanho borracha + auto-fechar malha + cores)
                    CompactToolbarIcon(
                        icon = Icons.Default.Tune,
                        contentDescription = "Configurações da lousa",
                        tint = if (settings.autoRecoverEnabled) AmberAccent else Color(0xFF38BDF8),
                        enabled = true,
                        onClick = { showBoardConfig = true },
                        testTag = "lousa_board_config_button",
                    )

                    // Ações rápidas compactas (revelar / cobrir)
                    CompactToolbarIcon(
                        icon = Icons.Default.Visibility,
                        contentDescription = "Revelar toda a lousa",
                        tint = TealAccent,
                        enabled = true,
                        onClick = { store.revealAllCurrentBoard() },
                        testTag = "lousa_reveal_all_button",
                    )
                    CompactToolbarIcon(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Cobrir malha novamente",
                        tint = Color(0xFF94A3B8),
                        enabled = true,
                        onClick = {
                            selectedTaskId = null
                            store.resetCurrentMesh()
                        },
                        testTag = "lousa_reset_mesh_button",
                    )
                    CompactToolbarIcon(
                        icon = Icons.Default.DeleteOutline,
                        contentDescription = "Excluir lousa atual",
                        tint = if (boardCount > 1) Color(0xFFF87171) else Color(0xFF475569),
                        enabled = boardCount > 1,
                        onClick = { showDeleteBoardConfirm = true },
                        testTag = "lousa_delete_board_button",
                    )
                }
            }

            // Aviso discreto de ação
            AnimatedVisibility(visible = banner != null, enter = fadeIn(), exit = fadeOut()) {
                banner?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0E3A38))
                            .border(1.dp, TealAccent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = msg,
                            color = Color(0xFFCCFBF1),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Área visível (viewport) da lousa 4x maior (2x largura x 2x altura)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(if (isFullscreen) 10.dp else 14.dp))
                    .border(1.dp, if (board?.isCompleted == true) MintAccent.copy(alpha = 0.45f) else SlateBorder, RoundedCornerShape(if (isFullscreen) 10.dp else 14.dp))
                    .background(boardBgColor),
            ) {
                val viewW = constraints.maxWidth.coerceAtLeast(1).toFloat()
                val viewH = constraints.maxHeight.coerceAtLeast(1).toFloat()
                val worldW = viewW * WORLD_BOARD_SCALE
                val worldH = viewH * WORLD_BOARD_SCALE
                val panX = (board?.panX ?: 0.25f).coerceIn(0f, 0.5f)
                val panY = (board?.panY ?: 0.25f).coerceIn(0f, 0.5f)
                val camX = panX * worldW
                val camY = panY * worldH

                // Camada 1: Planta baixa 4x + zonas coerentes destacadas + linhas guia
                val gridLineColor = if (isLightBoard) Color(0x180F172A) else Color(0x1A2A4365)
                val outerBorderColor = if (isLightBoard) Color(0x660284C7) else Color(0x6638BDF8)
                val quadrantColor = if (isLightBoard) Color(0x280284C7) else Color(0x2238BDF8)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gridStep = 44f
                    val startX = -(camX % gridStep)
                    var gx = startX
                    while (gx < size.width) {
                        drawLine(gridLineColor, Offset(gx, 0f), Offset(gx, size.height), 1f)
                        gx += gridStep
                    }
                    val startY = -(camY % gridStep)
                    var gy = startY
                    while (gy < size.height) {
                        drawLine(gridLineColor, Offset(0f, gy), Offset(size.width, gy), 1f)
                        gy += gridStep
                    }

                    // Moldura externa real da planta 4x
                    drawRoundRect(
                        color = outerBorderColor,
                        topLeft = Offset(10f - camX, 10f - camY),
                        size = Size(worldW - 20f, worldH - 20f),
                        cornerRadius = CornerRadius(28f, 28f),
                        style = Stroke(width = 4f),
                    )

                    // Divisórias sutis dos 4 quadrantes
                    drawLine(
                        color = quadrantColor,
                        start = Offset(worldW / 2f - camX, 12f - camY),
                        end = Offset(worldW / 2f - camX, worldH - 12f - camY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f)),
                    )
                    drawLine(
                        color = quadrantColor,
                        start = Offset(12f - camX, worldH / 2f - camY),
                        end = Offset(worldW - 12f - camX, worldH / 2f - camY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f)),
                    )

                    // Zonas coerentes destacadas
                    coherence.zones.forEach { zone ->
                        val cx = zone.centerX * worldW - camX
                        val cy = zone.centerY * worldH - camY
                        val rx = zone.radiusX * worldW
                        val ry = zone.radiusY * worldH
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    MintAccent.copy(alpha = 0.28f),
                                    TealAccent.copy(alpha = 0.12f),
                                    Color.Transparent,
                                ),
                                center = Offset(cx, cy),
                                radius = maxOf(rx, ry),
                            ),
                            topLeft = Offset(cx - rx, cy - ry),
                            size = Size(rx * 2f, ry * 2f),
                        )
                        drawOval(
                            color = MintAccent.copy(alpha = 0.58f),
                            topLeft = Offset(cx - rx, cy - ry),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(
                                width = 2.2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                            ),
                        )
                    }

                    // Linhas de coerência
                    val itemMap = items.associateBy { it.taskId }
                    coherence.links.forEach { link ->
                        val a = itemMap[link.fromBoardTaskId] ?: return@forEach
                        val b = itemMap[link.toBoardTaskId] ?: return@forEach
                        if (!a.isRevealed || !b.isRevealed) return@forEach
                        drawLine(
                            color = if (link.isSatisfied) MintAccent.copy(alpha = 0.85f) else AmberAccent.copy(alpha = 0.30f),
                            start = Offset(a.posX * worldW - camX, a.posY * worldH - camY),
                            end = Offset(b.posX * worldW - camX, b.posY * worldH - camY),
                            strokeWidth = if (link.isSatisfied) 3f else 1.5f,
                            pathEffect = if (link.isSatisfied) null else PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                        )
                    }
                }

                // Camada 2: Móveis-tarefa dentro do espaço 4x
                items.forEach { item ->
                    val pieceWpx = with(density) { item.furnitureType.widthDp.dp.toPx() }
                    val pieceHpx = with(density) { (item.furnitureType.heightDp + 20f).dp.toPx() }
                    val screenX = item.posX * worldW - camX - pieceWpx / 2f
                    val screenY = item.posY * worldH - camY - pieceHpx / 2f
                    if (screenX + pieceWpx < -20f || screenX > viewW + 20f || screenY + pieceHpx < -20f || screenY > viewH + 20f) {
                        return@forEach
                    }
                    FurnitureTaskPiece(
                        item = item,
                        isCoherent = item.taskId in coherence.coherentTaskIds,
                        isSelected = selectedTaskId == item.taskId,
                        nowMs = nowMs,
                        modifier = Modifier.offset { IntOffset(screenX.roundToInt(), screenY.roundToInt()) },
                    )
                }

                // Camada 3: Malha opaca apagável (móveis CONCLUÍDOS sempre furam a malha para ficarem visíveis!)
                val meshWeaveColor = if (isLightMesh) Color(0x180F172A) else Color(0x18FFFFFF)
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
                ) {
                    drawRect(color = meshColor)

                    // Textura sutil da malha trançada ancorada ao mundo 4x
                    val step = 18f
                    val ox = -(camX % step)
                    var gx = ox
                    while (gx < size.width) {
                        drawLine(meshWeaveColor, Offset(gx, 0f), Offset(gx, size.height), 1f)
                        gx += step
                    }
                    val oy = -(camY % step)
                    var gy = oy
                    while (gy < size.height) {
                        drawLine(meshWeaveColor, Offset(0f, gy), Offset(size.width, gy), 1f)
                        gy += step
                    }

                    // Borrachas limpas (com encolhimento suave quando auto-apagar está ativado)
                    val worldMinSide = minOf(worldW, worldH)
                    board?.erasePoints?.forEach { pt ->
                        val scaleFactor = if (settings.autoRecoverEnabled && pt.erasedAtMs > 0L) {
                            val age = nowMs - pt.erasedAtMs
                            when {
                                age <= settings.autoRecoverDelayMs -> 1f
                                age >= settings.autoRecoverDelayMs + AUTO_RECOVER_FADE_MS -> 0f
                                else -> 1f - ((age - settings.autoRecoverDelayMs).toFloat() / AUTO_RECOVER_FADE_MS.toFloat())
                            }
                        } else {
                            1f
                        }
                        if (scaleFactor <= 0.02f) return@forEach
                        val r = pt.radiusFraction * worldMinSide * scaleFactor
                        drawCircle(
                            color = Color.Black,
                            radius = r,
                            center = Offset(pt.x * worldW - camX, pt.y * worldH - camY),
                            blendMode = BlendMode.Clear,
                        )
                    }

                    // Regra 6: Apenas móveis marcados como CONCLUÍDOS permanecem sempre visíveis mesmo se a malha fechar!
                    items.filter { it.isCompleted }.forEach { doneItem ->
                        val cx = doneItem.posX * worldW - camX
                        val cy = doneItem.posY * worldH - camY
                        val rx = with(density) { (doneItem.furnitureType.widthDp * 0.62f).dp.toPx() }
                        val ry = with(density) { (doneItem.furnitureType.heightDp * 0.72f).dp.toPx() }
                        drawRoundRect(
                            color = Color.Black,
                            topLeft = Offset(cx - rx, cy - ry),
                            size = Size(rx * 2f, ry * 2f),
                            cornerRadius = CornerRadius(18f, 18f),
                            blendMode = BlendMode.Clear,
                        )
                    }
                }

                // Anel indicador da borracha apenas durante movimento de scrub
                activeScrubScreenPos?.let { cursor ->
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = settings.eraserRadiusFraction * 0.65f * minOf(worldW, worldH)
                        drawCircle(
                            color = TealAccent.copy(alpha = 0.20f),
                            radius = r,
                            center = cursor,
                        )
                        drawCircle(
                            color = TealAccent.copy(alpha = 0.85f),
                            radius = r,
                            center = cursor,
                            style = Stroke(width = 2f),
                        )
                    }
                }

                // Camada 4: Gestos distintos — Pan (arraste longo / 2 dedos), Scrub (esfregar curto), Mover móvel, Toque
                val scrubCommitDistPx = with(density) { 46.dp.toPx() }
                val tapSlopPx = with(density) { 10.dp.toPx() }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(viewW, viewH, board?.boardId) {
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                val startPos = firstDown.position
                                val startCamX = latestPanX * worldW
                                val startCamY = latestPanY * worldH

                                val hitOnDown = findWorldHit(
                                    screenPos = startPos,
                                    camX = startCamX,
                                    camY = startCamY,
                                    worldW = worldW,
                                    worldH = worldH,
                                    items = latestItems,
                                    density = density.density,
                                )

                                var mode = if (hitOnDown != null) BoardGestureMode.MOVE_FURNITURE else BoardGestureMode.UNDECIDED
                                var lastPos = startPos
                                var prevStepVec = Offset.Zero
                                var totalPath = 0f
                                var maxDisp = 0f
                                val bufferedPoints = mutableListOf(startPos)

                                if (mode == BoardGestureMode.MOVE_FURNITURE && hitOnDown != null) {
                                    selectedTaskId = hitOnDown.taskId
                                }

                                var gestureActive = true
                                while (gestureActive) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) {
                                        gestureActive = false
                                        break
                                    }

                                    // Dois dedos = sempre Pan imediato pela lousa 4x
                                    if (pressed.size >= 2) {
                                        val p0 = pressed[0]
                                        val p1 = pressed[1]
                                        val currCenter = (p0.position + p1.position) / 2f
                                        val prevCenter = (p0.previousPosition + p1.previousPosition) / 2f
                                        val delta = currCenter - prevCenter
                                        if (delta != Offset.Zero) {
                                            mode = BoardGestureMode.PAN
                                            isPanningActive = true
                                            activeScrubScreenPos = null
                                            store.updatePan(
                                                panX = latestPanX - delta.x / worldW,
                                                panY = latestPanY - delta.y / worldH,
                                            )
                                            pressed.forEach { it.consume() }
                                        }
                                        continue
                                    }

                                    val change = pressed.first()
                                    if (!change.positionChanged()) continue
                                    val currPos = change.position
                                    val stepVec = currPos - lastPos
                                    val stepLen = stepVec.getDistance()
                                    if (stepLen < 1.5f) continue

                                    when (mode) {
                                        BoardGestureMode.MOVE_FURNITURE -> {
                                            val moved = hitOnDown ?: continue
                                            change.consume()
                                            val wnX = (currPos.x + latestPanX * worldW) / worldW
                                            val wnY = (currPos.y + latestPanY * worldH) / worldH
                                            store.moveFurniture(moved.taskId, wnX, wnY)
                                        }

                                        BoardGestureMode.PAN -> {
                                            change.consume()
                                            isPanningActive = true
                                            activeScrubScreenPos = null
                                            store.updatePan(
                                                panX = latestPanX - stepVec.x / worldW,
                                                panY = latestPanY - stepVec.y / worldH,
                                            )
                                        }

                                        BoardGestureMode.SCRUB -> {
                                            change.consume()
                                            activeScrubScreenPos = currPos
                                            val wnX = (currPos.x + latestPanX * worldW) / worldW
                                            val wnY = (currPos.y + latestPanY * worldH) / worldH
                                            store.onEraseMove(wnX, wnY)
                                        }

                                        BoardGestureMode.UNDECIDED -> {
                                            bufferedPoints.add(currPos)
                                            totalPath += stepLen
                                            val netDisp = (currPos - startPos).getDistance()
                                            if (netDisp > maxDisp) maxDisp = netDisp

                                            // Mudança brusca de direção (esfregar vai-e-vem) -> SCRUB imediato!
                                            val hasReversal = prevStepVec.getDistance() >= 6f && stepLen >= 6f && run {
                                                val dot = (prevStepVec.x * stepVec.x + prevStepVec.y * stepVec.y) /
                                                    (prevStepVec.getDistance() * stepLen)
                                                dot < -0.25f
                                            }

                                            if (hasReversal) {
                                                mode = BoardGestureMode.SCRUB
                                                selectedTaskId = null
                                                bufferedPoints.forEach { bp ->
                                                    store.onEraseMove(
                                                        (bp.x + latestPanX * worldW) / worldW,
                                                        (bp.y + latestPanY * worldH) / worldH,
                                                    )
                                                }
                                                activeScrubScreenPos = currPos
                                                change.consume()
                                            } else if (totalPath >= scrubCommitDistPx && (netDisp / totalPath) >= 0.80f) {
                                                // Arraste longo e contínuo -> PAN imediato (não apaga nada!)
                                                mode = BoardGestureMode.PAN
                                                isPanningActive = true
                                                activeScrubScreenPos = null
                                                selectedTaskId = null
                                                val startDelta = currPos - startPos
                                                store.updatePan(
                                                    panX = startCamX / worldW - startDelta.x / worldW,
                                                    panY = startCamY / worldH - startDelta.y / worldH,
                                                )
                                                change.consume()
                                            }
                                        }
                                    }

                                    prevStepVec = stepVec
                                    lastPos = currPos
                                }

                                // Finalização do gesto
                                isPanningActive = false
                                activeScrubScreenPos = null
                                when (mode) {
                                    BoardGestureMode.MOVE_FURNITURE -> {
                                        if (maxDisp <= tapSlopPx && hitOnDown != null) {
                                            when (store.handleFurnitureTap(hitOnDown.taskId)) {
                                                FurnitureTapOutcome.MENU_OPENED,
                                                FurnitureTapOutcome.MENU_AND_TIMER_STARTED,
                                                FurnitureTapOutcome.COMPLETED_BY_DOUBLE_TAP,
                                                -> selectedTaskId = hitOnDown.taskId
                                                FurnitureTapOutcome.IGNORED_HIDDEN -> selectedTaskId = null
                                            }
                                        } else {
                                            store.commitFurnitureMove()
                                        }
                                    }
                                    BoardGestureMode.PAN -> store.commitPan()
                                    BoardGestureMode.SCRUB -> store.onEraseEnd()
                                    BoardGestureMode.UNDECIDED -> {
                                        selectedTaskId = null
                                        // Movimento curto sem virar arraste longo = scrub de borracha!
                                        bufferedPoints.forEach { bp ->
                                            store.onEraseMove(
                                                (bp.x + latestPanX * worldW) / worldW,
                                                (bp.y + latestPanY * worldH) / worldH,
                                            )
                                        }
                                        store.onEraseEnd()
                                    }
                                }
                            }
                        },
                )

                // Minimapa compacto no canto superior direito mostrando posição da câmera na lousa 4x
                BoardMinimap(
                    items = items,
                    panX = panX,
                    panY = panY,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                )

                // Indicador sutil enquanto desloca (pan) pela lousa 4x
                androidx.compose.animation.AnimatedVisibility(
                    visible = isPanningActive,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xD90F172A))
                            .border(1.dp, TealAccent.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(Icons.Default.OpenWith, contentDescription = null, tint = TealAccent, modifier = Modifier.size(12.dp))
                        Text("Movendo lousa", color = Color(0xFFCCFBF1), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Dica inicial quando vazia ou malha ainda inteira
                if (items.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xD90F172A))
                            .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (boardIndex == 0) "Nenhuma tarefa ainda" else "Sem tarefas pendentes",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Crie tarefas ou reabra uma tarefa (X) para preencher novas lousas.",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.5.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else if ((board?.clearedRatio ?: 0f) < 0.02f && items.none { it.isCompleted }) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xCC0F172A))
                            .border(1.dp, TealAccent.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "Esfregue p/ limpar · Arraste longo p/ navegar",
                            color = Color(0xFFCCFBF1),
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                // Menu pequeno com os 6 botões obrigatórios ao clicar em um móvel revelado/concluído
                if (selectedTask != null && (selectedTask.isRevealed || selectedTask.isCompleted)) {
                    CompactFurnitureActionMenu(
                        task = selectedTask,
                        nowMs = nowMs,
                        onDismiss = { selectedTaskId = null },
                        onMarkNotCompleted = { store.markNotCompleted(selectedTask.taskId) },
                        onMarkCompleted = { store.markCompleted(selectedTask.taskId) },
                        onOpenConfig = { taskConfigId = selectedTask.taskId },
                        onStart = {
                            store.startTask(
                                taskId = selectedTask.taskId,
                                onGuidanceReady = onAiGuidanceSpeak,
                            )
                        },
                        onStop = { store.stopTask(selectedTask.taskId) },
                        onReset = { store.resetTask(selectedTask.taskId) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(6.dp),
                    )
                }
            }

            // Card compacto de orientação da IA + checklist de requisitos ao iniciar tarefa
            AnimatedVisibility(visible = guidanceTask != null, enter = fadeIn(), exit = fadeOut()) {
                guidanceTask?.let { task ->
                    AiGuidanceChecklistCard(
                        task = task,
                        nowMs = nowMs,
                        onToggleRequirement = { reqId -> store.toggleRequirement(task.taskId, reqId) },
                        onOpenConfig = { taskConfigId = task.taskId },
                        onDismiss = { store.dismissGuidance() },
                    )
                }
            }
        }

        // Modal de Configuração da Lousa (tamanho da borracha + auto-fechar + tasks padrão + excluir)
        FurnitureLousaBoardConfigOverlay(
            visible = showBoardConfig,
            settings = settings,
            boardCount = boardCount,
            currentBoardTitle = board?.title ?: "Lousa ${boardIndex + 1}",
            onDismiss = { showBoardConfig = false },
            onSaveSettings = { nextSettings -> store.updateBoardSettings(nextSettings) },
            onDeleteCurrentBoard = { store.deleteCurrentBoard() },
        )

        // Confirmação in-box segura para excluir lousa (sem AlertDialog nativo)
        AnimatedVisibility(
            visible = showDeleteBoardConfirm && board != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xC2020617))
                    .clickable { showDeleteBoardConfirm = false }
                    .padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0F1929),
                    border = BorderStroke(1.dp, Color(0xFF7F1D1D)),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = false) {}
                        .testTag("lousa_delete_confirm_modal"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Excluir ${board?.title ?: "lousa"}?",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Esta lousa será removida. Suas tarefas continuam salvas e as pendentes voltam a ficar disponíveis para novas lousas.",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showDeleteBoardConfirm = false },
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text("Cancelar", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    showDeleteBoardConfirm = false
                                    selectedTaskId = null
                                    store.deleteCurrentBoard()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("lousa_delete_confirm_button"),
                            ) {
                                Text("Excluir", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Modal de Configuração do Móvel-Tarefa (toggles, descrição, requisitos, métricas, cronômetro negativo)
        FurnitureTaskConfigOverlay(
            visible = taskConfigTarget != null,
            task = taskConfigTarget,
            nowMs = nowMs,
            onDismiss = { taskConfigId = null },
            onUpdateToggles = { id, timerOnClick, doubleClick ->
                store.updateToggles(id, timerOnClick, doubleClick)
            },
            onSaveDetails = { id, desc, reqs ->
                store.updateTaskDetails(id, desc, reqs)
            },
        )
    }
}

private fun findWorldHit(
    screenPos: Offset,
    camX: Float,
    camY: Float,
    worldW: Float,
    worldH: Float,
    items: List<FurnitureTaskState>,
    density: Float,
): FurnitureTaskState? {
    val worldX = screenPos.x + camX
    val worldY = screenPos.y + camY
    return items.asReversed().firstOrNull { item ->
        if (!item.isRevealed && !item.isCompleted) return@firstOrNull false
        val cx = item.posX * worldW
        val cy = item.posY * worldH
        val halfW = (item.furnitureType.widthDp * density * 0.56f).coerceAtLeast(30f * density)
        val halfH = (item.furnitureType.heightDp * density * 0.62f).coerceAtLeast(28f * density)
        abs(worldX - cx) <= halfW && abs(worldY - cy) <= halfH
    } ?: items.asReversed().firstOrNull { item ->
        (item.isRevealed || item.isCompleted) &&
            hypot(worldX - item.posX * worldW, worldY - item.posY * worldH) <= 34f * density
    }
}

@Composable
private fun BoardMinimap(
    items: List<FurnitureTaskState>,
    panX: Float,
    panY: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xB809101C))
            .border(1.dp, Color(0x6638BDF8), RoundedCornerShape(6.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Viewport visível atual (metade x metade = 1/4 da área total 4x)
            drawRect(
                color = TealAccent.copy(alpha = 0.22f),
                topLeft = Offset(panX * size.width, panY * size.height),
                size = Size(size.width * 0.5f, size.height * 0.5f),
            )
            drawRect(
                color = TealAccent.copy(alpha = 0.85f),
                topLeft = Offset(panX * size.width, panY * size.height),
                size = Size(size.width * 0.5f, size.height * 0.5f),
                style = Stroke(width = 1.4f),
            )
            // Pontos dos móveis (verde = concluído, âmbar = revelado, cinza = oculto)
            items.forEach { item ->
                val color = when {
                    item.isCompleted -> MintAccent
                    item.isRevealed -> AmberAccent
                    else -> Color(0xFF475569)
                }
                drawCircle(
                    color = color,
                    radius = if (item.isCompleted || item.isRevealed) 2.5f else 1.8f,
                    center = Offset(item.posX * size.width, item.posY * size.height),
                )
            }
        }
    }
}

@Composable
private fun CompactToolbarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(30.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun CompactFurnitureActionMenu(
    task: FurnitureTaskState,
    nowMs: Long,
    onDismiss: () -> Unit,
    onMarkNotCompleted: () -> Unit,
    onMarkCompleted: () -> Unit,
    onOpenConfig: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xF50F172A),
        border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.6f)),
        shadowElevation = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("furniture_action_menu"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = task.title,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (task.isTimerRunning) {
                        formatLousaDuration(task.currentElapsedMs(nowMs))
                    } else if (task.isCompleted) {
                        "Feita · ${task.completionCount}×"
                    } else {
                        "${task.completionCount}×"
                    },
                    color = if (task.isTimerRunning || task.isCompleted) MintAccent else AmberAccent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar menu", tint = Color(0xFF94A3B8), modifier = Modifier.size(13.dp))
                }
            }

            // Os 6 botões obrigatórios em formato compacto com ícones menores
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CompactMenuPill(
                    icon = Icons.Default.Close,
                    label = "X",
                    tint = CoralAccent,
                    onClick = onMarkNotCompleted,
                    testTag = "menu_mark_not_completed",
                )
                CompactMenuPill(
                    icon = Icons.Default.Check,
                    label = "V",
                    tint = MintAccent,
                    onClick = onMarkCompleted,
                    testTag = "menu_mark_completed",
                )
                CompactMenuPill(
                    icon = Icons.Default.Settings,
                    label = "Config",
                    tint = Color(0xFF38BDF8),
                    onClick = onOpenConfig,
                    testTag = "menu_open_config",
                )
                CompactMenuPill(
                    icon = Icons.Default.PlayArrow,
                    label = "Iniciar",
                    tint = TealAccent,
                    onClick = onStart,
                    testTag = "menu_start_task",
                )
                CompactMenuPill(
                    icon = Icons.Default.Stop,
                    label = "Parar",
                    tint = AmberAccent,
                    onClick = onStop,
                    testTag = "menu_stop_task",
                )
                CompactMenuPill(
                    icon = Icons.Default.RestartAlt,
                    label = "Reiniciar",
                    tint = Color(0xFFCBD5E1),
                    onClick = onReset,
                    testTag = "menu_reset_task",
                )
            }
        }
    }
}

@Composable
private fun CompactMenuPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag(testTag),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(13.dp))
        Text(text = label, color = tint, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun AiGuidanceChecklistCard(
    task: FurnitureTaskState,
    nowMs: Long,
    onToggleRequirement: (String) -> Unit,
    onOpenConfig: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0E1D2F),
        border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_guidance_card"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = TealAccent, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Guia IA · ${task.title}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (task.isTimerRunning) {
                    Text(
                        text = formatLousaDuration(task.currentElapsedMs(nowMs)),
                        color = MintAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar guia", tint = Color(0xFF94A3B8), modifier = Modifier.size(14.dp))
                }
            }

            if (task.aiGuidanceLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), color = TealAccent, strokeWidth = 1.8.dp)
                    Text("A IA está preparando os requisitos...", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                }
            } else if (!task.aiGuidanceText.isNullOrBlank()) {
                Text(
                    text = task.aiGuidanceText,
                    color = Color(0xFFCCFBF1),
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                )
            }

            if (task.requirements.isNotEmpty()) {
                task.requirements.forEach { req ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleRequirement(req.id) }
                            .padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = req.isChecked,
                            onCheckedChange = { onToggleRequirement(req.id) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = MintAccent,
                                uncheckedColor = Color(0xFF64748B),
                            ),
                        )
                        Text(
                            text = req.text,
                            color = if (req.isChecked) Color(0xFF94A3B8) else Color.White,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else if (!task.aiGuidanceLoading) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onOpenConfig)
                        .padding(vertical = 2.dp),
                ) {
                    Text(
                        text = "Toque aqui para cadastrar requisitos em Config.",
                        color = TealAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
