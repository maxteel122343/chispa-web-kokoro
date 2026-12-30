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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.drawBehind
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
import com.example.lousa.data.ActiveCheckSession
import com.example.lousa.data.BacktimePendingSession
import com.example.lousa.data.SmartAlarmSession
import com.example.lousa.data.SmartAlarmStage
import com.example.lousa.data.TaskAlarmBanner
import com.example.lousa.data.formatRepeatShort
import com.example.lousa.data.formatStepTimeLeft
import com.example.lousa.model.BacktimeSettings
import com.example.lousa.model.DailyModeSettings
import com.example.lousa.model.DailyPack
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.RequirementType
import com.example.lousa.model.SermonModeSettings
import com.example.lousa.model.SmartAlarmSettings
import com.example.lousa.model.isPackExpired
import com.example.lousa.model.packDaysRemaining
import com.example.lousa.model.TaskCategory
import com.example.lousa.model.TaskLockConfig
import com.example.lousa.model.TaskPointsEngine
import com.example.lousa.model.TaskPointsSummary
import com.example.lousa.model.TaskScheduleType
import com.example.lousa.model.TaskSubcategory
import com.example.lousa.model.WeekScheduleProposal
import com.example.lousa.model.computeIncomingLinks
import com.example.lousa.model.computeSubtaskProgress
import com.example.lousa.model.formatClockTimeOrDate
import com.example.lousa.model.formatDeadlineShort
import com.example.lousa.model.formatDurationFriendly
import com.example.lousa.model.formatElapsedTimerClock
import com.example.lousa.model.formatIsoDateShortBr
import com.example.lousa.model.formatLinkTriggerLabel
import com.example.lousa.model.formatLousaDate
import com.example.lousa.model.formatLousaDuration
import com.example.lousa.model.formatShortDateTime
import com.example.lousa.model.formatShortNegativeIdle
import com.example.lousa.model.resolveCategoryDisplayLabel
import com.example.lousa.model.resolveEffectiveCategoryColorArgb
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
    latencyDebugText: String? = null,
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
            if (!latencyDebugText.isNullOrBlank()) {
                Surface(
                    color = Color.White.copy(alpha = 0.07f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.testTag("voice_latency_debug_badge"),
                ) {
                    Text(
                        text = latencyDebugText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp,
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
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
    IN_PROGRESS("Em curso"),
    DAILY("Modo Diário"),
    SHOWCASE("Vitrine"),
    DONE("Concluídas"),
    ALL("Todas"),
}

private enum class CategoryStatusFilter(val label: String) {
    OPEN("Pendentes"),
    ALL("Todas"),
    DONE("Concluídas"),
}

@OptIn(ExperimentalLayoutApi::class)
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
    smartAlarm: SmartAlarmSettings = SmartAlarmSettings(),
    smartAlarmSession: SmartAlarmSession? = null,
    activeCheckSession: ActiveCheckSession? = null,
    onSaveSmartAlarm: ((SmartAlarmSettings) -> Unit)? = null,
    onTestSmartAlarm: ((SmartAlarmSettings) -> Unit)? = null,
    onReplySmartAlarm: ((String) -> Unit)? = null,
    onDismissSmartAlarm: (() -> Unit)? = null,
    onStopNotification: (() -> Unit)? = null,
    onCompleteCheckStep: (() -> Unit)? = null,
    onDismissCheckSession: (() -> Unit)? = null,
    onStartTask: ((String) -> Unit)? = null,
    onPauseTask: ((String) -> Unit)? = null,
    onMarkCompleted: ((String) -> Unit)? = null,
    onMarkNotCompleted: ((String) -> Unit)? = null,
    onToggleTaskAlarm: ((String, String?) -> Unit)? = null,
    pendingWeekProposal: WeekScheduleProposal? = null,
    onConfirmWeekProposal: (() -> Unit)? = null,
    onDismissWeekProposal: (() -> Unit)? = null,
    categories: List<TaskCategory> = emptyList(),
    subcategories: List<TaskSubcategory> = emptyList(),
    onCreateCategory: ((String, Long) -> TaskCategory)? = null,
    onCreateSubcategory: ((String, String, Long) -> TaskSubcategory)? = null,
    onDeleteCategory: ((String) -> Unit)? = null,
    onDeleteSubcategory: ((String) -> Unit)? = null,
    onCreateSubtask: ((parentTaskId: String, title: String) -> Unit)? = null,
    dailyPacks: List<DailyPack> = emptyList(),
    activeDailyPackId: String? = null,
    onCreateDailyPack: ((name: String, taskIds: List<String>, durationDays: Int) -> Unit)? = null,
    onUpdateDailyPack: ((id: String, name: String, taskIds: List<String>, durationDays: Int) -> Unit)? = null,
    onDeleteDailyPack: ((id: String) -> Unit)? = null,
    onActivateDailyPack: ((id: String) -> Unit)? = null,
    onDeactivateDailyPackToDefault: (() -> Unit)? = null,
    pinnedFilterTab: String? = null,
    taskOrderByTab: Map<String, List<String>> = emptyMap(),
    onSetPinnedFilterTab: ((String?) -> Unit)? = null,
    onToggleTaskPinned: ((String) -> Unit)? = null,
    onAssignTaskCategory: ((taskId: String, categoryId: String?, subcategoryId: String?) -> Unit)? = null,
    onMoveTaskInTabOrder: ((tabKey: String, visibleTaskIds: List<String>, taskId: String, direction: Int) -> Unit)? = null,
    pointsSummary: TaskPointsSummary = TaskPointsSummary(),
    onAddRequirement: ((taskId: String, text: String, type: RequirementType) -> Unit)? = null,
    onRemoveRequirement: ((taskId: String, requirementId: String) -> Unit)? = null,
    onAddImprovementNote: ((taskId: String, text: String) -> Unit)? = null,
    onRemoveImprovementNote: ((taskId: String, noteId: String) -> Unit)? = null,
    onUnlockTask: ((taskId: String) -> Boolean)? = null,
    onPostponeTask: ((taskId: String) -> Unit)? = null,
    onUpdateLockConfig: ((taskId: String, config: TaskLockConfig) -> Unit)? = null,
) {
    var filter by remember {
        val pinned = pinnedFilterTab
        mutableStateOf(
            when (pinned) {
                "OPEN" -> TaskFilter.OPEN
                "IN_PROGRESS" -> TaskFilter.IN_PROGRESS
                "DAILY" -> TaskFilter.DAILY
                "SHOWCASE" -> TaskFilter.SHOWCASE
                "DONE" -> TaskFilter.DONE
                "ALL" -> TaskFilter.ALL
                else -> if (dailyMode.enabled) TaskFilter.DAILY else TaskFilter.OPEN
            },
        )
    }
    var selectedCategoryId by remember {
        val pinnedCat = pinnedFilterTab
            ?.takeIf { it.startsWith("CAT:") }
            ?.removePrefix("CAT:")
            ?.takeIf { id -> categories.any { it.id == id } }
        mutableStateOf(pinnedCat)
    }
    var categoryStatusFilter by remember { mutableStateOf(CategoryStatusFilter.OPEN) }
    var showCreateCategoryOverlay by remember { mutableStateOf(false) }
    var movingCategoryTask by remember { mutableStateOf<TaskItemEntity?>(null) }
    var confirmDeleteCatId by remember { mutableStateOf<String?>(null) }
    var quickTitle by remember { mutableStateOf("") }
    var editingTask by remember { mutableStateOf<TaskItemEntity?>(null) }
    var showCreateComplex by remember { mutableStateOf(false) }
    var showDailySermonOverlay by remember { mutableStateOf(false) }
    var showCalendarOverlay by remember { mutableStateOf(false) }
    var calendarPrefillDateIso by remember { mutableStateOf<String?>(null) }
    var calendarPrefillStartTime by remember { mutableStateOf<String?>(null) }
    val expandedTaskIds = remember { mutableStateListOf<String>() }
    val expandedReqTaskIds = remember { mutableStateListOf<String>() }
    var showPointsHistory by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Se a categoria selecionada for excluída, volta para Pendentes
    LaunchedEffect(categories, selectedCategoryId) {
        if (selectedCategoryId != null && categories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = null
        }
    }

    val activeTabKey = remember(filter, selectedCategoryId) {
        selectedCategoryId?.let { "CAT:$it" } ?: filter.name
    }
    val selectedCategory = remember(categories, selectedCategoryId) {
        selectedCategoryId?.let { id -> categories.firstOrNull { it.id == id } }
    }

    val anyTimerRunning = remember(taskMetadataById) {
        taskMetadataById.values.any { it.isTimerRunning }
    }
    LaunchedEffect(tasks.isNotEmpty(), expandedTaskIds.size, editingTask != null, backtime.enabled, activeCheckSession != null, anyTimerRunning) {
        while (tasks.isNotEmpty() || expandedTaskIds.isNotEmpty() || editingTask != null || backtime.enabled || activeCheckSession != null || anyTimerRunning) {
            nowMs = System.currentTimeMillis()
            delay(if (anyTimerRunning) 500L else 1000L)
        }
    }

    val todayIso = remember(nowMs / 60_000L) { todayIsoDate(nowMs) }
    val activeDailyPack = remember(dailyPacks, activeDailyPackId) {
        activeDailyPackId?.let { id -> dailyPacks.firstOrNull { it.id == id } }
    }
    val dailyMatchedTasks = remember(tasks, taskMetadataById, dailyTaskIds, dailyMode, activeDailyPack, todayIso) {
        if (activeDailyPack != null) {
            val packIdSet = activeDailyPack.taskIds.toSet()
            tasks.filter { it.id in packIdSet }
        } else if (dailyTaskIds.isNotEmpty()) {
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

    val filteredTasks = remember(
        tasks,
        taskMetadataById,
        filter,
        selectedCategoryId,
        categoryStatusFilter,
        dailyMatchedTasks,
        activeTabKey,
        taskOrderByTab,
    ) {
        val baseList = if (selectedCategoryId != null) {
            tasks.filter { t ->
                val meta = taskMetadataById[t.id]
                val matchesCat = meta?.categoryId == selectedCategoryId
                val matchesStatus = when (categoryStatusFilter) {
                    CategoryStatusFilter.OPEN -> !t.isCompleted
                    CategoryStatusFilter.DONE -> t.isCompleted
                    CategoryStatusFilter.ALL -> true
                }
                matchesCat && matchesStatus
            }
        } else {
            when (filter) {
                TaskFilter.OPEN -> tasks.filter { !it.isCompleted }
                TaskFilter.IN_PROGRESS -> tasks.filter { TaskPointsEngine.isInProgressTab(taskMetadataById[it.id]) }
                TaskFilter.DAILY -> dailyMatchedTasks
                TaskFilter.SHOWCASE -> tasks.filter {
                    val m = taskMetadataById[it.id]
                    m?.lockConfig?.isShowcaseItem == true || m?.lockConfig?.isLocked == true
                }
                TaskFilter.DONE -> tasks.filter { it.isCompleted }
                TaskFilter.ALL -> tasks
            }
        }
        val orderList = taskOrderByTab[activeTabKey].orEmpty()
        val orderIndex = orderList.withIndex().associate { it.value to it.index }
        baseList.sortedWith(
            compareByDescending<TaskItemEntity> { taskMetadataById[it.id]?.isPinned == true }
                .thenBy { orderIndex[it.id] ?: Int.MAX_VALUE },
        )
    }
    val visibleTaskIds = remember(filteredTasks) { filteredTasks.map { it.id } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Card compacto de saldo de pontos e histórico recente
            item(key = "header_points_summary") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ChispaSurface,
                    border = BorderStroke(1.dp, ChispaBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPointsHistory = !showPointsHistory }
                        .testTag("points_summary_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "${pointsSummary.balance} pts",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (pointsSummary.balance >= 0) ChispaSparkDark else ChispaDanger,
                                    ),
                                )
                                Text(
                                    text = "+${pointsSummary.totalEarned}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = ChispaSuccess,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                Text(
                                    text = "-${pointsSummary.totalLost}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = ChispaDanger,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                            Icon(
                                imageVector = if (showPointsHistory) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showPointsHistory) "Ocultar histórico de pontos" else "Ver histórico de pontos",
                                tint = ChispaInkMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (showPointsHistory && pointsSummary.recentEvents.isNotEmpty()) {
                            HorizontalDivider(color = ChispaBorder.copy(alpha = 0.6f))
                            pointsSummary.recentEvents.takeLast(6).reversed().forEach { ev ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = ev.reason,
                                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = if (ev.delta >= 0) "+${ev.delta}" else "${ev.delta}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = if (ev.delta >= 0) ChispaSuccess else ChispaDanger,
                                        ),
                                    )
                                }
                            }
                        } else if (showPointsHistory) {
                            Text(
                                text = "Nenhum evento de pontos ainda.",
                                style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                            )
                        }
                    }
                }
            }

            // Banner de Alarme / Modo Sermão ativo
            if (smartAlarmSession != null) {
                item(key = "header_smart_alarm_card") {
                    var smartInput by remember(smartAlarmSession.id) { mutableStateOf("") }
                    val stageBadge = when (smartAlarmSession.stage) {
                        SmartAlarmStage.CALLING_ATTENTION -> "Chamada ${smartAlarmSession.voiceAttempt}/3"
                        SmartAlarmStage.GUIDED_CONVERSATION -> "Conversando"
                        SmartAlarmStage.CONFIRM_EXIT -> "Confirmar saída"
                        SmartAlarmStage.WAITING_STEPS_DECISION -> "Dividir em passos?"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (smartAlarmSession.stage == SmartAlarmStage.CALLING_ATTENTION) Color(0xFFFFEFEA) else ChispaSparkSoft.copy(alpha = 0.72f),
                        border = BorderStroke(
                            1.dp,
                            if (smartAlarmSession.stage == SmartAlarmStage.CALLING_ATTENTION) ChispaDanger.copy(alpha = 0.65f) else ChispaSpark,
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("smart_alarm_active_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    Icon(
                                        Icons.Default.Alarm,
                                        contentDescription = null,
                                        tint = if (smartAlarmSession.stage == SmartAlarmStage.CALLING_ATTENTION) ChispaDanger else ChispaSparkDark,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "Alarme Inteligente · $stageBadge",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = if (smartAlarmSession.stage == SmartAlarmStage.CALLING_ATTENTION) ChispaDanger else ChispaSparkDark,
                                            ),
                                        )
                                        Text(
                                            text = smartAlarmSession.taskTitle,
                                            style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDismissSmartAlarm?.invoke() },
                                    modifier = Modifier.testTag("smart_alarm_dismiss_button"),
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Dispensar alarme", tint = ChispaInkSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                text = smartAlarmSession.lastSpokenMessage,
                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (smartAlarmSession.stage == SmartAlarmStage.CALLING_ATTENTION) {
                                    OutlinedButton(
                                        onClick = { onReplySmartAlarm?.invoke("Ok, já ouvi") },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("smart_alarm_ack_button"),
                                    ) {
                                        Text("Ok, já ouvi", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                } else if (smartAlarmSession.stage == SmartAlarmStage.GUIDED_CONVERSATION) {
                                    Button(
                                        onClick = { onReplySmartAlarm?.invoke("Sim, pode iniciar") },
                                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("smart_alarm_start_button"),
                                    ) {
                                        Text("Iniciar agora", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onReplySmartAlarm?.invoke("Já entendi") },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Já entendi", fontSize = 11.sp)
                                    }
                                } else if (smartAlarmSession.stage == SmartAlarmStage.WAITING_STEPS_DECISION) {
                                    Button(
                                        onClick = { onReplySmartAlarm?.invoke("Sim, organiza em ${smartAlarmSession.defaultCheckSteps} passos") },
                                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Sim, ${smartAlarmSession.defaultCheckSteps} passos", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else if (smartAlarmSession.stage == SmartAlarmStage.CONFIRM_EXIT) {
                                    Button(
                                        onClick = { onReplySmartAlarm?.invoke("Sim, parar por aqui") },
                                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Sim, encerrar", color = Color.White, fontSize = 11.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onStopNotification?.invoke() ?: onDismissSmartAlarm?.invoke() },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("smart_alarm_stop_notification_button"),
                                ) {
                                    Text("Parar notificação", fontSize = 11.sp, color = ChispaDanger, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { onDismissSmartAlarm?.invoke() },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Dispensar", fontSize = 11.sp, color = ChispaInkSecondary)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = smartInput,
                                    onValueChange = { smartInput = it },
                                    placeholder = { Text("Responder à IA…") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).testTag("smart_alarm_reply_input"),
                                )
                                Button(
                                    onClick = {
                                        val clean = smartInput.trim()
                                        if (clean.isNotEmpty()) {
                                            smartInput = ""
                                            onReplySmartAlarm?.invoke(clean)
                                        }
                                    },
                                    enabled = smartInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("smart_alarm_reply_send"),
                                ) {
                                    Text("Enviar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else if (alarmBanner != null) {
                item(key = "header_alarm_banner") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (alarmBanner.isSermon) Color(0xFFFFEFEA) else ChispaAmberSoft,
                    border = BorderStroke(1.dp, if (alarmBanner.isSermon) ChispaDanger.copy(alpha = 0.6f) else ChispaAmber),
                    modifier = Modifier.fillMaxWidth().testTag("task_alarm_banner"),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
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
                                onClick = { onStopNotification?.invoke() ?: onDismissAlarmBanner?.invoke() },
                                modifier = Modifier.testTag("task_alarm_banner_dismiss"),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Parar notificação", tint = ChispaInkSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            OutlinedButton(
                                onClick = { onStopNotification?.invoke() ?: onDismissAlarmBanner?.invoke() },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("banner_stop_notification_button"),
                            ) {
                                Text("Parar notificação", fontSize = 11.sp, color = ChispaDanger, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                }
            }

            // Card do Modo Check ativo (etapa por etapa)
            if (activeCheckSession != null) {
                item(key = "header_active_check_card") {
                    val step = activeCheckSession.currentStep
                    val timeLeft = step?.let { formatStepTimeLeft(it.dueAtMs, nowMs) } ?: "-"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ChispaSuccessSoft.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, ChispaSuccess.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().testTag("active_check_session_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Modo Check · Etapa ${activeCheckSession.currentStepIndex + 1}/${activeCheckSession.steps.size} ($timeLeft)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = ChispaSuccess),
                                    )
                                    Text(
                                        text = activeCheckSession.taskTitle,
                                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onDismissCheckSession?.invoke() },
                                    modifier = Modifier.testTag("check_session_dismiss"),
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Encerrar Modo Check", tint = ChispaInkSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                            if (step != null) {
                                Text(
                                    text = step.label,
                                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk, fontWeight = FontWeight.Medium),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onCompleteCheckStep?.invoke() },
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSuccess),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("check_step_done_button"),
                                ) {
                                    Text("Etapa feita", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onDismissCheckSession?.invoke() },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Encerrar", fontSize = 11.5.sp, color = ChispaInkSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Card enxuto do Modo Backtime (pergunta curta + resposta + retorno com 1 único dado)
            if (backtimeSession != null) {
                item(key = "header_backtime_card") {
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
            }

            // Card de confirmação da proposta semanal da IA
            if (pendingWeekProposal != null) {
                item(key = "header_week_proposal_card") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RoutineSoftColor,
                        border = BorderStroke(1.dp, RoutineAccentColor.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().testTag("week_schedule_proposal_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Proposta de agenda semanal (${pendingWeekProposal.slots.size})",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = RoutineAccentColor,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                IconButton(onClick = { onDismissWeekProposal?.invoke() }) {
                                    Icon(Icons.Default.Close, contentDescription = "Descartar proposta", tint = ChispaInkSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            pendingWeekProposal.slots.take(6).forEach { slot ->
                                Text(
                                    text = "• ${slot.taskTitle} — ${formatIsoDateShortBr(slot.dateIso)} às ${slot.startTimeText} (${slot.durationMinutes} min)",
                                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaInk),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (pendingWeekProposal.fixedPreservedCount > 0 || pendingWeekProposal.routineCount > 0) {
                                Text(
                                    text = "Preserva ${pendingWeekProposal.fixedPreservedCount} fixa(s) e ${pendingWeekProposal.routineCount} rotina(s).",
                                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onConfirmWeekProposal?.invoke() },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoutineAccentColor),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_week_proposal_button"),
                                ) {
                                    Text("Confirmar agendamento", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onDismissWeekProposal?.invoke() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("cancel_week_proposal_button"),
                                ) {
                                    Text("Cancelar", fontSize = 11.5.sp, color = ChispaInkSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Barra compacta de Modo Diário · Alarmes · Modo Sermão · Backtime + botão Agendar (Calendário)
            item(key = "header_daily_sermon_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
                    .weight(1f)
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
                        val headerModeText = when {
                            activeDailyPack != null && isPackExpired(activeDailyPack, nowMs) ->
                                "Pack: ${activeDailyPack.name} · Finalizado"
                            activeDailyPack != null ->
                                "Pack: ${activeDailyPack.name} · ${packDaysRemaining(activeDailyPack, nowMs)}d rest."
                            dailyMode.enabled -> "Diário: Padrão (${dailyMode.tasksPerDay}/dia)"
                            else -> "Diário · Packs · Sermão"
                        }
                        Text(
                            text = headerModeText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (activeDailyPack != null || dailyMode.enabled) ChispaSparkDark else ChispaInk,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                        )
                        if (backtime.enabled) {
                            val nextLabel = backtime.nextTriggerAtMs(nowMs)?.let { nextMs ->
                                if (nextMs <= nowMs) "agora" else formatClockTimeOrDate(nextMs, nowMs)
                            }
                            TinyMetaPill(
                                text = if (nextLabel != null) "Backtime ${backtime.intervalHours}h · Próx. $nextLabel" else "Backtime ${backtime.intervalHours}h",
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
                        if (smartAlarm.checkModeEnabled) {
                            TinyMetaPill(
                                text = "Check ${smartAlarm.checkDefaultSteps}p · ${formatRepeatShort(smartAlarm.soundRepeatMinutes)}",
                                bg = ChispaSuccessSoft,
                                ink = ChispaSuccess,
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
            Surface(
                onClick = { showCalendarOverlay = true },
                shape = RoundedCornerShape(12.dp),
                color = RoutineSoftColor,
                border = BorderStroke(1.dp, RoutineAccentColor.copy(alpha = 0.55f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("open_calendar_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Abrir calendário de agendamento",
                        tint = RoutineAccentColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Agendar",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = RoutineAccentColor,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
            }
            }
            }

            if (activeDailyPack != null) {
                item(key = "active_daily_pack_banner") {
                    ActivePackSummaryBanner(
                        pack = activeDailyPack,
                        tasks = tasks,
                        nowMs = nowMs,
                        onOpenPacksManager = { showDailySermonOverlay = true },
                        onRestartPack = { onActivateDailyPack?.invoke(activeDailyPack.id) },
                        onSwitchToDefault = { onDeactivateDailyPackToDefault?.invoke() },
                    )
                }
            }

            // Quick create (modo simples padrão + botão expandir para modo completo)
            item(key = "header_quick_create") {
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
            }

            // Filter row: abas padrão + abas de Categorias salvas + ícone "+" para criar categoria
            item(key = "header_filter_chips") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TaskFilter.entries.forEach { f ->
                            val count = when (f) {
                                TaskFilter.OPEN -> tasks.count { !it.isCompleted }
                                TaskFilter.IN_PROGRESS -> tasks.count { TaskPointsEngine.isInProgressTab(taskMetadataById[it.id]) }
                                TaskFilter.DAILY -> dailyMatchedTasks.size
                                TaskFilter.SHOWCASE -> tasks.count {
                                    val m = taskMetadataById[it.id]
                                    m?.lockConfig?.isShowcaseItem == true || m?.lockConfig?.isLocked == true
                                }
                                TaskFilter.DONE -> tasks.count { it.isCompleted }
                                TaskFilter.ALL -> tasks.size
                            }
                            val isTabSelected = selectedCategoryId == null && filter == f
                            val isTabPinned = pinnedFilterTab == f.name
                            FilterChip(
                                selected = isTabSelected,
                                onClick = {
                                    selectedCategoryId = null
                                    filter = f
                                },
                                leadingIcon = if (isTabPinned) {
                                    {
                                        Icon(
                                            Icons.Default.PushPin,
                                            contentDescription = "Aba fixada",
                                            tint = if (isTabSelected) ChispaSparkDark else ChispaAmberDark,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = { Text("${f.label} ($count)", fontSize = 11.5.sp) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("task_filter_${f.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChispaSparkSoft,
                                    selectedLabelColor = ChispaSparkDark,
                                ),
                            )
                        }

                        // Abas de Categorias salvas
                        categories.forEach { cat ->
                            val catColor = Color(cat.colorArgb)
                            val catCount = tasks.count { t ->
                                val matchesCat = taskMetadataById[t.id]?.categoryId == cat.id
                                matchesCat && when (categoryStatusFilter) {
                                    CategoryStatusFilter.OPEN -> !t.isCompleted
                                    CategoryStatusFilter.DONE -> t.isCompleted
                                    CategoryStatusFilter.ALL -> true
                                }
                            }
                            val isCatSelected = selectedCategoryId == cat.id
                            val isCatPinned = pinnedFilterTab == "CAT:${cat.id}"
                            FilterChip(
                                selected = isCatSelected,
                                onClick = { selectedCategoryId = cat.id },
                                leadingIcon = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        if (isCatPinned) {
                                            Icon(
                                                Icons.Default.PushPin,
                                                contentDescription = "Aba fixada",
                                                tint = catColor,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(catColor),
                                        )
                                    }
                                },
                                label = { Text("${cat.name} ($catCount)", fontSize = 11.5.sp) },
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isCatSelected,
                                    borderColor = catColor.copy(alpha = 0.45f),
                                    selectedBorderColor = catColor,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("task_filter_cat_${cat.id}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = catColor.copy(alpha = 0.2f),
                                    selectedLabelColor = ChispaInk,
                                ),
                            )
                        }

                        // Botão "+" para criar nova aba de Categoria
                        Surface(
                            onClick = { showCreateCategoryOverlay = true },
                            shape = RoundedCornerShape(10.dp),
                            color = ChispaSurface,
                            border = BorderStroke(1.dp, ChispaSpark.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("task_filter_add_category"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = "Criar categoria",
                                    tint = ChispaSparkDark,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Categoria",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = ChispaSparkDark,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                    }

                    // Linha contextual: Fixar aba atual + filtro combinado Categoria + Pendentes/Todas/Concluídas
                    val isCurrentPinned = pinnedFilterTab == activeTabKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selectedCategory != null) {
                            val scColor = Color(selectedCategory.colorArgb)
                            CategoryStatusFilter.entries.forEach { sf ->
                                FilterChip(
                                    selected = categoryStatusFilter == sf,
                                    onClick = { categoryStatusFilter = sf },
                                    label = { Text(sf.label, fontSize = 10.5.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("task_cat_status_${sf.name.lowercase()}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = scColor.copy(alpha = 0.22f),
                                        selectedLabelColor = ChispaInk,
                                    ),
                                )
                            }
                        }
                        if (onSetPinnedFilterTab != null) {
                            FilterChip(
                                selected = isCurrentPinned,
                                onClick = { onSetPinnedFilterTab(activeTabKey) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.PushPin,
                                        contentDescription = null,
                                        tint = if (isCurrentPinned) ChispaAmberText else ChispaInkSecondary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (isCurrentPinned) "Aba fixada" else "Fixar aba",
                                        fontSize = 10.5.sp,
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("task_pin_current_tab_button"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChispaAmberSoft,
                                    selectedLabelColor = ChispaAmberText,
                                ),
                            )
                        }
                        if (selectedCategory != null && onDeleteCategory != null) {
                            if (confirmDeleteCatId == selectedCategory.id) {
                                TextButton(
                                    onClick = {
                                        onDeleteCategory(selectedCategory.id)
                                        confirmDeleteCatId = null
                                        selectedCategoryId = null
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Confirmar excluir", color = ChispaDanger, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                TextButton(
                                    onClick = { confirmDeleteCatId = null },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Cancelar", color = ChispaInkSecondary, fontSize = 11.sp)
                                }
                            } else {
                                IconButton(
                                    onClick = { confirmDeleteCatId = selectedCategory.id },
                                    modifier = Modifier.testTag("task_delete_selected_category"),
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Excluir categoria ${selectedCategory.name}",
                                        tint = ChispaDanger,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item(key = "empty_tasks_state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = when {
                            selectedCategory != null -> "Nenhuma tarefa em \"${selectedCategory.name}\" (${categoryStatusFilter.label.lowercase()})."
                            filter == TaskFilter.OPEN -> "Nenhuma tarefa pendente. Crie acima ou fale no microfone."
                            filter == TaskFilter.IN_PROGRESS -> "Nenhuma tarefa em curso. Marque um requisito ou inicie e pause uma tarefa."
                            filter == TaskFilter.DAILY -> "Nenhuma tarefa selecionada para hoje. Ative o Modo Diário ou crie uma tarefa."
                            filter == TaskFilter.SHOWCASE -> "Nenhuma tarefa na vitrine ainda. Edite uma tarefa para colocá-la na vitrine."
                            filter == TaskFilter.DONE -> "Nenhuma tarefa concluída ainda."
                            else -> "Sua lista está vazia."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                        textAlign = TextAlign.Center,
                    )
                }
                }
            } else {
                itemsIndexed(filteredTasks, key = { _, it -> it.id }) { idx, task ->
                        val priority = TaskPriority.fromName(task.priority)
                        val meta = taskMetadataById[task.id]
                        val isTaskPinned = meta?.isPinned == true
                        val canMoveUp = idx > 0 && (taskMetadataById[filteredTasks[idx - 1].id]?.isPinned == true) == isTaskPinned
                        val canMoveDown = idx < filteredTasks.lastIndex && (taskMetadataById[filteredTasks[idx + 1].id]?.isPinned == true) == isTaskPinned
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

                        val isRoutine = meta?.recurrence?.isRoutine == true
                        val routineShortText = meta?.recurrence?.shortLabel().orEmpty()
                        val isRunning = meta?.isTimerRunning == true
                        val isLocked = meta?.lockConfig?.isLocked == true
                        val unlockCost = meta?.lockConfig?.unlockCostPoints ?: 0
                        val missingUnlockPts = TaskPointsEngine.missingPointsToUnlock(pointsSummary.balance, unlockCost)
                        val nearLock = meta?.let { TaskPointsEngine.nearLockInfo(it, nowMs) }
                        val isReqExpanded = task.id in expandedReqTaskIds
                        val elapsedMs = meta?.currentElapsedMs(nowMs) ?: 0L
                        val hasPausedElapsed = !isRunning && elapsedMs > 0L
                        val elapsedClock = if (isRunning || hasPausedElapsed) {
                            formatElapsedTimerClock(elapsedMs)
                        } else {
                            ""
                        }
                        val catColorArgb = resolveEffectiveCategoryColorArgb(meta, categories, subcategories)
                        val catColor = catColorArgb?.let { Color(it) }
                        val catLabel = resolveCategoryDisplayLabel(meta, categories, subcategories)
                        val deadlineTxt = meta?.let {
                            formatDeadlineShort(it.deadlineAtMs, it.deadlineDateIso, it.deadlineTimeText)
                        }.orEmpty()
                        val subtaskProgress = remember(task.id, tasks, taskMetadataById) {
                            computeSubtaskProgress(task.id, tasks, taskMetadataById)
                        }
                        val parentTitle = remember(meta?.parentTaskId, tasks) {
                            meta?.parentTaskId?.let { pid -> tasks.firstOrNull { it.id == pid && !it.isDeleted }?.title }
                        }
                        val outgoingLinks = remember(meta) {
                            if (meta?.linkingEnabled == true) meta.links else emptyList()
                        }
                        val incomingLinks = remember(task.id, taskMetadataById) {
                            computeIncomingLinks(task.id, taskMetadataById)
                        }

                        Surface(
                            color = ChispaSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (catColor != null || meta?.isTimerRunning == true || isTaskPinned) 1.3.dp else 1.dp,
                                color = when {
                                    meta?.isTimerRunning == true -> ChispaSuccess.copy(alpha = 0.7f)
                                    isTaskPinned -> ChispaAmber.copy(alpha = 0.75f)
                                    catColor != null -> catColor.copy(alpha = 0.5f)
                                    isRoutine -> RoutineAccentColor.copy(alpha = 0.45f)
                                    else -> ChispaBorder
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawBehind {
                                        if (catColor != null) {
                                            drawRect(
                                                color = catColor,
                                                topLeft = Offset.Zero,
                                                size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height),
                                            )
                                        }
                                    }
                                    .padding(start = if (catColor != null) 4.dp else 0.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp),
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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                                modifier = Modifier.weight(1f),
                                            )
                                            if ((isRunning || hasPausedElapsed) && elapsedClock.isNotEmpty()) {
                                                Surface(
                                                    color = if (isRunning) ChispaSuccessSoft else ChispaAmberSoft,
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isRunning) ChispaSuccess.copy(alpha = 0.55f) else ChispaAmberDark.copy(alpha = 0.45f),
                                                    ),
                                                    modifier = Modifier.testTag("task_running_timer_${task.id}"),
                                                ) {
                                                    Text(
                                                        text = if (isRunning) "▶ $elapsedClock" else "⏸ $elapsedClock",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = MonoFontFamily,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isRunning) ChispaSuccess else ChispaAmberText,
                                                            fontSize = 11.sp,
                                                        ),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        // Chips obrigatórios em TODA task (prioridade + rotina + fixo/relativo + alarme + métricas)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            TinyMetaPill(text = priority.label, bg = badgeBg, ink = badgeInk)
                                            if (isTaskPinned) {
                                                TinyMetaPill(
                                                    text = "📌 Fixada",
                                                    bg = ChispaAmberSoft,
                                                    ink = ChispaAmberText,
                                                )
                                            }
                                            if (catLabel.isNotEmpty() && catColor != null) {
                                                TinyMetaPill(
                                                    text = catLabel,
                                                    bg = catColor.copy(alpha = 0.16f),
                                                    ink = catColor,
                                                )
                                            }
                                            if (parentTitle != null) {
                                                TinyMetaPill(
                                                    text = "Filha de: $parentTitle",
                                                    bg = ChispaSparkSoft,
                                                    ink = ChispaSparkDark,
                                                )
                                            }
                                            if (outgoingLinks.isNotEmpty()) {
                                                TinyMetaPill(
                                                    text = "Linka ${outgoingLinks.size}",
                                                    bg = Color(0xFFE3F2F6),
                                                    ink = RoutineAccentColor,
                                                )
                                            }
                                            if (incomingLinks.isNotEmpty()) {
                                                TinyMetaPill(
                                                    text = "Linkada por ${incomingLinks.size}",
                                                    bg = ChispaCream,
                                                    ink = ChispaInkSecondary,
                                                )
                                            }
                                            if (deadlineTxt.isNotEmpty()) {
                                                TinyMetaPill(
                                                    text = "Prazo:$deadlineTxt",
                                                    bg = ChispaAmberSoft,
                                                    ink = ChispaAmberText,
                                                )
                                            }
                                            if (isRoutine) {
                                                TinyMetaPill(
                                                    text = if (routineShortText.isNotBlank()) "Rotina · $routineShortText" else "Rotina",
                                                    bg = RoutineSoftColor,
                                                    ink = RoutineAccentColor,
                                                )
                                            }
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
                                                text = when {
                                                    isRunning -> "▶$elapsedClock"
                                                    hasPausedElapsed -> "⏸$elapsedClock"
                                                    else -> idleLabel
                                                },
                                                bg = when {
                                                    task.isCompleted -> ChispaCream
                                                    isRunning -> ChispaSuccessSoft
                                                    hasPausedElapsed -> ChispaAmberSoft
                                                    else -> ChispaDangerSoft
                                                },
                                                ink = when {
                                                    task.isCompleted -> ChispaInkMuted
                                                    isRunning -> ChispaSuccess
                                                    hasPausedElapsed -> ChispaAmberText
                                                    else -> ChispaDanger
                                                },
                                            )
                                            TinyMetaPill(text = "Exp:$expiresLabel", bg = ChispaCream, ink = ChispaInkMuted)
                                        }
                                        if (subtaskProgress != null) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("task_subtask_progress_${task.id}"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                LinearProgressIndicator(
                                                    progress = { subtaskProgress.fraction },
                                                    color = if (subtaskProgress.percent == 100) ChispaSuccess else ChispaSpark,
                                                    trackColor = ChispaBorder,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(5.dp)
                                                        .clip(RoundedCornerShape(999.dp)),
                                                )
                                                Text(
                                                    text = "${subtaskProgress.completedCount}/${subtaskProgress.totalCount} · ${subtaskProgress.percent}%",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = MonoFontFamily,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (subtaskProgress.percent == 100) ChispaSuccess else ChispaSparkDark,
                                                    ),
                                                )
                                            }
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
                                }

                                // Barra de ações dividida em 2 linhas sempre visíveis (sem scroll horizontal, todos ≥ 48.dp)
                                HorizontalDivider(
                                    color = ChispaBorder.copy(alpha = 0.55f),
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    // Grupo 1: Execução & edição (Play/Bloqueada, Pause, V, X, Adiar, Editar, Excluir) — sempre visíveis
                                    IconButton(
                                        onClick = {
                                            nowMs = System.currentTimeMillis()
                                            onStartTask?.invoke(task.id)
                                        },
                                        enabled = !isRunning,
                                        modifier = Modifier.testTag(if (isLocked) "task_locked_play_${task.id}" else "task_play_${task.id}"),
                                    ) {
                                        Surface(
                                            color = when {
                                                isLocked -> ChispaDangerSoft
                                                !isRunning -> ChispaSuccessSoft
                                                else -> ChispaCream
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            border = when {
                                                isLocked -> BorderStroke(1.dp, ChispaDanger.copy(alpha = 0.5f))
                                                !isRunning -> BorderStroke(1.dp, ChispaSuccess.copy(alpha = 0.4f))
                                                else -> null
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.PlayArrow,
                                                contentDescription = when {
                                                    isLocked -> "Tarefa bloqueada ($unlockCost pts)"
                                                    hasPausedElapsed -> "Retomar tarefa"
                                                    else -> "Iniciar tarefa"
                                                },
                                                tint = when {
                                                    isLocked -> ChispaDanger
                                                    !isRunning -> ChispaSuccess
                                                    else -> ChispaInkMuted.copy(alpha = 0.4f)
                                                },
                                                modifier = Modifier.padding(4.dp).size(18.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            nowMs = System.currentTimeMillis()
                                            onPauseTask?.invoke(task.id)
                                        },
                                        enabled = isRunning,
                                        modifier = Modifier.testTag("task_pause_${task.id}"),
                                    ) {
                                        Surface(
                                            color = if (isRunning) ChispaAmberSoft else ChispaCream,
                                            shape = RoundedCornerShape(8.dp),
                                            border = if (isRunning) BorderStroke(1.dp, ChispaAmberDark.copy(alpha = 0.45f)) else null,
                                        ) {
                                            Icon(
                                                Icons.Default.Pause,
                                                contentDescription = "Pausar tarefa",
                                                tint = if (isRunning) ChispaAmberDark else ChispaInkMuted.copy(alpha = 0.4f),
                                                modifier = Modifier.padding(4.dp).size(18.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onMarkCompleted?.invoke(task.id) ?: onToggleCompleted(task) },
                                        modifier = Modifier.testTag("task_mark_done_${task.id}"),
                                    ) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = "Marcar como concluída",
                                            tint = ChispaSuccess,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (onMarkNotCompleted != null) {
                                                onMarkNotCompleted(task.id)
                                            } else if (task.isCompleted) {
                                                onToggleCompleted(task)
                                            }
                                        },
                                        modifier = Modifier.testTag("task_mark_undone_${task.id}"),
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Marcar como não feita",
                                            tint = ChispaDanger,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    if (onPostponeTask != null && !task.isCompleted) {
                                        IconButton(
                                            onClick = { onPostponeTask(task.id) },
                                            modifier = Modifier.testTag("task_postpone_${task.id}"),
                                        ) {
                                            Icon(
                                                Icons.Default.Schedule,
                                                contentDescription = "Adiar tarefa (${TaskPointsEngine.PTS_POSTPONED} pts)",
                                                tint = ChispaAmberDark,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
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
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    // Grupo 2: Organização (Categoria, Fixar no topo, Subir, Descer) — sempre visíveis
                                    IconButton(
                                        onClick = { movingCategoryTask = task },
                                        modifier = Modifier.testTag("task_move_cat_${task.id}"),
                                    ) {
                                        Icon(
                                            Icons.Default.FolderOpen,
                                            contentDescription = "Mover para categoria ou subcategoria",
                                            tint = catColor ?: ChispaInkSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (onToggleTaskPinned != null) {
                                        IconButton(
                                            onClick = { onToggleTaskPinned(task.id) },
                                            modifier = Modifier.testTag("task_pin_${task.id}"),
                                        ) {
                                            Surface(
                                                color = if (isTaskPinned) ChispaAmberSoft else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.PushPin,
                                                    contentDescription = if (isTaskPinned) "Desafixar tarefa" else "Fixar tarefa no topo",
                                                    tint = if (isTaskPinned) ChispaAmberDark else ChispaInkSecondary,
                                                    modifier = Modifier.padding(4.dp).size(17.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (onMoveTaskInTabOrder != null && (canMoveUp || canMoveDown)) {
                                        IconButton(
                                            onClick = {
                                                onMoveTaskInTabOrder(activeTabKey, visibleTaskIds, task.id, -1)
                                            },
                                            enabled = canMoveUp,
                                            modifier = Modifier.testTag("task_move_up_${task.id}"),
                                        ) {
                                            Icon(
                                                Icons.Default.ArrowUpward,
                                                contentDescription = "Subir posição da tarefa",
                                                tint = if (canMoveUp) ChispaSparkDark else ChispaInkMuted.copy(alpha = 0.3f),
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onMoveTaskInTabOrder(activeTabKey, visibleTaskIds, task.id, +1)
                                            },
                                            enabled = canMoveDown,
                                            modifier = Modifier.testTag("task_move_down_${task.id}"),
                                        ) {
                                            Icon(
                                                Icons.Default.ArrowDownward,
                                                contentDescription = "Descer posição da tarefa",
                                                tint = if (canMoveDown) ChispaSparkDark else ChispaInkMuted.copy(alpha = 0.3f),
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                    }
                                }

                                // Badges de pontuação, bloqueio na vitrine e alerta de negativos
                                val lastDelta = meta?.lastPointsDelta
                                if (isLocked || nearLock?.isNearLock == true || (lastDelta != null && lastDelta != 0)) {
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (lastDelta != null && lastDelta != 0) {
                                            Surface(
                                                color = if (lastDelta > 0) ChispaSuccessSoft else ChispaDangerSoft,
                                                shape = RoundedCornerShape(999.dp),
                                            ) {
                                                Text(
                                                    text = if (lastDelta > 0) "+$lastDelta pts" else "$lastDelta pts",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = if (lastDelta > 0) ChispaSuccess else ChispaDanger,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        if (nearLock?.isNearLock == true) {
                                            Surface(
                                                color = ChispaAmberSoft,
                                                shape = RoundedCornerShape(999.dp),
                                            ) {
                                                Text(
                                                    text = "⚠ ${nearLock.currentNegatives}/${nearLock.threshold} neg. (${nearLock.windowDays}d)",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = ChispaAmberText,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 10.sp,
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        if (isLocked) {
                                            Surface(
                                                color = ChispaDangerSoft,
                                                shape = RoundedCornerShape(999.dp),
                                                border = BorderStroke(1.dp, ChispaDanger.copy(alpha = 0.4f)),
                                            ) {
                                                Text(
                                                    text = "🔒 $unlockCost pts" + if (missingUnlockPts > 0) " · faltam $missingUnlockPts" else " · pronto!",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = ChispaDanger,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp,
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                            if (onUnlockTask != null) {
                                                TextButton(
                                                    onClick = { onUnlockTask(task.id) },
                                                    enabled = missingUnlockPts == 0,
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("task_unlock_${task.id}"),
                                                ) {
                                                    Icon(
                                                        Icons.Default.LockOpen,
                                                        contentDescription = "Desbloquear tarefa",
                                                        tint = if (missingUnlockPts == 0) ChispaSuccess else ChispaInkMuted,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (missingUnlockPts == 0) "Desbloquear" else "Faltam $missingUnlockPts pts",
                                                        fontSize = 11.sp,
                                                        color = if (missingUnlockPts == 0) ChispaSuccess else ChispaInkMuted,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Requisitos sempre acessíveis no card (mesmo sem iniciar a tarefa)
                                val cardReqs = meta?.requirements.orEmpty()
                                val checkedReqs = cardReqs.count { it.isChecked }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (isReqExpanded) expandedReqTaskIds.remove(task.id)
                                                else expandedReqTaskIds.add(task.id)
                                            }
                                            .padding(horizontal = 4.dp)
                                            .testTag("task_req_toggle_${task.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = if (cardReqs.isEmpty()) "Requisitos · + adicionar" else "Requisitos ($checkedReqs/${cardReqs.size})",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (cardReqs.isNotEmpty()) ChispaInk else ChispaInkMuted,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                        )
                                        Icon(
                                            imageVector = if (isReqExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isReqExpanded) "Reduzir requisitos" else "Expandir requisitos",
                                            tint = ChispaInkSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (isReqExpanded) {
                                        var inlineReqText by remember(task.id) { mutableStateOf("") }
                                        var inlineReqType by remember(task.id) { mutableStateOf(RequirementType.INFRA) }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            cardReqs.forEach { req ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(ChispaCream)
                                                        .clickable { onToggleRequirement?.invoke(task.id, req.id) }
                                                        .padding(end = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Checkbox(
                                                        checked = req.isChecked,
                                                        onCheckedChange = { onToggleRequirement?.invoke(task.id, req.id) },
                                                        colors = CheckboxDefaults.colors(checkedColor = ChispaSuccess),
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = req.text,
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                color = if (req.isChecked) ChispaInkMuted else ChispaInk,
                                                                textDecoration = if (req.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                                            ),
                                                        )
                                                        Text(
                                                            text = "${req.type.shortLabel} +${req.type.bonusPoints} pts",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                color = ChispaInkMuted,
                                                                fontSize = 10.sp,
                                                            ),
                                                        )
                                                    }
                                                    if (onRemoveRequirement != null) {
                                                        IconButton(
                                                            onClick = { onRemoveRequirement(task.id, req.id) },
                                                            modifier = Modifier.testTag("task_req_del_${req.id}"),
                                                        ) {
                                                            Icon(
                                                                Icons.Default.DeleteOutline,
                                                                contentDescription = "Remover requisito",
                                                                tint = ChispaDanger,
                                                                modifier = Modifier.size(16.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (onAddRequirement != null) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    RequirementType.entries.forEach { rType ->
                                                        FilterChip(
                                                            selected = inlineReqType == rType,
                                                            onClick = { inlineReqType = rType },
                                                            label = { Text("${rType.shortLabel}+${rType.bonusPoints}", fontSize = 10.sp) },
                                                            modifier = Modifier.heightIn(min = 48.dp),
                                                        )
                                                    }
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    OutlinedTextField(
                                                        value = inlineReqText,
                                                        onValueChange = { inlineReqText = it },
                                                        placeholder = { Text("Novo requisito…", fontSize = 12.sp) },
                                                        singleLine = true,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("task_req_input_${task.id}"),
                                                        shape = RoundedCornerShape(10.dp),
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            val clean = inlineReqText.trim()
                                                            if (clean.isNotEmpty()) {
                                                                onAddRequirement(task.id, clean, inlineReqType)
                                                                inlineReqText = ""
                                                            }
                                                        },
                                                        enabled = inlineReqText.isNotBlank(),
                                                        modifier = Modifier.testTag("task_req_add_${task.id}"),
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Add,
                                                            contentDescription = "Adicionar requisito",
                                                            tint = if (inlineReqText.isNotBlank()) ChispaSpark else ChispaInkMuted,
                                                        )
                                                    }
                                                }
                                            }
                                        }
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
                                        if (isRoutine) {
                                            Surface(color = RoutineSoftColor, shape = RoundedCornerShape(8.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                ) {
                                                    Icon(Icons.Default.Repeat, contentDescription = null, tint = RoutineAccentColor, modifier = Modifier.size(13.dp))
                                                    Text(
                                                        text = if (routineShortText.isNotBlank()) "Rotina · $routineShortText" else "Rotina",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            color = RoutineAccentColor,
                                                            fontWeight = FontWeight.SemiBold,
                                                        ),
                                                    )
                                                }
                                            }
                                        }
                                        if (!task.dueDateIso.isNullOrBlank() || scheduleType == TaskScheduleType.FIXED) {
                                            Text(
                                                text = buildString {
                                                    append("Agendamento: ${scheduleType.label}")
                                                    if (!task.dueDateIso.isNullOrBlank()) append(" · ${task.dueDateIso}")
                                                    val st = meta?.effectiveStartTimeText().orEmpty()
                                                    if (st.isNotBlank()) append(" às $st")
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = if (scheduleType == TaskScheduleType.FIXED) ChispaAmberText else ChispaInkMuted,
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = if (scheduleType == TaskScheduleType.FIXED) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                            )
                                        }
                                        // Data/horário de criação, alarme setado e duração definida
                                        Text(
                                            text = "Criada em: ${formatLousaDate(task.createdAtMs)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = ChispaInkSecondary,
                                                fontFamily = MonoFontFamily,
                                            ),
                                        )
                                        val alarmSummary = remember(meta?.alarm) {
                                            val cfg = meta?.alarm
                                            if (cfg == null || (!cfg.dateTimeEnabled && !cfg.idleEnabled)) {
                                                "Alarme: Nenhum"
                                            } else {
                                                val parts = mutableListOf<String>()
                                                if (cfg.dateTimeEnabled) {
                                                    val whenTxt = cfg.scheduledAtMs?.let { formatShortDateTime(it) }
                                                        ?: cfg.scheduledTimeText.ifBlank { "Ativo" }
                                                    parts.add("Data/hora $whenTxt")
                                                }
                                                if (cfg.idleEnabled) {
                                                    parts.add("Ocioso ${cfg.idleThresholdMinutes} min")
                                                }
                                                val channels = buildList {
                                                    if (cfg.playSound) add("Som")
                                                    if (cfg.voiceAi) add("Voz IA")
                                                    if (cfg.notifyPhone) add("Notificação")
                                                }
                                                val chTxt = if (channels.isNotEmpty()) " (${channels.joinToString(", ")})" else ""
                                                "Alarme: ${parts.joinToString(" + ")}$chTxt"
                                            }
                                        }
                                        Text(
                                            text = alarmSummary,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (hasAlarm) ChispaAmberText else ChispaInkMuted,
                                                fontWeight = if (hasAlarm) FontWeight.SemiBold else FontWeight.Normal,
                                            ),
                                        )
                                        if ((meta?.durationMinutes ?: 0) > 0) {
                                            Text(
                                                text = "Duração definida: ${formatDurationFriendly(meta?.durationMinutes ?: 0)}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = ChispaSparkDark,
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                            )
                                        }
                                        if (deadlineTxt.isNotEmpty()) {
                                            Text(
                                                text = "Prazo limite (Deadline): $deadlineTxt",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = ChispaAmberText,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                            )
                                        }
                                        if (catLabel.isNotEmpty() && catColor != null) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Box(Modifier.size(8.dp).clip(CircleShape).background(catColor))
                                                Text(
                                                    text = "Categoria: $catLabel",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = ChispaInk,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                )
                                            }
                                        }
                                        if (parentTitle != null) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(Icons.Default.SubdirectoryArrowRight, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(14.dp))
                                                Text(
                                                    text = "Tarefa filha de: $parentTitle",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = ChispaSparkDark,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                )
                                            }
                                        }
                                        if (!meta?.lastTriggeredByTitle.isNullOrBlank()) {
                                            Text(
                                                text = "Último disparo por linkagem: ${meta?.lastTriggeredByTitle}",
                                                style = MaterialTheme.typography.labelSmall.copy(color = RoutineAccentColor),
                                            )
                                        }
                                        if (outgoingLinks.isNotEmpty()) {
                                            Row(
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(Icons.Default.Link, contentDescription = null, tint = RoutineAccentColor, modifier = Modifier.size(14.dp).padding(top = 1.dp))
                                                val names = outgoingLinks.joinToString(", ") { rule ->
                                                    val targetName = tasks.firstOrNull { it.id == rule.targetTaskId }?.title ?: rule.targetTaskTitle.ifBlank { "Tarefa" }
                                                    "$targetName (${formatLinkTriggerLabel(rule.trigger, rule.delayMinutes)})"
                                                }
                                                Text(
                                                    text = "Linka ${outgoingLinks.size} tarefa(s): $names",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = RoutineAccentColor,
                                                        fontWeight = FontWeight.Medium,
                                                    ),
                                                )
                                            }
                                        }
                                        if (incomingLinks.isNotEmpty()) {
                                            val srcNames = incomingLinks.joinToString(", ") { info ->
                                                "${info.sourceTitle} (${formatLinkTriggerLabel(info.trigger, info.delayMinutes)})"
                                            }
                                            Text(
                                                text = "Linkada por ${incomingLinks.size} tarefa(s): $srcNames",
                                                style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                                            )
                                        }
                                        // Lista interativa de subtarefas (atualiza porcentagem automaticamente)
                                        val childTasks = remember(task.id, tasks, taskMetadataById) {
                                            tasks.filter { !it.isDeleted && taskMetadataById[it.id]?.parentTaskId == task.id }
                                        }
                                        if (childTasks.isNotEmpty() || onCreateSubtask != null) {
                                            var quickSubTitle by remember(task.id) { mutableStateOf("") }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = ChispaCream,
                                                border = BorderStroke(1.dp, ChispaBorder),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = "Subtarefas",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                color = ChispaInk,
                                                                fontWeight = FontWeight.Bold,
                                                            ),
                                                        )
                                                        if (subtaskProgress != null) {
                                                            Text(
                                                                text = "${subtaskProgress.completedCount}/${subtaskProgress.totalCount} · ${subtaskProgress.percent}%",
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    fontFamily = MonoFontFamily,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (subtaskProgress.percent == 100) ChispaSuccess else ChispaSparkDark,
                                                                ),
                                                            )
                                                        }
                                                    }
                                                    if (subtaskProgress != null) {
                                                        LinearProgressIndicator(
                                                            progress = { subtaskProgress.fraction },
                                                            color = if (subtaskProgress.percent == 100) ChispaSuccess else ChispaSpark,
                                                            trackColor = ChispaBorder,
                                                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                                                        )
                                                    }
                                                    childTasks.forEach { child ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .heightIn(min = 48.dp)
                                                                .clickable { onToggleCompleted(child) },
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Checkbox(
                                                                checked = child.isCompleted,
                                                                onCheckedChange = { onToggleCompleted(child) },
                                                                colors = CheckboxDefaults.colors(checkedColor = ChispaSuccess),
                                                            )
                                                            Text(
                                                                text = child.title,
                                                                style = MaterialTheme.typography.bodySmall.copy(
                                                                    color = if (child.isCompleted) ChispaInkMuted else ChispaInk,
                                                                    textDecoration = if (child.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                                                ),
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f),
                                                            )
                                                            IconButton(onClick = { onDeleteTask(child.id) }) {
                                                                Icon(
                                                                    Icons.Default.DeleteOutline,
                                                                    contentDescription = "Excluir subtarefa",
                                                                    tint = ChispaDanger,
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                    if (onCreateSubtask != null) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        ) {
                                                            OutlinedTextField(
                                                                value = quickSubTitle,
                                                                onValueChange = { quickSubTitle = it },
                                                                placeholder = { Text("Nova subtarefa…", fontSize = 12.sp) },
                                                                singleLine = true,
                                                                shape = RoundedCornerShape(10.dp),
                                                                modifier = Modifier.weight(1f),
                                                            )
                                                            Button(
                                                                onClick = {
                                                                    val clean = quickSubTitle.trim()
                                                                    if (clean.isNotEmpty()) {
                                                                        onCreateSubtask(task.id, clean)
                                                                        quickSubTitle = ""
                                                                    }
                                                                },
                                                                enabled = quickSubTitle.isNotBlank(),
                                                                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                                                shape = RoundedCornerShape(10.dp),
                                                                modifier = Modifier.heightIn(min = 48.dp),
                                                            ) {
                                                                Icon(Icons.Default.Add, contentDescription = "Adicionar subtarefa", modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        // Notas de melhoria (+8 pts ao sustentar na próxima repetição)
                                        if (meta != null && (meta.improvementNotes.isNotEmpty() || onAddImprovementNote != null)) {
                                            var inlineImpText by remember(task.id) { mutableStateOf("") }
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "Notas de melhoria (+${TaskPointsEngine.PTS_SUSTAINED_IMPROVEMENT} pts sustentada):",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = ChispaInk,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                )
                                                meta.improvementNotes.forEach { note ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(ChispaCream)
                                                            .padding(start = 8.dp, end = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f).padding(vertical = 4.dp)) {
                                                            Text(
                                                                text = note.text,
                                                                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                                                            )
                                                            if (note.sustainedCount > 0) {
                                                                Text(
                                                                    text = "Sustentada ${note.sustainedCount}x",
                                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                                        color = ChispaSuccess,
                                                                        fontSize = 10.sp,
                                                                    ),
                                                                )
                                                            }
                                                        }
                                                        if (onRemoveImprovementNote != null) {
                                                            IconButton(onClick = { onRemoveImprovementNote(task.id, note.id) }) {
                                                                Icon(
                                                                    Icons.Default.DeleteOutline,
                                                                    contentDescription = "Remover melhoria",
                                                                    tint = ChispaDanger,
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                if (onAddImprovementNote != null) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        OutlinedTextField(
                                                            value = inlineImpText,
                                                            onValueChange = { inlineImpText = it },
                                                            placeholder = { Text("Adicionar melhoria…", fontSize = 12.sp) },
                                                            singleLine = true,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .testTag("task_imp_input_${task.id}"),
                                                            shape = RoundedCornerShape(10.dp),
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                val clean = inlineImpText.trim()
                                                                if (clean.isNotEmpty()) {
                                                                    onAddImprovementNote(task.id, clean)
                                                                    inlineImpText = ""
                                                                }
                                                            },
                                                            enabled = inlineImpText.isNotBlank(),
                                                            modifier = Modifier.testTag("task_imp_add_${task.id}"),
                                                        ) {
                                                            Icon(
                                                                Icons.Default.Add,
                                                                contentDescription = "Adicionar nota de melhoria",
                                                                tint = if (inlineImpText.isNotBlank()) ChispaSuccess else ChispaInkMuted,
                                                            )
                                                        }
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

        // Calendário in-box (mensal 30 dias + linha do tempo 00:00–23:59 + bottom sheet de detalhes)
        TasksCalendarOverlay(
            visible = showCalendarOverlay,
            tasks = tasks,
            metadataById = taskMetadataById,
            categories = categories,
            subcategories = subcategories,
            onDismiss = { showCalendarOverlay = false },
            onCreateForSlot = { dateIso, startHHmm ->
                calendarPrefillDateIso = dateIso
                calendarPrefillStartTime = startHHmm
                editingTask = null
                showCreateComplex = true
            },
            onEditTask = { task ->
                calendarPrefillDateIso = null
                calendarPrefillStartTime = null
                editingTask = task
            },
            onDeleteTask = { id -> onDeleteTask(id) },
            onStartTaskNow = { id -> onStartTask?.invoke(id) },
            onToggleTaskAlarm = { id, dateIso -> onToggleTaskAlarm?.invoke(id, dateIso) },
        )

        // Modal in-box (NUNCA usa AlertDialog nativo — corrige crash no overlay!)
        TaskEditorInBoxOverlay(
            visible = showCreateComplex || editingTask != null,
            editingTask = editingTask,
            metadata = editingTask?.let { taskMetadataById[it.id] },
            nowMs = nowMs,
            initialTitle = if (editingTask == null) quickTitle else "",
            initialExpanded = showCreateComplex && editingTask == null,
            initialDueDateIso = if (editingTask == null) calendarPrefillDateIso else null,
            initialStartTimeText = if (editingTask == null) calendarPrefillStartTime else null,
            categories = categories,
            subcategories = subcategories,
            allTasks = tasks,
            allMetadataById = taskMetadataById,
            onCreateCategory = onCreateCategory,
            onCreateSubcategory = onCreateSubcategory,
            onDeleteCategory = onDeleteCategory,
            onDeleteSubcategory = onDeleteSubcategory,
            onToggleSubtaskCompleted = { child -> onToggleCompleted(child) },
            onDeleteSubtask = { childId -> onDeleteTask(childId) },
            onDismiss = {
                editingTask = null
                showCreateComplex = false
                calendarPrefillDateIso = null
                calendarPrefillStartTime = null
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
                calendarPrefillDateIso = null
                calendarPrefillStartTime = null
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
            smartAlarm = smartAlarm,
            onSaveSmartAlarm = onSaveSmartAlarm,
            onTestSmartAlarm = onTestSmartAlarm,
            tasks = tasks,
            dailyPacks = dailyPacks,
            activeDailyPackId = activeDailyPackId,
            onCreatePack = onCreateDailyPack,
            onUpdatePack = onUpdateDailyPack,
            onDeletePack = onDeleteDailyPack,
            onActivatePack = { id ->
                onActivateDailyPack?.invoke(id)
                selectedCategoryId = null
                filter = TaskFilter.DAILY
            },
            onDeactivatePackToDefault = onDeactivateDailyPackToDefault,
        )

        // Modal in-box para criar nova aba de Categoria + cor
        CreateCategoryTabOverlay(
            visible = showCreateCategoryOverlay,
            onDismiss = { showCreateCategoryOverlay = false },
            onCreate = { name, colorArgb, subName, pinAsDefault ->
                val created = onCreateCategory?.invoke(name, colorArgb)
                if (created != null) {
                    if (!subName.isNullOrBlank()) {
                        onCreateSubcategory?.invoke(created.id, subName, colorArgb)
                    }
                    selectedCategoryId = created.id
                    if (pinAsDefault) {
                        onSetPinnedFilterTab?.invoke("CAT:${created.id}")
                    }
                }
            },
        )

        // Modal in-box para mover tarefa para Categoria / Subcategoria
        MoveTaskCategoryOverlay(
            taskTitle = movingCategoryTask?.title,
            currentCategoryId = movingCategoryTask?.let { taskMetadataById[it.id]?.categoryId },
            currentSubcategoryId = movingCategoryTask?.let { taskMetadataById[it.id]?.subcategoryId },
            categories = categories,
            subcategories = subcategories,
            onDismiss = { movingCategoryTask = null },
            onAssign = { catId, subId ->
                val target = movingCategoryTask ?: return@MoveTaskCategoryOverlay
                onAssignTaskCategory?.invoke(target.id, catId, subId)
            },
            onCreateCategory = onCreateCategory,
            onCreateSubcategory = onCreateSubcategory,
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

