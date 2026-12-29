package com.example.lousa.model

import com.example.data.local.TaskItemEntity
import com.example.data.model.TaskPriority
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Tipo de recorrência para tarefas rotineiras.
 * `daysOfWeek` usa padrão ISO: 1=Seg, 2=Ter, 3=Qua, 4=Qui, 5=Sex, 6=Sáb, 7=Dom.
 */
@Serializable
enum class RecurrenceType(val label: String, val shortLabel: String) {
    NONE("Única", "Única"),
    DAILY("Todo dia", "Todo dia"),
    WEEKDAYS("Dias da semana", "Semanal"),
    EVERY_X_DAYS("A cada X dias", "A cada X dias"),
    EVERY_X_HOURS("A cada X horas", "A cada X horas"),
    MONTHLY("1x por mês", "Mensal"),
    YEARLY("1x por ano", "Anual");

    companion object {
        fun fromRaw(raw: String?): RecurrenceType = when (raw?.trim()?.lowercase()) {
            "daily", "todo dia", "todos os dias", "diario", "diário" -> DAILY
            "weekdays", "weekly", "dias da semana", "semanal" -> WEEKDAYS
            "every_x_days", "every_days", "x_days", "a cada x dias" -> EVERY_X_DAYS
            "every_x_hours", "every_hours", "x_hours", "a cada x horas" -> EVERY_X_HOURS
            "monthly", "mensal", "1x por mês", "1x por mes" -> MONTHLY
            "yearly", "annual", "anual", "1x por ano" -> YEARLY
            else -> NONE
        }
    }
}

@Serializable
data class TaskRecurrenceRule(
    val type: RecurrenceType = RecurrenceType.NONE,
    val interval: Int = 1,
    val daysOfWeek: List<Int> = emptyList(), // ISO: 1=Seg .. 7=Dom
    val timeOfDay: String = "", // "HH:mm"
    val anchorDateIso: String = "", // "YYYY-MM-DD"
    val rawPhrase: String = "",
) {
    val isRoutine: Boolean
        get() = type != RecurrenceType.NONE

    fun shortLabel(): String {
        val timeSuffix = timeOfDay.trim().takeIf { it.matches(TIME_HHMM_REGEX) }?.let { " $it" }.orEmpty()
        return when (type) {
            RecurrenceType.NONE -> ""
            RecurrenceType.DAILY -> "Todo dia$timeSuffix"
            RecurrenceType.WEEKDAYS -> {
                val sorted = daysOfWeek.filter { it in 1..7 }.distinct().sorted()
                if (sorted.isEmpty()) {
                    "Semanal$timeSuffix"
                } else {
                    val daysText = sorted.joinToString(", ") { isoWeekdayShort(it) }
                    val prefix = if (sorted.size == 1 && sorted.first() in listOf(6, 7)) "Todo" else "Toda"
                    "$prefix $daysText$timeSuffix"
                }
            }
            RecurrenceType.EVERY_X_DAYS -> {
                val d = interval.coerceAtLeast(1)
                if (d == 1) "Todo dia$timeSuffix" else "A cada $d dias$timeSuffix"
            }
            RecurrenceType.EVERY_X_HOURS -> {
                val h = interval.coerceAtLeast(1)
                if (h == 1) "A cada 1 hora$timeSuffix" else "A cada $h horas$timeSuffix"
            }
            RecurrenceType.MONTHLY -> {
                val day = anchorDateIso.split("-").getOrNull(2)?.toIntOrNull()
                if (day != null) "Todo mês dia $day$timeSuffix" else "1x por mês$timeSuffix"
            }
            RecurrenceType.YEARLY -> {
                val parts = anchorDateIso.split("-")
                val day = parts.getOrNull(2)?.toIntOrNull()
                val month = parts.getOrNull(1)?.toIntOrNull()
                if (day != null && month != null) {
                    String.format(Locale.US, "Todo ano %02d/%02d%s", day, month, timeSuffix)
                } else {
                    "1x por ano$timeSuffix"
                }
            }
        }
    }
}

private val TIME_HHMM_REGEX = Regex("""^\d{2}:\d{2}$""")

fun isoWeekdayShort(isoDay: Int): String = when (isoDay) {
    1 -> "seg"
    2 -> "ter"
    3 -> "qua"
    4 -> "qui"
    5 -> "sex"
    6 -> "sáb"
    7 -> "dom"
    else -> ""
}

fun isoWeekdayFull(isoDay: Int): String = when (isoDay) {
    1 -> "Segunda"
    2 -> "Terça"
    3 -> "Quarta"
    4 -> "Quinta"
    5 -> "Sexta"
    6 -> "Sábado"
    7 -> "Domingo"
    else -> ""
}

fun normalizeTimeHHmm(raw: String?): String {
    val clean = raw?.trim().orEmpty()
    val match = Regex("""^(\d{1,2}):(\d{2})$""").find(clean) ?: return ""
    val h = match.groupValues[1].toIntOrNull()?.takeIf { it in 0..23 } ?: return ""
    val m = match.groupValues[2].toIntOrNull()?.takeIf { it in 0..59 } ?: return ""
    return String.format(Locale.US, "%02d:%02d", h, m)
}

fun timeHHmmToMinutes(timeText: String?): Int? {
    val norm = normalizeTimeHHmm(timeText)
    if (norm.isEmpty()) return null
    val parts = norm.split(":")
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    return (h * 60 + m).coerceIn(0, 1439)
}

fun minutesToTimeHHmm(minutesOfDay: Int): String {
    val clamped = minutesOfDay.coerceIn(0, 1439)
    return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
}

fun formatElapsedTimerClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

fun parseIsoDateToCalendar(dateIso: String?): Calendar? {
    val clean = dateIso?.trim()?.takeIf { it.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) } ?: return null
    return runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.isLenient = false
        val d = sdf.parse(clean) ?: return null
        Calendar.getInstance().apply {
            time = d
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }.getOrNull()
}

fun calendarToIsoDate(cal: Calendar): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

fun addDaysIso(dateIso: String, days: Int): String {
    val cal = parseIsoDateToCalendar(dateIso) ?: Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, days)
    return calendarToIsoDate(cal)
}

fun isoWeekdayOfDate(dateIso: String): Int {
    val cal = parseIsoDateToCalendar(dateIso) ?: Calendar.getInstance()
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }
}

fun daysBetweenIso(fromIso: String, toIso: String): Long {
    val c1 = parseIsoDateToCalendar(fromIso) ?: return 0L
    val c2 = parseIsoDateToCalendar(toIso) ?: return 0L
    val diffMs = c2.timeInMillis - c1.timeInMillis
    return TimeUnit.MILLISECONDS.toDays(diffMs)
}

fun formatIsoDateBr(dateIso: String): String {
    val parts = dateIso.split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else dateIso
}

fun formatIsoDateShortBr(dateIso: String): String {
    val parts = dateIso.split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}" else dateIso
}

/**
 * Interpreta frases livres em português como:
 * - "toda segunda e quarta às 9h"
 * - "a cada 10 dias"
 * - "de 4 em 4 horas"
 * - "todo dia às 07:30"
 * - "uma vez por mês dia 15"
 * - "uma vez por ano"
 */
fun parseRecurrencePhrase(
    phrase: String,
    fallbackDateIso: String? = null,
): TaskRecurrenceRule? {
    val raw = phrase.trim()
    if (raw.isEmpty()) return null
    val lower = raw.lowercase()
        .replace('á', 'a').replace('à', 'a').replace('â', 'a').replace('ã', 'a')
        .replace('é', 'e').replace('ê', 'e')
        .replace('í', 'i')
        .replace('ó', 'o').replace('ô', 'o').replace('õ', 'o')
        .replace('ú', 'u')
        .replace('ç', 'c')

    val extractedTime = extractTimeFromPhrase(lower)
    val anchor = fallbackDateIso?.takeIf { it.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) } ?: todayIsoDate()

    // 1. A cada X horas / de X em X horas
    Regex("""(?:a cada|de)\s*(\d{1,3})(?:\s*em\s*\d{1,3})?\s*(?:hora|horas|h\b)""").find(lower)?.let { m ->
        val h = m.groupValues[1].toIntOrNull()?.coerceIn(1, 24) ?: 1
        return TaskRecurrenceRule(
            type = RecurrenceType.EVERY_X_HOURS,
            interval = h,
            timeOfDay = extractedTime,
            anchorDateIso = anchor,
            rawPhrase = raw,
        )
    }

    // 2. A cada X dias / de X em X dias
    Regex("""(?:a cada|de)\s*(\d{1,3})(?:\s*em\s*\d{1,3})?\s*(?:dia|dias)""").find(lower)?.let { m ->
        val d = m.groupValues[1].toIntOrNull()?.coerceIn(1, 365) ?: 1
        return TaskRecurrenceRule(
            type = if (d == 1) RecurrenceType.DAILY else RecurrenceType.EVERY_X_DAYS,
            interval = d,
            timeOfDay = extractedTime,
            anchorDateIso = anchor,
            rawPhrase = raw,
        )
    }

    // 3. Dias específicos da semana (ex.: "toda segunda e quarta às 9h", "seg, qua, sex")
    val detectedDays = mutableListOf<Int>()
    if (Regex("""\b(seg|segunda)\b""").containsMatchIn(lower)) detectedDays.add(1)
    if (Regex("""\b(ter|terca)\b""").containsMatchIn(lower)) detectedDays.add(2)
    if (Regex("""\b(qua|quarta)\b""").containsMatchIn(lower)) detectedDays.add(3)
    if (Regex("""\b(qui|quinta)\b""").containsMatchIn(lower)) detectedDays.add(4)
    if (Regex("""\b(sex|sexta)\b""").containsMatchIn(lower)) detectedDays.add(5)
    if (Regex("""\b(sab|sabado)\b""").containsMatchIn(lower)) detectedDays.add(6)
    if (Regex("""\b(dom|domingo)\b""").containsMatchIn(lower)) detectedDays.add(7)
    if ("dias uteis" in lower || "segunda a sexta" in lower || "seg a sex" in lower) {
        detectedDays.clear()
        detectedDays.addAll(listOf(1, 2, 3, 4, 5))
    } else if ("fim de semana" in lower || "finais de semana" in lower) {
        detectedDays.clear()
        detectedDays.addAll(listOf(6, 7))
    }
    if (detectedDays.isNotEmpty()) {
        return TaskRecurrenceRule(
            type = RecurrenceType.WEEKDAYS,
            interval = 1,
            daysOfWeek = detectedDays.distinct().sorted(),
            timeOfDay = extractedTime,
            anchorDateIso = anchor,
            rawPhrase = raw,
        )
    }

    // 4. Todo dia / diariamente
    if ("todo dia" in lower || "todos os dias" in lower || "diariamente" in lower || "diario" in lower || "diaria" in lower) {
        return TaskRecurrenceRule(
            type = RecurrenceType.DAILY,
            interval = 1,
            timeOfDay = extractedTime,
            anchorDateIso = anchor,
            rawPhrase = raw,
        )
    }

    // 5. Mensal
    if ("por mes" in lower || "todo mes" in lower || "mensal" in lower) {
        val dayMatch = Regex("""\bdia\s*(\d{1,2})\b""").find(lower)
        val anchorAdj = dayMatch?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..31 }?.let { day ->
            val parts = anchor.split("-")
            if (parts.size == 3) String.format(Locale.US, "%s-%s-%02d", parts[0], parts[1], day) else anchor
        } ?: anchor
        return TaskRecurrenceRule(
            type = RecurrenceType.MONTHLY,
            interval = 1,
            timeOfDay = extractedTime,
            anchorDateIso = anchorAdj,
            rawPhrase = raw,
        )
    }

    // 6. Anual
    if ("por ano" in lower || "todo ano" in lower || "anual" in lower) {
        return TaskRecurrenceRule(
            type = RecurrenceType.YEARLY,
            interval = 1,
            timeOfDay = extractedTime,
            anchorDateIso = anchor,
            rawPhrase = raw,
        )
    }

    // 7. Se mencionou apenas "toda semana" / "semanal"
    if ("toda semana" in lower || "por semana" in lower || "semanal" in lower) {
        return TaskRecurrenceRule(
            type = RecurrenceType.WEEKDAYS,
            interval = 1,
            daysOfWeek = listOf(isoWeekdayOfDate(anchor)),
            timeOfDay = extractedTime,
            anchorDateIso = anchor,
            rawPhrase = raw,
        )
    }

    return null
}

private fun extractTimeFromPhrase(normalizedLower: String): String {
    // Matches "09:30", "9:05"
    Regex("""\b(\d{1,2}):(\d{2})\b""").find(normalizedLower)?.let { m ->
        val h = m.groupValues[1].toIntOrNull()?.takeIf { it in 0..23 }
        val min = m.groupValues[2].toIntOrNull()?.takeIf { it in 0..59 }
        if (h != null && min != null) return String.format(Locale.US, "%02d:%02d", h, min)
    }
    // Matches "as 9h", "as 14h30", "9h"
    Regex("""(?:as\s*)?(\d{1,2})\s*h(?:\s*(\d{2}))?\b""").find(normalizedLower)?.let { m ->
        // Avoid matching "a cada 4 horas"
        val start = m.range.first
        val prefix = normalizedLower.substring(0, start)
        if (!prefix.trimEnd().endsWith("cada")) {
            val h = m.groupValues[1].toIntOrNull()?.takeIf { it in 0..23 }
            val min = m.groupValues[2].toIntOrNull()?.takeIf { it in 0..59 } ?: 0
            if (h != null) return String.format(Locale.US, "%02d:%02d", h, min)
        }
    }
    return ""
}

data class CalendarEventOccurrence(
    val task: TaskItemEntity,
    val metadata: FurnitureTaskState?,
    val dateIso: String,
    val startMinuteOfDay: Int,
    val durationMinutes: Int,
    val isRoutine: Boolean,
    val isFixed: Boolean,
    val shortRecurrenceLabel: String,
) {
    val endMinuteOfDay: Int
        get() = (startMinuteOfDay + durationMinutes).coerceAtMost(1440)

    val startTimeText: String
        get() = minutesToTimeHHmm(startMinuteOfDay)

    val endTimeText: String
        get() = minutesToTimeHHmm((startMinuteOfDay + durationMinutes).coerceAtMost(1439))
}

data class ProposedScheduleSlot(
    val taskId: String,
    val taskTitle: String,
    val dateIso: String,
    val startTimeText: String,
    val durationMinutes: Int,
    val usedPreferredHour: Boolean = false,
    val skippedFixedConflict: Boolean = false,
    val reason: String = "",
)

data class WeekScheduleProposal(
    val id: Long = System.currentTimeMillis(),
    val startDateIso: String,
    val slots: List<ProposedScheduleSlot>,
    val fixedPreservedCount: Int,
    val routineCount: Int,
    val summaryText: String,
)

object CalendarScheduleEngine {
    /**
     * Retorna todas as ocorrências (únicas, fixas e rotineiras) de uma data específica.
     */
    fun occurrencesForDate(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        dateIso: String,
    ): List<CalendarEventOccurrence> {
        val targetCal = parseIsoDateToCalendar(dateIso) ?: return emptyList()
        val targetIsoDay = isoWeekdayOfDate(dateIso)
        val targetDayOfMonth = targetCal.get(Calendar.DAY_OF_MONTH)
        val targetMonth = targetCal.get(Calendar.MONTH)
        val result = mutableListOf<CalendarEventOccurrence>()

        for (task in tasks) {
            if (task.isDeleted) continue
            val meta = metadataById[task.id]
            val rule = meta?.recurrence ?: TaskRecurrenceRule()
            val isFixed = meta?.scheduleType == TaskScheduleType.FIXED
            val duration = (meta?.durationMinutes?.takeIf { it > 0 } ?: 30).coerceIn(15, 720)
            val baseTimeText = meta?.effectiveStartTimeText().orEmpty()
            val baseStartMin = timeHHmmToMinutes(baseTimeText) ?: 9 * 60

            // Respeita expiração se definida (para rotinas)
            val expiresIso = meta?.expiresAtDateIso?.takeIf { it.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) }
            if (rule.isRoutine) {
                val anchorIso = rule.anchorDateIso.takeIf { it.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) }
                    ?: task.dueDateIso?.takeIf { it.matches(Regex("""^\d{4}-\d{2}-\d{2}$""")) }
                    ?: todayIsoDate(task.createdAtMs)
                if (dateIso < anchorIso) continue
                if (expiresIso != null && dateIso > expiresIso) continue

                val anchorCal = parseIsoDateToCalendar(anchorIso)
                when (rule.type) {
                    RecurrenceType.DAILY -> {
                        result.add(
                            CalendarEventOccurrence(
                                task = task,
                                metadata = meta,
                                dateIso = dateIso,
                                startMinuteOfDay = baseStartMin,
                                durationMinutes = duration,
                                isRoutine = true,
                                isFixed = isFixed,
                                shortRecurrenceLabel = rule.shortLabel(),
                            ),
                        )
                    }
                    RecurrenceType.WEEKDAYS -> {
                        val days = rule.daysOfWeek.filter { it in 1..7 }.distinct()
                        val matches = if (days.isEmpty()) {
                            isoWeekdayOfDate(anchorIso) == targetIsoDay
                        } else {
                            targetIsoDay in days
                        }
                        if (matches) {
                            result.add(
                                CalendarEventOccurrence(
                                    task = task,
                                    metadata = meta,
                                    dateIso = dateIso,
                                    startMinuteOfDay = baseStartMin,
                                    durationMinutes = duration,
                                    isRoutine = true,
                                    isFixed = isFixed,
                                    shortRecurrenceLabel = rule.shortLabel(),
                                ),
                            )
                        }
                    }
                    RecurrenceType.EVERY_X_DAYS -> {
                        val step = rule.interval.coerceAtLeast(1)
                        val diff = daysBetweenIso(anchorIso, dateIso)
                        if (diff >= 0 && diff % step == 0L) {
                            result.add(
                                CalendarEventOccurrence(
                                    task = task,
                                    metadata = meta,
                                    dateIso = dateIso,
                                    startMinuteOfDay = baseStartMin,
                                    durationMinutes = duration,
                                    isRoutine = true,
                                    isFixed = isFixed,
                                    shortRecurrenceLabel = rule.shortLabel(),
                                ),
                            )
                        }
                    }
                    RecurrenceType.EVERY_X_HOURS -> {
                        val stepHours = rule.interval.coerceAtLeast(1)
                        val startHour = (baseStartMin / 60).coerceIn(0, 23)
                        val startMinute = baseStartMin % 60
                        var curHour = startHour
                        var count = 0
                        while (curHour < 24 && count < 12) {
                            result.add(
                                CalendarEventOccurrence(
                                    task = task,
                                    metadata = meta,
                                    dateIso = dateIso,
                                    startMinuteOfDay = (curHour * 60 + startMinute).coerceIn(0, 1439),
                                    durationMinutes = duration.coerceAtMost(stepHours * 60),
                                    isRoutine = true,
                                    isFixed = isFixed,
                                    shortRecurrenceLabel = rule.shortLabel(),
                                ),
                            )
                            curHour += stepHours
                            count++
                        }
                    }
                    RecurrenceType.MONTHLY -> {
                        val anchorDay = anchorCal?.get(Calendar.DAY_OF_MONTH) ?: targetDayOfMonth
                        val maxDayInMonth = targetCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        if (targetDayOfMonth == minOf(anchorDay, maxDayInMonth)) {
                            result.add(
                                CalendarEventOccurrence(
                                    task = task,
                                    metadata = meta,
                                    dateIso = dateIso,
                                    startMinuteOfDay = baseStartMin,
                                    durationMinutes = duration,
                                    isRoutine = true,
                                    isFixed = isFixed,
                                    shortRecurrenceLabel = rule.shortLabel(),
                                ),
                            )
                        }
                    }
                    RecurrenceType.YEARLY -> {
                        val anchorDay = anchorCal?.get(Calendar.DAY_OF_MONTH) ?: targetDayOfMonth
                        val anchorMonth = anchorCal?.get(Calendar.MONTH) ?: targetMonth
                        if (targetMonth == anchorMonth && targetDayOfMonth == anchorDay) {
                            result.add(
                                CalendarEventOccurrence(
                                    task = task,
                                    metadata = meta,
                                    dateIso = dateIso,
                                    startMinuteOfDay = baseStartMin,
                                    durationMinutes = duration,
                                    isRoutine = true,
                                    isFixed = isFixed,
                                    shortRecurrenceLabel = rule.shortLabel(),
                                ),
                            )
                        }
                    }
                    RecurrenceType.NONE -> Unit
                }
            } else if (task.dueDateIso == dateIso) {
                result.add(
                    CalendarEventOccurrence(
                        task = task,
                        metadata = meta,
                        dateIso = dateIso,
                        startMinuteOfDay = baseStartMin,
                        durationMinutes = duration,
                        isRoutine = false,
                        isFixed = isFixed,
                        shortRecurrenceLabel = "",
                    ),
                )
            }
        }
        return result.sortedWith(compareBy<CalendarEventOccurrence> { it.startMinuteOfDay }.thenBy { it.task.title.lowercase() })
    }

    /**
     * Descobre os horários (horas cheias 6..22) mais usados pelo usuário com base no histórico
     * de tarefas agendadas, alarmes e conclusões.
     */
    fun preferredHoursFromHistory(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
    ): List<Int> {
        val counts = mutableMapOf<Int, Int>()
        val cal = Calendar.getInstance()
        for (task in tasks) {
            if (task.isDeleted) continue
            val meta = metadataById[task.id] ?: continue
            timeHHmmToMinutes(meta.effectiveStartTimeText())?.let { mins ->
                val h = (mins / 60).coerceIn(6, 22)
                counts[h] = (counts[h] ?: 0) + 2
            }
            meta.completionDatesMs.forEach { ts ->
                cal.timeInMillis = ts
                val h = cal.get(Calendar.HOUR_OF_DAY).coerceIn(6, 22)
                counts[h] = (counts[h] ?: 0) + 1
            }
        }
        val fromHistory = counts.entries
            .sortedByDescending { it.value }
            .map { it.key }
        val defaults = listOf(9, 10, 14, 16, 19, 11, 15, 20, 8)
        return (fromHistory + defaults).distinct()
    }

    /**
     * Monta uma proposta de agendamento semanal sem sobrescrever tarefas fixas nem sobrepor rotinas.
     */
    fun buildWeekScheduleProposal(
        tasks: List<TaskItemEntity>,
        metadataById: Map<String, FurnitureTaskState>,
        startDateIso: String = todayIsoDate(),
        nowMs: Long = System.currentTimeMillis(),
    ): WeekScheduleProposal {
        val weekDates = (0 until 7).map { addDaysIso(startDateIso, it) }
        val busyByDate = mutableMapOf<String, MutableList<IntRange>>()
        var fixedCount = 0
        var routineCount = 0

        for (d in weekDates) {
            val occ = occurrencesForDate(tasks, metadataById, d)
            val ranges = busyByDate.getOrPut(d) { mutableListOf() }
            for (o in occ) {
                if (o.isFixed) fixedCount++
                if (o.isRoutine) routineCount++
                ranges.add(o.startMinuteOfDay until (o.startMinuteOfDay + o.durationMinutes).coerceAtMost(1440))
            }
        }

        val preferredHours = preferredHoursFromHistory(tasks, metadataById)
        val hasHistory = tasks.any { t ->
            val m = metadataById[t.id]
            m != null && (m.completionDatesMs.isNotEmpty() || m.effectiveStartTimeText().isNotBlank())
        }

        // Seleciona tarefas pendentes que ainda não estão fixas/rotineiras nem agendadas nesta semana
        val candidates = tasks.filter { task ->
            if (task.isDeleted || task.isCompleted) return@filter false
            val meta = metadataById[task.id]
            val isRoutine = meta?.recurrence?.isRoutine == true
            val isFixed = meta?.scheduleType == TaskScheduleType.FIXED
            val alreadyInWeek = task.dueDateIso != null && task.dueDateIso in weekDates
            !isRoutine && !isFixed && !alreadyInWeek
        }.sortedWith(
            compareByDescending<TaskItemEntity> {
                when (TaskPriority.fromName(it.priority)) {
                    TaskPriority.HIGH -> 3
                    TaskPriority.MEDIUM -> 2
                    TaskPriority.LOW -> 1
                }
            }.thenByDescending { metadataById[it.id]?.idleDurationMs(nowMs) ?: 0L },
        ).take(10)

        val slots = mutableListOf<ProposedScheduleSlot>()
        for ((idx, task) in candidates.withIndex()) {
            val meta = metadataById[task.id]
            val duration = (meta?.durationMinutes?.takeIf { it > 0 } ?: 30).coerceIn(15, 180)
            var placed = false
            for (dayOffset in 0 until 7) {
                val dateIso = weekDates[(idx + dayOffset) % 7]
                val busy = busyByDate.getOrPut(dateIso) { mutableListOf() }
                for (hour in preferredHours) {
                    val startMin = hour * 60
                    val endMin = (startMin + duration).coerceAtMost(1440)
                    val overlaps = busy.any { existing -> startMin < existing.last + 1 && endMin > existing.first }
                    if (!overlaps) {
                        busy.add(startMin until endMin)
                        val reason = if (hasHistory) "horário habitual" else "horário livre"
                        slots.add(
                            ProposedScheduleSlot(
                                taskId = task.id,
                                taskTitle = task.title,
                                dateIso = dateIso,
                                startTimeText = minutesToTimeHHmm(startMin),
                                durationMinutes = duration,
                                usedPreferredHour = hasHistory,
                                reason = reason,
                            ),
                        )
                        placed = true
                        break
                    }
                }
                if (placed) break
            }
        }

        val summary = if (slots.isEmpty()) {
            "Não encontrei tarefas pendentes sem horário para agendar nesta semana (mantive $fixedCount compromisso(s) fixo(s) e $routineCount ocorrência(s) de rotina intactos)."
        } else {
            val lines = slots.take(8).joinToString("; ") { s ->
                "${s.taskTitle} em ${formatIsoDateShortBr(s.dateIso)} às ${s.startTimeText} (${s.durationMinutes} min)"
            }
            "Preparei uma proposta para ${slots.size} tarefa(s) preservando $fixedCount tarefa(s) fixa(s) e $routineCount rotina(s): $lines. Posso confirmar e aplicar esse agendamento no calendário?"
        }

        return WeekScheduleProposal(
            startDateIso = startDateIso,
            slots = slots,
            fixedPreservedCount = fixedCount,
            routineCount = routineCount,
            summaryText = summary,
        )
    }

    /**
     * Retorna se uma tarefa está agendada para hoje e o horário já passou (para exceção do Modo Check).
     */
    fun isScheduledForTodayAndOverdue(
        task: TaskItemEntity,
        meta: FurnitureTaskState?,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (task.isDeleted || task.isCompleted) return false
        val today = todayIsoDate(nowMs)
        val occToday = occurrencesForDate(listOf(task), meta?.let { mapOf(task.id to it) }.orEmpty(), today)
        if (occToday.isNotEmpty()) {
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMs }
            val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            return occToday.any { occ ->
                val hasExplicitTime = meta?.effectiveStartTimeText()?.isNotBlank() == true
                hasExplicitTime && nowMin >= occ.startMinuteOfDay
            }
        }
        val scheduledAt = meta?.alarm?.scheduledAtMs
        if (meta?.alarm?.dateTimeEnabled == true && scheduledAt != null && todayIsoDate(scheduledAt) == today) {
            return nowMs >= scheduledAt
        }
        return false
    }

    /**
     * Retorna o próximo horário (ms) no dia para a exceção do Modo Check (usado apenas na lógica local).
     */
    fun minuteDistance(a: Int, b: Int): Int = abs(a - b)
}
