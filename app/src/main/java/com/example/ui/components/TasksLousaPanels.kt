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
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import kotlinx.coroutines.delay
import com.example.data.local.TaskItemEntity
import com.example.data.model.LousaBoardPayload
import com.example.data.model.LousaPoint
import com.example.data.model.LousaStroke
import com.example.data.model.TaskChatMessage
import com.example.data.model.TaskPriority
import com.example.data.model.TaskVoiceStatus
import com.example.lousa.data.BacktimePendingSession
import com.example.lousa.data.TaskAlarmBanner
import com.example.lousa.model.BacktimeSettings
import com.example.lousa.model.DailyModeSettings
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.SermonModeSettings
import com.example.lousa.model.TaskScheduleType
import com.example.lousa.model.formatLousaDuration
import com.example.lousa.model.formatShortNegativeIdle
import com.example.lousa.model.todayIsoDate
import com.example.ui.theme.ChispaAmber
import com.example.ui.theme.ChispaAmberDark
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
    onSubmitNow: (() -> Unit)? = null,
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
        voiceStatus == TaskVoiceStatus.LISTENING -> "Ouvindo… fale no seu ritmo (pausas ok)"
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
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (lastUserText.isNotBlank()) {
                Text(
                    text = "Você: $lastUserText",
                    style = MaterialTheme.typography.labelMedium.copy(color = Color(0xFF94A3B8)),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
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
                        maxLines = 4,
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
                    if (onSubmitNow != null && voiceStatus == TaskVoiceStatus.LISTENING && partialTranscript.isNotBlank()) {
                        Button(
                            onClick = onSubmitNow,
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSuccess),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("task_voice_send_now_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Enviar fala agora",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Enviar")
                        }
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

private enum class TaskFilter(val label: String) {
    OPEN("Pendentes"),
    DAILY("Modo Diário"),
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
    taskMetadataById: Map<String, FurnitureTaskState> = emptyMap(),
    onCreateTaskRich: ((TaskEditorPayload) -> Unit)? = null,
    onUpdateTaskRich: ((String, TaskEditorPayload) -> Unit)? = null,
    onToggleRequirement: ((String, String) -> Unit)? = null,
    dailyMode: DailyModeSettings = DailyModeSettings(),
    sermonMode: SermonModeSettings = SermonModeSettings(),
    dailyTaskIds: Set<String> = emptySet(),
    alarmBanner: TaskAlarmBanner? = null,
    onSaveDailyMode: ((DailyModeSettings) -> Unit)? = null,
    onSaveSermonMode: ((SermonModeSettings) -> Unit)? = null,
    onTestAlarmOrSermon: ((DailyModeSettings, SermonModeSettings) -> Unit)? = null,
    onDismissAlarmBanner: (() -> Unit)? = null,
    backtime: BacktimeSettings = BacktimeSettings(),
    backtimeSession: BacktimePendingSession? = null,
    onSaveBacktime: ((BacktimeSettings) -> Unit)? = null,
    onTestBacktime: ((BacktimeSettings) -> Unit)? = null,
    onSubmitBacktimeAnswer: ((String) -> Unit)? = null,
    onDismissBacktime: (() -> Unit)? = null,
) {
    var filter by remember { mutableStateOf(if (dailyMode.enabled) TaskFilter.DAILY else TaskFilter.OPEN) }
    var quickTitle by remember { mutableStateOf("") }
    var editingTask by remember { mutableStateOf<TaskItemEntity?>(null) }
    var showCreateComplex by remember { mutableStateOf(false) }
    var showDailySermonOverlay by remember { mutableStateOf(false) }
    val expandedTaskIds = remember { mutableStateListOf<String>() }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(tasks.isNotEmpty(), expandedTaskIds.size, editingTask != null) {
        while (tasks.isNotEmpty() || expandedTaskIds.isNotEmpty() || editingTask != null) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val todayIso = remember(nowMs / 60_000L) { todayIsoDate(nowMs) }
    val dailyMatchedTasks = remember(tasks, taskMetadataById, dailyTaskIds, dailyMode, todayIso) {
        if (dailyTaskIds.isNotEmpty()) {
            tasks.filter { it.id in dailyTaskIds }
        } else {
            val fixedToday = tasks.filter { t ->
                val meta = taskMetadataById[t.id]
                !t.isCompleted && meta?.scheduleType == TaskScheduleType.FIXED && t.dueDateIso == todayIso
            }
            val others = tasks.filter { t ->
                if (t.isCompleted || fixedToday.any { it.id == t.id }) return@filter false
                val meta = taskMetadataById[t.id]
                val isFixed = meta?.scheduleType == TaskScheduleType.FIXED
                if (isFixed && !dailyMode.allowFixedOnOtherDays) {
                    t.dueDateIso.isNullOrBlank() || t.dueDateIso == todayIso
                } else {
                    true
                }
            }
            (fixedToday + others).take(dailyMode.tasksPerDay.coerceIn(1, 20))
        }
    }

    val filteredTasks = remember(tasks, filter, dailyMatchedTasks) {
        when (filter) {
            TaskFilter.OPEN -> tasks.filter { !it.isCompleted }
            TaskFilter.DAILY -> dailyMatchedTasks
            TaskFilter.DONE -> tasks.filter { it.isCompleted }
            TaskFilter.ALL -> tasks
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Banner de Alarme / Modo Sermão ativo
            if (alarmBanner != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (alarmBanner.isSermon) Color(0xFFFFEFEA) else ChispaAmberSoft,
                    border = BorderStroke(1.dp, if (alarmBanner.isSermon) ChispaDanger.copy(alpha = 0.6f) else ChispaAmber),
                    modifier = Modifier.fillMaxWidth().testTag("task_alarm_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (alarmBanner.isSermon) Icons.Default.Campaign else Icons.Default.Alarm,
                            contentDescription = null,
                            tint = if (alarmBanner.isSermon) ChispaDanger else ChispaAmberDark,
                            modifier = Modifier.size(18.dp).padding(top = 2.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = alarmBanner.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (alarmBanner.isSermon) ChispaDanger else ChispaAmberText,
                                ),
                            )
                            Text(
                                text = alarmBanner.message,
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                            )
                        }
                        IconButton(
                            onClick = { onDismissAlarmBanner?.invoke() },
                            modifier = Modifier.testTag("task_alarm_banner_dismiss"),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Dispensar aviso", tint = ChispaInkSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Card enxuto do Modo Backtime (pergunta curta + resposta + retorno com 1 único dado)
            if (backtimeSession != null) {
                var backtimeInput by remember(backtimeSession.id) { mutableStateOf("") }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ChispaSparkSoft.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, ChispaSpark.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth().testTag("backtime_session_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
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
                                TinyMetaPill(
                                    text = "BACKTIME · ${backtimeSession.tone.label.uppercase()}",
                                    bg = ChispaSpark,
                                    ink = Color.White,
                                )
                                TinyMetaPill(
                                    text = backtimeSession.datumType.label,
                                    bg = ChispaSurface,
                                    ink = ChispaSparkDark,
                                )
                            }
                            IconButton(
                                onClick = { onDismissBacktime?.invoke() },
                                modifier = Modifier.testTag("backtime_session_dismiss"),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Fechar Backtime", tint = ChispaInkSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = backtimeSession.question,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = ChispaInk,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        if (backtimeSession.replyText != null) {
                            Text(
                                text = backtimeSession.replyText,
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                            )
                        } else if (backtimeSession.isReplying) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ChispaSparkDark)
                                Text("Respondendo…", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary))
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = backtimeInput,
                                    onValueChange = { backtimeInput = it },
                                    placeholder = { Text("Ex.: revisando e-mails…") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).testTag("backtime_answer_input"),
                                )
                                Button(
                                    onClick = {
                                        val clean = backtimeInput.trim()
                                        if (clean.isNotEmpty()) {
                                            backtimeInput = ""
                                            onSubmitBacktimeAnswer?.invoke(clean)
                                        }
                                    },
                                    enabled = backtimeInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("backtime_answer_send"),
                                ) {
                                    Text("Enviar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Barra compacta de Modo Diário · Alarmes · Modo Sermão · Backtime
            Surface(
                onClick = { showDailySermonOverlay = true },
                shape = RoundedCornerShape(12.dp),
                color = if (dailyMode.enabled || sermonMode.enabled || backtime.enabled) ChispaSparkSoft.copy(alpha = 0.65f) else ChispaSurface,
                border = BorderStroke(
                    1.dp,
                    if (sermonMode.enabled) ChispaDanger.copy(alpha = 0.45f)
                    else if (dailyMode.enabled || backtime.enabled) ChispaSpark.copy(alpha = 0.55f)
                    else ChispaBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_daily_alarm_sermon_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Today,
                        contentDescription = null,
                        tint = if (dailyMode.enabled || backtime.enabled) ChispaSparkDark else ChispaInkSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = if (dailyMode.enabled) "Diário: ${dailyMode.tasksPerDay}/dia" else "Diário · Sermão · Backtime",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (dailyMode.enabled) ChispaSparkDark else ChispaInk,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                        )
                        if (backtime.enabled) {
                            TinyMetaPill(
                                text = "Backtime ${backtime.intervalHours}h",
                                bg = ChispaSparkSoft,
                                ink = ChispaSparkDark,
                            )
                        }
                        if (dailyMode.idleAlarmEnabled) {
                            TinyMetaPill(
                                text = "Ocioso ${dailyMode.idleAlarmMinutes}m",
                                bg = ChispaAmberSoft,
                                ink = ChispaAmberText,
                            )
                        }
                        if (sermonMode.enabled) {
                            TinyMetaPill(
                                text = if (sermonMode.giveSermon) "Sermão ON" else "Cobrança ON",
                                bg = ChispaDangerSoft,
                                ink = ChispaDanger,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Configurar Modo Diário, Sermão e Backtime",
                        tint = ChispaSparkDark,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Quick create (modo simples padrão + botão expandir para modo completo)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                IconButton(
                    onClick = { showCreateComplex = true },
                    modifier = Modifier.testTag("task_create_expand_button"),
                ) {
                    Icon(
                        Icons.Default.ExpandMore,
                        contentDescription = "Criar tarefa no modo completo",
                        tint = ChispaSparkDark,
                    )
                }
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

            // Filter row (inclui aba "Modo Diário")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TaskFilter.entries.forEach { f ->
                    val count = when (f) {
                        TaskFilter.OPEN -> tasks.count { !it.isCompleted }
                        TaskFilter.DAILY -> dailyMatchedTasks.size
                        TaskFilter.DONE -> tasks.count { it.isCompleted }
                        TaskFilter.ALL -> tasks.size
                    }
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text("${f.label} ($count)") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("task_filter_${f.name.lowercase()}"),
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
                            TaskFilter.DAILY -> "Nenhuma tarefa selecionada para hoje. Ative o Modo Diário ou crie uma tarefa."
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
                        val meta = taskMetadataById[task.id]
                        val isExpanded = task.id in expandedTaskIds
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
                        val completionCount = meta?.completionCount ?: 0
                        val avgLabel = meta?.averageDurationMs?.let { formatLousaDuration(it) } ?: "—"
                        val bestLabel = meta?.bestDurationMs?.let { formatLousaDuration(it) } ?: "—"
                        val idleMs = meta?.idleDurationMs(nowMs)
                            ?: if (task.isCompleted) 0L else (nowMs - task.createdAtMs).coerceAtLeast(0L)
                        val idleLabel = when {
                            task.isCompleted -> "0s"
                            meta?.isTimerRunning == true -> formatLousaDuration(meta.currentElapsedMs(nowMs))
                            else -> formatShortNegativeIdle(idleMs)
                        }
                        val expiresLabel = meta?.expiresAtDateIso?.takeIf { it.isNotBlank() }
                            ?: task.dueDateIso?.takeIf { it.isNotBlank() }
                            ?: "Sem data"
                        val scheduleType = meta?.scheduleType ?: TaskScheduleType.RELATIVE
                        val hasAlarm = meta?.alarm?.let { it.dateTimeEnabled || it.idleEnabled } == true

                        Surface(
                            color = ChispaSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ChispaBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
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
                                            .clickable {
                                                if (isExpanded) expandedTaskIds.remove(task.id) else expandedTaskIds.add(task.id)
                                            }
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
                                        Spacer(modifier = Modifier.height(3.dp))
                                        // Chips obrigatórios em TODA task (prioridade + fixo/relativo + alarme + 5 métricas)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            TinyMetaPill(text = priority.label, bg = badgeBg, ink = badgeInk)
                                            TinyMetaPill(
                                                text = scheduleType.shortLabel,
                                                bg = if (scheduleType == TaskScheduleType.FIXED) ChispaAmberSoft else ChispaCream,
                                                ink = if (scheduleType == TaskScheduleType.FIXED) ChispaAmberText else ChispaInkSecondary,
                                            )
                                            if (hasAlarm) {
                                                Icon(
                                                    imageVector = Icons.Default.Alarm,
                                                    contentDescription = "Alarme ativo",
                                                    tint = ChispaAmberDark,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                            TinyMetaPill(text = "${completionCount}×", bg = ChispaCream, ink = ChispaInk)
                                            TinyMetaPill(text = "Méd:$avgLabel", bg = ChispaCream, ink = ChispaInkSecondary)
                                            TinyMetaPill(text = "Rec:$bestLabel", bg = ChispaCream, ink = ChispaInkSecondary)
                                            TinyMetaPill(
                                                text = if (meta?.isTimerRunning == true) "▶$idleLabel" else idleLabel,
                                                bg = when {
                                                    task.isCompleted -> ChispaCream
                                                    meta?.isTimerRunning == true -> ChispaSuccessSoft
                                                    else -> ChispaDangerSoft
                                                },
                                                ink = when {
                                                    task.isCompleted -> ChispaInkMuted
                                                    meta?.isTimerRunning == true -> ChispaSuccess
                                                    else -> ChispaDanger
                                                },
                                            )
                                            TinyMetaPill(text = "Exp:$expiresLabel", bg = ChispaCream, ink = ChispaInkMuted)
                                        }
                                    }
                                    // Expandir / recolher ("Ver mais") na visualização da task
                                    IconButton(
                                        onClick = {
                                            if (isExpanded) expandedTaskIds.remove(task.id) else expandedTaskIds.add(task.id)
                                        },
                                        modifier = Modifier.testTag("task_expand_${task.id}"),
                                    ) {
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "Ocultar detalhes" else "Ver mais detalhes",
                                            tint = ChispaSparkDark,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { editingTask = task },
                                        modifier = Modifier.testTag("task_edit_${task.id}"),
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Editar tarefa",
                                            tint = ChispaInfo,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteTask(task.id) },
                                        modifier = Modifier.testTag("task_delete_${task.id}"),
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Excluir tarefa",
                                            tint = ChispaDanger,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                // Seção expandida ("Ver mais") da tarefa
                                if (isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        val desc = meta?.description?.ifBlank { task.notes } ?: task.notes
                                        if (desc.isNotBlank()) {
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                                            )
                                        }
                                        if (!task.dueDateIso.isNullOrBlank()) {
                                            Text(
                                                text = "Data agendada: ${task.dueDateIso} · ${scheduleType.label}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = ChispaInkMuted,
                                                    fontFamily = MonoFontFamily,
                                                ),
                                            )
                                        }
                                        if (meta != null && meta.requirements.isNotEmpty()) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "Requisitos:",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = ChispaInk,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                )
                                                meta.requirements.forEach { req ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                            .clickable { onToggleRequirement?.invoke(task.id, req.id) },
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Checkbox(
                                                            checked = req.isChecked,
                                                            onCheckedChange = { onToggleRequirement?.invoke(task.id, req.id) },
                                                            colors = CheckboxDefaults.colors(checkedColor = ChispaSuccess),
                                                        )
                                                        Text(
                                                            text = req.text,
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                color = if (req.isChecked) ChispaInkMuted else ChispaInk,
                                                                textDecoration = if (req.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                                            ),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (meta != null) {
                                            TaskMetricsSummaryCard(metadata = meta, nowMs = nowMs)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Modal in-box (NUNCA usa AlertDialog nativo — corrige crash no overlay!)
        TaskEditorInBoxOverlay(
            visible = showCreateComplex || editingTask != null,
            editingTask = editingTask,
            metadata = editingTask?.let { taskMetadataById[it.id] },
            nowMs = nowMs,
            initialTitle = if (editingTask == null) quickTitle else "",
            initialExpanded = showCreateComplex && editingTask == null,
            onDismiss = {
                editingTask = null
                showCreateComplex = false
            },
            onSave = { payload ->
                val target = editingTask
                if (target != null) {
                    if (onUpdateTaskRich != null) {
                        onUpdateTaskRich(target.id, payload)
                    } else {
                        onUpdateTask(target.id, payload.title, payload.description, payload.priority)
                    }
                    editingTask = null
                } else {
                    if (onCreateTaskRich != null) {
                        onCreateTaskRich(payload)
                    } else {
                        onCreateTask(payload.title, payload.description, payload.priority)
                    }
                    quickTitle = ""
                    showCreateComplex = false
                }
            },
        )

        // Modal in-box Modo Diário · Sermão · Backtime
        TaskDailyAlarmSermonOverlay(
            visible = showDailySermonOverlay,
            dailyMode = dailyMode,
            sermonMode = sermonMode,
            onDismiss = { showDailySermonOverlay = false },
            onSave = { nextDaily, nextSermon ->
                onSaveDailyMode?.invoke(nextDaily)
                onSaveSermonMode?.invoke(nextSermon)
                if (nextDaily.enabled) filter = TaskFilter.DAILY
            },
            onTestNow = { nextDaily, nextSermon ->
                onTestAlarmOrSermon?.invoke(nextDaily, nextSermon)
            },
            backtime = backtime,
            onSaveBacktime = onSaveBacktime,
            onTestBacktime = onTestBacktime,
        )
    }
}

@Composable
private fun TinyMetaPill(
    text: String,
    bg: Color,
    ink: Color,
) {
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = ink,
                fontFamily = MonoFontFamily,
                fontSize = 9.5.sp,
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
        )
    }
}

