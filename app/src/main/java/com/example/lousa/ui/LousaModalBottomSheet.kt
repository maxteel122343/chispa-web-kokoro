package com.example.lousa.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lousa.model.CoherenceStrictness
import com.example.lousa.model.LousaModalUiState
import kotlin.math.abs
import kotlin.math.roundToInt

private val LousaSheetBg = Color(0xFF0F1722)
private val LousaFloorBg = Color(0xFF101824)
private val LousaOpaqueMesh = Color(0xFF05070A) // 100% opaco: impede ver antes de revelar
private val LousaMeshLine = Color(0xFF141C28)
private val LousaTealAccent = Color(0xFF14B8A6)
private val LousaPetroleum = Color(0xFF0E7490)
private val LousaMint = Color(0xFF34D399)
private val LousaAmber = Color(0xFFF59E0B)

/**
 * Modal Bottom Sheet ocupando aproximadamente metade da tela com a Lousa espacial de móveis.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LousaModalBottomSheet(
    state: LousaModalUiState,
    onDismiss: () -> Unit,
    onEraseMove: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    onMoveFurniture: (String, Float, Float) -> Unit,
    onMoveFurnitureEnd: (String) -> Unit,
    onSelectFurniture: (String?) -> Unit,
    onCreateQuickTask: (String) -> Unit,
    onToggleSettings: () -> Unit,
    onChangeFurnitureCount: (Int) -> Unit,
    onApplyFurnitureCount: () -> Unit,
    onChangeStrictness: (CoherenceStrictness) -> Unit,
    onChangeMinArea: (Float) -> Unit,
    onRefreshBoard: () -> Unit,
    onDismissBanner: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LousaSheetBg,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF334155)),
            )
        },
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        LousaInteractiveSheetContent(
            state = state,
            onClose = onDismiss,
            onEraseMove = onEraseMove,
            onEraseEnd = onEraseEnd,
            onMoveFurniture = onMoveFurniture,
            onMoveFurnitureEnd = onMoveFurnitureEnd,
            onSelectFurniture = onSelectFurniture,
            onCreateQuickTask = onCreateQuickTask,
            onToggleSettings = onToggleSettings,
            onChangeFurnitureCount = onChangeFurnitureCount,
            onApplyFurnitureCount = onApplyFurnitureCount,
            onChangeStrictness = onChangeStrictness,
            onChangeMinArea = onChangeMinArea,
            onRefreshBoard = onRefreshBoard,
            onDismissBanner = onDismissBanner,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.60f),
        )
    }
}

/**
 * Conteúdo reutilizável da Lousa espacial (usado no ModalBottomSheet e no Overlay flutuante).
 */
@Composable
fun LousaInteractiveSheetContent(
    state: LousaModalUiState,
    onClose: () -> Unit,
    onEraseMove: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    onMoveFurniture: (String, Float, Float) -> Unit,
    onMoveFurnitureEnd: (String) -> Unit,
    onSelectFurniture: (String?) -> Unit,
    onCreateQuickTask: (String) -> Unit,
    onToggleSettings: () -> Unit,
    onChangeFurnitureCount: (Int) -> Unit,
    onApplyFurnitureCount: () -> Unit,
    onChangeStrictness: (CoherenceStrictness) -> Unit,
    onChangeMinArea: (Float) -> Unit,
    onRefreshBoard: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddTask by remember { mutableStateOf(false) }
    var newTaskDraft by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .background(LousaSheetBg)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Cabeçalho
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lousa Espacial",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${state.completedCount}/${state.totalItems} organizados · ${state.clearedAreaPercent}% limpa · ${state.progress.totalXp} XP",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showAddTask = !showAddTask },
                    modifier = Modifier.testTag("lousa_quick_add_toggle"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Nova tarefa", tint = LousaTealAccent)
                }
                IconButton(
                    onClick = onToggleSettings,
                    modifier = Modifier.testTag("lousa_settings_toggle"),
                ) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = "Configurar nível da lousa",
                        tint = if (state.showSettingsPanel) LousaTealAccent else Color(0xFFCBD5E1),
                    )
                }
                IconButton(
                    onClick = onRefreshBoard,
                    modifier = Modifier.testTag("lousa_refresh_button"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Recarregar lousa", tint = Color(0xFFCBD5E1))
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("lousa_close_button"),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar lousa", tint = Color(0xFFCBD5E1))
                }
            }
        }

        // Painel expansível: Configuração de nível
        AnimatedVisibility(
            visible = state.showSettingsPanel,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            LousaLevelSettingsPanel(
                state = state,
                onChangeFurnitureCount = onChangeFurnitureCount,
                onApplyFurnitureCount = onApplyFurnitureCount,
                onChangeStrictness = onChangeStrictness,
                onChangeMinArea = onChangeMinArea,
            )
        }

        // Criação rápida de tarefa
        AnimatedVisibility(visible = showAddTask) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newTaskDraft,
                    onValueChange = { newTaskDraft = it },
                    placeholder = { Text("Nome da tarefa (móvel)…", color = Color(0xFF64748B)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = LousaTealAccent,
                        unfocusedBorderColor = Color(0xFF334155),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lousa_quick_task_input"),
                    shape = RoundedCornerShape(12.dp),
                )
                Button(
                    onClick = {
                        val trimmed = newTaskDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreateQuickTask(trimmed)
                            newTaskDraft = ""
                            showAddTask = false
                        }
                    },
                    enabled = newTaskDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = LousaTealAccent),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lousa_quick_task_create"),
                ) {
                    Text("Criar", color = Color(0xFF042F2E), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        AnimatedVisibility(visible = state.boardCompletedBanner != null, enter = fadeIn(), exit = fadeOut()) {
            state.boardCompletedBanner?.let { banner ->
                Surface(
                    color = LousaPetroleum.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LousaTealAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDismissBanner() },
                ) {
                    Text(
                        text = banner,
                        color = Color(0xFFCCFBF1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Planta 2D da Lousa com malha preta opaca + móveis
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(LousaFloorBg),
        ) {
            if (state.furniture.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "Nenhum móvel pendente na lousa",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Toque em + acima ou crie tarefas por voz/chat para posicioná-las no espaço.",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LousaSpatialMeshSurface(
                    state = state,
                    onEraseMove = onEraseMove,
                    onEraseEnd = onEraseEnd,
                    onMoveFurniture = onMoveFurniture,
                    onMoveFurnitureEnd = onMoveFurnitureEnd,
                    onSelectFurniture = onSelectFurniture,
                )
            }
        }

        // Rodapé curto: progresso / bloqueio / dica de coerência
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (!state.organizeUnlocked) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "Organização bloqueada",
                        tint = LousaAmber,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Text(
                    text = state.statusMessage ?: when {
                        !state.organizeUnlocked ->
                            "Limpe ${state.minAreaPercent}% de forma contínua para organizar (${state.clearedAreaPercent}%)"
                        else ->
                            "Arraste móveis revelados para posições coerentes"
                    },
                    color = if (!state.organizeUnlocked) Color(0xFFFDE68A) else Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = state.levelConfig.strictness.label,
                color = LousaTealAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF162231))
                    .clickable { onToggleSettings() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("lousa_strictness_badge"),
            )
        }
    }
}

@Composable
private fun LousaLevelSettingsPanel(
    state: LousaModalUiState,
    onChangeFurnitureCount: (Int) -> Unit,
    onApplyFurnitureCount: () -> Unit,
    onChangeStrictness: (CoherenceStrictness) -> Unit,
    onChangeMinArea: (Float) -> Unit,
) {
    Surface(
        color = Color(0xFF152030),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0xFF233247)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lousa_settings_panel"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Rigidez da coerência
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Rigidez da coerência",
                    color = Color(0xFFE2E8F0),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CoherenceStrictness.entries.forEach { level ->
                        val selected = state.levelConfig.strictness == level
                        Surface(
                            color = if (selected) LousaTealAccent else Color(0xFF1E293B),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { onChangeStrictness(level) }
                                .testTag("lousa_strictness_${level.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = level.label,
                                    color = if (selected) Color(0xFF042F2E) else Color(0xFFCBD5E1),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // Área mínima limpa antes de organizar
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Área mínima limpa para organizar",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${state.minAreaPercent}%",
                        color = LousaTealAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Slider(
                    value = state.levelConfig.minAreaToOrganizeRatio,
                    onValueChange = onChangeMinArea,
                    valueRange = 0.15f..0.80f,
                    steps = 12,
                    colors = SliderDefaults.colors(
                        thumbColor = LousaTealAccent,
                        activeTrackColor = LousaTealAccent,
                        inactiveTrackColor = Color(0xFF334155),
                    ),
                    modifier = Modifier.testTag("lousa_min_area_slider"),
                )
            }

            // Quantidade de móveis
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Móveis: ${state.levelConfig.furnitureCount}",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Slider(
                        value = state.levelConfig.furnitureCount.toFloat(),
                        onValueChange = { onChangeFurnitureCount(it.roundToInt()) },
                        valueRange = 1f..10f,
                        steps = 8,
                        colors = SliderDefaults.colors(
                            thumbColor = LousaTealAccent,
                            activeTrackColor = LousaTealAccent,
                            inactiveTrackColor = Color(0xFF334155),
                        ),
                        modifier = Modifier.testTag("lousa_furniture_count_slider"),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onApplyFurnitureCount,
                    colors = ButtonDefaults.buttonColors(containerColor = LousaPetroleum),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lousa_apply_level_button"),
                ) {
                    Text("Aplicar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun LousaSpatialMeshSurface(
    state: LousaModalUiState,
    onEraseMove: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    onMoveFurniture: (String, Float, Float) -> Unit,
    onMoveFurnitureEnd: (String) -> Unit,
    onSelectFurniture: (String?) -> Unit,
) {
    val density = LocalDensity.current
    var draggedId by remember { mutableStateOf<String?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LousaFloorBg),
    ) {
        val boardW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val boardH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Camada 0: Planta baixa discreta (paredes, grade arquitetônica, cantos destacados)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepX = size.width / 8f
            val stepY = size.height / 5f
            for (i in 1 until 8) {
                drawLine(Color(0x16FFFFFF), Offset(i * stepX, 0f), Offset(i * stepX, size.height), 1f)
            }
            for (j in 1 until 5) {
                drawLine(Color(0x16FFFFFF), Offset(0f, j * stepY), Offset(size.width, j * stepY), 1f)
            }
            // Parede perimetral do cômodo
            drawRect(
                color = LousaPetroleum.copy(alpha = 0.45f),
                style = Stroke(width = 6f),
            )
            // Indicadores discretos nos 4 cantos (referência para Geladeira/Luminária)
            val cornerSize = 18f
            val accent = LousaTealAccent.copy(alpha = 0.40f)
            listOf(
                Offset(6f, 6f) to (1f to 1f),
                Offset(size.width - 6f, 6f) to (-1f to 1f),
                Offset(6f, size.height - 6f) to (1f to -1f),
                Offset(size.width - 6f, size.height - 6f) to (-1f to -1f),
            ).forEach { (origin, dir) ->
                drawLine(accent, origin, Offset(origin.x + dir.first * cornerSize, origin.y), 3f)
                drawLine(accent, origin, Offset(origin.x, origin.y + dir.second * cornerSize), 3f)
            }
        }

        // Camada 1: Linhas-guia tracejadas de coerência entre pares revelados
        Canvas(modifier = Modifier.fillMaxSize()) {
            val byId = state.furniture.associateBy { it.boardTaskId }
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            state.coherenceLinks.forEach { link ->
                val a = byId[link.fromBoardTaskId] ?: return@forEach
                val b = byId[link.toBoardTaskId] ?: return@forEach
                if (!a.isRevealed || !b.isRevealed) return@forEach
                drawLine(
                    color = if (link.isSatisfied) LousaMint.copy(alpha = 0.72f) else LousaAmber.copy(alpha = 0.62f),
                    start = Offset(a.posX * size.width, a.posY * size.height),
                    end = Offset(b.posX * size.width, b.posY * size.height),
                    strokeWidth = if (link.isSatisfied) 3.5f else 2.5f,
                    pathEffect = dash,
                )
            }
        }

        val currentFurnitureList by rememberUpdatedState(state.furniture)
        val currentUnlocked by rememberUpdatedState(state.organizeUnlocked)

        // Camada 2: Móveis 2D (cada um = 1 tarefa com nome escrito nele)
        state.furniture.forEach { item ->
            val wDp = item.furnitureType.widthDp.dp
            val hDp = item.furnitureType.heightDp.dp
            val wPx = with(density) { wDp.toPx() }
            val hPx = with(density) { hDp.toPx() }
            val cx = item.posX * boardW
            val cy = item.posY * boardH

            LousaFurniturePiece(
                item = item,
                isSelected = state.activeSelectedId == item.boardTaskId,
                isUnlockedToMove = state.organizeUnlocked,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (cx - wPx / 2f).roundToInt(),
                            (cy - hPx / 2f).roundToInt(),
                        )
                    }
                    .size(width = wDp, height = hDp)
                    .testTag("lousa_furniture_${item.taskId}"),
            )
        }

        // Camada 3: Malha preta opaca cobrindo toda a lousa (recortada com BlendMode.Clear)
        // Concentra os gestos de toque/arraste no topo para alternar sem conflito entre
        // limpar a malha e mover móveis já revelados.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .pointerInput(boardW, boardH) {
                    detectTapGestures { offset ->
                        val tapped = currentFurnitureList
                            .filter { it.isRevealed }
                            .firstOrNull { f ->
                                val hw = with(density) { (f.furnitureType.widthDp / 2f).dp.toPx() }
                                val hh = with(density) { (f.furnitureType.heightDp / 2f).dp.toPx() }
                                abs(offset.x - f.posX * boardW) <= hw &&
                                    abs(offset.y - f.posY * boardH) <= hh
                            }
                        onSelectFurniture(tapped?.boardTaskId)
                    }
                }
                .pointerInput(boardW, boardH) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val hit = if (currentUnlocked) {
                                currentFurnitureList
                                    .filter { it.isRevealed }
                                    .firstOrNull { f ->
                                        val hw = with(density) { (f.furnitureType.widthDp / 2f).dp.toPx() }
                                        val hh = with(density) { (f.furnitureType.heightDp / 2f).dp.toPx() }
                                        abs(offset.x - f.posX * boardW) <= hw &&
                                            abs(offset.y - f.posY * boardH) <= hh
                                    }
                            } else {
                                null
                            }
                            if (hit != null) {
                                draggedId = hit.boardTaskId
                                onSelectFurniture(hit.boardTaskId)
                            } else {
                                draggedId = null
                                onEraseMove(offset.x / boardW, offset.y / boardH)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val activeId = draggedId
                            if (activeId != null) {
                                val target = currentFurnitureList.firstOrNull { it.boardTaskId == activeId }
                                if (target != null) {
                                    val nx = ((target.posX * boardW) + dragAmount.x) / boardW
                                    val ny = ((target.posY * boardH) + dragAmount.y) / boardH
                                    onMoveFurniture(activeId, nx, ny)
                                }
                            } else {
                                onEraseMove(change.position.x / boardW, change.position.y / boardH)
                            }
                        },
                        onDragEnd = {
                            val activeId = draggedId
                            draggedId = null
                            if (activeId != null) {
                                onMoveFurnitureEnd(activeId)
                            } else {
                                onEraseEnd()
                            }
                        },
                        onDragCancel = {
                            val activeId = draggedId
                            draggedId = null
                            if (activeId != null) {
                                onMoveFurnitureEnd(activeId)
                            } else {
                                onEraseEnd()
                            }
                        },
                    )
                },
        ) {
            // Fundo 100% opaco preto
            drawRect(color = LousaOpaqueMesh)

            // Trama sutil de malha escura para reforçar a estética tátil
            val spacing = 22f
            var x = 0f
            while (x < size.width) {
                drawLine(LousaMeshLine, Offset(x, 0f), Offset(x, size.height), 1f)
                x += spacing
            }
            var y = 0f
            while (y < size.height) {
                drawLine(LousaMeshLine, Offset(0f, y), Offset(size.width, y), 1f)
                y += spacing
            }

            // Recortes contínuos onde o dedo já passou
            state.erasePoints.forEach { pt ->
                drawCircle(
                    color = Color.Transparent,
                    radius = pt.radiusFraction * minOf(size.width, size.height),
                    center = Offset(pt.x * size.width, pt.y * size.height),
                    blendMode = BlendMode.Clear,
                )
            }

            // Mantém nítido qualquer móvel totalmente revelado
            state.furniture.filter { it.isRevealed }.forEach { item ->
                val radius = maxOf(item.furnitureType.widthDp, item.furnitureType.heightDp) * 0.72f * density.density
                drawCircle(
                    color = Color.Transparent,
                    radius = radius,
                    center = Offset(item.posX * size.width, item.posY * size.height),
                    blendMode = BlendMode.Clear,
                )
            }
        }

        // Camada 4: Trilha luminosa ao limpar + alerta âmbar se tentar pular área
        if (state.activeFingerTrail.isNotEmpty() || state.jumpRejectedPoint != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trail = state.activeFingerTrail
                for (i in 1 until trail.size) {
                    val prev = trail[i - 1]
                    val curr = trail[i]
                    val t = i.toFloat() / trail.size.toFloat()
                    drawLine(
                        color = LousaTealAccent.copy(alpha = 0.58f * t),
                        start = Offset(prev.x * size.width, prev.y * size.height),
                        end = Offset(curr.x * size.width, curr.y * size.height),
                        strokeWidth = 9f * t,
                        cap = StrokeCap.Round,
                    )
                }
                trail.lastOrNull()?.let { head ->
                    val hc = Offset(head.x * size.width, head.y * size.height)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x99CCFBF1), LousaTealAccent.copy(alpha = 0.28f), Color.Transparent),
                            center = hc,
                            radius = 40f,
                        ),
                        center = hc,
                        radius = 40f,
                    )
                }
                state.jumpRejectedPoint?.let { blocked ->
                    val bc = Offset(blocked.x * size.width, blocked.y * size.height)
                    drawCircle(
                        color = LousaAmber,
                        radius = 28f,
                        center = bc,
                        style = Stroke(width = 4f),
                    )
                }
            }
        }

        // Dica inicial discreta quando a malha ainda está intacta
        if (state.maskClearedRatio < 0.02f) {
            Surface(
                color = Color(0xD90F172A),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, LousaTealAccent.copy(alpha = 0.50f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
            ) {
                Text(
                    text = "Limpe a malha preta de forma contínua",
                    color = Color(0xFFE2E8F0),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}
