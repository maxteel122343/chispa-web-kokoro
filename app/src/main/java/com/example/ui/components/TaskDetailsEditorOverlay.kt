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
import com.example.lousa.model.RecurrenceType
import com.example.lousa.model.RequirementType
import com.example.lousa.model.TaskAlarmConfig
import com.example.lousa.model.TaskCategory
import com.example.lousa.model.TaskImprovementNote
import com.example.lousa.model.TaskLinkRule
import com.example.lousa.model.TaskLockConfig
import com.example.lousa.model.TaskPointsEngine
import com.example.lousa.model.TaskRecurrenceRule
import com.example.lousa.model.TaskRequirement
import com.example.lousa.model.TaskScheduleType
import com.example.lousa.model.TaskSubcategory
import com.example.lousa.model.formatLousaDate
import com.example.lousa.model.formatLousaDuration
import com.example.lousa.model.formatNegativeIdleBadge
import com.example.lousa.model.isoWeekdayShort
import com.example.lousa.model.normalizeTimeHHmm
import com.example.lousa.model.parseRecurrencePhrase
import com.example.lousa.model.parseScheduledEpochMs
import com.example.lousa.model.todayIsoDate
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
    val durationMinutes: Int = 0,
    val startTimeText: String = "",
    val recurrence: TaskRecurrenceRule = TaskRecurrenceRule(),
    val requirements: List<TaskRequirement>,
    val timerOnClick: Boolean,
    val doubleClickCompletes: Boolean,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val deadlineDateIso: String = "",
    val deadlineTimeText: String = "",
    val deadlineAtMs: Long? = null,
    val linkingEnabled: Boolean = false,
    val links: List<TaskLinkRule> = emptyList(),
    val parentTaskId: String? = null,
    val newSubtaskTitles: List<String> = emptyList(),
    val improvementNotes: List<TaskImprovementNote> = emptyList(),
    val lockConfig: TaskLockConfig = TaskLockConfig(),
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
    initialDueDateIso: String? = null,
    initialStartTimeText: String? = null,
    categories: List<TaskCategory> = emptyList(),
    subcategories: List<TaskSubcategory> = emptyList(),
    allTasks: List<TaskItemEntity> = emptyList(),
    allMetadataById: Map<String, FurnitureTaskState> = emptyMap(),
    onCreateCategory: ((String, Long) -> TaskCategory)? = null,
    onCreateSubcategory: ((String, String, Long) -> TaskSubcategory)? = null,
    onDeleteCategory: ((String) -> Unit)? = null,
    onDeleteSubcategory: ((String) -> Unit)? = null,
    onToggleSubtaskCompleted: ((TaskItemEntity) -> Unit)? = null,
    onDeleteSubtask: ((String) -> Unit)? = null,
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
        var dueDateIso by remember(seedKey, visible, initialDueDateIso) {
            mutableStateOf(editingTask?.dueDateIso ?: initialDueDateIso.orEmpty())
        }
        var startTimeText by remember(seedKey, visible, initialStartTimeText) {
            mutableStateOf(metadata?.effectiveStartTimeText()?.ifBlank { initialStartTimeText.orEmpty() } ?: initialStartTimeText.orEmpty())
        }
        var recurrenceType by remember(seedKey, visible) {
            mutableStateOf(metadata?.recurrence?.type ?: RecurrenceType.NONE)
        }
        var recurrenceInterval by remember(seedKey, visible) {
            mutableStateOf((metadata?.recurrence?.interval ?: 2).coerceAtLeast(1))
        }
        val recurrenceDays = remember(seedKey, visible) {
            mutableStateListOf<Int>().apply {
                metadata?.recurrence?.daysOfWeek?.filter { it in 1..7 }?.distinct()?.sorted()?.let { addAll(it) }
            }
        }
        var recurrencePhrase by remember(seedKey, visible) {
            mutableStateOf(metadata?.recurrence?.rawPhrase.orEmpty())
        }
        var recurrenceParseFeedback by remember(seedKey, visible) { mutableStateOf<String?>(null) }
        var expiresAtDateIso by remember(seedKey, visible, initialDueDateIso) {
            mutableStateOf(metadata?.expiresAtDateIso ?: editingTask?.dueDateIso ?: initialDueDateIso.orEmpty())
        }
        var scheduleType by remember(seedKey, visible) {
            mutableStateOf(metadata?.scheduleType ?: TaskScheduleType.RELATIVE)
        }
        var durationMinutesText by remember(seedKey, visible) {
            val mins = metadata?.durationMinutes ?: 0
            mutableStateOf(if (mins > 0) mins.toString() else "")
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
        var alarmSoundRepeat by remember(seedKey, visible) {
            mutableStateOf(metadata?.alarm?.soundRepeatMinutes)
        }
        var alarmNotifRepeat by remember(seedKey, visible) {
            mutableStateOf(metadata?.alarm?.notificationRepeatMinutes)
        }
        var newReqText by remember(seedKey, visible) { mutableStateOf("") }
        var newReqType by remember(seedKey, visible) { mutableStateOf(RequirementType.INFRA) }
        val reqDrafts = remember(seedKey, visible) {
            mutableStateListOf<TaskRequirement>().apply {
                metadata?.requirements?.let { addAll(it) }
            }
        }
        var newImprovementText by remember(seedKey, visible) { mutableStateOf("") }
        val improvementDrafts = remember(seedKey, visible) {
            mutableStateListOf<TaskImprovementNote>().apply {
                metadata?.improvementNotes?.let { addAll(it) }
            }
        }
        var isShowcaseItem by remember(seedKey, visible) {
            mutableStateOf(metadata?.lockConfig?.isShowcaseItem ?: false)
        }
        var isTaskLocked by remember(seedKey, visible) {
            mutableStateOf(metadata?.lockConfig?.isLocked ?: false)
        }
        var unlockCostText by remember(seedKey, visible) {
            val v = metadata?.lockConfig?.unlockCostPoints ?: 25
            mutableStateOf(if (v > 0) v.toString() else "25")
        }
        var autoUnlockPriceText by remember(seedKey, visible) {
            mutableStateOf((metadata?.lockConfig?.autoUnlockPrice ?: 25).toString())
        }
        var negThresholdText by remember(seedKey, visible) {
            mutableStateOf((metadata?.lockConfig?.negativeThreshold ?: 3).toString())
        }
        var negWindowDaysText by remember(seedKey, visible) {
            mutableStateOf((metadata?.lockConfig?.windowDays ?: 7).toString())
        }
        var timerOnClick by remember(seedKey, visible) {
            mutableStateOf(metadata?.timerOnClick ?: false)
        }
        var doubleClickCompletes by remember(seedKey, visible) {
            mutableStateOf(metadata?.doubleClickCompletes ?: false)
        }
        var selectedCategoryId by remember(seedKey, visible) {
            mutableStateOf(metadata?.categoryId)
        }
        var selectedSubcategoryId by remember(seedKey, visible) {
            mutableStateOf(metadata?.subcategoryId)
        }
        var deadlineDateIso by remember(seedKey, visible) {
            mutableStateOf(metadata?.deadlineDateIso.orEmpty())
        }
        var deadlineTimeText by remember(seedKey, visible) {
            mutableStateOf(metadata?.deadlineTimeText.orEmpty())
        }
        var linkingEnabled by remember(seedKey, visible) {
            mutableStateOf(metadata?.linkingEnabled ?: false)
        }
        val linkRulesDraft = remember(seedKey, visible) {
            mutableStateListOf<TaskLinkRule>().apply {
                metadata?.links?.let { addAll(it) }
            }
        }
        var selectedParentTaskId by remember(seedKey, visible) {
            mutableStateOf(metadata?.parentTaskId)
        }
        val newSubtaskTitles = remember(seedKey, visible) {
            mutableStateListOf<String>()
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

                        OutlinedTextField(
                            value = startTimeText,
                            onValueChange = { startTimeText = it.take(5) },
                            label = { Text("Horário de início (HH:MM)") },
                            placeholder = { Text("Ex.: 09:00") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_editor_start_time_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        OutlinedTextField(
                            value = durationMinutesText,
                            onValueChange = { durationMinutesText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Duração da tarefa (minutos, opcional)") },
                            placeholder = { Text("Ex.: 25 (120 = 2 horas)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_editor_duration_input"),
                            shape = RoundedCornerShape(12.dp),
                        )

                        CategorySelectionSection(
                            categories = categories,
                            subcategories = subcategories,
                            selectedCategoryId = selectedCategoryId,
                            selectedSubcategoryId = selectedSubcategoryId,
                            onSelectCategory = { selectedCategoryId = it },
                            onSelectSubcategory = { selectedSubcategoryId = it },
                            onCreateCategory = onCreateCategory,
                            onCreateSubcategory = onCreateSubcategory,
                            onDeleteCategory = onDeleteCategory,
                            onDeleteSubcategory = onDeleteSubcategory,
                        )

                        DeadlineSection(
                            deadlineDateIso = deadlineDateIso,
                            deadlineTimeText = deadlineTimeText,
                            onDateChange = { deadlineDateIso = it },
                            onTimeChange = { deadlineTimeText = it },
                        )

                        TaskLinkingSection(
                            currentTaskId = editingTask?.id,
                            linkingEnabled = linkingEnabled,
                            links = linkRulesDraft.toList(),
                            availableTasks = allTasks,
                            onToggleEnabled = { linkingEnabled = it },
                            onAddRule = { rule -> linkRulesDraft.add(rule) },
                            onRemoveRule = { ruleId -> linkRulesDraft.removeAll { it.id == ruleId } },
                        )

                        SubtasksEditorSection(
                            editingTaskId = editingTask?.id,
                            allTasks = allTasks,
                            allMetadataById = allMetadataById,
                            selectedParentTaskId = selectedParentTaskId,
                            newSubtaskTitles = newSubtaskTitles.toList(),
                            onSelectParentTaskId = { selectedParentTaskId = it },
                            onAddNewSubtaskTitle = { newSubtaskTitles.add(it) },
                            onRemoveNewSubtaskTitleAt = { idx -> if (idx in newSubtaskTitles.indices) newSubtaskTitles.removeAt(idx) },
                            onToggleSubtaskCompleted = onToggleSubtaskCompleted,
                            onDeleteSubtask = onDeleteSubtask,
                        )

                        // Recorrência / Rotina
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ChispaCream,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Recorrência / Rotina",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = ChispaInk,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    RecurrenceType.entries.forEach { rt ->
                                        FilterChip(
                                            selected = recurrenceType == rt,
                                            onClick = {
                                                recurrenceType = rt
                                                recurrenceParseFeedback = null
                                            },
                                            label = { Text(rt.label, fontSize = 11.sp) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("recurrence_chip_${rt.name.lowercase()}"),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFFE3F2F6),
                                                selectedLabelColor = Color(0xFF1F7A8C),
                                            ),
                                        )
                                    }
                                }

                                if (recurrenceType == RecurrenceType.WEEKDAYS) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        (1..7).forEach { isoDay ->
                                            val selected = isoDay in recurrenceDays
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    if (selected) recurrenceDays.remove(isoDay) else recurrenceDays.add(isoDay)
                                                },
                                                label = { Text(isoWeekdayShort(isoDay).replaceFirstChar { it.uppercase() }, fontSize = 11.sp) },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = Color(0xFFE3F2F6),
                                                    selectedLabelColor = Color(0xFF1F7A8C),
                                                ),
                                            )
                                        }
                                    }
                                }

                                if (recurrenceType == RecurrenceType.EVERY_X_DAYS || recurrenceType == RecurrenceType.EVERY_X_HOURS) {
                                    val unitLabel = if (recurrenceType == RecurrenceType.EVERY_X_DAYS) "dia(s)" else "hora(s)"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Intervalo: a cada $recurrenceInterval $unitLabel",
                                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(
                                                onClick = { recurrenceInterval = (recurrenceInterval - 1).coerceAtLeast(1) },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) { Text("−", fontWeight = FontWeight.Bold) }
                                            TextButton(
                                                onClick = {
                                                    val max = if (recurrenceType == RecurrenceType.EVERY_X_DAYS) 365 else 24
                                                    recurrenceInterval = (recurrenceInterval + 1).coerceAtMost(max)
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) { Text("+", fontWeight = FontWeight.Bold) }
                                        }
                                    }
                                }

                                // Campo livre para a IA / parser interpretar
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    OutlinedTextField(
                                        value = recurrencePhrase,
                                        onValueChange = { recurrencePhrase = it },
                                        label = { Text("Frase livre (rotina)") },
                                        placeholder = { Text("Ex.: toda segunda e quarta às 9h") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("task_editor_recurrence_phrase_input"),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    Button(
                                        onClick = {
                                            val parsed = parseRecurrencePhrase(
                                                phrase = recurrencePhrase,
                                                fallbackDateIso = dueDateIso.trim().takeIf { it.isNotEmpty() },
                                            )
                                            if (parsed != null) {
                                                recurrenceType = parsed.type
                                                recurrenceInterval = parsed.interval.coerceAtLeast(1)
                                                recurrenceDays.clear()
                                                recurrenceDays.addAll(parsed.daysOfWeek)
                                                if (parsed.timeOfDay.isNotEmpty()) {
                                                    startTimeText = parsed.timeOfDay
                                                }
                                                recurrenceParseFeedback = "Entendido: ${parsed.shortLabel()}"
                                            } else {
                                                recurrenceParseFeedback = "Não entendi. Ex.: \"toda seg e qua às 9h\" ou \"a cada 10 dias\"."
                                            }
                                        },
                                        enabled = recurrencePhrase.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F7A8C)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("task_editor_recurrence_parse_button"),
                                    ) {
                                        Text("Interpretar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                val previewRule = TaskRecurrenceRule(
                                    type = recurrenceType,
                                    interval = recurrenceInterval.coerceAtLeast(1),
                                    daysOfWeek = recurrenceDays.toList().distinct().sorted(),
                                    timeOfDay = normalizeTimeHHmm(startTimeText),
                                    anchorDateIso = dueDateIso.trim().takeIf { it.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) }
                                        ?: metadata?.recurrence?.anchorDateIso?.takeIf { it.isNotBlank() }
                                        ?: todayIsoDate(),
                                    rawPhrase = recurrencePhrase.trim(),
                                )
                                if (previewRule.isRoutine) {
                                    Text(
                                        text = "Selo no card: Rotina · ${previewRule.shortLabel()}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = Color(0xFF1F7A8C),
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                                recurrenceParseFeedback?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                                    )
                                }
                            }
                        }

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
                                    if (alarmDateEnabled) {
                                        Text("Repetir som:", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted))
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            listOf(null to "Padrão", 0 to "1x", 1 to "1m", 5 to "5m", 10 to "10m").forEach { (value, label) ->
                                                FilterChip(
                                                    selected = alarmSoundRepeat == value,
                                                    onClick = { alarmSoundRepeat = value },
                                                    label = { Text(label, fontSize = 11.sp) },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Notificação exibe 1 única vez (com botão \"Parar notificação\").",
                                            style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                                        )
                                    }
                                }
                            }
                        }

                        // Requisitos / Regras (com tipo e pontuação)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Requisitos / Regras (não cumprir não perde pts)",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = ChispaInk,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                RequirementType.entries.forEach { rType ->
                                    val selected = newReqType == rType
                                    FilterChip(
                                        selected = selected,
                                        onClick = { newReqType = rType },
                                        label = {
                                            Text(
                                                "${rType.shortLabel} +${rType.bonusPoints}",
                                                fontSize = 11.sp,
                                            )
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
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
                                            reqDrafts.add(
                                                TaskRequirement(
                                                    id = UUID.randomUUID().toString(),
                                                    text = clean,
                                                    type = newReqType,
                                                ),
                                            )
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = req.text,
                                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${req.type.label} (+${req.type.bonusPoints} pts)",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = ChispaInkMuted,
                                                fontSize = 10.sp,
                                            ),
                                        )
                                    }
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

                        // Notas de melhoria (+8 pts ao sustentar na próxima repetição)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Notas de melhoria (+${TaskPointsEngine.PTS_SUSTAINED_IMPROVEMENT} pts por repetição sustentada)",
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
                                    value = newImprovementText,
                                    onValueChange = { newImprovementText = it },
                                    placeholder = { Text("Ex.: deixar material separado na noite anterior") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("task_editor_improvement_input"),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                Button(
                                    onClick = {
                                        val clean = newImprovementText.trim()
                                        if (clean.isNotEmpty()) {
                                            improvementDrafts.add(TaskImprovementNote(text = clean))
                                            newImprovementText = ""
                                        }
                                    },
                                    enabled = newImprovementText.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSuccess),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Adicionar nota de melhoria")
                                }
                            }
                            improvementDrafts.forEachIndexed { idx, note ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ChispaCream)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.text,
                                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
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
                                    IconButton(onClick = { improvementDrafts.removeAt(idx) }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Remover melhoria",
                                            tint = ChispaDanger,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Vitrine e bloqueio automático por negativos
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ChispaCream,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Vitrine e bloqueio por negativos",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = ChispaInk,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Exibir na vitrine", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk))
                                    Switch(
                                        checked = isShowcaseItem,
                                        onCheckedChange = { isShowcaseItem = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = negThresholdText,
                                        onValueChange = { negThresholdText = it.filter(Char::isDigit).take(2) },
                                        label = { Text("Neg. p/ bloquear", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    OutlinedTextField(
                                        value = negWindowDaysText,
                                        onValueChange = { negWindowDaysText = it.filter(Char::isDigit).take(2) },
                                        label = { Text("Período (dias)", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    OutlinedTextField(
                                        value = autoUnlockPriceText,
                                        onValueChange = { autoUnlockPriceText = it.filter(Char::isDigit).take(4) },
                                        label = { Text("Preço auto (pts)", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Bloqueada agora (não inicia)", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk))
                                    Switch(
                                        checked = isTaskLocked,
                                        onCheckedChange = {
                                            isTaskLocked = it
                                            if (it) isShowcaseItem = true
                                        },
                                        colors = SwitchDefaults.colors(checkedTrackColor = ChispaDanger),
                                    )
                                }
                                if (isTaskLocked) {
                                    OutlinedTextField(
                                        value = unlockCostText,
                                        onValueChange = { unlockCostText = it.filter(Char::isDigit).take(4) },
                                        label = { Text("Custo para desbloquear (pontos)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("task_editor_unlock_cost_input"),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                }
                                val currentNegCount = metadata?.let { TaskPointsEngine.activeNegativeCount(it, nowMs) } ?: 0
                                if (currentNegCount > 0) {
                                    Text(
                                        text = "Negativos ativos na janela: $currentNegCount/${negThresholdText.toIntOrNull() ?: 3}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = ChispaDanger),
                                    )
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
                                        soundRepeatMinutes = alarmSoundRepeat,
                                        notificationRepeatMinutes = 0,
                                        lastDateTimeFiredAtMs = if (parsedMs != metadata?.alarm?.scheduledAtMs) null else metadata?.alarm?.lastDateTimeFiredAtMs,
                                    )
                                    val durationMins = durationMinutesText.toIntOrNull()?.coerceIn(0, 720) ?: 0
                                    val cleanStartTime = normalizeTimeHHmm(startTimeText)
                                    val finalRule = if (recurrenceType == RecurrenceType.NONE) {
                                        TaskRecurrenceRule()
                                    } else {
                                        TaskRecurrenceRule(
                                            type = recurrenceType,
                                            interval = recurrenceInterval.coerceAtLeast(1),
                                            daysOfWeek = recurrenceDays.toList().filter { it in 1..7 }.distinct().sorted(),
                                            timeOfDay = cleanStartTime,
                                            anchorDateIso = cleanDue?.takeIf { it.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) }
                                                ?: metadata?.recurrence?.anchorDateIso?.takeIf { it.isNotBlank() }
                                                ?: todayIsoDate(),
                                            rawPhrase = recurrencePhrase.trim(),
                                        )
                                    }
                                    val cleanDeadlineDate = deadlineDateIso.trim()
                                    val cleanDeadlineTime = normalizeTimeHHmm(deadlineTimeText)
                                    val parsedDeadlineMs = when {
                                        cleanDeadlineDate.isNotEmpty() && cleanDeadlineTime.isNotEmpty() ->
                                            parseScheduledEpochMs(cleanDeadlineDate, cleanDeadlineTime)
                                        cleanDeadlineDate.isNotEmpty() ->
                                            parseScheduledEpochMs(cleanDeadlineDate, "23:59")
                                        cleanDeadlineTime.isNotEmpty() ->
                                            parseScheduledEpochMs(cleanDue, cleanDeadlineTime)
                                        else -> null
                                    }
                                    onSave(
                                        TaskEditorPayload(
                                            title = cleanTitle,
                                            description = description.trim(),
                                            priority = priority,
                                            dueDateIso = cleanDue,
                                            expiresAtDateIso = cleanExpires,
                                            scheduleType = scheduleType,
                                            alarm = nextAlarm,
                                            durationMinutes = durationMins,
                                            startTimeText = cleanStartTime,
                                            recurrence = finalRule,
                                            requirements = reqDrafts.toList(),
                                            timerOnClick = timerOnClick,
                                            doubleClickCompletes = doubleClickCompletes,
                                            categoryId = selectedCategoryId,
                                            subcategoryId = selectedSubcategoryId,
                                            deadlineDateIso = cleanDeadlineDate,
                                            deadlineTimeText = cleanDeadlineTime,
                                            deadlineAtMs = parsedDeadlineMs,
                                            linkingEnabled = linkingEnabled,
                                            links = linkRulesDraft.toList(),
                                            parentTaskId = selectedParentTaskId,
                                            newSubtaskTitles = newSubtaskTitles.toList(),
                                            improvementNotes = improvementDrafts.toList(),
                                            lockConfig = (metadata?.lockConfig ?: TaskLockConfig()).copy(
                                                isShowcaseItem = isShowcaseItem || isTaskLocked,
                                                isLocked = isTaskLocked,
                                                unlockCostPoints = if (isTaskLocked) {
                                                    unlockCostText.toIntOrNull()?.coerceAtLeast(0)
                                                        ?: autoUnlockPriceText.toIntOrNull()?.coerceAtLeast(5)
                                                        ?: 25
                                                } else {
                                                    0
                                                },
                                                autoUnlockPrice = autoUnlockPriceText.toIntOrNull()?.coerceAtLeast(5) ?: 25,
                                                negativeThreshold = negThresholdText.toIntOrNull()?.coerceIn(1, 30) ?: 3,
                                                windowDays = negWindowDaysText.toIntOrNull()?.coerceIn(1, 90) ?: 7,
                                            ),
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
                text = buildString {
                    if (metadata.effectiveStartTimeText().isNotBlank()) append("Início: ${metadata.effectiveStartTimeText()} · ")
                    if (metadata.durationMinutes > 0) append("Duração: ${metadata.durationMinutes} min · ")
                    if (metadata.recurrence.isRoutine) append("Rotina: ${metadata.recurrence.shortLabel()} · ")
                    append("Expiração: ${metadata.expiresAtDateIso?.takeIf { it.isNotBlank() } ?: "Sem data"} · ${metadata.scheduleType.label}")
                },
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
