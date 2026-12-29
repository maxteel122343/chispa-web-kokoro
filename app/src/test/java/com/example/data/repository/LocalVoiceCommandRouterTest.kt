package com.example.data.repository

import com.example.data.local.TaskItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalVoiceCommandRouterTest {

    private fun task(
        id: String,
        title: String,
        isCompleted: Boolean = false,
        isDeleted: Boolean = false,
    ) = TaskItemEntity(
        id = id,
        title = title,
        isCompleted = isCompleted,
        isDeleted = isDeleted,
    )

    @Test
    fun matchesExactStopVoiceAndAlarmAndCountPending() {
        val tasks = listOf(task("1", "Estudar inglês"))
        assertEquals(LocalVoiceCommand.StopVoice, LocalVoiceCommandRouter.tryMatch("Chispa, encerrar voz", tasks).let {
            // Commas are intentionally rejected for safety
            if (it == null) LocalVoiceCommandRouter.tryMatch("chispa encerrar voz", tasks) else it
        })
        assertNull(LocalVoiceCommandRouter.tryMatch("Chispa, encerrar voz", tasks))
        assertEquals(LocalVoiceCommand.StopVoice, LocalVoiceCommandRouter.tryMatch("parar voz por favor", tasks))
        assertEquals(LocalVoiceCommand.StopAlarm, LocalVoiceCommandRouter.tryMatch("dispensar alarme!", tasks))
        assertEquals(LocalVoiceCommand.CountPending, LocalVoiceCommandRouter.tryMatch("quantas pendentes eu tenho?", tasks))
    }

    @Test
    fun matchesUniqueTaskWithAccentsAndArticles() {
        val readBook = task("1", "Ler capítulo 3")
        val tasks = listOf(readBook, task("2", "Comprar leite"))

        val started = LocalVoiceCommandRouter.tryMatch("Iniciar a tarefa ler capitulo 3", tasks)
        assertTrue(started is LocalVoiceCommand.StartTask && started.task.id == "1")

        val paused = LocalVoiceCommandRouter.tryMatch("pausar ler capítulo 3 por favor", tasks)
        assertTrue(paused is LocalVoiceCommand.PauseTask && paused.task.id == "1")

        val completed = LocalVoiceCommandRouter.tryMatch("concluir a tarefa comprar leite", tasks)
        assertTrue(completed is LocalVoiceCommand.CompleteTask && completed.task.id == "2")
    }

    @Test
    fun matchesUncompleteOnlyForCompletedTasks() {
        val done = task("1", "Lavar louça", isCompleted = true)
        val pending = task("2", "Arrumar cama", isCompleted = false)
        val tasks = listOf(done, pending)

        val reopen = LocalVoiceCommandRouter.tryMatch("reabrir lavar louca", tasks)
        assertTrue(reopen is LocalVoiceCommand.UncompleteTask && reopen.task.id == "1")

        assertNull(LocalVoiceCommandRouter.tryMatch("concluir lavar louca", tasks))
        assertNull(LocalVoiceCommandRouter.tryMatch("desmarcar arrumar cama", tasks))
    }

    @Test
    fun rejectsAmbiguousDuplicateTitlesAndReturnsNull() {
        val tasks = listOf(
            task("1", "Estudar"),
            task("2", "Estudar"),
        )
        assertNull(LocalVoiceCommandRouter.tryMatch("iniciar estudar", tasks))
        assertNull(LocalVoiceCommandRouter.tryMatch("concluir estudar", tasks))
    }

    @Test
    fun rejectsNegationsCompoundPhrasesAndPartialMatches() {
        val tasks = listOf(task("1", "Estudar inglês"))
        assertNull(LocalVoiceCommandRouter.tryMatch("não iniciar estudar inglês", tasks))
        assertNull(LocalVoiceCommandRouter.tryMatch("iniciar estudar inglês e depois pausar", tasks))
        assertNull(LocalVoiceCommandRouter.tryMatch("concluir estudar inglês mas criar nova", tasks))
        assertNull(LocalVoiceCommandRouter.tryMatch("iniciar estudar", tasks))
        assertNull(LocalVoiceCommandRouter.tryMatch("quero falar alguma coisa", tasks))
    }

    @Test
    fun ignoresDeletedTasks() {
        val tasks = listOf(
            task("1", "Academia", isDeleted = true),
            task("2", "Academia", isDeleted = false),
        )
        val started = LocalVoiceCommandRouter.tryMatch("iniciar academia", tasks)
        assertTrue(started is LocalVoiceCommand.StartTask && started.task.id == "2")
    }

    @Test
    fun matchesDisableHeavySwearModeAndRejectsNegations() {
        val tasks = listOf(task("1", "Estudar inglês"))
        assertEquals(
            LocalVoiceCommand.DisableHeavySwearMode,
            LocalVoiceCommandRouter.tryMatch("desativar modo xingamento", tasks),
        )
        assertEquals(
            LocalVoiceCommand.DisableHeavySwearMode,
            LocalVoiceCommandRouter.tryMatch("desliga o modo xingamento super pesado por favor", tasks),
        )
        assertEquals(
            LocalVoiceCommand.DisableHeavySwearMode,
            LocalVoiceCommandRouter.tryMatch("Chispa sair do modo pesado!", tasks),
        )
        assertTrue(LocalVoiceCommandRouter.isDisableHeavySwearCommand("desligar o xingamento"))
        assertNull(LocalVoiceCommandRouter.tryMatch("não desativar modo xingamento", tasks))
        assertNull(LocalVoiceCommandRouter.tryMatch("Chispa, desligar modo pesado", tasks))
        assertNull(LocalVoiceCommandRouter.tryMatch("desativar modo pesado e iniciar estudar inglês", tasks))
    }
}
