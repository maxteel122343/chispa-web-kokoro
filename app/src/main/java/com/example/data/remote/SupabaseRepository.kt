package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.local.GameSessionEntity
import com.example.data.local.GrammarPracticeSessionEntity
import com.example.data.local.GrammarTopicEntity
import com.example.data.local.PhrasebookEntryEntity
import com.example.data.local.SituationHistoryEntity
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.UserLanguageEntity
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class AuthUser(
    val id: String,
    val email: String?,
)

sealed interface AuthUiState {
    data object NotConfigured : AuthUiState
    data object Loading : AuthUiState
    data object SignedOut : AuthUiState
    data class SignedIn(val user: AuthUser) : AuthUiState
}

/**
 * Full Supabase Auth + Postgrest repository for all Chispa synced entities.
 * All operations are strictly scoped to `user_id = currentUser.id` matching RLS
 * policies in `supabase/schema.sql`. Room stays the primary offline source of truth.
 */
class SupabaseRepository(
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
    private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val isConfigured: Boolean
        get() = isCredentialsConfigured(supabaseUrl, supabaseAnonKey)

    private val _authState = MutableStateFlow<AuthUiState>(
        if (isConfigured) AuthUiState.Loading else AuthUiState.NotConfigured,
    )
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private var cachedClient: SupabaseClient? = null

    init {
        if (isConfigured) {
            observeSession()
        }
    }

    private fun observeSession() {
        val client = getOrCreateClient() ?: return
        scope.launch {
            try {
                client.auth.sessionStatus.collect { status ->
                    _authState.value = when (status) {
                        is SessionStatus.Authenticated -> {
                            val user = status.session.user
                            if (user != null) AuthUiState.SignedIn(AuthUser(user.id, user.email))
                            else AuthUiState.SignedOut
                        }
                        is SessionStatus.NotAuthenticated,
                        is SessionStatus.RefreshFailure -> AuthUiState.SignedOut
                        is SessionStatus.Initializing -> AuthUiState.Loading
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                Log.w(TAG, "Failed observing Supabase session (${ex::class.simpleName}).")
                _authState.value = AuthUiState.SignedOut
            }
        }
    }

    private fun getOrCreateClient(): SupabaseClient? {
        if (!isConfigured) return null
        return cachedClient ?: synchronized(this) {
            cachedClient ?: createSupabaseClient(
                supabaseUrl = supabaseUrl.trim(),
                supabaseKey = supabaseAnonKey.trim(),
            ) {
                install(Auth)
                install(Postgrest)
            }.also { cachedClient = it }
        }
    }

    fun currentUserId(): String? = (authState.value as? AuthUiState.SignedIn)?.user?.id

    fun currentAccessToken(): String? = cachedClient
        ?.auth
        ?.currentSessionOrNull()
        ?.accessToken
        ?.takeIf { it.isNotBlank() }

    // ── Auth ────────────────────────────────────────────────────────────────
    suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> =
        withContext(Dispatchers.IO) {
            val client = getOrCreateClient()
                ?: return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
            val cleanEmail = email.trim()
            if (cleanEmail.isEmpty() || password.length < 6) {
                return@withContext Result.failure(
                    IllegalArgumentException("Informe um e-mail válido e senha com ao menos 6 caracteres."),
                )
            }
            try {
                client.auth.signInWith(Email) {
                    this.email = cleanEmail
                    this.password = password
                }
                val user = client.auth.currentUserOrNull()
                    ?: return@withContext Result.failure(IllegalStateException("Não foi possível carregar o usuário."))
                AuthUser(user.id, user.email).also {
                    _authState.value = AuthUiState.SignedIn(it)
                }.let { Result.success(it) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                Result.failure(Exception(friendlyAuthError(ex.message, isSignUp = false)))
            }
        }

    suspend fun signUpWithEmail(email: String, password: String): Result<AuthUser?> =
        withContext(Dispatchers.IO) {
            val client = getOrCreateClient()
                ?: return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
            val cleanEmail = email.trim()
            if (!cleanEmail.contains("@") || password.length < 6) {
                return@withContext Result.failure(
                    IllegalArgumentException("Informe um e-mail válido e senha com ao menos 6 caracteres."),
                )
            }
            try {
                client.auth.signUpWith(Email) {
                    this.email = cleanEmail
                    this.password = password
                }
                val user = client.auth.currentUserOrNull()
                if (user != null) {
                    AuthUser(user.id, user.email).also {
                        _authState.value = AuthUiState.SignedIn(it)
                    }.let { Result.success(it) }
                } else {
                    Result.success(null)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                Result.failure(Exception(friendlyAuthError(ex.message, isSignUp = true)))
            }
        }

    suspend fun signOut(): Result<Unit> = withContext(Dispatchers.IO) {
        val client = getOrCreateClient() ?: return@withContext Result.success(Unit)
        try {
            client.auth.signOut()
            _authState.value = AuthUiState.SignedOut
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Result.failure(ex)
        }
    }

    // ── Memories ────────────────────────────────────────────────────────────
    suspend fun saveMemory(memory: TutorMemoryEntity): Result<Unit> = guardedWrite { client, userId ->
        client.from(TABLE_TUTOR_MEMORIES).upsert(
            RemoteTutorMemory(
                userId = userId,
                localId = memory.id,
                content = memory.content.trim(),
                category = memory.category,
                studyLanguageCode = memory.studyLanguageCode,
                createdAtEpochMs = memory.createdAt,
            ),
        ) { onConflict = "user_id,study_language_code,content" }
    }

    suspend fun deleteMemoryByContent(content: String, studyLanguageCode: String): Result<Unit> =
        guardedWrite { client, userId ->
            client.from(TABLE_TUTOR_MEMORIES).delete {
                filter {
                    eq("user_id", userId)
                    eq("study_language_code", studyLanguageCode)
                    eq("content", content)
                }
            }
        }

    suspend fun fetchMemories(): Result<List<RemoteTutorMemory>> = guardedRead { client, userId ->
        client.from(TABLE_TUTOR_MEMORIES).select { filter { eq("user_id", userId) } }.decodeList()
    }

    // ── Language Progress ───────────────────────────────────────────────────
    suspend fun saveLanguageProgress(language: UserLanguageEntity): Result<Unit> =
        guardedWrite { client, userId ->
            client.from(TABLE_LANGUAGE_PROGRESS).upsert(
                RemoteLanguageProgress(
                    userId = userId,
                    languageCode = language.code,
                    cefrLevel = language.cefrLevel,
                    xpTotal = language.xpTotal,
                    streakDays = language.streakDays,
                    lastActiveDate = language.lastActiveDate,
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            ) { onConflict = "user_id,language_code" }
        }

    suspend fun fetchAllLanguageProgress(): Result<List<RemoteLanguageProgress>> =
        guardedRead { client, userId ->
            client.from(TABLE_LANGUAGE_PROGRESS).select { filter { eq("user_id", userId) } }.decodeList()
        }

    // ── Game Sessions ───────────────────────────────────────────────────────
    suspend fun saveGameSession(session: GameSessionEntity): Result<Unit> =
        guardedWrite { client, userId ->
            client.from(TABLE_GAME_SESSIONS).upsert(
                RemoteGameSession(
                    userId = userId,
                    studyLanguageCode = session.studyLanguageCode,
                    gameType = session.gameType,
                    mode = session.mode,
                    cefrLevel = session.cefrLevel,
                    score = session.score,
                    maxScore = session.maxScore,
                    xpAwarded = session.xpAwarded,
                    utcDate = session.utcDate,
                    detailsJson = session.detailsJson,
                    createdAtEpochMs = session.createdAt,
                ),
            ) { onConflict = "user_id,study_language_code,game_type,created_at_epoch_ms" }
        }

    suspend fun fetchGameSessions(): Result<List<RemoteGameSession>> =
        guardedRead { client, userId ->
            client.from(TABLE_GAME_SESSIONS).select { filter { eq("user_id", userId) } }.decodeList()
        }

    // ── Grammar Topics & Practice Sessions ──────────────────────────────────
    suspend fun saveGrammarTopic(topic: GrammarTopicEntity): Result<Unit> =
        guardedWrite { client, userId ->
            client.from(TABLE_GRAMMAR_TOPICS).upsert(
                RemoteGrammarTopic(
                    userId = userId,
                    studyLanguageCode = topic.studyLanguageCode,
                    slug = topic.slug,
                    title = topic.title,
                    category = topic.category,
                    cefrLevel = topic.cefrLevel,
                    summary = topic.summary,
                    attemptsCount = topic.attemptsCount,
                    correctCount = topic.correctCount,
                    completedSessions = topic.completedSessions,
                    lastPracticedAtEpochMs = topic.lastPracticedAt,
                ),
            ) { onConflict = "user_id,study_language_code,slug" }
        }

    suspend fun fetchGrammarTopics(): Result<List<RemoteGrammarTopic>> =
        guardedRead { client, userId ->
            client.from(TABLE_GRAMMAR_TOPICS).select { filter { eq("user_id", userId) } }.decodeList()
        }

    suspend fun saveGrammarSession(session: GrammarPracticeSessionEntity): Result<Unit> =
        guardedWrite { client, userId ->
            client.from(TABLE_GRAMMAR_SESSIONS).upsert(
                RemoteGrammarPracticeSession(
                    userId = userId,
                    studyLanguageCode = session.studyLanguageCode,
                    topicSlug = session.topicSlug,
                    topicTitle = session.topicTitle,
                    cefrLevel = session.cefrLevel,
                    score = session.score,
                    totalQuestions = session.totalQuestions,
                    answersJson = session.answersJson,
                    createdAtEpochMs = session.createdAt,
                ),
            ) { onConflict = "user_id,study_language_code,topic_slug,created_at_epoch_ms" }
        }

    suspend fun fetchGrammarSessions(): Result<List<RemoteGrammarPracticeSession>> =
        guardedRead { client, userId ->
            client.from(TABLE_GRAMMAR_SESSIONS).select { filter { eq("user_id", userId) } }.decodeList()
        }

    // ── Phrasebook ──────────────────────────────────────────────────────────
    suspend fun savePhrasebookEntry(entry: PhrasebookEntryEntity): Result<Unit> =
        guardedWrite { client, userId ->
            client.from(TABLE_PHRASEBOOK).upsert(
                RemotePhrasebookEntry(
                    userId = userId,
                    studyLanguageCode = entry.studyLanguageCode,
                    phrase = entry.phrase.trim(),
                    translation = entry.translation.trim(),
                    category = entry.category,
                    note = entry.note.trim(),
                    cefrLevel = entry.cefrLevel,
                    createdAtEpochMs = entry.createdAt,
                ),
            ) { onConflict = "user_id,study_language_code,phrase" }
        }

    suspend fun deletePhrasebookEntry(phrase: String, studyLanguageCode: String): Result<Unit> =
        guardedWrite { client, userId ->
            client.from(TABLE_PHRASEBOOK).delete {
                filter {
                    eq("user_id", userId)
                    eq("study_language_code", studyLanguageCode)
                    eq("phrase", phrase)
                }
            }
        }

    suspend fun fetchPhrasebookEntries(): Result<List<RemotePhrasebookEntry>> =
        guardedRead { client, userId ->
            client.from(TABLE_PHRASEBOOK).select { filter { eq("user_id", userId) } }.decodeList()
        }

    // ── Situation History ───────────────────────────────────────────────────
    suspend fun saveSituationHistory(entry: SituationHistoryEntity): Result<Unit> =
        guardedWrite { client, userId ->
            client.from(TABLE_SITUATION_HISTORY).upsert(
                RemoteSituationHistory(
                    userId = userId,
                    studyLanguageCode = entry.studyLanguageCode,
                    situationId = entry.situationId,
                    situationTitle = entry.situationTitle,
                    category = entry.category,
                    turnsCount = entry.turnsCount,
                    startedAtEpochMs = entry.startedAt,
                ),
            ) { onConflict = "user_id,study_language_code,situation_id,started_at_epoch_ms" }
        }

    suspend fun fetchSituationHistory(): Result<List<RemoteSituationHistory>> =
        guardedRead { client, userId ->
            client.from(TABLE_SITUATION_HISTORY).select { filter { eq("user_id", userId) } }.decodeList()
        }

    private suspend fun guardedWrite(
        block: suspend (SupabaseClient, String) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = getOrCreateClient()
            ?: return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        val userId = currentUserId()
            ?: return@withContext Result.failure(IllegalStateException("Usuário não autenticado."))
        try {
            block(client, userId)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "Supabase write failed (${ex::class.simpleName}).")
            Result.failure(ex)
        }
    }

    private suspend fun <T> guardedRead(
        block: suspend (SupabaseClient, String) -> T,
    ): Result<T> = withContext(Dispatchers.IO) {
        val client = getOrCreateClient()
            ?: return@withContext Result.failure(IllegalStateException("Supabase não configurado."))
        val userId = currentUserId()
            ?: return@withContext Result.failure(IllegalStateException("Usuário não autenticado."))
        try {
            Result.success(block(client, userId))
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            Log.w(TAG, "Supabase read failed (${ex::class.simpleName}).")
            Result.failure(ex)
        }
    }

    suspend fun close() {
        scope.cancel()
        cachedClient?.close()
        cachedClient = null
    }

    companion object {
        private const val TAG = "SupabaseRepository"

        const val TABLE_TUTOR_MEMORIES = "tutor_memories"
        const val TABLE_LANGUAGE_PROGRESS = "language_progress"
        const val TABLE_GAME_SESSIONS = "game_sessions"
        const val TABLE_GRAMMAR_TOPICS = "grammar_topics"
        const val TABLE_GRAMMAR_SESSIONS = "grammar_practice_sessions"
        const val TABLE_PHRASEBOOK = "phrasebook_entries"
        const val TABLE_SITUATION_HISTORY = "situation_history"

        private const val PLACEHOLDER_URL = "SUPABASE_URL_DEFAULT_VALUE"
        private const val PLACEHOLDER_ANON_KEY = "SUPABASE_ANON_KEY_DEFAULT_VALUE"

        fun isCredentialsConfigured(
            url: String = BuildConfig.SUPABASE_URL,
            anonKey: String = BuildConfig.SUPABASE_ANON_KEY,
        ): Boolean {
            val cleanUrl = url.trim()
            val cleanKey = anonKey.trim()
            return cleanUrl.startsWith("https://", ignoreCase = true) &&
                !cleanUrl.equals(PLACEHOLDER_URL, ignoreCase = true) &&
                cleanKey.isNotEmpty() &&
                !cleanKey.equals(PLACEHOLDER_ANON_KEY, ignoreCase = true) &&
                !cleanKey.startsWith("YOUR_", ignoreCase = true)
        }

        private fun friendlyAuthError(raw: String?, isSignUp: Boolean): String {
            val lower = raw.orEmpty().lowercase()
            return when {
                "invalid login" in lower || "invalid credentials" in lower -> "E-mail ou senha incorretos."
                "already registered" in lower || "user already exists" in lower -> "Este e-mail já está cadastrado."
                "network" in lower || "timeout" in lower || "unable to resolve" in lower -> "Sem conexão. Continue offline."
                "email not confirmed" in lower -> "Confirme seu e-mail antes de entrar."
                isSignUp -> "Não foi possível criar a conta."
                else -> "Não foi possível entrar agora."
            }
        }
    }
}

@Serializable
data class RemoteTutorMemory(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("local_id") val localId: Long? = null,
    val content: String,
    val category: String,
    @SerialName("study_language_code") val studyLanguageCode: String,
    @SerialName("created_at_epoch_ms") val createdAtEpochMs: Long,
)

@Serializable
data class RemoteLanguageProgress(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("language_code") val languageCode: String,
    @SerialName("cefr_level") val cefrLevel: String,
    @SerialName("xp_total") val xpTotal: Int,
    @SerialName("streak_days") val streakDays: Int,
    @SerialName("last_active_date") val lastActiveDate: String? = null,
    @SerialName("updated_at_epoch_ms") val updatedAtEpochMs: Long,
)

@Serializable
data class RemoteGameSession(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("study_language_code") val studyLanguageCode: String,
    @SerialName("game_type") val gameType: String,
    val mode: String,
    @SerialName("cefr_level") val cefrLevel: String,
    val score: Int,
    @SerialName("max_score") val maxScore: Int,
    @SerialName("xp_awarded") val xpAwarded: Int,
    @SerialName("utc_date") val utcDate: String,
    @SerialName("details_json") val detailsJson: String,
    @SerialName("created_at_epoch_ms") val createdAtEpochMs: Long,
)

@Serializable
data class RemoteGrammarTopic(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("study_language_code") val studyLanguageCode: String,
    val slug: String,
    val title: String,
    val category: String,
    @SerialName("cefr_level") val cefrLevel: String,
    val summary: String,
    @SerialName("attempts_count") val attemptsCount: Int,
    @SerialName("correct_count") val correctCount: Int,
    @SerialName("completed_sessions") val completedSessions: Int,
    @SerialName("last_practiced_at_epoch_ms") val lastPracticedAtEpochMs: Long? = null,
)

@Serializable
data class RemoteGrammarPracticeSession(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("study_language_code") val studyLanguageCode: String,
    @SerialName("topic_slug") val topicSlug: String,
    @SerialName("topic_title") val topicTitle: String,
    @SerialName("cefr_level") val cefrLevel: String,
    val score: Int,
    @SerialName("total_questions") val totalQuestions: Int,
    @SerialName("answers_json") val answersJson: String,
    @SerialName("created_at_epoch_ms") val createdAtEpochMs: Long,
)

@Serializable
data class RemotePhrasebookEntry(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("study_language_code") val studyLanguageCode: String,
    val phrase: String,
    val translation: String,
    val category: String,
    val note: String,
    @SerialName("cefr_level") val cefrLevel: String,
    @SerialName("created_at_epoch_ms") val createdAtEpochMs: Long,
)

@Serializable
data class RemoteSituationHistory(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("study_language_code") val studyLanguageCode: String,
    @SerialName("situation_id") val situationId: String,
    @SerialName("situation_title") val situationTitle: String,
    val category: String,
    @SerialName("turns_count") val turnsCount: Int,
    @SerialName("started_at_epoch_ms") val startedAtEpochMs: Long,
)
