package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TaskItemEntity
import com.example.lousa.model.CalendarEventOccurrence
import com.example.lousa.model.CalendarScheduleEngine
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.TaskCategory
import com.example.lousa.model.TaskSubcategory
import com.example.lousa.model.calendarToIsoDate
import com.example.lousa.model.computeIncomingLinks
import com.example.lousa.model.computeSubtaskProgress
import com.example.lousa.model.formatDeadlineShort
import com.example.lousa.model.formatDurationFriendly
import com.example.lousa.model.formatIsoDateBr
import com.example.lousa.model.formatLinkTriggerLabel
import com.example.lousa.model.isoWeekdayOfDate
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
import com.example.ui.theme.ChispaInfo
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar
import java.util.Locale

internal val RoutineAccentColor = Color(0xFF1F7A8C)
internal val RoutineSoftColor = Color(0xFFE3F2F6)

private enum class CalendarViewMode {
    MONTH,
    DAY_TIMELINE,
}

private data class PositionedCalendarEvent(
    val occurrence: CalendarEventOccurrence,
    val columnIndex: Int,
    val columnCount: Int,
)

/**
 * Calendário completo in-box (NÃO usa ModalBottomSheet/Dialog nativo — seguro no WindowManager overlay!).
 * - Visão mensal (grade de ~30 dias) com indicadores coloridos (Rotina / Única / Fixa) e botão "+".
 * - Ao tocar em um dia, abre a linha do tempo scrollável 00:00–23:59 com barras proporcionais à duração.
 * - Ao tocar na barra de uma tarefa, abre um bottom sheet in-box com detalhes, toggle de alarme,
 *   Iniciar agora, Editar e Excluir.
 */
@Composable
fun TasksCalendarOverlay(
    visible: Boolean,
    tasks: List<TaskItemEntity>,
    metadataById: Map<String, FurnitureTaskState>,
    categories: List<TaskCategory> = emptyList(),
    subcategories: List<TaskSubcategory> = emptyList(),
    onDismiss: () -> Unit,
    onCreateForSlot: (dateIso: String, startTimeHHmm: String?) -> Unit,
    onEditTask: (TaskItemEntity) -> Unit,
    onDeleteTask: (String) -> Unit,
    onStartTaskNow: (String) -> Unit,
    onToggleTaskAlarm: (taskId: String, dateIso: String) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val todayIso = remember { todayIsoDate() }
        val initialCal = remember { Calendar.getInstance() }
        var displayedYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
        var displayedMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) } // 0..11
        var selectedDateIso by remember { mutableStateOf(todayIso) }
        var viewMode by remember { mutableStateOf(CalendarViewMode.MONTH) }
        var selectedOccurrence by remember { mutableStateOf<CalendarEventOccurrence?>(null) }

        // Mantém os detalhes da barra selecionada sincronizados se alarme/tarefa mudar
        val activeOccurrence = remember(selectedOccurrence, tasks, metadataById) {
            val cur = selectedOccurrence ?: return@remember null
            val latestTask = tasks.firstOrNull { it.id == cur.task.id && !it.isDeleted } ?: return@remember null
            val latestMeta = metadataById[latestTask.id]
            cur.copy(task = latestTask, metadata = latestMeta)
        }

        val monthTitle = remember(displayedYear, displayedMonth) {
            val months = listOf(
                "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro",
            )
            "${months[displayedMonth.coerceIn(0, 11)]} $displayedYear"
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChispaCream)
                .testTag("tasks_calendar_overlay"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = ChispaSurface,
                    border = BorderStroke(1.dp, ChispaBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                if (viewMode == CalendarViewMode.DAY_TIMELINE) {
                                    viewMode = CalendarViewMode.MONTH
                                } else {
                                    onDismiss()
                                }
                            },
                            modifier = Modifier.testTag("calendar_back_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (viewMode == CalendarViewMode.DAY_TIMELINE) "Voltar ao mês" else "Fechar calendário",
                                tint = ChispaInk,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (viewMode == CalendarViewMode.MONTH) "Calendário" else formatIsoDateBr(selectedDateIso),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = ChispaInk,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (viewMode == CalendarViewMode.MONTH) monthTitle else "Linha do tempo · 00:00–23:59",
                                style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                                maxLines = 1,
                            )
                        }
                        TextButton(
                            onClick = {
                                val nowCal = Calendar.getInstance()
                                displayedYear = nowCal.get(Calendar.YEAR)
                                displayedMonth = nowCal.get(Calendar.MONTH)
                                selectedDateIso = todayIso
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Hoje", color = ChispaSparkDark, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                        IconButton(
                            onClick = { onCreateForSlot(selectedDateIso, "09:00") },
                            modifier = Modifier.testTag("calendar_add_task_button"),
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = "Nova tarefa no calendário",
                                tint = ChispaSpark,
                            )
                        }
                    }
                }

                // Legenda de cores
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LegendDot(color = ChispaSpark, label = "Única")
                    LegendDot(color = RoutineAccentColor, label = "Rotina")
                    LegendDot(color = ChispaAmberDark, label = "Fixa")
                    if (viewMode == CalendarViewMode.MONTH) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Toque em um dia para abrir 00:00–23:59",
                            style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                        )
                    }
                }

                if (viewMode == CalendarViewMode.MONTH) {
                    MonthCalendarView(
                        year = displayedYear,
                        month = displayedMonth,
                        todayIso = todayIso,
                        selectedDateIso = selectedDateIso,
                        tasks = tasks,
                        metadataById = metadataById,
                        categories = categories,
                        subcategories = subcategories,
                        onPrevMonth = {
                            if (displayedMonth == 0) {
                                displayedMonth = 11
                                displayedYear -= 1
                            } else {
                                displayedMonth -= 1
                            }
                        },
                        onNextMonth = {
                            if (displayedMonth == 11) {
                                displayedMonth = 0
                                displayedYear += 1
                            } else {
                                displayedMonth += 1
                            }
                        },
                        onDayClick = { dateIso ->
                            selectedDateIso = dateIso
                            viewMode = CalendarViewMode.DAY_TIMELINE
                        },
                        onSelectOccurrence = { occ -> selectedOccurrence = occ },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    DayTimelineView(
                        dateIso = selectedDateIso,
                        tasks = tasks,
                        metadataById = metadataById,
                        categories = categories,
                        subcategories = subcategories,
                        onEmptyHourClick = { hour ->
                            onCreateForSlot(selectedDateIso, String.format(Locale.US, "%02d:00", hour))
                        },
                        onSelectOccurrence = { occ -> selectedOccurrence = occ },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Bottom sheet IN-BOX ao tocar em uma barra de tarefa
            AnimatedVisibility(
                visible = activeOccurrence != null,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
                modifier = Modifier.fillMaxSize(),
            ) {
                val occ = activeOccurrence
                if (occ != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x88090D16))
                            .clickable { selectedOccurrence = null },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        CalendarEventDetailSheet(
                            occurrence = occ,
                            allTasks = tasks,
                            metadataById = metadataById,
                            categories = categories,
                            subcategories = subcategories,
                            onDismiss = { selectedOccurrence = null },
                            onStartNow = {
                                selectedOccurrence = null
                                onStartTaskNow(occ.task.id)
                            },
                            onEdit = {
                                selectedOccurrence = null
                                onEditTask(occ.task)
                            },
                            onDelete = {
                                selectedOccurrence = null
                                onDeleteTask(occ.task.id)
                            },
                            onToggleAlarm = {
                                onToggleTaskAlarm(occ.task.id, occ.dateIso)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCalendarView(
    year: Int,
    month: Int,
    todayIso: String,
    selectedDateIso: String,
    tasks: List<TaskItemEntity>,
    metadataById: Map<String, FurnitureTaskState>,
    categories: List<TaskCategory>,
    subcategories: List<TaskSubcategory>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (String) -> Unit,
    onSelectOccurrence: (CalendarEventOccurrence) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cells = remember(year, month) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val firstIsoDay = isoWeekdayOfDate(calendarToIsoDate(cal)) // 1=Seg..7=Dom
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val leadingEmpty = (firstIsoDay - 1).coerceIn(0, 6)
        val list = mutableListOf<String?>()
        repeat(leadingEmpty) { list.add(null) }
        for (d in 1..daysInMonth) {
            cal.set(Calendar.DAY_OF_MONTH, d)
            list.add(calendarToIsoDate(cal))
        }
        while (list.size % 7 != 0) list.add(null)
        list
    }

    val occurrencesByDate = remember(cells, tasks, metadataById) {
        cells.filterNotNull().associateWith { dateIso ->
            CalendarScheduleEngine.occurrencesForDate(tasks, metadataById, dateIso)
        }
    }

    val selectedOccurrences = occurrencesByDate[selectedDateIso]
        ?: CalendarScheduleEngine.occurrencesForDate(tasks, metadataById, selectedDateIso)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Navegação de mês
        Surface(
            color = ChispaSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ChispaBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onPrevMonth, modifier = Modifier.testTag("calendar_prev_month")) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Mês anterior", tint = ChispaInk)
                    }
                    val monthNames = listOf(
                        "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                        "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro",
                    )
                    Text(
                        text = "${monthNames[month.coerceIn(0, 11)]} · $year",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = ChispaInk,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    IconButton(onClick = onNextMonth, modifier = Modifier.testTag("calendar_next_month")) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Próximo mês", tint = ChispaInk)
                    }
                }

                // Cabeçalho dias da semana
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom").forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ChispaInkMuted,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                        )
                    }
                }

                // Semanas
                val rows = cells.chunked(7)
                rows.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        week.forEach { dateIso ->
                            if (dateIso == null) {
                                Box(modifier = Modifier.weight(1f).height(48.dp))
                            } else {
                                val dayNum = dateIso.substringAfterLast("-").toIntOrNull() ?: 1
                                val isToday = dateIso == todayIso
                                val isSelected = dateIso == selectedDateIso
                                val occs = occurrencesByDate[dateIso].orEmpty()
                                val hasRoutine = occs.any { it.isRoutine }
                                val hasUnique = occs.any { !it.isRoutine && !it.isFixed }
                                val hasFixed = occs.any { it.isFixed }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> ChispaSparkSoft
                                                isToday -> ChispaAmberSoft.copy(alpha = 0.6f)
                                                else -> Color.Transparent
                                            },
                                        )
                                        .border(
                                            width = if (isSelected) 1.5.dp else if (isToday) 1.dp else 0.dp,
                                            color = when {
                                                isSelected -> ChispaSpark
                                                isToday -> ChispaAmber
                                                else -> Color.Transparent
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable { onDayClick(dateIso) }
                                        .testTag("calendar_day_$dateIso"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = when {
                                                    isSelected -> ChispaSparkDark
                                                    isToday -> ChispaAmberText
                                                    else -> ChispaInk
                                                },
                                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            val catColors = occs
                                                .mapNotNull { resolveEffectiveCategoryColorArgb(it.metadata, categories, subcategories) }
                                                .distinct()
                                                .take(3)
                                            if (catColors.isNotEmpty()) {
                                                catColors.forEach { cArgb ->
                                                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color(cArgb)))
                                                }
                                            } else {
                                                if (hasRoutine) {
                                                    Box(Modifier.size(5.dp).clip(CircleShape).background(RoutineAccentColor))
                                                }
                                                if (hasUnique) {
                                                    Box(Modifier.size(5.dp).clip(CircleShape).background(ChispaSpark))
                                                }
                                                if (hasFixed) {
                                                    Box(Modifier.size(5.dp).clip(CircleShape).background(ChispaAmberDark))
                                                }
                                            }
                                        }
                                        if (occs.size > 1) {
                                            Text(
                                                text = "${occs.size}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 8.5.sp,
                                                    fontFamily = MonoFontFamily,
                                                    color = ChispaInkMuted,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Resumo rápido do dia selecionado
        Text(
            text = "Eventos de ${formatIsoDateBr(selectedDateIso)} (${selectedOccurrences.size})",
            style = MaterialTheme.typography.labelLarge.copy(
                color = ChispaInk,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        if (selectedOccurrences.isEmpty()) {
            Surface(
                color = ChispaSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ChispaBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Nenhuma tarefa agendada para este dia. Toque no dia para ver a linha do tempo ou em + para criar.",
                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                    modifier = Modifier.padding(14.dp),
                )
            }
        } else {
            selectedOccurrences.forEach { occ ->
                val catColorArgb = resolveEffectiveCategoryColorArgb(occ.metadata, categories, subcategories)
                val catLabel = resolveCategoryDisplayLabel(occ.metadata, categories, subcategories)
                val accent = when {
                    catColorArgb != null -> Color(catColorArgb)
                    occ.isRoutine -> RoutineAccentColor
                    else -> ChispaSpark
                }
                val bg = when {
                    catColorArgb != null -> Color(catColorArgb).copy(alpha = 0.14f)
                    occ.isRoutine -> RoutineSoftColor
                    else -> ChispaSparkSoft
                }
                val deadlineTxt = occ.metadata?.let {
                    formatDeadlineShort(it.deadlineAtMs, it.deadlineDateIso, it.deadlineTimeText)
                }.orEmpty()
                Surface(
                    onClick = { onSelectOccurrence(occ) },
                    color = bg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (occ.isFixed) 1.5.dp else 1.dp,
                        color = if (occ.isFixed) ChispaAmberDark else accent.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent),
                        )
                        Text(
                            text = "${occ.startTimeText}–${occ.endTimeText}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                            ),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = occ.task.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = ChispaInk,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = buildString {
                                if (catLabel.isNotEmpty()) append(catLabel)
                                if (occ.isRoutine) {
                                    if (isNotEmpty()) append(" · ")
                                    append("Rotina · ${occ.shortRecurrenceLabel}")
                                }
                                if (occ.isFixed) {
                                    if (isNotEmpty()) append(" · ")
                                    append("Fixa")
                                }
                                if (deadlineTxt.isNotEmpty()) {
                                    if (isNotEmpty()) append(" · ")
                                    append("Prazo $deadlineTxt")
                                }
                                if (isEmpty()) append("Única · ${occ.durationMinutes} min")
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (occ.metadata?.alarm?.dateTimeEnabled == true) {
                            Icon(Icons.Default.Alarm, contentDescription = "Alarme ativo", tint = ChispaAmberDark, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun DayTimelineView(
    dateIso: String,
    tasks: List<TaskItemEntity>,
    metadataById: Map<String, FurnitureTaskState>,
    categories: List<TaskCategory>,
    subcategories: List<TaskSubcategory>,
    onEmptyHourClick: (Int) -> Unit,
    onSelectOccurrence: (CalendarEventOccurrence) -> Unit,
    modifier: Modifier = Modifier,
) {
    val occurrences = remember(dateIso, tasks, metadataById) {
        CalendarScheduleEngine.occurrencesForDate(tasks, metadataById, dateIso)
    }
    val positioned = remember(occurrences) { layoutOverlappingEvents(occurrences) }
    val hourHeight = 56.dp
    val totalHeight = hourHeight * 24
    val scrollState = rememberScrollState()
    val density = LocalDensity.current

    LaunchedEffect(dateIso, occurrences.size) {
        val firstMin = occurrences.minOfOrNull { it.startMinuteOfDay } ?: (8 * 60)
        val scrollHour = ((firstMin / 60) - 1).coerceIn(0, 18)
        val px = with(density) { (hourHeight * scrollHour).toPx() }.toInt()
        scrollState.scrollTo(px)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("calendar_day_timeline"),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight),
        ) {
            val labelWidth = 48.dp
            val areaWidth = (maxWidth - labelWidth).coerceAtLeast(120.dp)

            // Linhas de hora 00:00–23:59 clicáveis para criar tarefa naquela hora
            Column(modifier = Modifier.fillMaxSize()) {
                for (hour in 0..23) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(hourHeight)
                            .clickable { onEmptyHourClick(hour) },
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = String.format(Locale.US, "%02d:00", hour),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                color = ChispaInkMuted,
                                fontSize = 10.sp,
                            ),
                            modifier = Modifier
                                .width(labelWidth)
                                .padding(end = 6.dp),
                            textAlign = TextAlign.End,
                        )
                        HorizontalDivider(
                            color = ChispaBorder,
                            thickness = 1.dp,
                            modifier = Modifier.weight(1f).padding(top = 6.dp),
                        )
                    }
                }
            }

            // Barras coloridas proporcionais à duração (estilo Google Calendar)
            positioned.forEach { pe ->
                val occ = pe.occurrence
                val topDp = hourHeight * (occ.startMinuteOfDay / 60f)
                val barHeightDp = (hourHeight * (occ.durationMinutes.coerceAtLeast(20) / 60f)).coerceAtLeast(26.dp)
                val colWidth = areaWidth / pe.columnCount.coerceAtLeast(1)
                val leftDp = labelWidth + colWidth * pe.columnIndex + 2.dp
                val catColorArgb = resolveEffectiveCategoryColorArgb(occ.metadata, categories, subcategories)
                val accentColor = when {
                    catColorArgb != null -> Color(catColorArgb)
                    occ.isRoutine -> RoutineAccentColor
                    else -> ChispaSpark
                }
                val bgColor = when {
                    catColorArgb != null -> Color(catColorArgb).copy(alpha = 0.16f)
                    occ.isRoutine -> RoutineSoftColor
                    else -> ChispaSparkSoft
                }
                val borderColor = if (occ.isFixed) ChispaAmberDark else accentColor

                Surface(
                    onClick = { onSelectOccurrence(occ) },
                    shape = RoundedCornerShape(10.dp),
                    color = bgColor,
                    border = BorderStroke(if (occ.isFixed) 1.6.dp else 1.dp, borderColor),
                    modifier = Modifier
                        .offset(x = leftDp, y = topDp)
                        .width((colWidth - 4.dp).coerceAtLeast(48.dp))
                        .height(barHeightDp)
                        .testTag("calendar_event_bar_${occ.task.id}"),
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxSize()
                                .background(accentColor),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = occ.task.title,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = ChispaInk,
                                        fontSize = 11.5.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (occ.isFixed) {
                                    Text(
                                        text = "FIXA",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ChispaAmberText,
                                            fontFamily = MonoFontFamily,
                                        ),
                                    )
                                }
                            }
                            if (barHeightDp >= 38.dp) {
                                Text(
                                    text = buildString {
                                        append("${occ.startTimeText}–${occ.endTimeText}")
                                        if (occ.isRoutine) append(" · Rotina")
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        color = if (occ.isRoutine) RoutineAccentColor else ChispaInkSecondary,
                                        fontFamily = MonoFontFamily,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarEventDetailSheet(
    occurrence: CalendarEventOccurrence,
    allTasks: List<TaskItemEntity>,
    metadataById: Map<String, FurnitureTaskState>,
    categories: List<TaskCategory>,
    subcategories: List<TaskSubcategory>,
    onDismiss: () -> Unit,
    onStartNow: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleAlarm: () -> Unit,
) {
    val task = occurrence.task
    val meta = occurrence.metadata
    val alarmEnabled = meta?.alarm?.dateTimeEnabled == true
    val catColorArgb = resolveEffectiveCategoryColorArgb(meta, categories, subcategories)
    val catLabel = resolveCategoryDisplayLabel(meta, categories, subcategories)
    val accentColor = when {
        catColorArgb != null -> Color(catColorArgb)
        occurrence.isRoutine -> RoutineAccentColor
        else -> ChispaSpark
    }
    val deadlineTxt = meta?.let {
        formatDeadlineShort(it.deadlineAtMs, it.deadlineDateIso, it.deadlineTimeText)
    }.orEmpty()
    val subtaskProgress = remember(task.id, allTasks, metadataById) {
        computeSubtaskProgress(task.id, allTasks, metadataById)
    }
    val parentTitle = remember(meta?.parentTaskId, allTasks) {
        meta?.parentTaskId?.let { pid -> allTasks.firstOrNull { it.id == pid && !it.isDeleted }?.title }
    }
    val incomingLinks = remember(task.id, metadataById) {
        computeIncomingLinks(task.id, metadataById)
    }
    val outgoingLinks = remember(meta) {
        if (meta?.linkingEnabled == true) meta.links else emptyList()
    }

    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = ChispaSurface,
        border = BorderStroke(1.dp, ChispaBorder),
        shadowElevation = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = false) {}
            .testTag("calendar_event_detail_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Handle visual
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(ChispaBorder),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = ChispaInk,
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar detalhes", tint = ChispaInkSecondary)
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(color = ChispaCream, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "${formatIsoDateBr(occurrence.dateIso)} · ${occurrence.startTimeText}–${occurrence.endTimeText} (${occurrence.durationMinutes} min)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = ChispaInk,
                            fontFamily = MonoFontFamily,
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (occurrence.isRoutine) {
                    Surface(color = RoutineSoftColor, shape = RoundedCornerShape(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.Repeat, contentDescription = null, tint = RoutineAccentColor, modifier = Modifier.size(13.dp))
                            Text(
                                text = "Rotina · ${occurrence.shortRecurrenceLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = RoutineAccentColor,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
                if (occurrence.isFixed) {
                    Surface(color = ChispaAmberSoft, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "Fixa",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ChispaAmberText,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (catLabel.isNotEmpty() || deadlineTxt.isNotEmpty() || parentTitle != null) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (catLabel.isNotEmpty()) {
                        Surface(
                            color = accentColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(accentColor))
                                Text(
                                    text = catLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = ChispaInk,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                    }
                    if (deadlineTxt.isNotEmpty()) {
                        Surface(color = ChispaAmberSoft, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "Prazo: $deadlineTxt",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = ChispaAmberText,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (parentTitle != null) {
                        Surface(color = ChispaCream, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "Filha de: $parentTitle",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = ChispaInkSecondary,
                                    fontWeight = FontWeight.Medium,
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (subtaskProgress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Subtarefas",
                            style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "${subtaskProgress.completedCount}/${subtaskProgress.totalCount} · ${subtaskProgress.percent}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (subtaskProgress.percent == 100) ChispaSuccess else ChispaSparkDark,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    LinearProgressIndicator(
                        progress = { subtaskProgress.fraction },
                        color = if (subtaskProgress.percent == 100) ChispaSuccess else ChispaSpark,
                        trackColor = ChispaBorder,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                    )
                }
            }

            val desc = meta?.description?.ifBlank { task.notes } ?: task.notes
            if (desc.isNotBlank()) {
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (meta != null && meta.requirements.isNotEmpty()) {
                Text(
                    text = "Requisitos: " + meta.requirements.joinToString(", ") { it.text },
                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (outgoingLinks.isNotEmpty()) {
                val names = outgoingLinks.joinToString(", ") { rule ->
                    val targetName = allTasks.firstOrNull { it.id == rule.targetTaskId }?.title ?: rule.targetTaskTitle.ifBlank { "Tarefa" }
                    "$targetName (${formatLinkTriggerLabel(rule.trigger, rule.delayMinutes)})"
                }
                Text(
                    text = "Linka ${outgoingLinks.size} tarefa(s): $names",
                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaSparkDark, fontWeight = FontWeight.Medium),
                )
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

            // Toggle de alarme
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ChispaCream,
                border = BorderStroke(1.dp, ChispaBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Default.Alarm,
                            contentDescription = null,
                            tint = if (alarmEnabled) ChispaAmberDark else ChispaInkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (alarmEnabled) "Alarme ativo (${meta?.alarm?.scheduledTimeText?.ifBlank { occurrence.startTimeText } ?: occurrence.startTimeText})" else "Ativar alarme desta tarefa",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk, fontWeight = FontWeight.Medium),
                        )
                    }
                    Switch(
                        checked = alarmEnabled,
                        onCheckedChange = { onToggleAlarm() },
                        colors = SwitchDefaults.colors(checkedTrackColor = accentColor),
                        modifier = Modifier.testTag("calendar_detail_alarm_toggle"),
                    )
                }
            }

            // Botões: Iniciar agora, Editar, Excluir
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onStartNow,
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSuccess),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("calendar_detail_start_button"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Iniciar agora", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onEdit,
                    border = BorderStroke(1.dp, ChispaBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("calendar_detail_edit_button"),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = ChispaInfo, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Editar", color = ChispaInk, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onDelete,
                    border = BorderStroke(1.dp, ChispaDanger.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("calendar_detail_delete_button"),
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Excluir tarefa", tint = ChispaDanger, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontSize = 11.sp))
    }
}

/**
 * Distribui eventos sobrepostos em colunas lado a lado para evitar barras escondidas.
 */
private fun layoutOverlappingEvents(events: List<CalendarEventOccurrence>): List<PositionedCalendarEvent> {
    if (events.isEmpty()) return emptyList()
    val sorted = events.sortedWith(compareBy<CalendarEventOccurrence> { it.startMinuteOfDay }.thenByDescending { it.durationMinutes })
    val colEndTimes = mutableListOf<Int>()
    val assignedCol = mutableMapOf<Int, Int>()
    val groups = mutableListOf<MutableList<Int>>()
    var currentGroupEnd = -1

    sorted.forEachIndexed { idx, ev ->
        val start = ev.startMinuteOfDay
        val end = (ev.startMinuteOfDay + ev.durationMinutes.coerceAtLeast(20)).coerceAtMost(1440)
        if (groups.isEmpty() || start >= currentGroupEnd) {
            groups.add(mutableListOf(idx))
            colEndTimes.clear()
            colEndTimes.add(end)
            assignedCol[idx] = 0
            currentGroupEnd = end
        } else {
            var placedCol = colEndTimes.indexOfFirst { it <= start }
            if (placedCol == -1) {
                placedCol = colEndTimes.size
                colEndTimes.add(end)
            } else {
                colEndTimes[placedCol] = end
            }
            assignedCol[idx] = placedCol
            groups.last().add(idx)
            if (end > currentGroupEnd) currentGroupEnd = end
        }
    }

    val result = mutableListOf<PositionedCalendarEvent>()
    for (group in groups) {
        val maxCol = group.maxOf { assignedCol[it] ?: 0 } + 1
        for (idx in group) {
            result.add(
                PositionedCalendarEvent(
                    occurrence = sorted[idx],
                    columnIndex = assignedCol[idx] ?: 0,
                    columnCount = maxCol,
                ),
            )
        }
    }
    return result
}
