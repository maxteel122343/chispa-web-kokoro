package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.GameSessionEntity
import com.example.data.local.GrammarTopicEntity
import com.example.data.local.PhrasebookEntryEntity
import com.example.data.local.ReaderDocumentHistoryEntity
import com.example.data.local.SituationHistoryEntity
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.GlobalTutorPersonality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class SupabaseSessionResult(
    val accessToken: String,
    val userId: String,
    val email: String?,
)

class SupabaseRestClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun supabaseUrl(): String =
        BuildConfig.SUPABASE_URL.trim().ifEmpty { BuildConfig.VITE_SUPABASE_URL.trim() }.trimEnd('/')

    private fun supabaseAnonKey(): String =
        BuildConfig.SUPABASE_ANON_KEY.trim().ifEmpty { BuildConfig.VITE_SUPABASE_ANON_KEY.trim() }

    fun isConfigured(): Boolean {
        val url = supabaseUrl()
        val key = supabaseAnonKey()
        return url.startsWith("https://") &&
            !url.uppercase().contains("DEFAULT_VALUE") &&
            key.isNotEmpty() &&
            !key.uppercase().contains("DEFAULT_VALUE")
    }

    suspend fun signIn(email: String, password: String): Result<SupabaseSessionResult> =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) {
                return@withContext Result.failure(IllegalStateException("Supabase não configurado neste ambiente."))
            }
            val payload = buildJsonObject {
                put("email", email.trim())
                put("password", password)
            }
            val req = Request.Builder()
                .url("${supabaseUrl()}/auth/v1/token?grant_type=password")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            parseAuthResponse(req)
        }

    suspend fun signUp(email: String, password: String): Result<SupabaseSessionResult?> =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) {
                return@withContext Result.failure(IllegalStateException("Supabase não configurado neste ambiente."))
            }
            val payload = buildJsonObject {
                put("email", email.trim())
                put("password", password)
            }
            val req = Request.Builder()
                .url("${supabaseUrl()}/auth/v1/signup")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = extractError(raw, "Falha ao criar conta (HTTP ${resp.code})")
                        throw IllegalStateException(msg)
                    }
                    val root = json.parseToJsonElement(raw).jsonObject
                    val accessToken = root["access_token"]?.jsonPrimitive?.contentOrNull
                    val user = root["user"]?.jsonObject
                    val userId = user?.get("id")?.jsonPrimitive?.contentOrNull
                    val userEmail = user?.get("email")?.jsonPrimitive?.contentOrNull
                    if (!accessToken.isNullOrBlank() && !userId.isNullOrBlank()) {
                        SupabaseSessionResult(accessToken, userId, userEmail)
                    } else {
                        null
                    }
                }
            }
        }

    suspend fun signOut(accessToken: String) = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext
        val req = Request.Builder()
            .url("${supabaseUrl()}/auth/v1/logout")
            .addHeader("apikey", supabaseAnonKey())
            .addHeader("Authorization", "Bearer $accessToken")
            .post("{}".toRequestBody(jsonMediaType))
            .build()
        runCatching { httpClient.newCall(req).execute().close() }
    }

    suspend fun syncTables(
        accessToken: String,
        userId: String,
        languages: List<UserLanguageEntity>,
        memories: List<TutorMemoryEntity>,
        gameSessions: List<GameSessionEntity>,
        grammarTopics: List<GrammarTopicEntity>,
        phrasebookEntries: List<PhrasebookEntryEntity>,
        situationHistory: List<SituationHistoryEntity>,
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado"))
        }
        runCatching {
            var pushed = 0
            if (languages.isNotEmpty()) {
                val arr = buildJsonArray {
                    languages.forEach { l ->
                        add(
                            buildJsonObject {
                                put("user_id", userId)
                                put("code", l.code)
                                put("cefr_level", l.cefrLevel)
                                put("plan_weeks", l.planWeeks)
                                put("days_per_week", l.daysPerWeek)
                                put("current_day", l.currentDay)
                                put("xp_total", l.xpTotal)
                                put("streak_days", l.streakDays)
                                if (l.lastActiveDate != null) put("last_active_date", l.lastActiveDate)
                                put("is_active", l.isActive)
                            },
                        )
                    }
                }
                if (postTable(accessToken, "language_progress?on_conflict=user_id,code", arr.toString(), true)) {
                    pushed += languages.size
                }
            }
            if (memories.isNotEmpty()) {
                val arr = buildJsonArray {
                    memories.forEach { m ->
                        add(
                            buildJsonObject {
                                put("user_id", userId)
                                put("content", m.content)
                                put("category", m.category)
                                put("study_language_code", m.studyLanguageCode)
                            },
                        )
                    }
                }
                if (postTable(accessToken, "tutor_memories", arr.toString(), false)) pushed += memories.size
            }
            if (grammarTopics.isNotEmpty()) {
                val arr = buildJsonArray {
                    grammarTopics.forEach { t ->
                        add(
                            buildJsonObject {
                                put("user_id", userId)
                                put("study_language_code", t.studyLanguageCode)
                                put("slug", t.slug)
                                put("title", t.title)
                                put("category", t.category)
                                put("cefr_level", t.cefrLevel)
                                put("summary", t.summary)
                                put("attempts_count", t.attemptsCount)
                                put("correct_count", t.correctCount)
                                put("completed_sessions", t.completedSessions)
                            },
                        )
                    }
                }
                if (postTable(accessToken, "grammar_topics?on_conflict=user_id,study_language_code,slug", arr.toString(), true)) {
                    pushed += grammarTopics.size
                }
            }
            if (gameSessions.isNotEmpty()) {
                val subset = gameSessions.take(20)
                val arr = buildJsonArray {
                    subset.forEach { g ->
                        add(
                            buildJsonObject {
                                put("user_id", userId)
                                put("study_language_code", g.studyLanguageCode)
                                put("game_type", g.gameType)
                                put("mode", g.mode)
                                put("cefr_level", g.cefrLevel)
                                put("score", g.score)
                                put("max_score", g.maxScore)
                                put("xp_awarded", g.xpAwarded)
                                put("utc_date", g.utcDate)
                                put("details_json", g.detailsJson)
                            },
                        )
                    }
                }
                if (postTable(accessToken, "game_sessions", arr.toString(), false)) pushed += subset.size
            }
            if (phrasebookEntries.isNotEmpty()) {
                val subset = phrasebookEntries.take(30)
                val arr = buildJsonArray {
                    subset.forEach { p ->
                        add(
                            buildJsonObject {
                                put("user_id", userId)
                                put("study_language_code", p.studyLanguageCode)
                                put("phrase", p.phrase)
                                put("translation", p.translation)
                                put("category", p.category)
                                put("note", p.note)
                                put("cefr_level", p.cefrLevel)
                            },
                        )
                    }
                }
                if (postTable(accessToken, "phrasebook_entries", arr.toString(), false)) pushed += subset.size
            }
            if (situationHistory.isNotEmpty()) {
                val subset = situationHistory.take(20)
                val arr = buildJsonArray {
                    subset.forEach { s ->
                        add(
                            buildJsonObject {
                                put("user_id", userId)
                                put("study_language_code", s.studyLanguageCode)
                                put("situation_id", s.situationId)
                                put("situation_title", s.situationTitle)
                                put("category", s.category)
                                put("turns_count", s.turnsCount)
                            },
                        )
                    }
                }
                if (postTable(accessToken, "situation_history", arr.toString(), false)) pushed += subset.size
            }

            val pullReq = Request.Builder()
                .url("${supabaseUrl()}/rest/v1/language_progress?select=code&user_id=eq.$userId")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val pulled = httpClient.newCall(pullReq).execute().use { resp ->
                if (!resp.isSuccessful) 0
                else runCatching {
                    json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray.size
                }.getOrDefault(0)
            }
            pushed to pulled
        }
    }

    suspend fun pullTutorPersonality(
        accessToken: String,
        userId: String,
    ): Result<GlobalTutorPersonality?> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado"))
        }
        runCatching {
            val encodedUser = URLEncoder.encode(userId, Charsets.UTF_8.name())
            val req = Request.Builder()
                .url("${supabaseUrl()}/rest/v1/tutor_personality_settings?select=config_json,schema_version,updated_at_ms&user_id=eq.$encodedUser&limit=1")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException(extractError(raw, "Erro HTTP ${resp.code} ao ler tutor_personality_settings"))
                }
                val rows = json.parseToJsonElement(raw).jsonArray
                val row = rows.firstOrNull()?.jsonObject ?: return@use null
                val configElem = row["config_json"] ?: return@use null
                val parsed = when (configElem) {
                    is JsonObject -> json.decodeFromString<GlobalTutorPersonality>(configElem.toString())
                    else -> json.decodeFromString<GlobalTutorPersonality>(configElem.jsonPrimitive.content)
                }
                val remoteUpdatedAt = row["updated_at_ms"]?.jsonPrimitive?.longOrNull ?: parsed.updatedAt
                val remoteVersion = row["schema_version"]?.jsonPrimitive?.intOrNull ?: parsed.schemaVersion
                parsed.copy(updatedAt = remoteUpdatedAt, schemaVersion = remoteVersion)
            }
        }
    }

    suspend fun pushTutorPersonality(
        accessToken: String,
        userId: String,
        personality: GlobalTutorPersonality,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado"))
        }
        runCatching {
            val configObj = json.parseToJsonElement(json.encodeToString(personality)).jsonObject
            val payload = buildJsonObject {
                put("user_id", userId)
                put("config_json", configObj)
                put("schema_version", personality.schemaVersion)
                put("updated_at_ms", personality.updatedAt)
            }
            val req = Request.Builder()
                .url("${supabaseUrl()}/rest/v1/tutor_personality_settings?on_conflict=user_id")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    throw IllegalStateException(extractError(raw, "Erro HTTP ${resp.code} ao salvar tutor_personality_settings"))
                }
                true
            }
        }
    }

    suspend fun upsertReaderDocument(
        accessToken: String,
        userId: String,
        doc: ReaderDocumentHistoryEntity,
    ): Result<Unit> = upsertAllReaderDocuments(accessToken, userId, listOf(doc)).map { Unit }

    suspend fun upsertAllReaderDocuments(
        accessToken: String,
        userId: String,
        docs: List<ReaderDocumentHistoryEntity>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        }
        if (docs.isEmpty()) return@withContext Result.success(0)
        runCatching {
            val payload = buildJsonArray {
                docs.forEach { doc ->
                    add(
                        buildJsonObject {
                            put("user_id", userId)
                            put("document_key", doc.documentKey)
                            put("file_name", doc.fileName)
                            put("file_size_bytes", doc.fileSizeBytes.coerceAtLeast(0L))
                            put("pdf_page_count", doc.pdfPageCount.coerceAtLeast(0))
                            put("total_source_chars", doc.totalSourceChars.coerceAtLeast(0))
                            put("chars_per_part_limit", doc.charsPerPartLimit.coerceAtLeast(100))
                            put("target_language_code", doc.targetLanguageCode.ifBlank { "en-GB" })
                            put("parts_json", doc.partsJson)
                            put("translated_part_count", doc.translatedPartCount.coerceAtLeast(0))
                            put("total_part_count", doc.totalPartCount.coerceAtLeast(0))
                            put("active_line_index", doc.activeLineIndex.coerceAtLeast(0))
                            put("current_page_index", doc.currentPageIndex.coerceAtLeast(0))
                            put("created_at_epoch_ms", doc.createdAtMs)
                            put("updated_at_epoch_ms", doc.updatedAtMs)
                        },
                    )
                }
            }
            val req = Request.Builder()
                .url("${supabaseUrl()}/rest/v1/reader_documents?on_conflict=user_id,document_key")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    throw IllegalStateException(formatReaderTableError(resp.code, raw, "salvar backup dos PDFs"))
                }
                docs.size
            }
        }
    }

    suspend fun fetchReaderDocuments(
        accessToken: String,
        userId: String,
    ): Result<List<ReaderDocumentHistoryEntity>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        }
        runCatching {
            val encodedUser = URLEncoder.encode(userId, Charsets.UTF_8.name())
            val req = Request.Builder()
                .url(
                    "${supabaseUrl()}/rest/v1/reader_documents" +
                        "?select=document_key,file_name,file_size_bytes,pdf_page_count,total_source_chars," +
                        "chars_per_part_limit,target_language_code,parts_json,translated_part_count," +
                        "total_part_count,active_line_index,current_page_index,created_at_epoch_ms,updated_at_epoch_ms" +
                        "&user_id=eq.$encodedUser&order=updated_at_epoch_ms.desc",
                )
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException(formatReaderTableError(resp.code, raw, "restaurar backup dos PDFs"))
                }
                val rows = json.parseToJsonElement(raw).jsonArray
                rows.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val key = obj["document_key"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val fileName = obj["file_name"]?.jsonPrimitive?.contentOrNull ?: "PDF"
                    val now = System.currentTimeMillis()
                    val updatedAt = obj["updated_at_epoch_ms"]?.jsonPrimitive?.longOrNull ?: now
                    ReaderDocumentHistoryEntity(
                        documentKey = key,
                        fileName = fileName,
                        fileSizeBytes = obj["file_size_bytes"]?.jsonPrimitive?.longOrNull ?: 0L,
                        pdfPageCount = obj["pdf_page_count"]?.jsonPrimitive?.intOrNull ?: 0,
                        totalSourceChars = obj["total_source_chars"]?.jsonPrimitive?.intOrNull ?: 0,
                        charsPerPartLimit = obj["chars_per_part_limit"]?.jsonPrimitive?.intOrNull ?: 2500,
                        targetLanguageCode = obj["target_language_code"]?.jsonPrimitive?.contentOrNull ?: "en-GB",
                        partsJson = obj["parts_json"]?.jsonPrimitive?.contentOrNull ?: "[]",
                        translatedPartCount = obj["translated_part_count"]?.jsonPrimitive?.intOrNull ?: 0,
                        totalPartCount = obj["total_part_count"]?.jsonPrimitive?.intOrNull ?: 0,
                        activeLineIndex = obj["active_line_index"]?.jsonPrimitive?.intOrNull ?: 0,
                        currentPageIndex = obj["current_page_index"]?.jsonPrimitive?.intOrNull ?: 0,
                        isBackedUp = true,
                        lastBackedUpAtMs = updatedAt,
                        createdAtMs = obj["created_at_epoch_ms"]?.jsonPrimitive?.longOrNull ?: updatedAt,
                        updatedAtMs = updatedAt,
                    )
                }
            }
        }
    }

    suspend fun deleteReaderDocument(
        accessToken: String,
        userId: String,
        documentKey: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        }
        runCatching {
            val encodedUser = URLEncoder.encode(userId, Charsets.UTF_8.name())
            val encodedKey = URLEncoder.encode(documentKey, Charsets.UTF_8.name())
            val req = Request.Builder()
                .url("${supabaseUrl()}/rest/v1/reader_documents?user_id=eq.$encodedUser&document_key=eq.$encodedKey")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    throw IllegalStateException(formatReaderTableError(resp.code, raw, "remover PDF do banco"))
                }
                Unit
            }
        }
    }

    private fun formatReaderTableError(code: Int, raw: String, action: String): String {
        val missingTable = code == 404 ||
            raw.contains("PGRST205", ignoreCase = true) ||
            raw.contains("does not exist", ignoreCase = true)
        return if (missingTable) {
            "Tabela reader_documents não encontrada no Supabase. Execute o SQL de supabase/schema.sql no editor SQL."
        } else {
            extractError(raw, "Erro HTTP $code ao $action.")
        }
    }

    // =========================================================================
    // Tasks & Lousa (Supabase sync — awaits user SQL table creation)
    // =========================================================================

    suspend fun upsertUserTasks(
        accessToken: String,
        userId: String,
        tasks: List<com.example.data.local.TaskItemEntity>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        }
        val active = tasks.filter { !it.isDeleted }
        if (active.isEmpty()) return@withContext Result.success(0)
        runCatching {
            val payload = buildJsonArray {
                active.forEach { task ->
                    add(
                        buildJsonObject {
                            put("id", task.id)
                            put("user_id", userId)
                            put("title", task.title)
                            put("notes", task.notes)
                            put("is_completed", task.isCompleted)
                            put("priority", task.priority)
                            if (task.dueDateIso != null) put("due_date_iso", task.dueDateIso)
                            put("sort_order", task.sortOrder)
                            put("created_at_epoch_ms", task.createdAtMs)
                            put("updated_at_epoch_ms", task.updatedAtMs)
                        },
                    )
                }
            }
            val req = Request.Builder()
                .url("${supabaseUrl()}/rest/v1/user_tasks?on_conflict=id")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    throw IllegalStateException(formatTaskTableError(resp.code, raw, "user_tasks", "salvar tarefas"))
                }
                active.size
            }
        }
    }

    suspend fun fetchUserTasks(
        accessToken: String,
        userId: String,
    ): Result<List<com.example.data.local.TaskItemEntity>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        }
        runCatching {
            val encodedUser = URLEncoder.encode(userId, Charsets.UTF_8.name())
            val req = Request.Builder()
                .url(
                    "${supabaseUrl()}/rest/v1/user_tasks" +
                        "?select=id,title,notes,is_completed,priority,due_date_iso,sort_order,created_at_epoch_ms,updated_at_epoch_ms" +
                        "&user_id=eq.$encodedUser&order=updated_at_epoch_ms.desc",
                )
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException(formatTaskTableError(resp.code, raw, "user_tasks", "buscar tarefas"))
                }
                val rows = json.parseToJsonElement(raw).jsonArray
                rows.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val now = System.currentTimeMillis()
                    val isDone = obj["is_completed"]?.jsonPrimitive?.contentOrNull?.equals("true", ignoreCase = true) == true
                    com.example.data.local.TaskItemEntity(
                        id = id,
                        title = title,
                        notes = obj["notes"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        isCompleted = isDone,
                        priority = obj["priority"]?.jsonPrimitive?.contentOrNull ?: "MEDIUM",
                        dueDateIso = obj["due_date_iso"]?.jsonPrimitive?.contentOrNull,
                        sortOrder = obj["sort_order"]?.jsonPrimitive?.intOrNull ?: 0,
                        pendingSync = false,
                        isDeleted = false,
                        createdAtMs = obj["created_at_epoch_ms"]?.jsonPrimitive?.longOrNull ?: now,
                        updatedAtMs = obj["updated_at_epoch_ms"]?.jsonPrimitive?.longOrNull ?: now,
                    )
                }
            }
        }
    }

    suspend fun deleteUserTaskRemote(
        accessToken: String,
        userId: String,
        taskId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        }
        runCatching {
            val encodedUser = URLEncoder.encode(userId, Charsets.UTF_8.name())
            val encodedId = URLEncoder.encode(taskId, Charsets.UTF_8.name())
            val req = Request.Builder()
                .url("${supabaseUrl()}/rest/v1/user_tasks?user_id=eq.$encodedUser&id=eq.$encodedId")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    throw IllegalStateException(formatTaskTableError(resp.code, raw, "user_tasks", "excluir tarefa"))
                }
                Unit
            }
        }
    }

    suspend fun upsertTaskBoard(
        accessToken: String,
        userId: String,
        board: com.example.data.local.BoardStateEntity,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        }
        runCatching {
            val payload = buildJsonObject {
                put("user_id", userId)
                put("board_key", board.boardKey)
                put("title", board.title)
                put("payload_json", board.payloadJson)
                put("updated_at_epoch_ms", board.updatedAtMs)
            }
            val req = Request.Builder()
                .url("${supabaseUrl()}/rest/v1/task_boards?on_conflict=user_id,board_key")
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    throw IllegalStateException(formatTaskTableError(resp.code, raw, "task_boards", "salvar lousa"))
                }
                Unit
            }
        }
    }

    suspend fun fetchTaskBoard(
        accessToken: String,
        userId: String,
        boardKey: String = "default",
    ): Result<com.example.data.local.BoardStateEntity?> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        }
        runCatching {
            val encodedUser = URLEncoder.encode(userId, Charsets.UTF_8.name())
            val encodedKey = URLEncoder.encode(boardKey, Charsets.UTF_8.name())
            val req = Request.Builder()
                .url(
                    "${supabaseUrl()}/rest/v1/task_boards" +
                        "?select=board_key,title,payload_json,updated_at_epoch_ms" +
                        "&user_id=eq.$encodedUser&board_key=eq.$encodedKey&limit=1",
                )
                .addHeader("apikey", supabaseAnonKey())
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException(formatTaskTableError(resp.code, raw, "task_boards", "buscar lousa"))
                }
                val row = json.parseToJsonElement(raw).jsonArray.firstOrNull()?.jsonObject
                    ?: return@use null
                com.example.data.local.BoardStateEntity(
                    boardKey = row["board_key"]?.jsonPrimitive?.contentOrNull ?: boardKey,
                    title = row["title"]?.jsonPrimitive?.contentOrNull ?: "Lousa Chispa",
                    payloadJson = row["payload_json"]?.jsonPrimitive?.contentOrNull
                        ?: "{\"strokes\":[],\"notes\":[]}",
                    pendingSync = false,
                    updatedAtMs = row["updated_at_epoch_ms"]?.jsonPrimitive?.longOrNull
                        ?: System.currentTimeMillis(),
                )
            }
        }
    }

    private fun formatTaskTableError(code: Int, raw: String, table: String, action: String): String {
        val missingTable = code == 404 ||
            raw.contains("PGRST205", ignoreCase = true) ||
            raw.contains("does not exist", ignoreCase = true)
        return if (missingTable) {
            "Tabela $table ainda não existe no Supabase. Os dados continuam salvos localmente e serão sincronizados após rodar o SQL."
        } else {
            extractError(raw, "Erro HTTP $code ao $action.")
        }
    }

    private fun postTable(accessToken: String, path: String, body: String, upsert: Boolean): Boolean {
        val builder = Request.Builder()
            .url("${supabaseUrl()}/rest/v1/$path")
            .addHeader("apikey", supabaseAnonKey())
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Content-Type", "application/json")
        if (upsert) {
            builder.addHeader("Prefer", "resolution=merge-duplicates")
        }
        return runCatching {
            httpClient.newCall(builder.post(body.toRequestBody(jsonMediaType)).build()).execute().use {
                it.isSuccessful
            }
        }.getOrDefault(false)
    }

    private fun parseAuthResponse(req: Request): Result<SupabaseSessionResult> = runCatching {
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(extractError(raw, "Falha na autenticação (HTTP ${resp.code})"))
            }
            val root = json.parseToJsonElement(raw).jsonObject
            val token = root["access_token"]?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Resposta de login inválida.")
            val user = root["user"]?.jsonObject
            val userId = user?.get("id")?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Usuário não retornado.")
            val userEmail = user["email"]?.jsonPrimitive?.contentOrNull
            SupabaseSessionResult(token, userId, userEmail)
        }
    }

    private fun extractError(raw: String, fallback: String): String =
        runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            obj["error_description"]?.jsonPrimitive?.contentOrNull
                ?: obj["msg"]?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: fallback
        }.getOrDefault(fallback)
}
