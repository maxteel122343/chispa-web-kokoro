package com.example.lousa.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TaskPointsEngineTest {

    private fun epochAt(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun requirementAwards_followTypeAndBeforeStartRule() {
        val infra = TaskRequirement(id = "r1", text = "Separar ferramentas", type = RequirementType.INFRA)
        val org = TaskRequirement(id = "r2", text = "Limpar mesa", type = RequirementType.ORGANIZATION)
        val imp = TaskRequirement(id = "r3", text = "Timer visível", type = RequirementType.IMPROVEMENT)

        assertEquals(3, TaskPointsEngine.awardForCheckingRequirement(infra, checkedBeforeStart = false)?.delta)
        assertEquals(2, TaskPointsEngine.awardForCheckingRequirement(org, checkedBeforeStart = true)?.delta)
        assertNull(TaskPointsEngine.awardForCheckingRequirement(org, checkedBeforeStart = false))
        assertEquals(5, TaskPointsEngine.awardForCheckingRequirement(imp, checkedBeforeStart = false)?.delta)

        val alreadyAwarded = infra.copy(awardedPoints = true)
        assertNull(TaskPointsEngine.awardForCheckingRequirement(alreadyAwarded, checkedBeforeStart = true))
    }

    @Test
    fun isInProgressTab_includesRunningPausedOrCheckedRequirements() {
        val idle = FurnitureTaskState(taskId = "t1", title = "A")
        assertFalse(TaskPointsEngine.isInProgressTab(idle))

        val running = idle.copy(isTimerRunning = true)
        assertTrue(TaskPointsEngine.isInProgressTab(running))

        val paused = idle.copy(isTimerRunning = false, accumulatedElapsedMs = 30_000L)
        assertTrue(TaskPointsEngine.isInProgressTab(paused))

        val checkedBeforeStart = idle.copy(
            requirements = listOf(TaskRequirement(id = "r", text = "Infra", isChecked = true, type = RequirementType.INFRA)),
        )
        assertTrue(TaskPointsEngine.isInProgressTab(checkedBeforeStart))

        val completed = checkedBeforeStart.copy(isCompleted = true)
        assertFalse(TaskPointsEngine.isInProgressTab(completed))
    }

    @Test
    fun completionPoints_earlyStartOfDayWithinDeadline_andIgnoresTimeWhenNoDuration() {
        val nowMs = epochAt(2026, Calendar.DECEMBER, 29, 9, 0) // 09:00 (< 10h = start of day)
        val item = FurnitureTaskState(
            taskId = "t1",
            title = "Estudar",
            startTimeText = "09:30", // 30min early (>10min)
            deadlineDateIso = "2026-12-29",
            deadlineTimeText = "23:59",
            durationMinutes = 0, // sem duração definida -> ignora tempo
            bestDurationMs = 60_000L,
            executionDurationsMs = listOf(120_000L),
        )
        val awards = TaskPointsEngine.evaluateCompletionPoints(item, elapsedMs = 30_000L, nowMs = nowMs)
        val deltas = awards.map { it.delta }
        assertTrue(deltas.contains(TaskPointsEngine.PTS_EARLY))
        assertTrue(deltas.contains(TaskPointsEngine.PTS_START_OF_DAY))
        assertTrue(deltas.contains(TaskPointsEngine.PTS_WITHIN_DEADLINE))
        assertFalse(deltas.contains(TaskPointsEngine.PTS_NEW_RECORD))
        assertFalse(deltas.contains(TaskPointsEngine.PTS_ACCEPTABLE_AVG))
        assertFalse(deltas.contains(TaskPointsEngine.PTS_SLOWER_THAN_AVG))
    }

    @Test
    fun completionPoints_recordAverageSlower_whenDurationDefined() {
        val nowMs = epochAt(2026, Calendar.DECEMBER, 29, 14, 0)
        val base = FurnitureTaskState(
            taskId = "t2",
            title = "Treino",
            durationMinutes = 30,
            bestDurationMs = 600_000L,
            executionDurationsMs = listOf(1_000_000L),
        )

        val recordAwards = TaskPointsEngine.evaluateCompletionPoints(base, elapsedMs = 500_000L, nowMs = nowMs)
        assertTrue(recordAwards.any { it.delta == TaskPointsEngine.PTS_NEW_RECORD })

        val avgAwards = TaskPointsEngine.evaluateCompletionPoints(base, elapsedMs = 1_050_000L, nowMs = nowMs)
        assertTrue(avgAwards.any { it.delta == TaskPointsEngine.PTS_ACCEPTABLE_AVG })

        val slowAwards = TaskPointsEngine.evaluateCompletionPoints(base, elapsedMs = 1_500_000L, nowMs = nowMs)
        assertTrue(slowAwards.any { it.delta == TaskPointsEngine.PTS_SLOWER_THAN_AVG && it.countsAsNegative })
    }

    @Test
    fun completionPoints_onTimeAndMultipleSustainedImprovements() {
        val nowMs = epochAt(2026, Calendar.DECEMBER, 29, 14, 5)
        val item = FurnitureTaskState(
            taskId = "t3",
            title = "Revisar",
            startTimeText = "14:00",
            completionCount = 1,
            improvementNotes = listOf(
                TaskImprovementNote(text = "Preparar caderno antes"),
                TaskImprovementNote(text = "Sem celular na mesa"),
            ),
        )
        val awards = TaskPointsEngine.evaluateCompletionPoints(item, elapsedMs = 0L, nowMs = nowMs)
        assertTrue(awards.any { it.delta == TaskPointsEngine.PTS_ON_TIME })
        assertTrue(awards.any { it.delta == TaskPointsEngine.PTS_REPEATED_TASK })
        assertEquals(2, awards.count { it.delta == TaskPointsEngine.PTS_SUSTAINED_IMPROVEMENT })
    }

    @Test
    fun autoLock_triggersInsideWindowDaysAndIgnoresExpiredNegatives() {
        val nowMs = epochAt(2026, Calendar.DECEMBER, 29, 15, 0)
        val dayMs = 24L * 60L * 60L * 1000L
        val item = FurnitureTaskState(
            taskId = "t4",
            title = "Limpar quarto",
            lockConfig = TaskLockConfig(negativeThreshold = 3, windowDays = 7, autoUnlockPrice = 40),
            negativeRecords = listOf(
                TaskNegativeRecord(reason = "antigo", createdAtMs = nowMs - 10 * dayMs),
                TaskNegativeRecord(reason = "neg1", createdAtMs = nowMs - 2 * dayMs),
                TaskNegativeRecord(reason = "neg2", createdAtMs = nowMs - 1 * dayMs),
            ),
        )
        val near = TaskPointsEngine.nearLockInfo(item, nowMs)
        assertNotNull(near)
        assertEquals(2, near!!.currentNegatives)
        assertTrue(near.isNearLock)
        assertFalse(TaskPointsEngine.applyAutoLockIfNeeded(item, nowMs).lockConfig.isLocked)

        val lockedItem = TaskPointsEngine.applyAutoLockIfNeeded(
            item.copy(negativeRecords = item.negativeRecords + TaskNegativeRecord(reason = "neg3", createdAtMs = nowMs)),
            nowMs,
        )
        assertTrue(lockedItem.lockConfig.isLocked)
        assertTrue(lockedItem.lockConfig.isShowcaseItem)
        assertEquals(40, lockedItem.lockConfig.unlockCostPoints)
    }

    @Test
    fun idleAndMissedSpecificDayPenalties_andAiContext() {
        val nowMs = epochAt(2026, Calendar.DECEMBER, 29, 18, 0)
        val dayMs = 24L * 60L * 60L * 1000L
        val overdueSpecific = FurnitureTaskState(
            taskId = "t5",
            title = "Pagar boleto",
            scheduleType = TaskScheduleType.FIXED,
            deadlineDateIso = "2026-12-28",
            lastStoppedAtMs = nowMs - 2 * dayMs,
        )
        val penalties = TaskPointsEngine.evaluateIdleAndMissedPenalties(overdueSpecific, nowMs)
        assertTrue(penalties.any { it.delta == TaskPointsEngine.PTS_IDLE_TOO_LONG })
        assertTrue(penalties.any { it.delta == TaskPointsEngine.PTS_MISSED_SPECIFIC_DAY })

        val locked = overdueSpecific.copy(
            lockConfig = TaskLockConfig(isShowcaseItem = true, isLocked = true, unlockCostPoints = 30),
        )
        val snapshot = MultiBoardLousaSnapshot(
            taskMetadataCache = mapOf(locked.taskId to locked),
            points = TaskPointsSummary(balance = 12, totalEarned = 20, totalLost = 8),
        )
        val ctx = TaskPointsEngine.buildPointsAiContext(snapshot, nowMs)
        assertTrue(ctx.contains("12 pontos"))
        assertTrue(ctx.contains("Faltam 18 pontos para desbloquear"))
        assertEquals("Faltam 18 pontos para desbloquear.", TaskPointsEngine.formatUnlockHint(12, 30))
    }
}
