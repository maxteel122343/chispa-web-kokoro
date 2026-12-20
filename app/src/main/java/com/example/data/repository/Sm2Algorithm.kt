package com.example.data.repository

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Exact Kotlin port of FreeLingo's backend/app/services/flashcard_sm2.py.
 * Quality ratings: 1 = Again, 3 = Hard, 4 = Good, 5 = Easy.
 */
data class Sm2Result(
    val interval: Int,
    val repetitions: Int,
    val easeFactor: Double,
    val nextReviewEpochDay: Long,
)

object Sm2Algorithm {
    fun update(
        quality: Int,
        repetitions: Int,
        interval: Int,
        easeFactor: Double,
        todayEpochDay: Long,
    ): Sm2Result {
        val q = quality.coerceIn(0, 5)
        val newRepetitions: Int
        val newInterval: Int
        if (q < 3) {
            newRepetitions = 0
            newInterval = 1
        } else {
            newInterval = when (repetitions) {
                0 -> 1
                1 -> 6
                else -> max(1, (interval * easeFactor).roundToInt())
            }
            newRepetitions = repetitions + 1
        }

        val delta = 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)
        val newEase = max(1.3, easeFactor + delta)

        return Sm2Result(
            interval = newInterval,
            repetitions = newRepetitions,
            easeFactor = newEase,
            nextReviewEpochDay = todayEpochDay + newInterval.toLong(),
        )
    }

    fun todayUtcEpochDay(): Long = System.currentTimeMillis() / 86_400_000L

    fun previewIntervalLabel(
        quality: Int,
        repetitions: Int,
        interval: Int,
        easeFactor: Double,
    ): String {
        val result = update(
            quality = quality,
            repetitions = repetitions,
            interval = interval,
            easeFactor = easeFactor,
            todayEpochDay = 0L,
        )
        return when {
            result.interval <= 1 -> "1d"
            result.interval < 30 -> "${result.interval}d"
            else -> "${result.interval / 30}mo"
        }
    }
}
