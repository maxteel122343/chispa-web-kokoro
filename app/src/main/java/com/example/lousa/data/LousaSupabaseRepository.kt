package com.example.lousa.data

import com.example.BuildConfig
import com.example.data.local.PreferencesStore
import com.example.lousa.domain.LousaCoherenceEngine
import com.example.lousa.model.BoardFurnitureUiState
import com.example.lousa.model.BoardRecord
import com.example.lousa.model.BoardTaskRecord
import com.example.lousa.model.CoherenceStrictness
import com.example.lousa.model.FurnitureType
import com.example.lousa.model.LousaBoardStatus
import com.example.lousa.model.LousaLevelConfig
import com.example.lousa.model.LousaPalette
import com.example.lousa.model.LousaTaskPriority
import com.example.lousa.model.TaskRecord
import com.example.lousa.model.UserProgressRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class LoadedBoardSnapshot(
    val board: BoardRecord?,
    val furniture: List<BoardFurnitureUiState>,
    val allTasks: List<TaskRecord>,
    val progress: UserProgressRecord,
    val levelConfig: LousaLevelConfig,
    val usingLocalFallback: Boolean,
    val message: String? = null,
)

/**
 * Repositório Supabase dedicado às tabelas:
 * - public.tasks
 * - public.boards (com configuração de nível: quantidade, rigidez, área mínima)
 * - public.board_tasks (móveis 2D, posição, revelação e status de coerência)
 * - public.user_progress
 *
 * Mantém fallback em memória automático quando o Supabase não estiver configurado
 * ou o SQL ainda não tiver sido aplicado.
 */
class LousaSupabaseRepository(
    private val preferencesStore: PreferencesStore,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val localTasks = mutableListOf<TaskRecord>()
    private var localBoard: BoardRecord? = null
    private val localBoardTasks = mutableListOf<BoardTaskRecord>()
    private var localProgress = UserProgressRecord()

    private fun baseUrl(): String =
        BuildConfig.SUPABASE_URL.trim().ifEmpty { BuildConfig.VITE_SUPABASE_URL.trim() }.trimEnd('/')

    private fun anonKey(): String =
        BuildConfig.SUPABASE_ANON_KEY.trim().ifEmpty { BuildConfig.VITE_SUPABASE_ANON_KEY.trim() }

    private fun isSupabaseConfigured(): Boolean {
        val url = baseUrl()
        val key = anonKey()
        return url.startsWith("https://") &&
            !url.uppercase().contains("DEFAULT_VALUE") &&
            key.isNotEmpty() &&
            !key.uppercase().contains("DEFAULT_VALUE")
    }

    private suspend fun authSession(): Pair<String, String>? {
        if (!isSupabaseConfigured()) return null
        val session = preferencesStore.getSupabaseSession() ?: return null
        return session.first to session.second
    }

    suspend fun loadOrCreateActiveBoard(config: LousaLevelConfig = LousaLevelConfig()): LoadedBoardSnapshot =
        withContext(Dispatchers.IO) {
            val safeConfig = sanitizeConfig(config)
            val auth = authSession()
            if (auth != null) {
                val remote = runCatching {
                    val (token, userId) = auth
                    val tasks = fetchTasksRemote(token, userId)
                    val progress = fetchProgressRemote(token, userId)
                        ?: UserProgressRecord(
                            userId = userId,
                            preferredSphereCount = safeConfig.furnitureCount,
                            preferredCoherenceStrictness = safeConfig.strictness.name,
                            preferredMinArea = safeConfig.minAreaToOrganizeRatio,
                        )
                    var board = fetchActiveBoardRemote(token, userId)
                    var boardTasks = if (board != null) {
                        fetchBoardTasksRemote(token, userId, board.id)
                    } else {
                        emptyList()
                    }
                    val resolvedConfig = if (board != null) {
                        LousaLevelConfig(
                            furnitureCount = (if (board.furnitureCount > 0) board.furnitureCount else board.sphereCount)
                                .coerceIn(0, 10),
                            strictness = CoherenceStrictness.fromRaw(board.coherenceStrictness),
                            minAreaToOrganizeRatio = board.minAreaToOrganize.coerceIn(0.15f, 0.80f),
                        )
                    } else {
                        LousaLevelConfig(
                            furnitureCount = progress.preferredSphereCount.coerceIn(0, 10),
                            strictness = CoherenceStrictness.fromRaw(progress.preferredCoherenceStrictness),
                            minAreaToOrganizeRatio = progress.preferredMinArea.coerceIn(0.15f, 0.80f),
                        )
                    }
                    if (board == null) {
                        val pending = tasks.filter { !it.isCompleted }.shuffled()
                        val picked = pending.take(resolvedConfig.furnitureCount)
                        board = createBoardRemote(token, userId, picked.size, resolvedConfig)
                        boardTasks = buildFurnitureBoardTasks(userId, board.id, picked)
                        if (boardTasks.isNotEmpty()) {
                            upsertBoardTasksRemote(token, boardTasks)
                        }
                    }
                    val taskById = tasks.associateBy { it.id }
                    val items = boardTasks.mapNotNull { bt ->
                        val t = taskById[bt.taskId] ?: return@mapNotNull null
                        toFurnitureUi(bt, t)
                    }
                    LoadedBoardSnapshot(
                        board = board,
                        furniture = items,
                        allTasks = tasks,
                        progress = progress,
                        levelConfig = resolvedConfig,
                        usingLocalFallback = false,
                    )
                }
                if (remote.isSuccess) return@withContext remote.getOrThrow()
                return@withContext loadOrCreateLocal(
                    safeConfig,
                    message = "Supabase indisponível ou SQL pendente — operando localmente.",
                )
            }
            loadOrCreateLocal(
                safeConfig,
                message = "Modo local ativo. Aplique o SQL no Supabase e entre em Settings para sincronizar.",
            )
        }

    suspend fun createTask(
        title: String,
        notes: String = "",
        priority: LousaTaskPriority = LousaTaskPriority.MEDIUM,
        colorHex: String = LousaPalette.colorAt(Random.nextInt(5)),
    ): TaskRecord = withContext(Dispatchers.IO) {
        val auth = authSession()
        val nowIso = utcIsoNow()
        val record = TaskRecord(
            id = UUID.randomUUID().toString(),
            userId = auth?.second.orEmpty(),
            title = title.trim(),
            notes = notes.trim(),
            priority = priority.name,
            colorHex = colorHex,
            isCompleted = false,
            createdAt = nowIso,
            updatedAt = nowIso,
        )
        if (auth != null) {
            runCatching { upsertTaskRemote(auth.first, record) }
        }
        localTasks.add(0, record)
        record
    }

    suspend fun persistLevelConfig(
        boardId: String?,
        config: LousaLevelConfig,
    ) = withContext(Dispatchers.IO) {
        val safe = sanitizeConfig(config)
        localProgress = localProgress.copy(
            preferredSphereCount = safe.furnitureCount,
            preferredCoherenceStrictness = safe.strictness.name,
            preferredMinArea = safe.minAreaToOrganizeRatio,
        )
        localBoard = localBoard?.takeIf { it.id == boardId }?.copy(
            sphereCount = safe.furnitureCount,
            furnitureCount = safe.furnitureCount,
            coherenceStrictness = safe.strictness.name,
            minAreaToOrganize = safe.minAreaToOrganizeRatio,
        )
        val auth = authSession() ?: return@withContext
        runCatching {
            upsertProgressRemote(auth.first, localProgress.copy(userId = auth.second))
            if (!boardId.isNullOrBlank()) {
                patchBoardRemote(
                    token = auth.first,
                    userId = auth.second,
                    boardId = boardId,
                    payloadJson = buildJsonObject {
                        put("furniture_count", safe.furnitureCount)
                        put("sphere_count", safe.furnitureCount)
                        put("coherence_strictness", safe.strictness.name)
                        put("min_area_to_organize", safe.minAreaToOrganizeRatio)
                    }.toString(),
                )
            }
        }
    }

    suspend fun persistFurnitureState(
        item: BoardFurnitureUiState,
    ): UserProgressRecord = withContext(Dispatchers.IO) {
        val nowIso = utcIsoNow()
        val auth = authSession()
        val tIdx = localTasks.indexOfFirst { it.id == item.taskId }
        val wasCompleted = tIdx >= 0 && localTasks[tIdx].isCompleted
        if (tIdx >= 0) {
            localTasks[tIdx] = localTasks[tIdx].copy(
                isCompleted = item.isCompleted,
                completedAt = if (item.isCompleted) nowIso else null,
                updatedAt = nowIso,
            )
        }
        val btIdx = localBoardTasks.indexOfFirst { it.id == item.boardTaskId }
        if (btIdx >= 0) {
            localBoardTasks[btIdx] = localBoardTasks[btIdx].copy(
                posX = item.posX.coerceIn(0.08f, 0.92f),
                posY = item.posY.coerceIn(0.10f, 0.90f),
                revealRatio = item.revealRatio.coerceIn(0f, 1f),
                isRevealed = item.isRevealed,
                isCoherent = item.isCoherent,
                coherenceHint = item.coherenceHint,
                isCompleted = item.isCompleted,
            )
        }
        if (item.isCompleted && !wasCompleted) {
            localProgress = localProgress.copy(
                tasksCompleted = localProgress.tasksCompleted + 1,
                totalXp = localProgress.totalXp + 20,
                lastCompletedDate = utcDateKey(),
            )
        }
        if (auth != null) {
            runCatching {
                patchTaskCompletedRemote(auth.first, auth.second, item.taskId, item.isCompleted, nowIso)
                patchBoardTaskRemote(
                    token = auth.first,
                    userId = auth.second,
                    boardTaskId = item.boardTaskId,
                    payloadJson = buildJsonObject {
                        put("pos_x", item.posX.coerceIn(0.08f, 0.92f))
                        put("pos_y", item.posY.coerceIn(0.10f, 0.90f))
                        put("reveal_ratio", item.revealRatio.coerceIn(0f, 1f))
                        put("is_revealed", item.isRevealed)
                        put("is_coherent", item.isCoherent)
                        put("coherence_hint", item.coherenceHint)
                        put("is_completed", item.isCompleted)
                    }.toString(),
                )
                if (item.isCompleted && !wasCompleted) {
                    upsertProgressRemote(auth.first, localProgress.copy(userId = auth.second))
                }
            }
        }
        localProgress
    }

    suspend fun persistBoardRevealState(
        boardId: String,
        maskClearedRatio: Float,
        items: List<BoardFurnitureUiState>,
    ) = withContext(Dispatchers.IO) {
        val safeMask = maskClearedRatio.coerceIn(0f, 1f)
        localBoard = localBoard?.takeIf { it.id == boardId }?.copy(
            maskClearedRatio = safeMask,
        )
        items.forEach { item ->
            val idx = localBoardTasks.indexOfFirst { it.id == item.boardTaskId }
            if (idx >= 0) {
                localBoardTasks[idx] = localBoardTasks[idx].copy(
                    revealRatio = item.revealRatio,
                    isRevealed = item.isRevealed,
                    isCoherent = item.isCoherent,
                    coherenceHint = item.coherenceHint,
                    isCompleted = item.isCompleted,
                )
            }
        }
        val auth = authSession() ?: return@withContext
        runCatching {
            patchBoardRemote(
                token = auth.first,
                userId = auth.second,
                boardId = boardId,
                payloadJson = buildJsonObject {
                    put("mask_cleared_ratio", safeMask)
                }.toString(),
            )
            items.filter { it.revealRatio > 0f }.forEach { item ->
                patchBoardTaskRemote(
                    token = auth.first,
                    userId = auth.second,
                    boardTaskId = item.boardTaskId,
                    payloadJson = buildJsonObject {
                        put("reveal_ratio", item.revealRatio.coerceIn(0f, 1f))
                        put("is_revealed", item.isRevealed)
                        put("is_coherent", item.isCoherent)
                        put("coherence_hint", item.coherenceHint)
                        put("is_completed", item.isCompleted)
                    }.toString(),
                )
            }
        }
    }

    suspend fun regenerateBoardWithTasks(
        currentBoardId: String?,
        config: LousaLevelConfig,
        currentTasks: List<TaskRecord>,
        awardCompletionXp: Boolean,
    ): LoadedBoardSnapshot = withContext(Dispatchers.IO) {
        val safe = sanitizeConfig(config)
        val nowIso = utcIsoNow()
        val auth = authSession()
        val pendingTasks = currentTasks.filter { !it.isCompleted }.shuffled()
        val nextBatch = pendingTasks.take(safe.furnitureCount)

        if (auth != null) {
            val remote = runCatching {
                val (token, userId) = auth
                if (!currentBoardId.isNullOrBlank()) {
                    patchBoardRemote(
                        token = token,
                        userId = userId,
                        boardId = currentBoardId,
                        payloadJson = buildJsonObject {
                            put("status", LousaBoardStatus.COMPLETED.dbValue)
                            put("mask_cleared_ratio", 1f)
                            put("completed_at", nowIso)
                        }.toString(),
                    )
                }
                val existingProgress = fetchProgressRemote(token, userId)
                    ?: UserProgressRecord(userId = userId)
                val nextProgress = existingProgress.copy(
                    boardsCompleted = existingProgress.boardsCompleted + if (awardCompletionXp) 1 else 0,
                    totalXp = existingProgress.totalXp + if (awardCompletionXp) 50 else 0,
                    preferredSphereCount = safe.furnitureCount,
                    preferredCoherenceStrictness = safe.strictness.name,
                    preferredMinArea = safe.minAreaToOrganizeRatio,
                    lastCompletedDate = if (awardCompletionXp) utcDateKey() else existingProgress.lastCompletedDate,
                )
                upsertProgressRemote(token, nextProgress)

                val newBoard = createBoardRemote(token, userId, nextBatch.size, safe)
                val newBoardTasks = buildFurnitureBoardTasks(userId, newBoard.id, nextBatch)
                if (newBoardTasks.isNotEmpty()) {
                    upsertBoardTasksRemote(token, newBoardTasks)
                }
                val taskById = currentTasks.associateBy { it.id }
                val items = newBoardTasks.mapNotNull { bt ->
                    taskById[bt.taskId]?.let { toFurnitureUi(bt, it) }
                }
                LoadedBoardSnapshot(
                    board = newBoard,
                    furniture = items,
                    allTasks = currentTasks,
                    progress = nextProgress,
                    levelConfig = safe,
                    usingLocalFallback = false,
                )
            }
            if (remote.isSuccess) return@withContext remote.getOrThrow()
        }

        // Local fallback
        localProgress = localProgress.copy(
            boardsCompleted = localProgress.boardsCompleted + if (awardCompletionXp) 1 else 0,
            totalXp = localProgress.totalXp + if (awardCompletionXp) 50 else 0,
            preferredSphereCount = safe.furnitureCount,
            preferredCoherenceStrictness = safe.strictness.name,
            preferredMinArea = safe.minAreaToOrganizeRatio,
            lastCompletedDate = if (awardCompletionXp) utcDateKey() else localProgress.lastCompletedDate,
        )
        val newBoard = BoardRecord(
            id = UUID.randomUUID().toString(),
            title = "Lousa #${localProgress.boardsCompleted + 1}",
            sphereCount = nextBatch.size,
            furnitureCount = nextBatch.size,
            coherenceStrictness = safe.strictness.name,
            minAreaToOrganize = safe.minAreaToOrganizeRatio,
            status = LousaBoardStatus.ACTIVE.dbValue,
            maskClearedRatio = 0f,
            isRevealLocked = false,
            createdAt = nowIso,
            updatedAt = nowIso,
        )
        val newBoardTasks = buildFurnitureBoardTasks("", newBoard.id, nextBatch)
        localBoard = newBoard
        localBoardTasks.clear()
        localBoardTasks.addAll(newBoardTasks)
        val taskById = localTasks.associateBy { it.id }
        LoadedBoardSnapshot(
            board = newBoard,
            furniture = newBoardTasks.mapNotNull { bt -> taskById[bt.taskId]?.let { toFurnitureUi(bt, it) } },
            allTasks = localTasks.toList(),
            progress = localProgress,
            levelConfig = safe,
            usingLocalFallback = true,
        )
    }

    private fun loadOrCreateLocal(config: LousaLevelConfig, message: String?): LoadedBoardSnapshot {
        val safe = sanitizeConfig(config)
        if (localBoard == null) {
            val pending = localTasks.filter { !it.isCompleted }.shuffled()
            val batch = pending.take(safe.furnitureCount)
            val board = BoardRecord(
                id = UUID.randomUUID().toString(),
                title = "Lousa Chispa",
                sphereCount = batch.size,
                furnitureCount = batch.size,
                coherenceStrictness = safe.strictness.name,
                minAreaToOrganize = safe.minAreaToOrganizeRatio,
                status = LousaBoardStatus.ACTIVE.dbValue,
                maskClearedRatio = 0f,
                createdAt = utcIsoNow(),
                updatedAt = utcIsoNow(),
            )
            localBoard = board
            localBoardTasks.clear()
            localBoardTasks.addAll(buildFurnitureBoardTasks("", board.id, batch))
        }
        val taskById = localTasks.associateBy { it.id }
        val items = localBoardTasks.mapNotNull { bt ->
            taskById[bt.taskId]?.let { toFurnitureUi(bt, it) }
        }
        return LoadedBoardSnapshot(
            board = localBoard,
            furniture = items,
            allTasks = localTasks.toList(),
            progress = localProgress,
            levelConfig = localBoard?.let {
                LousaLevelConfig(
                    furnitureCount = safe.furnitureCount,
                    strictness = CoherenceStrictness.fromRaw(it.coherenceStrictness),
                    minAreaToOrganizeRatio = it.minAreaToOrganize.coerceIn(0.15f, 0.80f),
                )
            } ?: safe,
            usingLocalFallback = true,
            message = message,
        )
    }

    private fun buildFurnitureBoardTasks(
        userId: String,
        boardId: String,
        tasks: List<TaskRecord>,
    ): List<BoardTaskRecord> {
        val types = LousaCoherenceEngine.assignFurnitureTypes(tasks.size)
        val positions = LousaCoherenceEngine.scatterInitialPositions(tasks.size)
        return tasks.mapIndexed { idx, task ->
            val type = types.getOrElse(idx) { FurnitureType.TABLE }
            val (px, py) = positions.getOrElse(idx) { 0.5f to 0.5f }
            BoardTaskRecord(
                id = UUID.randomUUID().toString(),
                userId = userId,
                boardId = boardId,
                taskId = task.id,
                sphereColorHex = type.colorHex,
                furnitureType = type.name,
                posX = px,
                posY = py,
                revealRatio = 0f,
                isRevealed = false,
                isCoherent = false,
                coherenceHint = "Limpe a malha para revelar",
                isCompleted = false,
            )
        }
    }

    private fun toFurnitureUi(bt: BoardTaskRecord, task: TaskRecord): BoardFurnitureUiState {
        val type = FurnitureType.fromRaw(bt.furnitureType)
        return BoardFurnitureUiState(
            boardTaskId = bt.id,
            boardId = bt.boardId,
            taskId = task.id,
            title = task.title,
            notes = task.notes,
            priority = LousaTaskPriority.fromRaw(task.priority),
            furnitureType = type,
            colorHex = type.colorHex,
            posX = bt.posX,
            posY = bt.posY,
            revealRatio = bt.revealRatio,
            isRevealed = bt.isRevealed,
            isCoherent = bt.isCoherent,
            coherenceHint = bt.coherenceHint.ifBlank { type.ruleSummary },
            isCompleted = bt.isCoherent && bt.isRevealed,
        )
    }

    private fun sanitizeConfig(config: LousaLevelConfig): LousaLevelConfig =
        config.copy(
            furnitureCount = config.furnitureCount.coerceIn(0, 10),
            minAreaToOrganizeRatio = config.minAreaToOrganizeRatio.coerceIn(0.15f, 0.80f),
        )

    // -------------------------------------------------------------------------
    // Supabase PostgREST calls (tasks, boards, board_tasks, user_progress)
    // -------------------------------------------------------------------------
    private fun fetchTasksRemote(token: String, userId: String): List<TaskRecord> {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/tasks?user_id=eq.${encode(userId)}&order=updated_at.desc")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .get()
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} ao ler tasks")
            json.decodeFromString(raw)
        }
    }

    private fun fetchActiveBoardRemote(token: String, userId: String): BoardRecord? {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/boards?user_id=eq.${encode(userId)}&status=eq.active&order=updated_at.desc&limit=1")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .get()
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} ao ler boards")
            json.decodeFromString<List<BoardRecord>>(raw).firstOrNull()
        }
    }

    private fun fetchBoardTasksRemote(token: String, userId: String, boardId: String): List<BoardTaskRecord> {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/board_tasks?user_id=eq.${encode(userId)}&board_id=eq.${encode(boardId)}")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .get()
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} ao ler board_tasks")
            json.decodeFromString(raw)
        }
    }

    private fun fetchProgressRemote(token: String, userId: String): UserProgressRecord? {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/user_progress?user_id=eq.${encode(userId)}&limit=1")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .get()
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} ao ler user_progress")
            json.decodeFromString<List<UserProgressRecord>>(raw).firstOrNull()
        }
    }

    private fun createBoardRemote(
        token: String,
        userId: String,
        count: Int,
        config: LousaLevelConfig,
    ): BoardRecord {
        val board = BoardRecord(
            id = UUID.randomUUID().toString(),
            userId = userId,
            title = "Lousa Chispa",
            sphereCount = count.coerceIn(0, 10),
            furnitureCount = count.coerceIn(0, 10),
            coherenceStrictness = config.strictness.name,
            minAreaToOrganize = config.minAreaToOrganizeRatio,
            status = LousaBoardStatus.ACTIVE.dbValue,
            maskClearedRatio = 0f,
            isRevealLocked = false,
            createdAt = utcIsoNow(),
            updatedAt = utcIsoNow(),
        )
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/boards")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=representation")
            .post(json.encodeToString(board).toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} ao criar board")
        }
        return board
    }

    private fun upsertTaskRemote(token: String, task: TaskRecord) {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/tasks?on_conflict=id")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(json.encodeToString(task).toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} ao salvar task")
        }
    }

    private fun upsertBoardTasksRemote(token: String, items: List<BoardTaskRecord>) {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/board_tasks?on_conflict=board_id,task_id")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(json.encodeToString(items).toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} ao salvar board_tasks")
        }
    }

    private fun upsertProgressRemote(token: String, progress: UserProgressRecord) {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/user_progress?on_conflict=user_id")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(json.encodeToString(progress).toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} ao salvar user_progress")
        }
    }

    private fun patchTaskCompletedRemote(
        token: String,
        userId: String,
        taskId: String,
        completed: Boolean,
        nowIso: String,
    ) {
        val payload = buildJsonObject {
            put("is_completed", completed)
            if (completed) put("completed_at", nowIso)
        }.toString()
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/tasks?user_id=eq.${encode(userId)}&id=eq.${encode(taskId)}")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .patch(payload.toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().close()
    }

    private fun patchBoardTaskRemote(
        token: String,
        userId: String,
        boardTaskId: String,
        payloadJson: String,
    ) {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/board_tasks?user_id=eq.${encode(userId)}&id=eq.${encode(boardTaskId)}")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .patch(payloadJson.toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().close()
    }

    private fun patchBoardRemote(
        token: String,
        userId: String,
        boardId: String,
        payloadJson: String,
    ) {
        val req = Request.Builder()
            .url("${baseUrl()}/rest/v1/boards?user_id=eq.${encode(userId)}&id=eq.${encode(boardId)}")
            .addHeader("apikey", anonKey())
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .patch(payloadJson.toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().close()
    }

    private fun encode(v: String): String = URLEncoder.encode(v, Charsets.UTF_8.name())

    private fun utcIsoNow(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }

    private fun utcDateKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date())
    }
}
