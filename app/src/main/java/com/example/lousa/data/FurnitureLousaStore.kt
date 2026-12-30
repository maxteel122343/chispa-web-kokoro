package com.example.lousa.data

import com.example.data.local.BoardStateDao
import com.example.data.local.BoardStateEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.TaskItemEntity
import com.example.data.model.getNativeLanguageName
import com.example.data.remote.ChispaApiClient
import com.example.lousa.domain.LousaCoherenceEngine
import com.example.lousa.model.AUTO_RECOVER_FADE_MS
import com.example.lousa.model.BacktimeSettings
import com.example.lousa.model.CoherenceStrictness
import com.example.lousa.model.DAILY_PACK_DAY_MS
import com.example.lousa.model.DailyModeSettings
import com.example.lousa.model.DailyPack
import com.example.lousa.model.FurnitureCoherenceResult
import com.example.lousa.model.FurnitureLousaSnapshot
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.LousaBoardPage
import com.example.lousa.model.LousaBoardSettings
import com.example.lousa.model.MeshErasePoint
import com.example.lousa.model.MultiBoardLousaSnapshot
import com.example.lousa.model.PointAward
import com.example.lousa.model.RequirementType
import com.example.lousa.model.SermonModeSettings
import com.example.lousa.model.SmartAlarmSettings
import com.example.lousa.model.TaskAlarmConfig
import com.example.lousa.model.TaskCategory
import com.example.lousa.model.TaskImprovementNote
import com.example.lousa.model.TaskLinkRule
import com.example.lousa.model.TaskLinkTrigger
import com.example.lousa.model.TaskLockConfig
import com.example.lousa.model.TaskNegativeRecord
import com.example.lousa.model.TaskPointEvent
import com.example.lousa.model.TaskPointsEngine
import com.example.lousa.model.TaskRequirement
import com.example.lousa.model.TaskScheduleType
import com.example.lousa.model.TaskSubcategory
import com.example.lousa.model.computeLivePackStats
import com.example.lousa.model.formatPackStatsLine
import com.example.lousa.model.isPackExpired
import com.example.lousa.model.todayIsoDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.math.hypot
import kotlin.random.Random

enum class FurnitureTapOutcome {
    IGNORED_HIDDEN,
    MENU_OPENED,
    MENU_AND_TIMER_STARTED,
    COMPLETED_BY_DOUBLE_TAP,
}

/**
 * Repositório reativo e persistente (Room JSON sem migração) da Lousa 4x multi-lousas sem desenho livre.
 * - A área limpa NÃO se apaga sozinha por padrão (autoRecoverEnabled = false).
 * - Quando o auto-apagar é ativado, apenas os móveis concluídos (V) permanecem visíveis.
 * - Novas lousas recebem tarefas pendentes aleatórias (nunca feitas ou reabertas via X).
 */
class FurnitureLousaStore(
    private val boardDao: BoardStateDao,
    private val preferencesStore: PreferencesStore,
    private val apiClient: ChispaApiClient,
    private val onSyncTaskCompletion: suspend (taskId: String, completed: Boolean) -> Unit,
    private val onBacktimeSettingsChanged: ((BacktimeSettings) -> Unit)? = null,
    private val onTaskLinkEvent: ((sourceTaskId: String, sourceTitle: String, trigger: TaskLinkTrigger, nowMs: Long) -> Unit)? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val gridCols = 32
    private val gridRows = 24
    private val clearedCells = BooleanArray(gridCols * gridRows)

    private val _state = MutableStateFlow(MultiBoardLousaSnapshot())
    val state: StateFlow<MultiBoardLousaSnapshot> = _state.asStateFlow()

    private val _coherence = MutableStateFlow(
        FurnitureCoherenceResult(emptySet(), emptyMap(), emptyList(), emptyList()),
    )
    val coherence: StateFlow<FurnitureCoherenceResult> = _coherence.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var loadedFromDb = false
    private var latestTasks: List<TaskItemEntity> = emptyList()
    private var persistJob: Job? = null

    private var lastTapTaskId: String? = null
    private var lastTapAtMs: Long = 0L

    init {
        scope.launch {
            val savedV2 = boardDao.getBoard(BOARD_KEY_V2)?.payloadJson
            val loaded = if (!savedV2.isNullOrBlank()) {
                decodeV2(savedV2)
            } else {
                // Migração transparente da versão v1 para manter todas as tarefas e métricas
                val savedV1 = boardDao.getBoard(LEGACY_BOARD_KEY_V1)?.payloadJson
                if (!savedV1.isNullOrBlank()) {
                    migrateV1(decodeV1(savedV1))
                } else {
                    MultiBoardLousaSnapshot(
                        boards = listOf(createEmptyBoardPage(index = 1)),
                        currentBoardIndex = 0,
                    )
                }
            }
            val ensured = if (loaded.boards.isEmpty()) {
                loaded.copy(boards = listOf(createEmptyBoardPage(index = 1)), currentBoardIndex = 0)
            } else {
                loaded
            }
            val reconciled = reconcileActiveBoardWithTasks(ensured, latestTasks, populateIfEmpty = true)
            rebuildGridFromBoard(reconciled.activeBoard)
            loadedFromDb = true
            publish(reconciled, persistNow = savedV2.isNullOrBlank())
        }
    }

    fun syncTasks(tasks: List<TaskItemEntity>) {
        latestTasks = tasks
        if (!loadedFromDb) return
        val updated = reconcileActiveBoardWithTasks(_state.value, tasks, populateIfEmpty = true)
        if (updated != _state.value) {
            publish(updated, persistNow = true)
        }
    }

    private fun reconcileActiveBoardWithTasks(
        current: MultiBoardLousaSnapshot,
        tasks: List<TaskItemEntity>,
        populateIfEmpty: Boolean,
    ): MultiBoardLousaSnapshot {
        val board = current.activeBoard ?: return current
        val tasksById = tasks.associateBy { it.id }
        val metaCache = current.taskMetadataCache.toMutableMap()

        // Garante que TODA tarefa criada possua registro obrigatório de métricas, timer negativo e data de expiração
        tasks.forEachIndexed { idx, task ->
            val existing = metaCache[task.id]
            if (existing == null) {
                metaCache[task.id] = FurnitureTaskState(
                    taskId = task.id,
                    title = task.title,
                    description = task.notes,
                    furnitureType = LousaCoherenceEngine.suggestFurnitureType(task.title, idx),
                    isCompleted = task.isCompleted,
                    lastStoppedAtMs = task.createdAtMs,
                    expiresAtDateIso = task.dueDateIso,
                )
            } else {
                metaCache[task.id] = existing.copy(
                    title = task.title,
                    description = existing.description.ifBlank { task.notes },
                    isCompleted = task.isCompleted,
                    expiresAtDateIso = existing.expiresAtDateIso ?: task.dueDateIso,
                )
            }
        }

        // Atualiza dados de itens já presentes na lousa atual e preserva no cache global
        val syncedExisting = board.items.mapNotNull { item ->
            val task = tasksById[item.taskId] ?: return@mapNotNull null // removida da lista de tarefas
            val cached = metaCache[item.taskId]
            val merged = mergeTaskIntoFurniture(
                existing = cached ?: item,
                placed = item,
                task = task,
            )
            metaCache[item.taskId] = merged
            merged
        }

        // Na lousa inicial única (quando ainda vazia) preenche com tarefas pendentes respeitando o limite padrão configurado.
        val finalItems = if (board.items.isEmpty() && populateIfEmpty && !board.isCompleted && current.boards.size == 1 && tasks.isNotEmpty()) {
            val targetCount = current.settings.defaultTasksPerBoard.coerceIn(0, MAX_DEFAULT_TASKS_PER_BOARD)
            val pending = tasks.filter { !it.isCompleted }.shuffled()
            buildFurnitureListForBoard(pending.take(targetCount), metaCache)
        } else if (!board.isCompleted && current.boards.size == 1 && syncedExisting.size < current.settings.defaultTasksPerBoard.coerceIn(0, MAX_DEFAULT_TASKS_PER_BOARD)) {
            // Na primeira lousa única, novas tarefas pendentes respeitam o limite configurado por lousa
            val existingIds = syncedExisting.map { it.taskId }.toSet()
            val remainingSlots = (current.settings.defaultTasksPerBoard.coerceIn(0, MAX_DEFAULT_TASKS_PER_BOARD) - syncedExisting.size)
                .coerceAtLeast(0)
            val positions = syncedExisting.map { it.posX to it.posY }.toMutableList()
            val additions = tasks
                .filter { !it.isCompleted && it.id !in existingIds }
                .take(remainingSlots)
                .mapIndexed { idx, task ->
                    val pos = pickFreeWorldPosition(positions)
                    positions.add(pos)
                    val base = metaCache[task.id]
                    val item = FurnitureTaskState(
                        taskId = task.id,
                        title = task.title,
                        description = base?.description?.ifBlank { task.notes } ?: task.notes,
                        requirements = base?.requirements.orEmpty(),
                        furnitureType = base?.furnitureType
                            ?: LousaCoherenceEngine.suggestFurnitureType(task.title, syncedExisting.size + idx),
                        posX = pos.first,
                        posY = pos.second,
                        revealRatio = if (task.isCompleted) 1f else computePieceRevealRatio(pos.first, pos.second),
                        isRevealed = task.isCompleted || computePieceRevealRatio(pos.first, pos.second) >= REVEAL_THRESHOLD,
                        isCompleted = task.isCompleted,
                        timerOnClick = base?.timerOnClick ?: false,
                        doubleClickCompletes = base?.doubleClickCompletes ?: false,
                        isTimerRunning = base?.isTimerRunning ?: false,
                        runningStartedAtMs = base?.runningStartedAtMs,
                        accumulatedElapsedMs = base?.accumulatedElapsedMs ?: 0L,
                        lastStoppedAtMs = base?.lastStoppedAtMs ?: task.createdAtMs,
                        completionCount = base?.completionCount ?: 0,
                        completionDatesMs = base?.completionDatesMs.orEmpty(),
                        executionDurationsMs = base?.executionDurationsMs.orEmpty(),
                        bestDurationMs = base?.bestDurationMs,
                        aiGuidanceText = base?.aiGuidanceText,
                        aiGuidanceLoading = false,
                    )
                    metaCache[task.id] = item
                    item
                }
            syncedExisting + additions
        } else {
            syncedExisting
        }

        // Atualiza também cache em outras lousas (mantendo apenas título & completion sincronizados)
        val updatedBoards = current.boards.mapIndexed { idx, page ->
            if (idx == current.currentBoardIndex) {
                page.copy(
                    items = finalItems,
                    activeGuidanceTaskId = page.activeGuidanceTaskId?.takeIf { gid -> finalItems.any { it.taskId == gid } },
                )
            } else {
                page.copy(
                    items = page.items.mapNotNull { other ->
                        val t = tasksById[other.taskId] ?: return@mapNotNull null
                        val cached = metaCache[other.taskId]
                        if (cached != null) {
                            mergeTaskIntoFurniture(cached, other, t)
                        } else {
                            other.copy(title = t.title, isCompleted = t.isCompleted)
                        }
                    },
                )
            }
        }

        return current.copy(
            boards = updatedBoards,
            taskMetadataCache = metaCache,
        )
    }

    private fun mergeTaskIntoFurniture(
        existing: FurnitureTaskState,
        placed: FurnitureTaskState,
        task: TaskItemEntity,
    ): FurnitureTaskState {
        val now = System.currentTimeMillis()
        val completed = task.isCompleted
        return existing.copy(
            title = task.title,
            description = existing.description.ifBlank { task.notes },
            posX = placed.posX,
            posY = placed.posY,
            revealRatio = if (completed) 1f else placed.revealRatio,
            isRevealed = completed || placed.isRevealed,
            isCompleted = completed,
            lastStoppedAtMs = if (placed.isCompleted && !completed && !existing.isTimerRunning) {
                now
            } else {
                existing.lastStoppedAtMs
            },
        )
    }

    private fun buildFurnitureListForBoard(
        tasks: List<TaskItemEntity>,
        metaCache: MutableMap<String, FurnitureTaskState>,
    ): List<FurnitureTaskState> {
        val positions = mutableListOf<Pair<Float, Float>>()
        return tasks.mapIndexed { idx, task ->
            val pos = pickFreeWorldPosition(positions)
            positions.add(pos)
            val base = metaCache[task.id]
            val item = FurnitureTaskState(
                taskId = task.id,
                title = task.title,
                description = base?.description?.ifBlank { task.notes } ?: task.notes,
                requirements = base?.requirements.orEmpty(),
                furnitureType = base?.furnitureType
                    ?: LousaCoherenceEngine.suggestFurnitureType(task.title, idx),
                posX = pos.first,
                posY = pos.second,
                revealRatio = 0f,
                isRevealed = false,
                isCompleted = false, // novas lousas só recebem tarefas pendentes
                timerOnClick = base?.timerOnClick ?: false,
                doubleClickCompletes = base?.doubleClickCompletes ?: false,
                isTimerRunning = base?.isTimerRunning ?: false,
                runningStartedAtMs = if (base?.isTimerRunning == true) base.runningStartedAtMs else null,
                accumulatedElapsedMs = base?.accumulatedElapsedMs ?: 0L,
                lastStoppedAtMs = base?.lastStoppedAtMs ?: task.createdAtMs,
                completionCount = base?.completionCount ?: 0,
                completionDatesMs = base?.completionDatesMs.orEmpty(),
                executionDurationsMs = base?.executionDurationsMs.orEmpty(),
                bestDurationMs = base?.bestDurationMs,
                expiresAtDateIso = base?.expiresAtDateIso ?: task.dueDateIso,
                scheduleType = base?.scheduleType ?: TaskScheduleType.RELATIVE,
                alarm = base?.alarm ?: TaskAlarmConfig(),
                aiGuidanceText = null,
                aiGuidanceLoading = false,
            )
            metaCache[task.id] = item
            item
        }
    }

    private fun pickFreeWorldPosition(existing: List<Pair<Float, Float>>): Pair<Float, Float> {
        val minDist = 0.14f // espaço 4x permite móveis bem espalhados sem sobreposição
        var best = 0.5f to 0.5f
        for (attempt in 0 until 80) {
            // 1º terço mais próximo do centro (onde câmera abre), restante espalhado pela planta 4x inteira
            val x = if (attempt < 25) 0.24f + Random.nextFloat() * 0.52f else 0.08f + Random.nextFloat() * 0.84f
            val y = if (attempt < 25) 0.24f + Random.nextFloat() * 0.52f else 0.09f + Random.nextFloat() * 0.82f
            if (existing.all { (ex, ey) -> hypot(x - ex, y - ey) >= minDist }) {
                return x to y
            }
            best = x to y
        }
        return best
    }

    // ------------------------------------------------------------------
    // Navegação multi-lousas & Finalizar / Reabrir
    // ------------------------------------------------------------------

    fun createNewBoard() {
        val current = _state.value
        val targetCount = current.settings.defaultTasksPerBoard.coerceIn(0, MAX_DEFAULT_TASKS_PER_BOARD)
        // Nunca insere tarefas que já existem em qualquer outra lousa ativa ou concluída
        val alreadyPlacedTaskIds = current.boards
            .flatMap { it.items }
            .map { it.taskId }
            .toSet()
        val today = todayIsoDate()
        val allowFixedOther = current.dailyMode.allowFixedOnOtherDays
        val availablePending = latestTasks
            .filter { task ->
                if (task.isCompleted || task.id in alreadyPlacedTaskIds) return@filter false
                val meta = current.taskMetadataCache[task.id]
                val isFixed = meta?.scheduleType == TaskScheduleType.FIXED
                if (isFixed && !allowFixedOther) {
                    val date = task.dueDateIso?.takeIf { it.isNotBlank() }
                    date == null || date == today
                } else {
                    true
                }
            }
            .shuffled()
        val chosen = availablePending.take(targetCount)
        val metaCache = current.taskMetadataCache.toMutableMap()
        val newItems = buildFurnitureListForBoard(chosen, metaCache)

        val highestNumber = current.boards.mapNotNull { page ->
            Regex("""(\d+)$""").find(page.title.trim())?.groupValues?.get(1)?.toIntOrNull()
        }.maxOrNull() ?: current.boards.size
        val nextNumber = highestNumber + 1

        val newPage = LousaBoardPage(
            boardId = UUID.randomUUID().toString(),
            title = "Lousa $nextNumber",
            isCompleted = false,
            createdAtMs = System.currentTimeMillis(),
            erasePoints = emptyList(),
            clearedRatio = 0f,
            items = newItems,
            panX = 0.25f,
            panY = 0.25f,
        )
        val updatedBoards = current.boards + newPage
        val nextIndex = updatedBoards.lastIndex
        clearedCells.fill(false)
        publish(
            current.copy(
                boards = updatedBoards,
                currentBoardIndex = nextIndex,
                taskMetadataCache = metaCache,
            ),
            persistNow = true,
        )
        val msg = when {
            targetCount == 0 -> "Nova lousa criada vazia (padrão: 0 tarefas)."
            chosen.isEmpty() && alreadyPlacedTaskIds.isNotEmpty() ->
                "Nova lousa criada vazia: todas as pendentes já estão em outras lousas."
            chosen.isEmpty() -> "Nova lousa criada. Nenhuma tarefa pendente disponível."
            else -> "Nova lousa criada com ${chosen.size} tarefa(s) pendente(s) nova(s)!"
        }
        showBanner(msg)
    }

    fun deleteCurrentBoard() {
        val boardId = _state.value.activeBoard?.boardId ?: return
        deleteBoard(boardId)
    }

    fun deleteBoard(boardId: String) {
        val current = _state.value
        val removeIdx = current.boards.indexOfFirst { it.boardId == boardId }
        if (removeIdx < 0) return
        if (current.boards.size <= 1) {
            showBanner("Crie outra lousa antes de excluir a única existente.")
            return
        }
        val removedTitle = current.boards[removeIdx].title
        val updatedBoards = current.boards.toMutableList().apply { removeAt(removeIdx) }
        val nextIndex = when {
            current.currentBoardIndex > removeIdx -> current.currentBoardIndex - 1
            current.currentBoardIndex >= updatedBoards.size -> updatedBoards.lastIndex
            else -> current.currentBoardIndex
        }.coerceIn(0, updatedBoards.lastIndex)

        // Preserva taskMetadataCache intacto (contadores, recordes, médias, requisitos, datas)
        val nextState = current.copy(
            boards = updatedBoards,
            currentBoardIndex = nextIndex,
        )
        rebuildGridFromBoard(nextState.activeBoard)
        publish(nextState, persistNow = true)
        showBanner("$removedTitle excluída. Suas tarefas pendentes voltaram a ficar disponíveis.")
    }

    fun goToPreviousBoard() {
        val current = _state.value
        val allowedIndices = visibleBoardIndices(current)
        val pos = allowedIndices.indexOf(current.currentBoardIndex)
        if (pos <= 0) return
        val nextIndex = allowedIndices[pos - 1]
        val nextState = current.copy(currentBoardIndex = nextIndex)
        rebuildGridFromBoard(nextState.activeBoard)
        publish(nextState, persistNow = true)
    }

    fun goToNextBoard() {
        val current = _state.value
        val allowedIndices = visibleBoardIndices(current)
        val pos = allowedIndices.indexOf(current.currentBoardIndex)
        if (pos in 0 until allowedIndices.lastIndex) {
            val nextIndex = allowedIndices[pos + 1]
            val nextState = current.copy(currentBoardIndex = nextIndex)
            rebuildGridFromBoard(nextState.activeBoard)
            publish(nextState, persistNow = true)
        } else if (!current.dailyMode.enabled) {
            createNewBoard()
        } else {
            // No Modo Diário, regenera/atualiza a lousa do dia respeitando tasksPerDay e fixas
            refreshDailyBoard(current.dailyMode)
        }
    }

    fun visibleBoardIndices(snapshot: MultiBoardLousaSnapshot = _state.value): List<Int> {
        if (!snapshot.dailyMode.enabled) return snapshot.boards.indices.toList()
        val today = todayIsoDate()
        val dailyMatches = snapshot.boards.indices.filter { idx ->
            val p = snapshot.boards[idx]
            p.isDailyBoard && p.dailyDateIso == today
        }
        return if (dailyMatches.isNotEmpty()) dailyMatches else snapshot.boards.indices.toList()
    }

    fun finishCurrentBoard() {
        val now = System.currentTimeMillis()
        updateActiveBoard(persistNow = true) { page ->
            page.copy(isCompleted = true, completedAtMs = now)
        }
        showBanner("Lousa finalizada e marcada como concluída!")
    }

    fun reopenCurrentBoard() {
        updateActiveBoard(persistNow = true) { page ->
            page.copy(isCompleted = false, completedAtMs = null)
        }
        showBanner("Lousa reaberta.")
    }

    // ------------------------------------------------------------------
    // Configurações da Lousa (borracha + auto-apagar)
    // ------------------------------------------------------------------

    fun updateBoardSettings(settings: LousaBoardSettings) {
        val clamped = settings.copy(
            eraserRadiusFraction = settings.eraserRadiusFraction.coerceIn(0.04f, 0.22f),
            autoRecoverDelayMs = settings.autoRecoverDelayMs.coerceIn(10_000L, 600_000L),
            defaultTasksPerBoard = settings.defaultTasksPerBoard.coerceIn(0, MAX_DEFAULT_TASKS_PER_BOARD),
        )
        publish(_state.value.copy(settings = clamped), persistNow = true)
        val recoverPart = if (clamped.autoRecoverEnabled) {
            "malha fecha após ${clamped.autoRecoverDelayMs / 1000L}s"
        } else {
            "área limpa permanece aberta"
        }
        showBanner("Salvo: ${clamped.defaultTasksPerBoard} task(s)/lousa · $recoverPart.")
    }

    fun setEraserRadius(radiusFraction: Float) {
        val current = _state.value
        val clamped = radiusFraction.coerceIn(0.04f, 0.22f)
        if (current.settings.eraserRadiusFraction == clamped) return
        publish(
            current.copy(settings = current.settings.copy(eraserRadiusFraction = clamped)),
            persistNow = true,
        )
    }

    /**
     * Chamado periodicamente (1x/seg) apenas quando a Lousa está aberta.
     * Se autoRecoverEnabled for false (padrão), NÃO faz nada — a área limpa permanece para sempre.
     * Se ativado, apenas móveis marcados como concluídos (V) permanecem visíveis mesmo se tudo fechar.
     */
    fun tickAutoRecover(nowMs: Long = System.currentTimeMillis()) {
        val current = _state.value
        if (!current.settings.autoRecoverEnabled) return
        val board = current.activeBoard ?: return
        if (board.erasePoints.isEmpty()) return

        val expiryMs = current.settings.autoRecoverDelayMs + AUTO_RECOVER_FADE_MS
        val remaining = board.erasePoints.filter { pt ->
            pt.erasedAtMs <= 0L || (nowMs - pt.erasedAtMs) < expiryMs
        }
        if (remaining.size == board.erasePoints.size) return

        rebuildGridFromPoints(remaining)
        val clearedRatio = clearedCells.count { it }.toFloat() / clearedCells.size.toFloat()
        val updatedItems = board.items.map { item ->
            if (item.isCompleted) {
                // Regra: móveis concluídos SEMPRE permanecem visíveis
                item.copy(revealRatio = 1f, isRevealed = true)
            } else {
                val ratio = computePieceRevealRatio(item.posX, item.posY)
                item.copy(
                    revealRatio = ratio,
                    isRevealed = ratio >= REVEAL_THRESHOLD,
                )
            }
        }
        updateActiveBoard(persistNow = false, schedulePersist = true) {
            it.copy(
                erasePoints = remaining,
                clearedRatio = clearedRatio,
                items = updatedItems,
            )
        }
    }

    // ------------------------------------------------------------------
    // Pan (deslocamento 4x) & Borracha (scrub)
    // ------------------------------------------------------------------

    fun updatePan(panX: Float, panY: Float) {
        val clampedX = panX.coerceIn(0f, 0.5f)
        val clampedY = panY.coerceIn(0f, 0.5f)
        val board = _state.value.activeBoard ?: return
        if (board.panX == clampedX && board.panY == clampedY) return
        updateActiveBoard(persistNow = false) {
            it.copy(panX = clampedX, panY = clampedY)
        }
    }

    fun commitPan() {
        schedulePersist(delayMs = 180L)
    }

    fun onEraseMove(worldNx: Float, worldNy: Float, nowMs: Long = System.currentTimeMillis()) {
        val nx = worldNx.coerceIn(0f, 1f)
        val ny = worldNy.coerceIn(0f, 1f)
        val current = _state.value
        val board = current.activeBoard ?: return
        val radius = current.settings.eraserRadiusFraction * 0.65f // ajustado para escala 4x

        val last = board.erasePoints.lastOrNull()
        val tooClose = last != null &&
            hypot(nx - last.x, ny - last.y) < radius * 0.22f &&
            (nowMs - last.erasedAtMs) < 1500L
        if (tooClose) return

        markCellsCleared(nx, ny, radius)
        val clearedRatio = clearedCells.count { it }.toFloat() / clearedCells.size.toFloat()
        val updatedPoints = (board.erasePoints + MeshErasePoint(nx, ny, radius, nowMs)).takeLast(MAX_ERASE_POINTS)
        val updatedItems = board.items.map { item ->
            if (item.isCompleted) {
                item.copy(revealRatio = 1f, isRevealed = true)
            } else {
                val ratio = computePieceRevealRatio(item.posX, item.posY)
                item.copy(
                    revealRatio = ratio,
                    isRevealed = item.isRevealed || ratio >= REVEAL_THRESHOLD,
                )
            }
        }
        updateActiveBoard(persistNow = false, schedulePersist = true) {
            it.copy(
                erasePoints = updatedPoints,
                clearedRatio = clearedRatio,
                items = updatedItems,
            )
        }
    }

    fun onEraseEnd() {
        schedulePersist(delayMs = 140L)
    }

    fun resetCurrentMesh() {
        clearedCells.fill(false)
        updateActiveBoard(persistNow = true) { page ->
            val itemsAfterCover = page.items.map { item ->
                if (item.isCompleted) {
                    // Concluídos permanecem visíveis mesmo ao cobrir a lousa inteira
                    item.copy(revealRatio = 1f, isRevealed = true)
                } else {
                    item.copy(revealRatio = 0f, isRevealed = false)
                }
            }
            page.copy(
                erasePoints = emptyList(),
                clearedRatio = 0f,
                items = itemsAfterCover,
            )
        }
        showBanner("Malha restaurada. Concluídos continuam visíveis.")
    }

    fun revealAllCurrentBoard() {
        val now = System.currentTimeMillis()
        clearedCells.fill(true)
        updateActiveBoard(persistNow = true) { page ->
            page.copy(
                erasePoints = listOf(MeshErasePoint(0.5f, 0.5f, 1.3f, now)),
                clearedRatio = 1f,
                items = page.items.map { it.copy(revealRatio = 1f, isRevealed = true) },
            )
        }
    }

    // ------------------------------------------------------------------
    // Interações nos móveis (mover, tocar, menu, config, IA)
    // ------------------------------------------------------------------

    fun moveFurniture(taskId: String, worldNx: Float, worldNy: Float) {
        val nx = worldNx.coerceIn(0.05f, 0.95f)
        val ny = worldNy.coerceIn(0.06f, 0.94f)
        updateActiveBoard(persistNow = false) { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item.taskId == taskId) item.copy(posX = nx, posY = ny) else item
                },
            )
        }
    }

    fun commitFurnitureMove() {
        schedulePersist(delayMs = 120L)
    }

    fun handleFurnitureTap(taskId: String, nowMs: Long = System.currentTimeMillis()): FurnitureTapOutcome {
        val item = _state.value.activeBoard?.items?.firstOrNull { it.taskId == taskId }
            ?: return FurnitureTapOutcome.IGNORED_HIDDEN
        if (!item.isRevealed && !item.isCompleted) return FurnitureTapOutcome.IGNORED_HIDDEN

        val isDoubleTap = lastTapTaskId == taskId && (nowMs - lastTapAtMs) in 1L..DOUBLE_TAP_WINDOW_MS
        if (isDoubleTap && item.doubleClickCompletes) {
            lastTapTaskId = null
            lastTapAtMs = 0L
            markCompleted(taskId, nowMs)
            showBanner("\"${item.title}\" concluída com dois cliques!")
            return FurnitureTapOutcome.COMPLETED_BY_DOUBLE_TAP
        }

        lastTapTaskId = taskId
        lastTapAtMs = nowMs

        if (item.timerOnClick && !item.isTimerRunning && !item.isCompleted) {
            if (item.lockConfig.isLocked) {
                showBanner(
                    "Bloqueada! ${TaskPointsEngine.formatUnlockHint(_state.value.points.balance, item.lockConfig.unlockCostPoints)}",
                )
                return FurnitureTapOutcome.MENU_OPENED
            }
            updateItemAndCache(taskId, persistNow = true) {
                it.copy(isTimerRunning = true, runningStartedAtMs = nowMs)
            }
            showBanner("Cronômetro iniciado em \"${item.title}\".")
            return FurnitureTapOutcome.MENU_AND_TIMER_STARTED
        }

        return FurnitureTapOutcome.MENU_OPENED
    }

    fun markCompleted(taskId: String, nowMs: Long = System.currentTimeMillis()) {
        var targetTitle = ""
        var computedAwards: List<PointAward> = emptyList()
        updateItemAndCache(taskId, persistNow = true) { item ->
            targetTitle = item.title
            val elapsed = item.currentElapsedMs(nowMs)
            computedAwards = TaskPointsEngine.evaluateCompletionPoints(item, elapsed, nowMs)
            val newDurations = if (elapsed > 0L) {
                (item.executionDurationsMs + elapsed).takeLast(30)
            } else {
                item.executionDurationsMs
            }
            val newBest = when {
                elapsed <= 0L -> item.bestDurationMs
                item.bestDurationMs == null -> elapsed
                else -> minOf(item.bestDurationMs, elapsed)
            }
            val nextNotes = if (item.completionCount >= 1) {
                item.improvementNotes.map { note ->
                    if (note.isActive && note.text.isNotBlank()) {
                        note.copy(
                            sustainedCount = note.sustainedCount + 1,
                            lastSustainedAtMs = nowMs,
                        )
                    } else {
                        note
                    }
                }
            } else {
                item.improvementNotes
            }
            item.copy(
                isCompleted = true,
                isRevealed = true,
                revealRatio = 1f,
                isTimerRunning = false,
                runningStartedAtMs = null,
                accumulatedElapsedMs = 0L,
                lastStoppedAtMs = nowMs,
                completionCount = item.completionCount + 1,
                completionDatesMs = (item.completionDatesMs + nowMs).takeLast(30),
                executionDurationsMs = newDurations,
                bestDurationMs = newBest,
                durationAlertFiredForStartMs = null,
                improvementNotes = nextNotes,
            )
        }
        val netPoints = if (computedAwards.isNotEmpty()) {
            applyPointAwards(taskId, targetTitle, computedAwards, nowMs)
        } else {
            0
        }
        if (targetTitle.isNotEmpty()) {
            val ptsSuffix = when {
                netPoints > 0 -> " (+$netPoints pts)"
                netPoints < 0 -> " ($netPoints pts)"
                else -> ""
            }
            showBanner("Concluída: $targetTitle$ptsSuffix")
        }
        scope.launch { onSyncTaskCompletion(taskId, true) }
        onTaskLinkEvent?.invoke(taskId, targetTitle, TaskLinkTrigger.ON_COMPLETE, nowMs)
    }

    fun markNotCompleted(taskId: String, nowMs: Long = System.currentTimeMillis()) {
        var targetTitle = ""
        updateItemAndCache(taskId, persistNow = true) { item ->
            targetTitle = item.title
            item.copy(
                isCompleted = false,
                lastStoppedAtMs = if (!item.isTimerRunning) nowMs else item.lastStoppedAtMs,
            )
        }
        if (targetTitle.isNotEmpty()) {
            showBanner("Pendente: $targetTitle")
        }
        scope.launch { onSyncTaskCompletion(taskId, false) }
    }

    fun startTask(
        taskId: String,
        onGuidanceReady: ((String) -> Unit)? = null,
    ) {
        val now = System.currentTimeMillis()
        val current = _state.value
        val target = resolveOrCreateTaskState(current, taskId) ?: return
        if (target.lockConfig.isLocked) {
            showBanner(
                "Bloqueada! ${TaskPointsEngine.formatUnlockHint(current.points.balance, target.lockConfig.unlockCostPoints)}",
            )
            return
        }
        val nextStartMs = if (target.isTimerRunning && target.runningStartedAtMs != null) {
            target.runningStartedAtMs
        } else {
            now
        }
        updateItemAndCache(taskId, persistNow = true) { item ->
            val startAt = if (item.isTimerRunning && item.runningStartedAtMs != null) {
                item.runningStartedAtMs
            } else {
                now
            }
            item.copy(
                isCompleted = false,
                isTimerRunning = true,
                runningStartedAtMs = startAt,
                lastStartedAtMs = now,
                durationAlertFiredForStartMs = if (!item.isTimerRunning) null else item.durationAlertFiredForStartMs,
                aiGuidanceLoading = true,
            )
        }
        val isOnActiveBoard = current.activeBoard?.items?.any { it.taskId == taskId } == true
        if (isOnActiveBoard) {
            updateActiveBoard(persistNow = false) { it.copy(activeGuidanceTaskId = taskId) }
        }
        showBanner("Tarefa iniciada: ${target.title}")
        onTaskLinkEvent?.invoke(taskId, target.title, TaskLinkTrigger.ON_START, nextStartMs)

        scope.launch {
            if (target.isCompleted) {
                onSyncTaskCompletion(taskId, false)
            }
            val prefs = preferencesStore.current()
            val langName = getNativeLanguageName(prefs.effectiveExplanationLanguageCode())
            val guidance = apiClient.requestTaskStartGuidance(
                title = target.title,
                description = target.description,
                requirements = target.requirements.map { it.text },
                responseLanguageName = langName,
            )
            updateItemAndCache(taskId, persistNow = true) { item ->
                item.copy(
                    aiGuidanceText = guidance,
                    aiGuidanceLoading = false,
                )
            }
            onGuidanceReady?.invoke(guidance)
        }
    }

    fun stopTask(taskId: String, nowMs: Long = System.currentTimeMillis()) {
        var pausedTitle = ""
        var savedElapsed = 0L
        updateItemAndCache(taskId, persistNow = true) { item ->
            val totalSoFar = item.currentElapsedMs(nowMs)
            pausedTitle = item.title
            savedElapsed = totalSoFar
            item.copy(
                isTimerRunning = false,
                runningStartedAtMs = null,
                accumulatedElapsedMs = totalSoFar,
                lastStoppedAtMs = nowMs,
            )
        }
        val elapsedTxt = com.example.lousa.model.formatLousaDuration(savedElapsed)
        showBanner(
            if (pausedTitle.isNotBlank()) "Tarefa pausada ($elapsedTxt): $pausedTitle"
            else "Tarefa pausada ($elapsedTxt).",
        )
    }

    fun resetTask(taskId: String, nowMs: Long = System.currentTimeMillis()) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(
                isCompleted = false,
                isTimerRunning = false,
                runningStartedAtMs = null,
                accumulatedElapsedMs = 0L,
                lastStoppedAtMs = nowMs,
                requirements = item.requirements.map {
                    it.copy(isChecked = false, awardedPoints = false, checkedBeforeStart = false)
                },
                durationAlertFiredForStartMs = null,
                aiGuidanceText = null,
                aiGuidanceLoading = false,
            )
        }
        updateActiveBoard(persistNow = false) { page ->
            page.copy(
                activeGuidanceTaskId = if (page.activeGuidanceTaskId == taskId) null else page.activeGuidanceTaskId,
            )
        }
        showBanner("Tarefa reiniciada.")
        scope.launch { onSyncTaskCompletion(taskId, false) }
    }

    fun dismissGuidance() {
        updateActiveBoard(persistNow = false) { it.copy(activeGuidanceTaskId = null) }
    }

    fun toggleRequirement(taskId: String, requirementId: String) {
        val nowMs = System.currentTimeMillis()
        var targetTitle = ""
        var award: PointAward? = null
        updateItemAndCache(taskId, persistNow = true) { item ->
            targetTitle = item.title
            val beforeStart = !item.isTimerRunning && item.accumulatedElapsedMs == 0L
            item.copy(
                requirements = item.requirements.map { req ->
                    if (req.id != requirementId) return@map req
                    val nextChecked = !req.isChecked
                    if (nextChecked) {
                        val candidate = TaskPointsEngine.awardForCheckingRequirement(req, beforeStart)
                        if (candidate != null) {
                            award = candidate
                            req.copy(
                                isChecked = true,
                                awardedPoints = true,
                                checkedBeforeStart = beforeStart,
                            )
                        } else {
                            req.copy(
                                isChecked = true,
                                checkedBeforeStart = req.checkedBeforeStart || beforeStart,
                            )
                        }
                    } else {
                        // Desmarcar nunca perde pontos
                        req.copy(isChecked = false)
                    }
                },
            )
        }
        val earned = award
        if (earned != null) {
            applyPointAwards(taskId, targetTitle, listOf(earned), nowMs)
            showBanner("+${earned.delta} pts · ${earned.reason}")
        }
    }

    fun updateTaskDetails(
        taskId: String,
        description: String,
        requirements: List<TaskRequirement>,
    ) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(
                description = description.trim(),
                requirements = requirements.filter { it.text.isNotBlank() },
            )
        }
        showBanner("Detalhes salvos.")
    }

    fun updateToggles(
        taskId: String,
        timerOnClick: Boolean,
        doubleClickCompletes: Boolean,
    ) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(
                timerOnClick = timerOnClick,
                doubleClickCompletes = doubleClickCompletes,
            )
        }
    }

    /**
     * Retorna os metadados ricos (descrição, requisitos, contador, datas, média, recorde, timers)
     * de uma task, seja da lousa ativa ou do cache global.
     */
    fun getMetadataForTask(taskId: String): FurnitureTaskState? {
        val current = _state.value
        return current.activeBoard?.items?.firstOrNull { it.taskId == taskId }
            ?: current.taskMetadataCache[taskId]
    }

    fun allMetadataByTaskId(snapshot: MultiBoardLousaSnapshot = _state.value): Map<String, FurnitureTaskState> {
        val merged = snapshot.taskMetadataCache.toMutableMap()
        snapshot.activeBoard?.items?.forEach { merged[it.taskId] = it }
        return merged
    }

    /**
     * Salva descrição, requisitos e toggles a partir da lista de tarefas ou da IA,
     * mantendo cache e lousa atual sempre sincronizados (mesmo se a task não estiver na lousa aberta).
     */
    fun applyRichTaskDetails(
        taskId: String,
        title: String,
        description: String?,
        requirements: List<TaskRequirement>?,
        timerOnClick: Boolean? = null,
        doubleClickCompletes: Boolean? = null,
        expiresAtDateIso: String? = null,
        updateExpiresAt: Boolean = false,
        scheduleType: TaskScheduleType? = null,
        alarm: TaskAlarmConfig? = null,
        durationMinutes: Int? = null,
        startTimeText: String? = null,
        recurrence: com.example.lousa.model.TaskRecurrenceRule? = null,
        categoryId: String? = null,
        updateCategory: Boolean = false,
        subcategoryId: String? = null,
        updateSubcategory: Boolean = false,
        deadlineAtMs: Long? = null,
        deadlineDateIso: String? = null,
        deadlineTimeText: String? = null,
        updateDeadline: Boolean = false,
        linkingEnabled: Boolean? = null,
        links: List<TaskLinkRule>? = null,
        parentTaskId: String? = null,
        updateParentTask: Boolean = false,
        improvementNotes: List<TaskImprovementNote>? = null,
        lockConfig: TaskLockConfig? = null,
    ) {
        val current = _state.value
        val existing = current.activeBoard?.items?.firstOrNull { it.taskId == taskId }
            ?: current.taskMetadataCache[taskId]
        val base = existing ?: FurnitureTaskState(
            taskId = taskId,
            title = title,
            furnitureType = LousaCoherenceEngine.suggestFurnitureType(title, current.taskMetadataCache.size),
        )
        val cleanStartTime = startTimeText?.let { com.example.lousa.model.normalizeTimeHHmm(it) }
        val cleanLinks = links?.filter { it.targetTaskId.isNotBlank() && it.targetTaskId != taskId }
        val updated = base.copy(
            title = title.ifBlank { base.title },
            description = description?.trim() ?: base.description,
            requirements = requirements?.filter { it.text.isNotBlank() } ?: base.requirements,
            timerOnClick = timerOnClick ?: base.timerOnClick,
            doubleClickCompletes = doubleClickCompletes ?: base.doubleClickCompletes,
            expiresAtDateIso = if (updateExpiresAt) expiresAtDateIso?.trim()?.takeIf { it.isNotEmpty() } else base.expiresAtDateIso,
            durationMinutes = durationMinutes?.coerceIn(0, 720) ?: base.durationMinutes,
            scheduleType = scheduleType ?: base.scheduleType,
            startTimeText = cleanStartTime ?: base.startTimeText,
            recurrence = recurrence ?: base.recurrence,
            alarm = alarm ?: base.alarm,
            categoryId = if (updateCategory) categoryId?.trim()?.takeIf { it.isNotEmpty() } else base.categoryId,
            subcategoryId = if (updateSubcategory) subcategoryId?.trim()?.takeIf { it.isNotEmpty() } else base.subcategoryId,
            deadlineAtMs = if (updateDeadline) deadlineAtMs else base.deadlineAtMs,
            deadlineDateIso = if (updateDeadline) deadlineDateIso?.trim().orEmpty() else base.deadlineDateIso,
            deadlineTimeText = if (updateDeadline) com.example.lousa.model.normalizeTimeHHmm(deadlineTimeText) else base.deadlineTimeText,
            linkingEnabled = linkingEnabled ?: base.linkingEnabled,
            links = cleanLinks ?: base.links,
            parentTaskId = if (updateParentTask) parentTaskId?.takeIf { it.isNotBlank() && it != taskId } else base.parentTaskId,
            improvementNotes = improvementNotes?.filter { it.text.isNotBlank() } ?: base.improvementNotes,
            lockConfig = lockConfig ?: base.lockConfig,
        )
        val nextCache = current.taskMetadataCache.toMutableMap().apply { put(taskId, updated) }
        val nextBoards = current.boards.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item.taskId == taskId) {
                        item.copy(
                            title = updated.title,
                            description = updated.description,
                            requirements = updated.requirements,
                            timerOnClick = updated.timerOnClick,
                            doubleClickCompletes = updated.doubleClickCompletes,
                            expiresAtDateIso = updated.expiresAtDateIso,
                            durationMinutes = updated.durationMinutes,
                            scheduleType = updated.scheduleType,
                            startTimeText = updated.startTimeText,
                            recurrence = updated.recurrence,
                            alarm = updated.alarm,
                            categoryId = updated.categoryId,
                            subcategoryId = updated.subcategoryId,
                            deadlineAtMs = updated.deadlineAtMs,
                            deadlineDateIso = updated.deadlineDateIso,
                            deadlineTimeText = updated.deadlineTimeText,
                            linkingEnabled = updated.linkingEnabled,
                            links = updated.links,
                            parentTaskId = updated.parentTaskId,
                            improvementNotes = updated.improvementNotes,
                            lockConfig = updated.lockConfig,
                        )
                    } else {
                        item
                    }
                },
            )
        }
        publish(current.copy(boards = nextBoards, taskMetadataCache = nextCache), persistNow = true)
    }

    // ------------------------------------------------------------------
    // Pontuação, requisitos no card, notas de melhoria, vitrine e bloqueio
    // ------------------------------------------------------------------

    fun addRequirementToTask(
        taskId: String,
        text: String,
        type: RequirementType = RequirementType.INFRA,
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val newReq = TaskRequirement(
            id = UUID.randomUUID().toString(),
            text = clean,
            type = type,
        )
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(requirements = item.requirements + newReq)
        }
        showBanner("Requisito (${type.shortLabel}) adicionado.")
    }

    fun removeRequirementFromTask(taskId: String, requirementId: String) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(requirements = item.requirements.filterNot { it.id == requirementId })
        }
    }

    fun addImprovementNote(taskId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val note = TaskImprovementNote(text = clean)
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(improvementNotes = item.improvementNotes + note)
        }
        showBanner("Nota de melhoria salva (+${TaskPointsEngine.PTS_SUSTAINED_IMPROVEMENT} pts ao sustentar).")
    }

    fun removeImprovementNote(taskId: String, noteId: String) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(improvementNotes = item.improvementNotes.filterNot { it.id == noteId })
        }
    }

    fun updateTaskLockConfig(taskId: String, config: TaskLockConfig) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(
                lockConfig = config.copy(
                    unlockCostPoints = config.unlockCostPoints.coerceAtLeast(0),
                    autoUnlockPrice = config.autoUnlockPrice.coerceAtLeast(5),
                    negativeThreshold = config.negativeThreshold.coerceIn(1, 30),
                    windowDays = config.windowDays.coerceIn(1, 90),
                ),
            )
        }
        showBanner(
            when {
                config.isLocked -> "Tarefa bloqueada na vitrine (${config.unlockCostPoints} pts)."
                config.isShowcaseItem -> "Tarefa adicionada à vitrine."
                else -> "Configuração de vitrine salva."
            },
        )
    }

    fun unlockTask(taskId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val current = _state.value
        val target = resolveOrCreateTaskState(current, taskId) ?: return false
        if (!target.lockConfig.isLocked) return true
        val cost = target.lockConfig.unlockCostPoints.coerceAtLeast(0)
        if (current.points.balance < cost) {
            showBanner(TaskPointsEngine.formatUnlockHint(current.points.balance, cost))
            return false
        }
        val nextPoints = if (cost > 0) {
            current.points.copy(
                balance = current.points.balance - cost,
                totalLost = current.points.totalLost + cost,
                recentEvents = (
                    current.points.recentEvents + TaskPointEvent(
                        taskId = taskId,
                        taskTitle = target.title,
                        delta = -cost,
                        reason = "Desbloqueou tarefa na vitrine",
                        createdAtMs = nowMs,
                    )
                    ).takeLast(40),
            )
        } else {
            current.points
        }
        val metaCache = current.taskMetadataCache.toMutableMap()
        val unlockTransform: (FurnitureTaskState) -> FurnitureTaskState = { item ->
            item.copy(
                lastStoppedAtMs = nowMs,
                negativeRecords = emptyList(),
                lockConfig = item.lockConfig.copy(
                    isLocked = false,
                    lockedReason = "",
                    lockedAtMs = null,
                ),
            )
        }
        var updatedInAny = false
        val nextBoards = current.boards.mapIndexed { idx, page ->
            page.copy(
                items = page.items.map { item ->
                    if (item.taskId == taskId) {
                        updatedInAny = true
                        val t = unlockTransform(item)
                        if (idx == current.currentBoardIndex || !metaCache.containsKey(taskId)) {
                            metaCache[taskId] = t
                        }
                        t
                    } else {
                        item
                    }
                },
            )
        }
        if (!updatedInAny) {
            metaCache[taskId] = unlockTransform(target)
        }
        publish(
            current.copy(boards = nextBoards, taskMetadataCache = metaCache, points = nextPoints),
            persistNow = true,
        )
        showBanner("Desbloqueada: ${target.title} (-$cost pts)")
        return true
    }

    fun postponeTask(
        taskId: String,
        newDueDateIso: String? = null,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        var targetTitle = ""
        updateItemAndCache(taskId, persistNow = true) { item ->
            targetTitle = item.title
            item.copy(
                isTimerRunning = false,
                runningStartedAtMs = null,
                lastStoppedAtMs = nowMs,
                expiresAtDateIso = newDueDateIso ?: item.expiresAtDateIso,
            )
        }
        if (targetTitle.isBlank()) return
        val award = TaskPointsEngine.evaluatePostponePenalty(targetTitle)
        applyPointAwards(taskId, targetTitle, listOf(award), nowMs)
        val after = getMetadataForTask(taskId)
        val lockNote = if (after?.lockConfig?.isLocked == true) {
            " Bloqueada! ${TaskPointsEngine.formatUnlockHint(_state.value.points.balance, after.lockConfig.unlockCostPoints)}"
        } else {
            ""
        }
        showBanner("${award.delta} pts · Tarefa adiada.$lockNote")
    }

    fun checkIdleAndMissedPenalties(nowMs: Long = System.currentTimeMillis()): Int {
        val current = _state.value
        val today = todayIsoDate(nowMs)
        val merged = allMetadataByTaskId(current)
        var appliedCount = 0
        merged.values.forEach { item ->
            val awards = TaskPointsEngine.evaluateIdleAndMissedPenalties(item, nowMs)
            if (awards.isNotEmpty()) {
                val hasIdle = awards.any { it.delta == TaskPointsEngine.PTS_IDLE_TOO_LONG }
                val hasMissed = awards.any {
                    it.delta == TaskPointsEngine.PTS_MISSED_SCHEDULED ||
                        it.delta == TaskPointsEngine.PTS_MISSED_SPECIFIC_DAY
                }
                updateItemAndCache(item.taskId, persistNow = false) { target ->
                    target.copy(
                        lastIdlePenaltyAtMs = if (hasIdle) nowMs else target.lastIdlePenaltyAtMs,
                        lastMissedPenaltyDateIso = if (hasMissed) today else target.lastMissedPenaltyDateIso,
                    )
                }
                applyPointAwards(item.taskId, item.title, awards, nowMs)
                appliedCount += awards.size
            }
        }
        return appliedCount
    }

    private fun applyPointAwards(
        taskId: String,
        taskTitle: String,
        awards: List<PointAward>,
        nowMs: Long,
    ): Int {
        if (awards.isEmpty()) return 0
        val current = _state.value
        val delta = awards.sumOf { it.delta }
        val earned = awards.filter { it.delta > 0 }.sumOf { it.delta }
        val lost = awards.filter { it.delta < 0 }.sumOf { -it.delta }
        val newEvents = awards.map { award ->
            TaskPointEvent(
                taskId = taskId,
                taskTitle = taskTitle,
                delta = award.delta,
                reason = award.reason,
                createdAtMs = nowMs,
            )
        }
        val nextPoints = current.points.copy(
            balance = current.points.balance + delta,
            totalEarned = current.points.totalEarned + earned,
            totalLost = current.points.totalLost + lost,
            recentEvents = (current.points.recentEvents + newEvents).takeLast(40),
        )
        val newNegatives = awards.filter { it.countsAsNegative }.map { award ->
            TaskNegativeRecord(reason = award.reason, createdAtMs = nowMs)
        }
        val summaryLine = awards.joinToString(" • ") { a ->
            val sign = if (a.delta >= 0) "+${a.delta}" else "${a.delta}"
            "$sign ${a.reason}"
        }
        val itemTransform: (FurnitureTaskState) -> FurnitureTaskState = { item ->
            val withNegatives = if (newNegatives.isNotEmpty()) {
                item.copy(negativeRecords = (item.negativeRecords + newNegatives).takeLast(60))
            } else {
                item
            }
            val withDelta = withNegatives.copy(
                lastPointsDelta = delta,
                lastPointsSummary = summaryLine.take(180),
            )
            if (newNegatives.isNotEmpty()) {
                TaskPointsEngine.applyAutoLockIfNeeded(withDelta, nowMs)
            } else {
                withDelta
            }
        }
        val metaCache = current.taskMetadataCache.toMutableMap()
        var updatedInAny = false
        val nextBoards = current.boards.mapIndexed { idx, page ->
            page.copy(
                items = page.items.map { item ->
                    if (item.taskId == taskId) {
                        updatedInAny = true
                        val t = itemTransform(item)
                        if (idx == current.currentBoardIndex || !metaCache.containsKey(taskId)) {
                            metaCache[taskId] = t
                        }
                        t
                    } else {
                        item
                    }
                },
            )
        }
        if (!updatedInAny) {
            val base = metaCache[taskId] ?: buildFallbackTaskState(current, taskId)
            if (base != null) {
                metaCache[taskId] = itemTransform(base)
            }
        }
        publish(
            current.copy(boards = nextBoards, taskMetadataCache = metaCache, points = nextPoints),
            persistNow = true,
        )
        return delta
    }

    // ------------------------------------------------------------------
    // Categorias, Subcategorias e Linkagem entre tarefas
    // ------------------------------------------------------------------

    fun addCategory(name: String, colorArgb: Long): TaskCategory {
        val clean = name.trim().ifEmpty { "Geral" }
        val category = TaskCategory(
            id = UUID.randomUUID().toString(),
            name = clean,
            colorArgb = colorArgb,
        )
        val current = _state.value
        publish(current.copy(categories = current.categories + category), persistNow = true)
        showBanner("Categoria criada: $clean")
        return category
    }

    fun updateCategory(id: String, name: String, colorArgb: Long) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val current = _state.value
        val next = current.categories.map {
            if (it.id == id) it.copy(name = clean, colorArgb = colorArgb) else it
        }
        publish(current.copy(categories = next), persistNow = true)
    }

    fun deleteCategory(id: String) {
        val current = _state.value
        val removedSubIds = current.subcategories.filter { it.categoryId == id }.map { it.id }.toSet()
        val nextCats = current.categories.filterNot { it.id == id }
        val nextSubs = current.subcategories.filterNot { it.categoryId == id }
        val nextCache = current.taskMetadataCache.mapValues { (_, item) ->
            val clearCat = item.categoryId == id
            val clearSub = item.subcategoryId in removedSubIds
            if (clearCat || clearSub) {
                item.copy(
                    categoryId = if (clearCat) null else item.categoryId,
                    subcategoryId = if (clearSub) null else item.subcategoryId,
                )
            } else {
                item
            }
        }
        val nextBoards = current.boards.map { page ->
            page.copy(
                items = page.items.map { item ->
                    val clearCat = item.categoryId == id
                    val clearSub = item.subcategoryId in removedSubIds
                    if (clearCat || clearSub) {
                        item.copy(
                            categoryId = if (clearCat) null else item.categoryId,
                            subcategoryId = if (clearSub) null else item.subcategoryId,
                        )
                    } else {
                        item
                    }
                },
            )
        }
        val nextPinnedTab = if (current.pinnedFilterTab == "CAT:$id") null else current.pinnedFilterTab
        val nextOrders = current.taskOrderByTab - "CAT:$id"
        publish(
            current.copy(
                categories = nextCats,
                subcategories = nextSubs,
                pinnedFilterTab = nextPinnedTab,
                taskOrderByTab = nextOrders,
                taskMetadataCache = nextCache,
                boards = nextBoards,
            ),
            persistNow = true,
        )
        showBanner("Categoria removida.")
    }

    fun addSubcategory(categoryId: String, name: String, colorArgb: Long): TaskSubcategory {
        val clean = name.trim().ifEmpty { "Subcategoria" }
        val sub = TaskSubcategory(
            id = UUID.randomUUID().toString(),
            categoryId = categoryId,
            name = clean,
            colorArgb = colorArgb,
        )
        val current = _state.value
        publish(current.copy(subcategories = current.subcategories + sub), persistNow = true)
        showBanner("Subcategoria criada: $clean")
        return sub
    }

    fun deleteSubcategory(id: String) {
        val current = _state.value
        val nextSubs = current.subcategories.filterNot { it.id == id }
        val nextCache = current.taskMetadataCache.mapValues { (_, item) ->
            if (item.subcategoryId == id) item.copy(subcategoryId = null) else item
        }
        val nextBoards = current.boards.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item.subcategoryId == id) item.copy(subcategoryId = null) else item
                },
            )
        }
        publish(current.copy(subcategories = nextSubs, taskMetadataCache = nextCache, boards = nextBoards), persistNow = true)
    }

    fun toggleTaskPinned(taskId: String) {
        var nowPinned = false
        var title = ""
        updateItemAndCache(taskId, persistNow = true) { item ->
            nowPinned = !item.isPinned
            title = item.title
            item.copy(isPinned = nowPinned)
        }
        showBanner(
            when {
                title.isBlank() -> if (nowPinned) "Tarefa fixada no topo." else "Tarefa desafixada."
                nowPinned -> "Fixada no topo: $title"
                else -> "Desafixada: $title"
            },
        )
    }

    fun assignTaskCategory(
        taskId: String,
        categoryId: String?,
        subcategoryId: String?,
    ) {
        val current = _state.value
        val cleanCatId = categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanSubId = if (cleanCatId != null) {
            subcategoryId?.trim()?.takeIf { subId ->
                subId.isNotEmpty() && current.subcategories.any { it.id == subId && it.categoryId == cleanCatId }
            }
        } else {
            null
        }
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(
                categoryId = cleanCatId,
                subcategoryId = cleanSubId,
            )
        }
        val catName = cleanCatId?.let { id -> current.categories.firstOrNull { it.id == id }?.name }
        val subName = cleanSubId?.let { id -> current.subcategories.firstOrNull { it.id == id }?.name }
        val label = when {
            catName == null -> "Sem categoria"
            subName != null -> "$catName / $subName"
            else -> catName
        }
        showBanner("Movida para: $label")
    }

    fun setPinnedFilterTab(tabKey: String?) {
        val current = _state.value
        val clean = tabKey?.trim()?.takeIf { it.isNotEmpty() }
        val next = if (clean != null && current.pinnedFilterTab == clean) null else clean
        publish(current.copy(pinnedFilterTab = next), persistNow = true)
        val label = when {
            next == null -> "Aba fixa removida."
            next == "OPEN" -> "Aba fixada: Pendentes"
            next == "DAILY" -> "Aba fixada: Modo Diário"
            next == "DONE" -> "Aba fixada: Concluídas"
            next == "ALL" -> "Aba fixada: Todas"
            next.startsWith("CAT:") -> {
                val catName = current.categories.firstOrNull { it.id == next.removePrefix("CAT:") }?.name ?: "Categoria"
                "Aba fixada: $catName"
            }
            else -> "Aba padrão atualizada."
        }
        showBanner(label)
    }

    fun moveTaskInTabOrder(
        tabKey: String,
        visibleTaskIds: List<String>,
        taskId: String,
        direction: Int,
    ) {
        val cleanKey = tabKey.trim().ifEmpty { "OPEN" }
        val idx = visibleTaskIds.indexOf(taskId)
        if (idx < 0) return
        val targetIdx = idx + direction
        if (targetIdx !in visibleTaskIds.indices) return
        val current = _state.value
        val metaMap = allMetadataByTaskId(current)
        val sourcePinned = metaMap[taskId]?.isPinned == true
        val neighborId = visibleTaskIds[targetIdx]
        val neighborPinned = metaMap[neighborId]?.isPinned == true
        if (sourcePinned != neighborPinned) return

        val mutable = visibleTaskIds.toMutableList()
        val moved = mutable.removeAt(idx)
        mutable.add(targetIdx, moved)

        // Preserva IDs que podem estar ocultos pelo filtro (ex.: concluídas quando em Categoria+Pendentes)
        val existingOrder = current.taskOrderByTab[cleanKey].orEmpty()
        val hiddenIds = existingOrder.filter { it !in mutable }
        val mergedOrder = (mutable + hiddenIds).distinct()

        val nextOrders = current.taskOrderByTab.toMutableMap().apply {
            put(cleanKey, mergedOrder)
        }
        publish(current.copy(taskOrderByTab = nextOrders), persistNow = true)
    }

    fun markLinkRuleFired(sourceTaskId: String, ruleId: String, firedAtMs: Long) {
        updateItemAndCache(sourceTaskId, persistNow = true) { item ->
            item.copy(
                links = item.links.map { rule ->
                    if (rule.id == ruleId) rule.copy(lastFiredAtMs = firedAtMs) else rule
                },
            )
        }
    }

    fun setLastTriggeredBy(taskId: String, sourceTitle: String?) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(lastTriggeredByTitle = sourceTitle)
        }
    }

    fun toggleTaskAlarm(taskId: String, dateIso: String?) {
        val currentMeta = getMetadataForTask(taskId)
        val curAlarm = currentMeta?.alarm ?: TaskAlarmConfig()
        val timeText = currentMeta?.effectiveStartTimeText().orEmpty().ifBlank { "09:00" }
        val enableNext = !curAlarm.dateTimeEnabled
        val nextMs = if (enableNext) com.example.lousa.model.parseScheduledEpochMs(dateIso, timeText) else curAlarm.scheduledAtMs
        val nextAlarm = curAlarm.copy(
            dateTimeEnabled = enableNext,
            scheduledTimeText = if (enableNext) timeText else curAlarm.scheduledTimeText,
            scheduledAtMs = if (enableNext) nextMs else curAlarm.scheduledAtMs,
            lastDateTimeFiredAtMs = if (enableNext) null else curAlarm.lastDateTimeFiredAtMs,
        )
        applyRichTaskDetails(
            taskId = taskId,
            title = currentMeta?.title.orEmpty(),
            description = null,
            requirements = null,
            alarm = nextAlarm,
        )
    }

    fun markDurationAlertFired(taskId: String, startedAtMs: Long) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(durationAlertFiredForStartMs = startedAtMs)
        }
    }

    // ------------------------------------------------------------------
    // Modo Diário & Modo Sermão & Marcadores de Alarme
    // ------------------------------------------------------------------

    fun updateDailyMode(settings: DailyModeSettings) {
        val clamped = settings.copy(
            tasksPerDay = settings.tasksPerDay.coerceIn(1, 20),
            idleAlarmMinutes = settings.idleAlarmMinutes.coerceIn(1, 720),
        )
        if (clamped.enabled) {
            refreshDailyBoard(clamped)
            val activePack = _state.value.activeDailyPack
            if (activePack != null) {
                showBanner("Modo Diário ativo · Pack \"${activePack.name}\".")
            } else {
                showBanner("Modo Diário Padrão ativo: ${clamped.tasksPerDay} task(s)/dia.")
            }
        } else {
            val current = _state.value
            publish(current.copy(dailyMode = clamped), persistNow = true)
            showBanner("Modo Diário desativado.")
        }
    }

    fun refreshDailyBoard(settings: DailyModeSettings = _state.value.dailyMode) {
        val current = _state.value
        val today = todayIsoDate()
        val metaCache = current.taskMetadataCache.toMutableMap()
        val targetCount = settings.tasksPerDay.coerceIn(1, 20)
        val activePack = current.activeDailyPack

        val selected = if (activePack != null) {
            // Quando um Pack está ativo, entrega APENAS as tarefas desse Pack durante o período
            val packIdSet = activePack.taskIds.toSet()
            latestTasks.filter { !it.isDeleted && it.id in packIdSet }
        } else {
            // Modo Diário Padrão — comportamento original preservado integralmente
            val pending = latestTasks.filter { !it.isCompleted && !it.isDeleted }
            val fixedToday = pending.filter { task ->
                val meta = metaCache[task.id]
                meta?.scheduleType == TaskScheduleType.FIXED && task.dueDateIso == today
            }
            val otherEligible = pending.filter { task ->
                if (fixedToday.any { it.id == task.id }) return@filter false
                val meta = metaCache[task.id]
                val isFixed = meta?.scheduleType == TaskScheduleType.FIXED
                if (isFixed && !settings.allowFixedOnOtherDays) {
                    task.dueDateIso.isNullOrBlank() || task.dueDateIso == today
                } else {
                    true
                }
            }
            (fixedToday + otherEligible).take(targetCount)
        }
        val dailyIds = selected.map { it.id }

        val existingDailyIdx = current.boards.indexOfFirst { it.isDailyBoard && it.dailyDateIso == today }
        val newItems = buildFurnitureListForBoard(selected, metaCache).map { built ->
            // Se a task já está concluída ou em execução, preserva status real
            val orig = current.taskMetadataCache[built.taskId]
            if (orig != null) {
                built.copy(
                    isCompleted = orig.isCompleted,
                    isRevealed = orig.isCompleted,
                    revealRatio = if (orig.isCompleted) 1f else 0f,
                    isTimerRunning = orig.isTimerRunning,
                    runningStartedAtMs = if (orig.isTimerRunning) orig.runningStartedAtMs else null,
                    accumulatedElapsedMs = orig.accumulatedElapsedMs,
                    lastStartedAtMs = orig.lastStartedAtMs,
                    lastStoppedAtMs = orig.lastStoppedAtMs,
                    durationAlertFiredForStartMs = orig.durationAlertFiredForStartMs,
                    scheduleType = orig.scheduleType,
                    expiresAtDateIso = orig.expiresAtDateIso,
                    alarm = orig.alarm,
                )
            } else {
                built
            }
        }

        val updatedBoards = if (existingDailyIdx >= 0) {
            val prev = current.boards[existingDailyIdx]
            // Preserva posição/revelação dos itens que já estavam na lousa diária de hoje
            val prevById = prev.items.associateBy { it.taskId }
            val mergedItems = newItems.map { item ->
                val old = prevById[item.taskId]
                if (old != null) item.copy(posX = old.posX, posY = old.posY, revealRatio = old.revealRatio, isRevealed = old.isRevealed)
                else item
            }
            current.boards.toMutableList().apply {
                this[existingDailyIdx] = prev.copy(items = mergedItems, isDailyBoard = true, dailyDateIso = today)
            }
        } else {
            current.boards + LousaBoardPage(
                boardId = UUID.randomUUID().toString(),
                title = "Diário $today",
                isCompleted = false,
                isDailyBoard = true,
                dailyDateIso = today,
                createdAtMs = System.currentTimeMillis(),
                items = newItems,
                panX = 0.25f,
                panY = 0.25f,
            )
        }
        val nextDailyIdx = updatedBoards.indexOfFirst { it.isDailyBoard && it.dailyDateIso == today }
            .coerceAtLeast(0)

        val nextDailySettings = settings.copy(
            dailyBoardDateIso = today,
            dailyTaskIds = dailyIds,
        )
        val nextState = current.copy(
            dailyMode = nextDailySettings,
            boards = updatedBoards,
            currentBoardIndex = nextDailyIdx,
            taskMetadataCache = metaCache,
        )
        rebuildGridFromBoard(nextState.activeBoard)
        publish(nextState, persistNow = true)
    }

    // ------------------------------------------------------------------
    // Packs personalizados do Modo Diário
    // ------------------------------------------------------------------

    fun createDailyPack(
        name: String,
        taskIds: List<String>,
        durationDays: Int,
    ): DailyPack {
        val cleanName = name.trim().ifEmpty { "Pack ${_state.value.dailyPacks.size + 1}" }
        val cleanDays = durationDays.coerceIn(1, 365)
        val cleanIds = taskIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val pack = DailyPack(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            taskIds = cleanIds,
            durationDays = cleanDays,
            createdAtMs = System.currentTimeMillis(),
        )
        val current = _state.value
        publish(current.copy(dailyPacks = current.dailyPacks + pack), persistNow = true)
        showBanner("Pack \"$cleanName\" salvo (${cleanIds.size} tarefas · ${cleanDays}d).")
        return pack
    }

    fun updateDailyPack(
        id: String,
        name: String,
        taskIds: List<String>,
        durationDays: Int,
    ) {
        val current = _state.value
        val existing = current.dailyPacks.firstOrNull { it.id == id } ?: return
        val cleanName = name.trim().ifEmpty { existing.name }
        val cleanDays = durationDays.coerceIn(1, 365)
        val cleanIds = taskIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val isActive = current.activeDailyPackId == id
        val nextEndsAt = if (isActive && existing.startedAtMs != null) {
            existing.startedAtMs + cleanDays * DAILY_PACK_DAY_MS
        } else {
            existing.endsAtMs
        }
        val updated = existing.copy(
            name = cleanName,
            taskIds = cleanIds,
            durationDays = cleanDays,
            endsAtMs = nextEndsAt,
            lastFinishedAtMs = if (isActive && nextEndsAt != null && System.currentTimeMillis() < nextEndsAt) null else existing.lastFinishedAtMs,
        )
        val updatedList = current.dailyPacks.map { if (it.id == id) updated else it }
        publish(current.copy(dailyPacks = updatedList), persistNow = true)
        if (isActive) {
            refreshDailyBoard(_state.value.dailyMode)
        }
        showBanner("Pack \"$cleanName\" atualizado (${cleanIds.size} tarefas · ${cleanDays}d).")
    }

    fun deleteDailyPack(id: String) {
        val current = _state.value
        val target = current.dailyPacks.firstOrNull { it.id == id } ?: return
        val wasActive = current.activeDailyPackId == id
        val updatedList = current.dailyPacks.filterNot { it.id == id }
        val nextActiveId = if (wasActive) null else current.activeDailyPackId
        publish(
            current.copy(
                dailyPacks = updatedList,
                activeDailyPackId = nextActiveId,
            ),
            persistNow = true,
        )
        if (wasActive && _state.value.dailyMode.enabled) {
            refreshDailyBoard(_state.value.dailyMode)
        }
        showBanner(
            if (wasActive) "Pack \"${target.name}\" excluído. Voltando ao Modo Diário Padrão."
            else "Pack \"${target.name}\" excluído.",
        )
    }

    fun activateDailyPack(
        id: String,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val current = _state.value
        val target = current.dailyPacks.firstOrNull { it.id == id } ?: return
        val existingIds = latestTasks.filter { !it.isDeleted }.map { it.id }.toSet()
        val completedIds = latestTasks.filter { !it.isDeleted && it.isCompleted }.map { it.id }.toSet()
        val prevActiveId = current.activeDailyPackId

        val updatedList = current.dailyPacks.map { pack ->
            when {
                pack.id == id -> pack.copy(
                    startedAtMs = nowMs,
                    endsAtMs = nowMs + pack.durationDays.coerceIn(1, 365) * DAILY_PACK_DAY_MS,
                    lastFinishedAtMs = null,
                    lastStats = null,
                )
                pack.id == prevActiveId -> {
                    val snap = computeLivePackStats(pack, existingIds, completedIds)
                    pack.copy(
                        lastFinishedAtMs = nowMs,
                        lastStats = snap,
                    )
                }
                else -> pack
            }
        }
        val nextDaily = current.dailyMode.copy(enabled = true)
        publish(
            current.copy(
                dailyPacks = updatedList,
                activeDailyPackId = id,
                dailyMode = nextDaily,
            ),
            persistNow = true,
        )
        refreshDailyBoard(nextDaily)
        showBanner("Pack \"${target.name}\" ativado (${target.durationDays} dia(s)).")
    }

    fun deactivateDailyPackToDefault(nowMs: Long = System.currentTimeMillis()) {
        val current = _state.value
        val activePack = current.activeDailyPack ?: run {
            showBanner("Você já está no Modo Diário Padrão.")
            return
        }
        val existingIds = latestTasks.filter { !it.isDeleted }.map { it.id }.toSet()
        val completedIds = latestTasks.filter { !it.isDeleted && it.isCompleted }.map { it.id }.toSet()
        val stats = computeLivePackStats(activePack, existingIds, completedIds)
        val updatedList = current.dailyPacks.map { pack ->
            if (pack.id == activePack.id) {
                pack.copy(lastFinishedAtMs = nowMs, lastStats = stats)
            } else {
                pack
            }
        }
        publish(
            current.copy(
                dailyPacks = updatedList,
                activeDailyPackId = null,
            ),
            persistNow = true,
        )
        if (_state.value.dailyMode.enabled) {
            refreshDailyBoard(_state.value.dailyMode)
        }
        showBanner("Voltou ao Modo Diário Padrão. \"${activePack.name}\": ${formatPackStatsLine(stats)}.")
    }

    fun checkActiveDailyPackExpiration(nowMs: Long = System.currentTimeMillis()) {
        val current = _state.value
        val activePack = current.activeDailyPack ?: return
        if (!isPackExpired(activePack, nowMs)) return
        if (activePack.lastFinishedAtMs != null && activePack.lastStats != null) return
        val existingIds = latestTasks.filter { !it.isDeleted }.map { it.id }.toSet()
        val completedIds = latestTasks.filter { !it.isDeleted && it.isCompleted }.map { it.id }.toSet()
        val stats = computeLivePackStats(activePack, existingIds, completedIds)
        val updatedList = current.dailyPacks.map { pack ->
            if (pack.id == activePack.id) {
                pack.copy(lastFinishedAtMs = nowMs, lastStats = stats)
            } else {
                pack
            }
        }
        publish(current.copy(dailyPacks = updatedList), persistNow = true)
        showBanner("Pack \"${activePack.name}\" concluído! ${formatPackStatsLine(stats)}.")
    }

    fun updateSermonMode(settings: SermonModeSettings) {
        val current = _state.value
        publish(current.copy(sermonMode = settings), persistNow = true)
        val label = when {
            !settings.enabled -> "Modo Sermão desativado."
            settings.giveSermon -> "Modo Sermão + Dar Sermão ativados!"
            else -> "Modo Sermão ativado (lembretes inteligentes)."
        }
        showBanner(label)
    }

    fun markTaskDateTimeAlarmFired(taskId: String, firedAtMs: Long) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(alarm = item.alarm.copy(lastDateTimeFiredAtMs = firedAtMs))
        }
    }

    fun markTaskIdleAlarmFired(taskId: String, firedAtMs: Long) {
        updateItemAndCache(taskId, persistNow = true) { item ->
            item.copy(alarm = item.alarm.copy(lastIdleFiredAtMs = firedAtMs))
        }
    }

    fun markDailyIdleAlarmFired(firedAtMs: Long) {
        val current = _state.value
        publish(
            current.copy(dailyMode = current.dailyMode.copy(lastIdleAlarmFiredAtMs = firedAtMs)),
            persistNow = true,
        )
    }

    fun updateBacktimeSettings(settings: BacktimeSettings) {
        val current = _state.value
        val wasEnabled = current.backtime.enabled
        val newInterval = settings.intervalHours.coerceIn(1, 24)
        val intervalChanged = newInterval != current.backtime.intervalHours
        val now = System.currentTimeMillis()
        val clamped = settings.copy(
            intervalHours = newInterval,
            lastFiredAtMs = when {
                !settings.enabled -> settings.lastFiredAtMs
                !wasEnabled || intervalChanged || settings.lastFiredAtMs == null -> now
                else -> settings.lastFiredAtMs
            },
        )
        publish(current.copy(backtime = clamped), persistNow = true)
        onBacktimeSettingsChanged?.invoke(clamped)
        val nextLabel = clamped.nextTriggerAtMs(now)?.let {
            com.example.lousa.model.formatClockTimeOrDate(it, now)
        }
        showBanner(
            if (clamped.enabled) {
                if (nextLabel != null) {
                    "Backtime ativo: a cada ${clamped.intervalHours}h · Próx. $nextLabel · ${clamped.tone.label}."
                } else {
                    "Backtime ativo: a cada ${clamped.intervalHours}h · ${clamped.tone.label}."
                }
            } else {
                "Modo Backtime desativado."
            },
        )
    }

    fun markBacktimeFired(firedAtMs: Long, nextRotationIndex: Int) {
        val current = _state.value
        val updated = current.backtime.copy(
            lastFiredAtMs = firedAtMs,
            rotationIndex = nextRotationIndex,
        )
        publish(
            current.copy(backtime = updated),
            persistNow = true,
        )
        onBacktimeSettingsChanged?.invoke(updated)
    }

    fun updateSmartAlarmSettings(settings: SmartAlarmSettings) {
        val current = _state.value
        val clamped = settings.copy(
            soundRepeatMinutes = settings.soundRepeatMinutes.coerceIn(0, 120),
            notificationRepeatMinutes = 0, // notificação sempre exibe 1 única vez
            voiceCallIntervalSeconds = settings.voiceCallIntervalSeconds.coerceIn(10, 180),
            checkDefaultSteps = settings.checkDefaultSteps.coerceIn(2, 10),
        )
        publish(current.copy(smartAlarm = clamped), persistNow = true)
        val soundTxt = if (clamped.soundRepeatMinutes == 0) "1x" else "${clamped.soundRepeatMinutes}m"
        val checkTxt = if (clamped.checkModeEnabled) "Check ${clamped.checkDefaultSteps}p" else "Check OFF"
        showBanner("Alarme Inteligente salvo: Som $soundTxt · Notif 1x · Voz ${clamped.voiceCallIntervalSeconds}s · $checkTxt.")
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    // ------------------------------------------------------------------
    // Helpers internos
    // ------------------------------------------------------------------

    private fun updateActiveBoard(
        persistNow: Boolean,
        schedulePersist: Boolean = false,
        transform: (LousaBoardPage) -> LousaBoardPage,
    ) {
        val current = _state.value
        val idx = current.currentBoardIndex.coerceIn(0, (current.boards.size - 1).coerceAtLeast(0))
        val target = current.boards.getOrNull(idx) ?: return
        val updatedBoards = current.boards.toMutableList()
        updatedBoards[idx] = transform(target)
        publish(current.copy(boards = updatedBoards), persistNow, schedulePersist)
    }

    private fun resolveOrCreateTaskState(
        current: MultiBoardLousaSnapshot,
        taskId: String,
    ): FurnitureTaskState? {
        current.activeBoard?.items?.firstOrNull { it.taskId == taskId }?.let { return it }
        current.boards.forEach { page ->
            page.items.firstOrNull { it.taskId == taskId }?.let { return it }
        }
        current.taskMetadataCache[taskId]?.let { return it }
        return buildFallbackTaskState(current, taskId)
    }

    private fun buildFallbackTaskState(
        current: MultiBoardLousaSnapshot,
        taskId: String,
    ): FurnitureTaskState? {
        val task = latestTasks.firstOrNull { it.id == taskId } ?: return null
        return FurnitureTaskState(
            taskId = task.id,
            title = task.title,
            description = task.notes,
            furnitureType = LousaCoherenceEngine.suggestFurnitureType(task.title, current.taskMetadataCache.size),
            isCompleted = task.isCompleted,
            lastStoppedAtMs = task.createdAtMs,
            expiresAtDateIso = task.dueDateIso,
        )
    }

    private fun updateItemAndCache(
        taskId: String,
        persistNow: Boolean,
        transform: (FurnitureTaskState) -> FurnitureTaskState,
    ) {
        val current = _state.value
        val metaCache = current.taskMetadataCache.toMutableMap()
        var updatedInCurrentBoard = false
        var updatedInAnyBoard = false
        val updatedBoards = current.boards.mapIndexed { idx, page ->
            val updatedItems = page.items.map { item ->
                if (item.taskId == taskId) {
                    updatedInAnyBoard = true
                    val transformed = transform(item)
                    if (idx == current.currentBoardIndex) {
                        updatedInCurrentBoard = true
                        metaCache[taskId] = transformed
                        transformed
                    } else {
                        // Propaga apenas metadados/status, preservando posição/revelação da outra lousa
                        val propagated = transformed.copy(
                            posX = item.posX,
                            posY = item.posY,
                            revealRatio = if (transformed.isCompleted) 1f else item.revealRatio,
                            isRevealed = transformed.isCompleted || item.isRevealed,
                        )
                        if (!updatedInCurrentBoard) {
                            metaCache[taskId] = propagated
                        }
                        propagated
                    }
                } else {
                    item
                }
            }
            page.copy(items = updatedItems)
        }
        // Também atualiza quando a tarefa existe apenas no cache ou ainda só em latestTasks
        if (!updatedInAnyBoard) {
            val cached = metaCache[taskId] ?: buildFallbackTaskState(current, taskId)
            if (cached != null) {
                metaCache[taskId] = transform(cached)
            }
        }
        publish(
            current.copy(boards = updatedBoards, taskMetadataCache = metaCache),
            persistNow = persistNow,
        )
    }

    private fun showBanner(message: String) {
        _statusBanner.value = message
    }

    private fun publish(
        next: MultiBoardLousaSnapshot,
        persistNow: Boolean,
        schedulePersist: Boolean = false,
    ) {
        _state.value = next
        val activeItems = next.activeBoard?.items.orEmpty()
        _coherence.value = LousaCoherenceEngine.evaluateFurnitureZones(
            items = activeItems,
            strictness = CoherenceStrictness.MODERATE,
        )
        if (persistNow) {
            persistJob?.cancel()
            scope.launch { persistSnapshot(next) }
        } else if (schedulePersist) {
            schedulePersist(delayMs = 260L)
        }
    }

    private fun schedulePersist(delayMs: Long) {
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(delayMs)
            persistSnapshot(_state.value)
        }
    }

    private suspend fun persistSnapshot(data: MultiBoardLousaSnapshot) {
        runCatching {
            val encoded = json.encodeToString(data)
            boardDao.upsert(
                BoardStateEntity(
                    boardKey = BOARD_KEY_V2,
                    title = data.activeBoard?.title ?: "Lousa de Móveis",
                    payloadJson = encoded,
                    pendingSync = false,
                    updatedAtMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    private fun decodeV2(raw: String): MultiBoardLousaSnapshot =
        runCatching { json.decodeFromString<MultiBoardLousaSnapshot>(raw) }
            .getOrDefault(MultiBoardLousaSnapshot())

    private fun decodeV1(raw: String): FurnitureLousaSnapshot =
        runCatching { json.decodeFromString<FurnitureLousaSnapshot>(raw) }
            .getOrDefault(FurnitureLousaSnapshot())

    private fun migrateV1(v1: FurnitureLousaSnapshot): MultiBoardLousaSnapshot {
        val now = System.currentTimeMillis()
        val migratedItems = v1.items.map {
            // Re-escala suavemente posições antigas para ficarem centralizadas no espaço 4x
            it.copy(
                posX = 0.25f + it.posX * 0.50f,
                posY = 0.25f + it.posY * 0.50f,
            )
        }
        val migratedPoints = v1.erasePoints.map {
            MeshErasePoint(
                x = 0.25f + it.x * 0.50f,
                y = 0.25f + it.y * 0.50f,
                radiusFraction = it.radiusFraction * 0.55f,
                erasedAtMs = now,
            )
        }
        val cache = migratedItems.associateBy { it.taskId }
        return MultiBoardLousaSnapshot(
            settings = LousaBoardSettings(
                eraserRadiusFraction = v1.eraserRadiusFraction,
                autoRecoverEnabled = false, // nunca apaga sozinha por padrão
                autoRecoverDelayMs = 60_000L,
            ),
            boards = listOf(
                LousaBoardPage(
                    boardId = UUID.randomUUID().toString(),
                    title = "Lousa 1",
                    isCompleted = false,
                    erasePoints = migratedPoints,
                    clearedRatio = v1.clearedRatio,
                    items = migratedItems,
                    activeGuidanceTaskId = v1.activeGuidanceTaskId,
                    panX = 0.25f,
                    panY = 0.25f,
                ),
            ),
            currentBoardIndex = 0,
            taskMetadataCache = cache,
        )
    }

    private fun createEmptyBoardPage(index: Int): LousaBoardPage = LousaBoardPage(
        boardId = UUID.randomUUID().toString(),
        title = "Lousa $index",
        panX = 0.25f,
        panY = 0.25f,
    )

    private fun rebuildGridFromBoard(board: LousaBoardPage?) {
        clearedCells.fill(false)
        board?.erasePoints?.let { rebuildGridFromPoints(it) }
    }

    private fun rebuildGridFromPoints(points: List<MeshErasePoint>) {
        clearedCells.fill(false)
        points.forEach { pt -> markCellsCleared(pt.x, pt.y, pt.radiusFraction) }
    }

    private fun markCellsCleared(nx: Float, ny: Float, radiusFraction: Float) {
        val r = radiusFraction.coerceIn(0.02f, 1.5f)
        for (row in 0 until gridRows) {
            val cy = (row + 0.5f) / gridRows
            for (col in 0 until gridCols) {
                val cx = (col + 0.5f) / gridCols
                if (hypot(cx - nx, cy - ny) <= r) {
                    clearedCells[row * gridCols + col] = true
                }
            }
        }
    }

    private fun computePieceRevealRatio(nx: Float, ny: Float): Float {
        val sampleRadius = 0.055f // adaptado à escala 4x
        var total = 0
        var cleared = 0
        for (row in 0 until gridRows) {
            val cy = (row + 0.5f) / gridRows
            for (col in 0 until gridCols) {
                val cx = (col + 0.5f) / gridCols
                if (hypot(cx - nx, cy - ny) <= sampleRadius) {
                    total++
                    if (clearedCells[row * gridCols + col]) cleared++
                }
            }
        }
        return if (total == 0) 0f else (cleared.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    companion object {
        const val BOARD_KEY_V2 = "furniture_lousa_v2"
        const val LEGACY_BOARD_KEY_V1 = "furniture_lousa_v1"
        private const val REVEAL_THRESHOLD = 0.40f
        private const val DOUBLE_TAP_WINDOW_MS = 380L
        private const val MAX_ERASE_POINTS = 750
        private const val MAX_DEFAULT_TASKS_PER_BOARD = 10
    }
}
