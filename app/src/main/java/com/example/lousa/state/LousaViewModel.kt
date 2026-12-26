package com.example.lousa.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ChispaApplication
import com.example.lousa.data.LousaSupabaseRepository
import com.example.lousa.domain.LousaCoherenceEngine
import com.example.lousa.model.BoardFurnitureUiState
import com.example.lousa.model.CoherenceStrictness
import com.example.lousa.model.EraseStrokePoint
import com.example.lousa.model.LousaLevelConfig
import com.example.lousa.model.LousaModalUiState
import com.example.lousa.model.LousaTaskPriority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * ViewModel da Lousa espacial 2D:
 * - Começa coberta por malha preta opaca.
 * - Limpeza ESTRITAMENTE contínua (sem pular áreas não conectadas).
 * - Cada móvel representa uma task com nome escrito nele.
 * - Liberdade restrita: só permite organizar móveis já revelados depois de limpar a área mínima
 *   configurada, e apenas dentro da área já revelada.
 * - Apenas a coerência espacial marca/desmarca a task como concluída.
 * - Configurações ajustáveis: quantidade de móveis, rigidez da coerência e área mínima limpa.
 */
class LousaViewModel(
    private val repository: LousaSupabaseRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LousaModalUiState(isLoading = true))
    val uiState: StateFlow<LousaModalUiState> = _uiState.asStateFlow()

    // Grade fina 16x10 usada para garantir revelação contínua e medir área limpa
    private val gridCols = 16
    private val gridRows = 10
    private val clearedCells = BooleanArray(gridCols * gridRows)

    init {
        loadBoard()
    }

    fun loadBoard(config: LousaLevelConfig = _uiState.value.levelConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, levelConfig = config) }
            val snapshot = repository.loadOrCreateActiveBoard(config)
            clearedCells.fill(false)
            val evaluated = LousaCoherenceEngine.evaluateBoard(
                items = snapshot.furniture,
                strictness = snapshot.levelConfig.strictness,
            )
            val clearedRatio = snapshot.board?.maskClearedRatio ?: 0f
            _uiState.value = LousaModalUiState(
                isLoading = false,
                activeBoard = snapshot.board,
                furniture = evaluated.furniture,
                coherenceLinks = evaluated.links,
                allTasks = snapshot.allTasks,
                progress = snapshot.progress,
                levelConfig = snapshot.levelConfig,
                erasePoints = emptyList(),
                activeFingerTrail = emptyList(),
                maskClearedRatio = clearedRatio,
                organizeUnlocked = clearedRatio >= snapshot.levelConfig.minAreaToOrganizeRatio,
                statusMessage = snapshot.message,
                isUsingLocalFallback = snapshot.usingLocalFallback,
            )
        }
    }

    fun toggleSettingsPanel() {
        _uiState.update { it.copy(showSettingsPanel = !it.showSettingsPanel) }
    }

    fun updateStrictness(strictness: CoherenceStrictness) {
        val current = _uiState.value
        val nextConfig = current.levelConfig.copy(strictness = strictness)
        val evaluated = LousaCoherenceEngine.evaluateBoard(current.furniture, strictness)
        _uiState.update {
            it.copy(
                levelConfig = nextConfig,
                furniture = evaluated.furniture,
                coherenceLinks = evaluated.links,
                statusMessage = "Rigidez alterada para ${strictness.label}.",
            )
        }
        viewModelScope.launch {
            repository.persistLevelConfig(current.activeBoard?.id, nextConfig)
            evaluated.furniture.forEach { item ->
                if (item.isRevealed) repository.persistFurnitureState(item)
            }
            maybeAdvanceToNextBoard()
        }
    }

    fun updateMinAreaToOrganize(ratio: Float) {
        val safeRatio = ratio.coerceIn(0.15f, 0.80f)
        val current = _uiState.value
        val nextConfig = current.levelConfig.copy(minAreaToOrganizeRatio = safeRatio)
        val unlocked = current.maskClearedRatio >= safeRatio
        _uiState.update {
            it.copy(
                levelConfig = nextConfig,
                organizeUnlocked = unlocked,
                statusMessage = if (unlocked) {
                    "Organização liberada! Arraste os móveis revelados."
                } else {
                    "Limpe ${(safeRatio * 100).toInt()}% da malha para organizar."
                },
            )
        }
        viewModelScope.launch {
            repository.persistLevelConfig(current.activeBoard?.id, nextConfig)
        }
    }

    fun updateFurnitureCount(count: Int) {
        val safeCount = count.coerceIn(1, 10)
        val nextConfig = _uiState.value.levelConfig.copy(furnitureCount = safeCount)
        _uiState.update { it.copy(levelConfig = nextConfig) }
        viewModelScope.launch {
            repository.persistLevelConfig(_uiState.value.activeBoard?.id, nextConfig)
        }
    }

    fun applyFurnitureCountAndRebuild() {
        val current = _uiState.value
        viewModelScope.launch {
            val nextSnapshot = repository.regenerateBoardWithTasks(
                currentBoardId = current.activeBoard?.id,
                config = current.levelConfig,
                currentTasks = current.allTasks,
                awardCompletionXp = false,
            )
            clearedCells.fill(false)
            val evaluated = LousaCoherenceEngine.evaluateBoard(
                items = nextSnapshot.furniture,
                strictness = nextSnapshot.levelConfig.strictness,
            )
            _uiState.update {
                it.copy(
                    activeBoard = nextSnapshot.board,
                    furniture = evaluated.furniture,
                    coherenceLinks = evaluated.links,
                    allTasks = nextSnapshot.allTasks,
                    progress = nextSnapshot.progress,
                    levelConfig = nextSnapshot.levelConfig,
                    erasePoints = emptyList(),
                    activeFingerTrail = emptyList(),
                    jumpRejectedPoint = null,
                    maskClearedRatio = 0f,
                    organizeUnlocked = false,
                    activeSelectedId = null,
                    showSettingsPanel = false,
                    statusMessage = "Lousa atualizada com ${evaluated.furniture.size} móveis.",
                )
            }
        }
    }

    fun createTaskAndRefresh(
        title: String,
        notes: String = "",
        priority: LousaTaskPriority = LousaTaskPriority.MEDIUM,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.createTask(clean, notes, priority)
            val current = _uiState.value
            val snapshot = repository.loadOrCreateActiveBoard(current.levelConfig)
            if (current.furniture.size < current.levelConfig.furnitureCount) {
                val rebuilt = repository.regenerateBoardWithTasks(
                    currentBoardId = current.activeBoard?.id,
                    config = current.levelConfig,
                    currentTasks = snapshot.allTasks,
                    awardCompletionXp = false,
                )
                clearedCells.fill(false)
                val evaluated = LousaCoherenceEngine.evaluateBoard(
                    items = rebuilt.furniture,
                    strictness = current.levelConfig.strictness,
                )
                _uiState.update {
                    it.copy(
                        activeBoard = rebuilt.board,
                        furniture = evaluated.furniture,
                        coherenceLinks = evaluated.links,
                        allTasks = rebuilt.allTasks,
                        erasePoints = emptyList(),
                        maskClearedRatio = 0f,
                        organizeUnlocked = false,
                        statusMessage = "Nova tarefa adicionada como móvel na lousa.",
                    )
                }
            } else {
                _uiState.update { it.copy(allTasks = snapshot.allTasks) }
            }
        }
    }

    /**
     * Limpa a malha preta opaca de forma ESTRITAMENTE contínua.
     * Se o usuário tentar pular para uma região desconectada, o gesto é bloqueado.
     */
    fun onEraseMove(normX: Float, normY: Float, brushRadiusFraction: Float = DEFAULT_BRUSH_RADIUS) {
        val current = _uiState.value
        val nx = normX.coerceIn(0f, 1f)
        val ny = normY.coerceIn(0f, 1f)

        val isConnected = LousaCoherenceEngine.isConnectedToClearedFrontier(
            nx = nx,
            ny = ny,
            clearedCells = clearedCells,
            gridCols = gridCols,
            gridRows = gridRows,
            radiusCells = 2,
        )
        if (!isConnected) {
            _uiState.update {
                it.copy(
                    jumpRejectedPoint = EraseStrokePoint(nx, ny, 0.06f),
                    statusMessage = "Limpe a partir da área já aberta — sem pular.",
                )
            }
            return
        }

        val clamped = EraseStrokePoint(
            x = nx,
            y = ny,
            radiusFraction = brushRadiusFraction,
        )
        val updatedPoints = current.erasePoints + clamped
        val updatedTrail = (current.activeFingerTrail + clamped).takeLast(14)

        markGridCellsCleared(nx, ny, brushRadiusFraction)
        val clearedRatio = clearedCells.count { it }.toFloat() / clearedCells.size.toFloat()
        val nowUnlocked = clearedRatio >= current.levelConfig.minAreaToOrganizeRatio
        val justUnlocked = nowUnlocked && !current.organizeUnlocked

        val updatedReveal = current.furniture.map { item ->
            if (item.isRevealed) {
                item
            } else {
                val ratio = estimateFurnitureRevealRatio(item, updatedPoints)
                item.copy(
                    revealRatio = ratio.coerceAtLeast(item.revealRatio),
                    isRevealed = ratio >= FURNITURE_FULL_REVEAL_THRESHOLD,
                )
            }
        }

        val evaluated = LousaCoherenceEngine.evaluateBoard(
            items = updatedReveal,
            strictness = current.levelConfig.strictness,
        )

        _uiState.update {
            it.copy(
                erasePoints = updatedPoints,
                activeFingerTrail = updatedTrail,
                jumpRejectedPoint = null,
                furniture = evaluated.furniture,
                coherenceLinks = evaluated.links,
                maskClearedRatio = clearedRatio.coerceAtLeast(it.maskClearedRatio),
                organizeUnlocked = nowUnlocked,
                statusMessage = if (justUnlocked) {
                    "Área mínima limpa! Agora organize os móveis revelados."
                } else {
                    null
                },
            )
        }
    }

    fun onEraseGestureEnd() {
        val current = _uiState.value
        _uiState.update { it.copy(activeFingerTrail = emptyList(), jumpRejectedPoint = null) }
        val boardId = current.activeBoard?.id ?: return
        viewModelScope.launch {
            repository.persistBoardRevealState(
                boardId = boardId,
                maskClearedRatio = current.maskClearedRatio,
                items = current.furniture,
            )
            maybeAdvanceToNextBoard()
        }
    }

    /**
     * Move um móvel já revelado SOMENTE se:
     * 1) A área mínima configurada já foi limpa de forma contínua.
     * 2) O destino também pertence à área revelada (sem pular para dentro da malha preta).
     */
    fun onMoveFurniture(boardTaskId: String, normX: Float, normY: Float) {
        val current = _uiState.value
        val item = current.furniture.firstOrNull { it.boardTaskId == boardTaskId } ?: return

        if (!item.isRevealed) {
            _uiState.update { it.copy(statusMessage = "Revele este móvel completamente antes de mover.") }
            return
        }
        if (!current.organizeUnlocked) {
            val missingPct = ((current.levelConfig.minAreaToOrganizeRatio - current.maskClearedRatio) * 100f)
                .toInt()
                .coerceAtLeast(1)
            _uiState.update {
                it.copy(statusMessage = "Limpe mais $missingPct% da malha para liberar a organização.")
            }
            return
        }

        val cx = normX.coerceIn(0.08f, 0.92f)
        val cy = normY.coerceIn(0.10f, 0.90f)
        val targetRevealed = LousaCoherenceEngine.isPositionRevealed(
            nx = cx,
            ny = cy,
            clearedCells = clearedCells,
            gridCols = gridCols,
            gridRows = gridRows,
        )
        if (!targetRevealed) {
            _uiState.update {
                it.copy(
                    jumpRejectedPoint = EraseStrokePoint(cx, cy, 0.05f),
                    statusMessage = "Limpe esta área antes de mover o móvel.",
                )
            }
            return
        }

        val moved = current.furniture.map { f ->
            if (f.boardTaskId == boardTaskId) f.copy(posX = cx, posY = cy) else f
        }
        val evaluated = LousaCoherenceEngine.evaluateBoard(
            items = moved,
            strictness = current.levelConfig.strictness,
        )
        val targetEval = evaluated.furniture.firstOrNull { it.boardTaskId == boardTaskId }
        _uiState.update {
            it.copy(
                furniture = evaluated.furniture,
                coherenceLinks = evaluated.links,
                activeSelectedId = boardTaskId,
                jumpRejectedPoint = null,
                statusMessage = targetEval?.coherenceHint,
            )
        }
    }

    fun onMoveFurnitureEnd(boardTaskId: String) {
        val current = _uiState.value
        _uiState.update { it.copy(jumpRejectedPoint = null) }
        val movedItem = current.furniture.firstOrNull { it.boardTaskId == boardTaskId } ?: return
        viewModelScope.launch {
            var latestProgress = current.progress
            current.furniture.filter { it.isRevealed }.forEach { item ->
                latestProgress = repository.persistFurnitureState(item)
            }
            _uiState.update { state ->
                state.copy(
                    progress = latestProgress,
                    allTasks = state.allTasks.map { t ->
                        val match = state.furniture.firstOrNull { it.taskId == t.id }
                        if (match != null) t.copy(isCompleted = match.isCompleted) else t
                    },
                    statusMessage = movedItem.coherenceHint,
                )
            }
            maybeAdvanceToNextBoard()
        }
    }

    fun onSelectFurniture(boardTaskId: String?) {
        val item = _uiState.value.furniture.firstOrNull { it.boardTaskId == boardTaskId }
        _uiState.update {
            it.copy(
                activeSelectedId = boardTaskId,
                statusMessage = if (item != null && item.isRevealed) {
                    "${item.furnitureType.label}: ${item.coherenceHint}"
                } else {
                    it.statusMessage
                },
            )
        }
    }

    private suspend fun maybeAdvanceToNextBoard() {
        val state = _uiState.value
        val boardId = state.activeBoard?.id ?: return
        if (state.allCompleted && state.organizeUnlocked && state.furniture.all { it.isRevealed }) {
            advanceBoardNow(boardId)
        }
    }

    private suspend fun advanceBoardNow(currentBoardId: String) {
        val state = _uiState.value
        val nextSnapshot = repository.regenerateBoardWithTasks(
            currentBoardId = currentBoardId,
            config = state.levelConfig,
            currentTasks = state.allTasks,
            awardCompletionXp = true,
        )
        clearedCells.fill(false)
        val evaluated = LousaCoherenceEngine.evaluateBoard(
            items = nextSnapshot.furniture,
            strictness = nextSnapshot.levelConfig.strictness,
        )
        _uiState.value = state.copy(
            activeBoard = nextSnapshot.board,
            furniture = evaluated.furniture,
            coherenceLinks = evaluated.links,
            allTasks = nextSnapshot.allTasks,
            progress = nextSnapshot.progress,
            erasePoints = emptyList(),
            activeFingerTrail = emptyList(),
            jumpRejectedPoint = null,
            maskClearedRatio = 0f,
            organizeUnlocked = false,
            activeSelectedId = null,
            boardCompletedBanner = if (evaluated.furniture.isNotEmpty()) {
                "Espaço organizado! +50 XP · Nova lousa gerada."
            } else {
                "Espaço organizado! +50 XP · Todas as tarefas concluídas."
            },
            statusMessage = null,
            isUsingLocalFallback = nextSnapshot.usingLocalFallback,
        )
    }

    fun dismissBanner() {
        _uiState.update { it.copy(boardCompletedBanner = null) }
    }

    private fun markGridCellsCleared(nx: Float, ny: Float, radius: Float) {
        val rSq = (radius * 1.05f) * (radius * 1.05f)
        for (row in 0 until gridRows) {
            val cy = (row + 0.5f) / gridRows
            for (col in 0 until gridCols) {
                val idx = row * gridCols + col
                if (clearedCells[idx]) continue
                val cx = (col + 0.5f) / gridCols
                val dx = cx - nx
                val dy = cy - ny
                if (dx * dx + dy * dy <= rSq) {
                    clearedCells[idx] = true
                }
            }
        }
    }

    private fun estimateFurnitureRevealRatio(
        item: BoardFurnitureUiState,
        points: List<EraseStrokePoint>,
    ): Float {
        if (points.isEmpty()) return 0f
        val sampleOffsets = buildList {
            add(0f to 0f)
            for (i in 0 until 8) {
                val angle = (i * Math.PI * 2.0) / 8.0
                add(
                    (cos(angle) * FURNITURE_SAMPLE_RADIUS).toFloat() to
                        (sin(angle) * FURNITURE_SAMPLE_RADIUS).toFloat(),
                )
            }
        }
        val hitCount = sampleOffsets.count { (ox, oy) ->
            val sx = item.posX + ox
            val sy = item.posY + oy
            points.any { p -> hypot(sx - p.x, sy - p.y) <= p.radiusFraction }
        }
        return hitCount.toFloat() / sampleOffsets.size.toFloat()
    }

    class Factory(private val app: ChispaApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LousaViewModel(
                repository = LousaSupabaseRepository(app.preferencesStore),
            ) as T
        }
    }

    companion object {
        const val FURNITURE_FULL_REVEAL_THRESHOLD = 0.72f
        const val DEFAULT_BRUSH_RADIUS = 0.095f
        private const val FURNITURE_SAMPLE_RADIUS = 0.058f
    }
}
