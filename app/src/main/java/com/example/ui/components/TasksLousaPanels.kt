package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TaskItemEntity
import com.example.data.model.LousaBoardPayload
import com.example.data.model.LousaPoint
import com.example.data.model.LousaStroke
import com.example.data.model.TaskChatMessage
import com.example.data.model.TaskPriority
import com.example.data.model.TaskVoiceStatus
import com.example.ui.theme.ChispaAmber
import com.example.ui.theme.ChispaAmberSoft
import com.example.ui.theme.ChispaAmberText
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaDanger
import com.example.ui.theme.ChispaDangerSoft
import com.example.ui.theme.ChispaInfo
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaSuccessSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily

@Composable
fun TaskContinuousVoicePanel(
    voiceStatus: TaskVoiceStatus,
    audioLevel: Float,
    partialTranscript: String,
    lastUserText: String,
    lastReply: String,
    errorMessage: String?,
    continuousActive: Boolean,
    micPermissionGranted: Boolean,
    onToggleContinuous: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onStopVoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "task_voice_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val ringScale = when (voiceStatus) {
        TaskVoiceStatus.LISTENING -> 1f + (audioLevel * 0.28f).coerceIn(0f, 0.28f)
        TaskVoiceStatus.SPEAKING -> pulse
        TaskVoiceStatus.THINKING -> 1.05f
        TaskVoiceStatus.IDLE -> 1f
    }
    val statusColor by animateColorAsState(
        targetValue = when (voiceStatus) {
            TaskVoiceStatus.LISTENING -> ChispaSpark
            TaskVoiceStatus.THINKING -> ChispaAmber
            TaskVoiceStatus.SPEAKING -> ChispaSuccess
            TaskVoiceStatus.IDLE -> Color(0xFF475569)
        },
        label = "status_color",
    )
    val statusLabel = when {
        !micPermissionGranted -> "Permissão de microfone necessária"
        voiceStatus == TaskVoiceStatus.LISTENING -> "Ouvindo você… fale livremente"
        voiceStatus == TaskVoiceStatus.THINKING -> "Processando sua tarefa…"
        voiceStatus == TaskVoiceStatus.SPEAKING -> "Respondendo…"
        continuousActive -> "Aguardando próxima fala…"
        else -> "Voz contínua pausada"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E111A), Color(0xFF17141E), Color(0xFF0B0E16)),
                ),
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Surface(
                color = statusColor.copy(alpha = 0.20f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
            ) {
                Text(
                    text = if (continuousActive) "CONVERSA CONTÍNUA" else "MODO VOZ · TASKS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        color = Color.White,
                        letterSpacing = 1.sp,
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFE2E8F0)),
                textAlign = TextAlign.Center,
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(132.dp)
                .clickable {
                    if (!micPermissionGranted) {
                        onRequestMicPermission()
                    } else {
                        onToggleContinuous()
                    }
                }
                .testTag("task_voice_orb_button"),
        ) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .scale(ringScale)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.22f)),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            ) {
                when (voiceStatus) {
                    TaskVoiceStatus.THINKING -> CircularProgressIndicator(
                        modifier = Modifier.size(34.dp),
                        color = Color.White,
                        strokeWidth = 3.dp,
                    )
                    else -> Icon(
                        imageVector = if (continuousActive || voiceStatus == TaskVoiceStatus.LISTENING) {
                            Icons.Default.Mic
                        } else {
                            Icons.Default.MicOff
                        },
                        contentDescription = if (continuousActive) "Pausar voz contínua" else "Iniciar voz contínua",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (errorMessage != null) {
                Surface(
                    color = ChispaDanger.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ChispaDanger.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFECACA)),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (partialTranscript.isNotBlank()) {
                Text(
                    text = "“$partialTranscript”",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFFFD8BD)),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (lastUserText.isNotBlank()) {
                Text(
                    text = "Você: $lastUserText",
                    style = MaterialTheme.typography.labelMedium.copy(color = Color(0xFF94A3B8)),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (lastReply.isNotBlank()) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = lastReply,
                        style = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            } else {
                Text(
                    text = "Converse livremente sobre qualquer assunto ou peça ações (ex.: “criar tarefa revisar inglês”). Você pode fechar este modal (X) e continuar falando pela barra lateral.",
                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF94A3B8)),
                    textAlign = TextAlign.Center,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!micPermissionGranted) {
                    Button(
                        onClick = onRequestMicPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Permitir Microfone")
                    }
                } else {
                    Button(
                        onClick = onToggleContinuous,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (continuousActive) Color(0xFF334155) else ChispaSpark,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("task_voice_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (continuousActive) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (continuousActive) "Encerrar voz" else "Iniciar conversa")
                    }
                    if (voiceStatus == TaskVoiceStatus.SPEAKING || voiceStatus == TaskVoiceStatus.LISTENING) {
                        OutlinedButton(
                            onClick = onStopVoice,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Silenciar", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskChatPanel(
    messages: List<TaskChatMessage>,
    isBusy: Boolean,
    onSendMessage: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val quickPrompts = listOf(
        "Quais tarefas pendentes?",
        "Criar tarefa estudar inglês",
        "Na lousa revisar verbos",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(18.dp))
                Text("Chat · Tasks & Lousa", style = MaterialTheme.typography.titleSmall.copy(fontFamily = DisplayFontFamily))
            }
            if (messages.isNotEmpty()) {
                TextButton(
                    onClick = onClearHistory,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Limpar", color = ChispaInkMuted)
                }
            }
        }

        if (messages.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Converse para criar, consultar, concluir ou apagar tarefas — ou fixar notas na Lousa.",
                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickPrompts.forEach { prompt ->
                        Surface(
                            onClick = { onSendMessage(prompt) },
                            shape = RoundedCornerShape(999.dp),
                            color = ChispaSurface,
                            border = BorderStroke(1.dp, ChispaBorder),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(prompt, style = MaterialTheme.typography.labelSmall.copy(color = ChispaInk))
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isUser) ChispaSpark else ChispaSurface,
                            border = if (isUser) null else BorderStroke(1.dp, ChispaBorder),
                            modifier = Modifier.fillMaxWidth(0.86f),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (isUser) Color.White else ChispaInk,
                                    ),
                                )
                                if (msg.actionSummary.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = msg.actionSummary,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            color = ChispaSuccess,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ex.: Criar tarefa ligar para…") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("task_chat_input"),
                shape = RoundedCornerShape(12.dp),
            )
            Button(
                onClick = {
                    val trimmed = input.trim()
                    if (trimmed.isNotEmpty() && !isBusy) {
                        input = ""
                        onSendMessage(trimmed)
                    }
                },
                enabled = input.isNotBlank() && !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 50.dp)
                    .testTag("task_chat_send_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar mensagem")
                }
            }
        }
    }
}

@Composable
fun LousaWhiteboardPanel(
    board: LousaBoardPayload,
    onAddStroke: (LousaStroke) -> Unit,
    onUndoStroke: () -> Unit,
    onClearStrokes: () -> Unit,
    onAddStickyNote: (String) -> Unit,
    onRemoveStickyNote: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = listOf(
        0xFF18181BL, // ink
        0xFFFF6A1AL, // chispa orange
        0xFF1D4ED8L, // blue
        0xFF15803DL, // green
        0xFFDC2626L, // red
    )
    var selectedColor by remember { mutableLongStateOf(palette.first()) }
    var isEraser by remember { mutableStateOf(false) }
    var noteDraft by remember { mutableStateOf("") }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val activePoints = remember { mutableStateListOf<LousaPoint>() }
    var strokeWidth by remember { mutableFloatStateOf(7f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Drawing toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            palette.forEach { colorArgb ->
                val selected = !isEraser && selectedColor == colorArgb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(colorArgb))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) ChispaSpark else ChispaBorder,
                            shape = CircleShape,
                        )
                        .clickable {
                            selectedColor = colorArgb
                            isEraser = false
                        },
                ) {}
            }
            FilterChip(
                selected = isEraser,
                onClick = { isEraser = !isEraser },
                label = { Text("Borracha") },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChispaSparkSoft,
                    selectedLabelColor = ChispaSparkDark,
                ),
            )
            IconButton(
                onClick = onUndoStroke,
                enabled = board.strokes.isNotEmpty(),
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Desfazer traço")
            }
            IconButton(
                onClick = onClearStrokes,
                enabled = board.strokes.isNotEmpty(),
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Limpar desenho", tint = ChispaDanger)
            }
        }

        // Drawing canvas
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFFFFDF8),
            border = BorderStroke(1.dp, ChispaBorder),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onSizeChanged { canvasSize = it },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(selectedColor, isEraser, strokeWidth, canvasSize) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    activePoints.clear()
                                    val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                    val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                    activePoints.add(LousaPoint(offset.x / w, offset.y / h))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                    val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                    activePoints.add(LousaPoint(change.position.x / w, change.position.y / h))
                                },
                                onDragEnd = {
                                    if (activePoints.isNotEmpty()) {
                                        onAddStroke(
                                            LousaStroke(
                                                colorArgb = if (isEraser) 0xFFFFFDF8L else selectedColor,
                                                strokeWidth = if (isEraser) 24f else strokeWidth,
                                                isEraser = isEraser,
                                                points = activePoints.toList(),
                                            ),
                                        )
                                        activePoints.clear()
                                    }
                                },
                                onDragCancel = { activePoints.clear() },
                            )
                        },
                ) {
                    val allStrokes = board.strokes + if (activePoints.isNotEmpty()) {
                        listOf(
                            LousaStroke(
                                colorArgb = if (isEraser) 0xFFFFFDF8L else selectedColor,
                                strokeWidth = if (isEraser) 24f else strokeWidth,
                                isEraser = isEraser,
                                points = activePoints.toList(),
                            ),
                        )
                    } else {
                        emptyList()
                    }
                    allStrokes.forEach { stroke ->
                        val pts = stroke.points
                        if (pts.size == 1) {
                            drawCircle(
                                color = Color(stroke.colorArgb),
                                radius = stroke.strokeWidth / 2f,
                                center = Offset(pts[0].x * size.width, pts[0].y * size.height),
                            )
                        } else if (pts.size > 1) {
                            val path = Path().apply {
                                moveTo(pts[0].x * size.width, pts[0].y * size.height)
                                for (i in 1 until pts.size) {
                                    lineTo(pts[i].x * size.width, pts[i].y * size.height)
                                }
                            }
                            drawPath(
                                path = path,
                                color = Color(stroke.colorArgb),
                                style = Stroke(
                                    width = stroke.strokeWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                    }
                }
                if (board.strokes.isEmpty() && activePoints.isEmpty()) {
                    Text(
                        text = "Desenhe livremente aqui com o dedo",
                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }

        // Sticky notes strip
        if (board.notes.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                board.notes.forEach { note ->
                    Surface(
                        color = Color(note.colorArgb),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ChispaBorder),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        ) {
                            Icon(
                                Icons.Default.StickyNote2,
                                contentDescription = null,
                                tint = ChispaAmberText,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = note.text,
                                style = MaterialTheme.typography.labelMedium.copy(color = ChispaInk),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(onClick = { onRemoveStickyNote(note.id) }) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Remover nota",
                                    tint = ChispaInkSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Add sticky note bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                placeholder = { Text("Colar nota rápida na lousa…") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("lousa_note_input"),
                shape = RoundedCornerShape(12.dp),
            )
            Button(
                onClick = {
                    val trimmed = noteDraft.trim()
                    if (trimmed.isNotEmpty()) {
                        onAddStickyNote(trimmed)
                        noteDraft = ""
                    }
                },
                enabled = noteDraft.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 50.dp)
                    .testTag("lousa_add_note_button"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar nota na lousa")
            }
        }
    }
}

private enum class TaskFilter(val label: String) {
    OPEN("Pendentes"),
    DONE("Concluídas"),
    ALL("Todas"),
}

@Composable
fun TasksListPanel(
    tasks: List<TaskItemEntity>,
    onCreateTask: (String, String, TaskPriority) -> Unit,
    onUpdateTask: (String, String, String, TaskPriority) -> Unit,
    onToggleCompleted: (TaskItemEntity) -> Unit,
    onDeleteTask: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filter by remember { mutableStateOf(TaskFilter.OPEN) }
    var quickTitle by remember { mutableStateOf("") }
    var editingTask by remember { mutableStateOf<TaskItemEntity?>(null) }

    val filteredTasks = remember(tasks, filter) {
        when (filter) {
            TaskFilter.OPEN -> tasks.filter { !it.isCompleted }
            TaskFilter.DONE -> tasks.filter { it.isCompleted }
            TaskFilter.ALL -> tasks
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Quick create
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = quickTitle,
                onValueChange = { quickTitle = it },
                placeholder = { Text("Nova tarefa…") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("task_quick_input"),
                shape = RoundedCornerShape(12.dp),
            )
            Button(
                onClick = {
                    val trimmed = quickTitle.trim()
                    if (trimmed.isNotEmpty()) {
                        onCreateTask(trimmed, "", TaskPriority.MEDIUM)
                        quickTitle = ""
                    }
                },
                enabled = quickTitle.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 50.dp)
                    .testTag("task_add_button"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Criar tarefa")
            }
        }

        // Filter row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TaskFilter.entries.forEach { f ->
                val count = when (f) {
                    TaskFilter.OPEN -> tasks.count { !it.isCompleted }
                    TaskFilter.DONE -> tasks.count { it.isCompleted }
                    TaskFilter.ALL -> tasks.size
                }
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text("${f.label} ($count)") },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChispaSparkSoft,
                        selectedLabelColor = ChispaSparkDark,
                    ),
                )
            }
        }

        if (filteredTasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = when (filter) {
                        TaskFilter.OPEN -> "Nenhuma tarefa pendente. Crie acima ou fale no microfone."
                        TaskFilter.DONE -> "Nenhuma tarefa concluída ainda."
                        TaskFilter.ALL -> "Sua lista está vazia."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(filteredTasks, key = { it.id }) { task ->
                    val priority = TaskPriority.fromName(task.priority)
                    val badgeBg = when (priority) {
                        TaskPriority.HIGH -> ChispaDangerSoft
                        TaskPriority.MEDIUM -> ChispaAmberSoft
                        TaskPriority.LOW -> ChispaSuccessSoft
                    }
                    val badgeInk = when (priority) {
                        TaskPriority.HIGH -> ChispaDanger
                        TaskPriority.MEDIUM -> ChispaAmberText
                        TaskPriority.LOW -> ChispaSuccess
                    }
                    Surface(
                        color = ChispaSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChispaBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            IconButton(
                                onClick = { onToggleCompleted(task) },
                                modifier = Modifier.testTag("task_toggle_${task.id}"),
                            ) {
                                Icon(
                                    imageVector = if (task.isCompleted) {
                                        Icons.Default.CheckCircle
                                    } else {
                                        Icons.Default.RadioButtonUnchecked
                                    },
                                    contentDescription = if (task.isCompleted) "Reabrir tarefa" else "Concluir tarefa",
                                    tint = if (task.isCompleted) ChispaSuccess else ChispaInkMuted,
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { editingTask = task }
                                    .padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (task.isCompleted) ChispaInkMuted else ChispaInk,
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (task.notes.isNotBlank()) {
                                    Text(
                                        text = task.notes,
                                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = priority.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = badgeInk,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 10.sp,
                                        ),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            IconButton(onClick = { editingTask = task }) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Editar tarefa",
                                    tint = ChispaInfo,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = { onDeleteTask(task.id) }) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Excluir tarefa",
                                    tint = ChispaDanger,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingTask?.let { task ->
        TaskEditDialog(
            task = task,
            onDismiss = { editingTask = null },
            onSave = { title, notes, priority ->
                onUpdateTask(task.id, title, notes, priority)
                editingTask = null
            },
        )
    }
}

@Composable
private fun TaskEditDialog(
    task: TaskItemEntity,
    onDismiss: () -> Unit,
    onSave: (String, String, TaskPriority) -> Unit,
) {
    var title by remember(task.id) { mutableStateOf(task.title) }
    var notes by remember(task.id) { mutableStateOf(task.notes) }
    var priority by remember(task.id) { mutableStateOf(TaskPriority.fromName(task.priority)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChispaSurface,
        title = { Text("Editar tarefa", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChispaSparkSoft,
                                selectedLabelColor = ChispaSparkDark,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) onSave(title.trim(), notes.trim(), priority)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancelar", color = ChispaInkSecondary)
            }
        },
    )
}
