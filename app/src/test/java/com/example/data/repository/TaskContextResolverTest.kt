package com.example.data.repository

import com.example.data.local.TaskItemEntity
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.TaskRequirement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskContextResolverTest {

    private fun task(id: String, title: String, completed: Boolean = false, deleted: Boolean = false) =
        TaskItemEntity(
            id = id,
            title = title,
            notes = "",
            priority = "MEDIUM",
            isCompleted = completed,
            isDeleted = deleted,
            createdAtMs = 1L,
            updatedAtMs = 1L,
        )

    @Test
    fun resolveFocusedTask_prefersLastFocusedThenRunningTimer() {
        val t1 = task("1", "Tomar banho")
        val t2 = task("2", "Estudar inglês")
        val meta = mapOf("2" to FurnitureTaskState(taskId = "2", title = t2.title, isTimerRunning = true))

        assertEquals("1", TaskContextResolver.resolveFocusedTask("1", listOf(t1, t2), meta)?.id)
        assertEquals("2", TaskContextResolver.resolveFocusedTask("deleted", listOf(t1, t2), meta)?.id)
        assertEquals("2", TaskContextResolver.resolveFocusedTask(null, listOf(t1, t2), meta)?.id)
        assertNull(TaskContextResolver.resolveFocusedTask(null, listOf(t1), emptyMap()))
    }

    @Test
    fun buildFocusedTaskContext_containsIdTitleAndStatus() {
        val t = task("42", "Limpar cozinha")
        val ctx = TaskContextResolver.buildFocusedTaskContext(
            lastFocusedTaskId = "42",
            tasks = listOf(t),
            taskMetadata = mapOf("42" to FurnitureTaskState(taskId = "42", title = t.title, isTimerRunning = true)),
        )
        assertTrue(ctx.contains("id=42"))
        assertTrue(ctx.contains("Limpar cozinha"))
        assertTrue(ctx.contains("RODANDO"))
        assertEquals("", TaskContextResolver.buildFocusedTaskContext(null, listOf(t), emptyMap()))
    }

    @Test
    fun mergeRequirements_preservesExistingAndDeduplicates() {
        val existing = listOf(
            TaskRequirement(id = "r1", text = "Separar toalha"),
            TaskRequirement(id = "r2", text = "Água quente"),
        )
        val merged = TaskContextResolver.mergeRequirements(
            existing = existing,
            incoming = listOf("agua quente", "Separar sabonete", "  "),
        )
        assertEquals(3, merged.size)
        assertEquals("r1", merged[0].id)
        assertEquals("r2", merged[1].id)
        assertEquals("Separar sabonete", merged[2].text)
    }

    @Test
    fun findMatchingTasks_resolvesShortPhraseAndReportsAmbiguity() {
        val tasks = listOf(
            task("1", "Limpar banheiro"),
            task("2", "Tomar banho"),
            task("3", "Banho do cachorro"),
        )
        val single = TaskContextResolver.findMatchingTasks("limpar", tasks)
        assertEquals(1, single.size)
        assertEquals("1", single.first().id)

        val ambiguous = TaskContextResolver.findMatchingTasks("a de banho", tasks)
        assertEquals(2, ambiguous.size)
        assertTrue(ambiguous.map { it.id }.containsAll(listOf("2", "3")))
    }

    @Test
    fun rulesConstant_includesCoreDirectives() {
        val rules = TaskContextResolver.PRECISION_AND_CONTEXT_RULES
        assertTrue(rules.contains("PRECISÃO E CONTEXTO"))
        assertTrue(rules.contains("FOCO ATUAL"))
        assertTrue(rules.contains("opções curtas"))
    }
}
