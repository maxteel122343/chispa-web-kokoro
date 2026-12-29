package com.example.lousa.model

import kotlinx.serialization.Serializable
import kotlin.math.ceil

const val DAILY_PACK_DAY_MS: Long = 86_400_000L

@Serializable
data class DailyPackStats(
    val doneCount: Int = 0,
    val notDoneCount: Int = 0,
    val totalCount: Int = 0,
) {
    val percent: Int
        get() = if (totalCount <= 0) 0 else ((doneCount * 100f) / totalCount.toFloat()).toInt().coerceIn(0, 100)
}

@Serializable
data class DailyPack(
    val id: String,
    val name: String,
    val taskIds: List<String> = emptyList(),
    val durationDays: Int = 7,
    val createdAtMs: Long = System.currentTimeMillis(),
    val startedAtMs: Long? = null,
    val endsAtMs: Long? = null,
    val lastFinishedAtMs: Long? = null,
    val lastStats: DailyPackStats? = null,
)

fun packDaysRemaining(
    pack: DailyPack,
    nowMs: Long = System.currentTimeMillis(),
): Int {
    val end = pack.endsAtMs ?: return pack.durationDays.coerceAtLeast(1)
    if (nowMs >= end) return 0
    return ceil((end - nowMs).toDouble() / DAILY_PACK_DAY_MS.toDouble())
        .toInt()
        .coerceAtLeast(1)
}

fun isPackExpired(
    pack: DailyPack,
    nowMs: Long = System.currentTimeMillis(),
): Boolean {
    val end = pack.endsAtMs ?: return false
    return nowMs >= end
}

fun computeLivePackStats(
    pack: DailyPack,
    existingTaskIds: Set<String>,
    completedTaskIds: Set<String>,
): DailyPackStats {
    val validIds = pack.taskIds.distinct().filter { it in existingTaskIds }
    val done = validIds.count { it in completedTaskIds }
    val notDone = (validIds.size - done).coerceAtLeast(0)
    return DailyPackStats(
        doneCount = done,
        notDoneCount = notDone,
        totalCount = validIds.size,
    )
}

fun formatPackStatsLine(stats: DailyPackStats): String =
    "${stats.doneCount} feitas · ${stats.notDoneCount} não feitas · ${stats.percent}%"
