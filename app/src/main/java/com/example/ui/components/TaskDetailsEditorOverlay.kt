package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TaskItemEntity
import com.example.data.model.TaskPriority
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.TaskAlarmConfig
import com.example.lousa.model.TaskRequirement
import com.example.lousa.model.TaskScheduleType
import com.example.lousa.model.formatLousaDate
import com.example.lousa.model.formatLousaDuration
import com.example.lousa.model.formatNegativeIdleBadge
import com.example.lousa.model.parseScheduledEpochMs
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaDanger
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaSurface
import java.util.UUID

data class TaskEditorPayload(
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val dueDateIso: String?,
    val expiresAtDateIso: String? = null,
    val scheduleType: TaskScheduleType = TaskScheduleType.RELATIVE,
    val alarm: TaskAlarmConfig = TaskAlarmConfig(),
    val requirements: List<TaskRequirement>,
    val timerOnClick: Boolean,
    val doubleClickCompletes: Boolean,
)

/**
 * Modal in-box (NÃO usa AlertDialog nativo!) para Criar ou Editar tarefas.
 * Funciona sem crash tanto dentro do app quanto dentro do WindowManager overlay.
 * Possui dois modos:
 * - Modo simples (padrão): apenas título e prioridade.
 * - Modo complexo ("Ver mais"): descrição, requisitos/regras, data, toggles e métricas.
 */
@Composable
fun TaskEditorInBoxOverlay(
    visible: Boolean,
    editingTask: TaskItemEntity?,
    metadata: FurnitureTaskState?,
    nowMs: Long,
    initialTitle: String = "",
    initialExpanded: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (TaskEditorPayload) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val seedKey = editingTask?.id ?: "create_new"
        var title by remember(seedKey, visible, initialTitle) {
            mutableStateOf(editingTask?.title ?: initialTitle)
        }
        var priority by remember(seedKey, visible) {
            mutableStateOf(TaskPriority.fromName(editingTask?.priority))
        }
        var description by remember(seedKey, visible) {
            mutableStateOf(metadata?.description?.ifBlank { editingTask?.notes.orEmpty() } ?: editingTask?.notes.orEmpty())
        }
        var dueDateIso by remember(seedKey, visible) {
            mutableStateOf(editingTask?.dueDateIso.orEmpty())
        }
        var expiresAtDateIso by remember(seedKey, visible) {
            mutableStateOf(metadata?.expiresAtDateIso ?: editingTask?.dueDateIso.orEmpty())
        }
        var scheduleType by remember(seedKey, visible) {
            mutableStateOf(metadata?.scheduleType ?: TaskScheduleType.RELATIVE)
        }
        var alarmDateEnabled by remember(seedKey, visible) {
            mutableStateOf(metadata?.alarm?.dateTimeEnabled ?: false)
        }
        var alarmTimeText by remember(seedKey, visible) {
            mutableStateOf(metadata?.alarm?.scheduledTimeText.orEmpty())
        }
        var alarmIdleEnabled by remember(seedKey, visible) {
            mutableStateOf(metadata?.alarm?.idleEnabled ?: false)
        }
        var alarmIdleMinutesText by remember(seedKey, visible) {
            mutableStateOf((metadata?.alarm?.idleThresholdMinutes ?: 60).toString())
        }
        var alarmPlaySound by remember(seedKey, visible) {
            mutableStateOf(metadata?.alarm?.playSound ?: true)
        }
        var alarmVoiceAi by remember(seedKey, visible) {
            mutableStateOf(metadata?.alarm?.voiceAi ?: true)
        }
        var alarmNotifyPhone by remember(seedKey, visible) {
            mutableStateOf(metadata?.alarm?.notifyPhone ?: true)
        }
        var newReqText by remember(seedKey, visible) { mutableStateOf("") }
        val reqDrafts = remember(seedKey, visible) {
            mutableStateListOf<TaskRequirement>().apply {
                metadata?.requirements?.let { addAll(it) }
            }
        }
        var timerOnClick by remember(seedKey, visible) {
            mutableStateOf(metadata?.timerOnClick ?: false)
        }
        var doubleClickCompletes by remember(seedKey, visible) {
            mutableStateOf(metadata?.doubleClickCompletes ?: false)
        }
        var expanded by remember(seedKey, visible, initialExpanded) {
            mutableStateOf(initialExpanded)
        }

        val isEditing = editingTask != null

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99090D16))
                .clickable(onClick = onDismiss)
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ChispaSurface,
                border = BorderStroke(1.dp, ChispaBorder),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .testTag(if (isEditing) "task_edit_modal" else "task_create_modal"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (isEditing) "Editar tarefa" else "Nova tarefa",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = ChispaInk,
                            ),
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("task_editor_close"),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = ChispaInkSecondary)
                        }
                    }

                    // MODO SIMPLES (sempre visível)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Título") },
                        placeholder = { Text("Ex.: Limpar a casa") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_editor_title_input"),
                        shape = RoundedCornerShape(12.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.label, fontSize = 12.sp) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChispaSparkSoft,
                                    selectedLabelColor = ChispaSparkDark,
                                ),
                            )
                        }
                    }

                    // Botão expandir/recolher ("Ver mais" = Modo complexo)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ChispaCream)
                            .clickable { expanded = !expanded }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (expanded) "Ocultar detalhes (modo simples)" else "Ver mais (modo completo)",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = ChispaSparkDark,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Recolher modo complexo" else "Expandir modo complexo",
                            tint = ChispaSparkDark,
                        )
                    }

                    // MODO COMPLEXO (descrição, requisitos, data, métricas e toggles)
                    if (expanded) {
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Descrição / detalhes") },
                            placeholder = { Text("Explique como executar ou detalhes importantes…") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_editor_description_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        OutlinedTextField(
                            value = dueDateIso,
                            onValueChange = { dueDateIso = it },
                            label = { Text("Data agendada (AAAA-MM-DD)") },
                            placeholder = { Text("Ex.: 2026-12-30") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_editor_date_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        OutlinedTextField(
                            value = expiresAtDateIso,
                            onValueChange = { expiresAtDateIso = it },
                            label = { Text("Data de duração / expiração (AAAA-MM-DD)") },
                            placeholder = { Text("Ex.: 2026-12-31") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_editor_expires_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        // Agendamento Fixo vs Relativo
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Agendamento",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = ChispaInk,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TaskScheduleType.entries.forEach { st ->
                                    FilterChip(
                                        selected = scheduleType == st,
                                        onClick = { scheduleType = st },
                                        label = {
                                            Text(
                                                if (st == TaskScheduleType.FIXED) "Fixo (só no dia)" else "Relativo",
                                                fontSize = 11.5.sp,
                                            )
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ChispaSparkSoft,
                                            selectedLabelColor = ChispaSparkDark,
                                        ),
                                    )
                                }
                            }
                        }

                        // Alarmes por tarefa (data/horário e tempo ocioso + canais combináveis)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ChispaCream,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Alarmes desta tarefa",
                                    style = MaterialTheme.typography.labelLarge.copy(color = ChispaInk, fontWeight = FontWeight.SemiBold),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Alarme de data/horário", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk))
                                    Switch(
                                        checked = alarmDateEnabled,
                                        onCheckedChange = { alarmDateEnabled = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                                    )
                                }
                                if (alarmDateEnabled) {
                                    OutlinedTextField(
                                        value = alarmTimeText,
                                        onValueChange = { alarmTimeText = it },
                                        label = { Text("Horário (HH:MM)") },
                                        placeholder = { Text("Ex.: 14:30") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                }
                                HorizontalDivider(color = ChispaBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Alarme de tempo ocioso", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk))
                                    Switch(
                                        checked = alarmIdleEnabled,
                                        onCheckedChange = { alarmIdleEnabled = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                                    )
                                }
                                if (alarmIdleEnabled) {
                                    OutlinedTextField(
                                        value = alarmIdleMinutesText,
                                        onValueChange = { alarmIdleMinutesText = it.filter { ch -> ch.isDigit() }.take(3) },
                                        label = { Text("Minutos parada antes de avisar") },
                                        placeholder = { Text("60") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                }
                                if (alarmDateEnabled || alarmIdleEnabled) {
                                    Text("Avisar por:", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FilterChip(
                                            selected = alarmPlaySound,
                                            onClick = { alarmPlaySound = !alarmPlaySound },
                                            label = { Text("Alarme", fontSize = 11.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                        FilterChip(
                                            selected = alarmVoiceAi,
                                            onClick = { alarmVoiceAi = !alarmVoiceAi },
                                            label = { Text("Voz IA", fontSize = 11.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                        FilterChip(
                                            selected = alarmNotifyPhone,
                                            onClick = { alarmNotifyPhone = !alarmNotifyPhone },
                                            label = { Text("Notificação", fontSize = 11.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Requisitos / Regras
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Requisitos / Regras",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = ChispaInk,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedTextField(
                                    value = newReqText,
                                    onValueChange = { newReqText = it },
                                    placeholder = { Text("Ex.: juntar produtos, pôr luvas…") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("task_editor_req_input"),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                Button(
                                    onClick = {
                                        val clean = newReqText.trim()
                                        if (clean.isNotEmpty()) {
                                            reqDrafts.add(TaskRequirement(UUID.randomUUID().toString(), clean))
                                            newReqText = ""
                                        }
                                    },
                                    enabled = newReqText.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Adicionar requisito")
                                }
                            }
                            reqDrafts.forEachIndexed { idx, req ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ChispaCream)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = req.isChecked,
                                        onCheckedChange = { checked -> reqDrafts[idx] = req.copy(isChecked = checked) },
                                        colors = CheckboxDefaults.colors(checkedColor = ChispaSuccess),
                                    )
                                    Text(
                                        text = req.text,
                                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    IconButton(onClick = { reqDrafts.removeAt(idx) }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Remover requisito",
                                            tint = ChispaDanger,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Toggles sincronizados com a Lousa
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ChispaCream,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Timer no clique", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk, fontWeight = FontWeight.Medium))
                                    Switch(
                                        checked = timerOnClick,
                                        onCheckedChange = { timerOnClick = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                                    )
                                }
                                HorizontalDivider(color = ChispaBorder)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Dois cliques conclui", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk, fontWeight = FontWeight.Medium))
                                    Switch(
                                        checked = doubleClickCompletes,
                                        onCheckedChange = { doubleClickCompletes = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = ChispaSuccess),
                                    )
                                }
                            }
                        }

                        // Métricas ao editar uma task já existente
                        if (metadata != null) {
                            TaskMetricsSummaryCard(metadata = metadata, nowMs = nowMs)
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Ações
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Cancelar", color = ChispaInkSecondary)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                val cleanTitle = title.trim()
                                if (cleanTitle.isNotEmpty()) {
                                    val cleanDue = dueDateIso.trim().takeIf { it.isNotEmpty() }
                                    val cleanExpires = expiresAtDateIso.trim().takeIf { it.isNotEmpty() } ?: cleanDue
                                    val parsedMs = if (alarmDateEnabled) parseScheduledEpochMs(cleanDue, alarmTimeText) else null
                                    val idleMins = alarmIdleMinutesText.toIntOrNull()?.coerceIn(1, 720) ?: 60
                                    val nextAlarm = (metadata?.alarm ?: TaskAlarmConfig()).copy(
                                        dateTimeEnabled = alarmDateEnabled,
                                        scheduledTimeText = alarmTimeText.trim(),
                                        scheduledAtMs = parsedMs,
                                        idleEnabled = alarmIdleEnabled,
                                        idleThresholdMinutes = idleMins,
                                        playSound = alarmPlaySound,
                                        voiceAi = alarmVoiceAi,
                                        notifyPhone = alarmNotifyPhone,
                                        lastDateTimeFiredAtMs = if (parsedMs != metadata?.alarm?.scheduledAtMs) null else metadata?.alarm?.lastDateTimeFiredAtMs,
                                    )
                                    onSave(
                                        TaskEditorPayload(
                                            title = cleanTitle,
                                            description = description.trim(),
                                            priority = priority,
                                            dueDateIso = cleanDue,
                                            expiresAtDateIso = cleanExpires,
                                            scheduleType = scheduleType,
                                            alarm = nextAlarm,
                                            requirements = reqDrafts.toList(),
                                            timerOnClick = timerOnClick,
                                            doubleClickCompletes = doubleClickCompletes,
                                        ),
                                    )
                                }
                            },
                            enabled = title.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("task_editor_save_button"),
                        ) {
                            Text(if (isEditing) "Salvar" else "Criar", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskMetricsSummaryCard(
    metadata: FurnitureTaskState,
    nowMs: Long,
    modifier: Modifier = Modifier,
) {
    val idleMs = metadata.idleDurationMs(nowMs)
    val idleRatio = metadata.negativeProportionalRatio(nowMs)
    val avgText = metadata.averageDurationMs?.let { formatLousaDuration(it) } ?: "—"
    val bestText = metadata.bestDurationMs?.let { formatLousaDuration(it) } ?: "—"

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ChispaCream,
        border = BorderStroke(1.dp, ChispaBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricCell(icon = Icons.Default.Check, label = "Vezes", value = "${metadata.completionCount}×", modifier = Modifier.weight(1f))
                MetricCell(icon = Icons.Default.Schedule, label = "Média", value = avgText, modifier = Modifier.weight(1f))
                MetricCell(icon = Icons.Default.WorkspacePremium, label = "Recorde", value = bestText, modifier = Modifier.weight(1f))
            }
            if (!metadata.isCompleted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingDown,
                        contentDescription = null,
                        tint = if (metadata.isTimerRunning) ChispaSuccess else ChispaDanger,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (metadata.isTimerRunning) {
                            "Rodando agora: ${formatLousaDuration(metadata.currentElapsedMs(nowMs))}"
                        } else {
                            "Parada: ${formatNegativeIdleBadge(idleMs, idleRatio)}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (metadata.isTimerRunning) ChispaSuccess else ChispaDanger,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
            Text(
                text = "Duração / expiração: ${metadata.expiresAtDateIso?.takeIf { it.isNotBlank() } ?: "Sem data"} · ${metadata.scheduleType.label}",
                style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontWeight = FontWeight.Medium),
            )
            if (metadata.completionDatesMs.isNotEmpty()) {
                Text(
                    text = "Últimas conclusões: " + metadata.completionDatesMs.asReversed().take(3).joinToString(" · ") { formatLousaDate(it) },
                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MetricCell(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ChispaSurface)
            .padding(vertical = 5.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(13.dp))
        Text(text = value, style = MaterialTheme.typography.labelMedium.copy(color = ChispaInk, fontWeight = FontWeight.Bold), maxLines = 1)
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted, fontSize = 10.sp), maxLines = 1)
    }
}
