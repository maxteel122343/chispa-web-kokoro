package com.example.data.repository

import com.example.data.ai.TutorAiRepository
import com.example.data.ai.TutorTurnEvent
import com.example.data.local.ChispaDao
import com.example.data.local.ConversationEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.GameSessionEntity
import com.example.data.local.GrammarPracticeSessionEntity
import com.example.data.local.GrammarTopicEntity
import com.example.data.local.MessageEntity
import com.example.data.local.PhrasebookEntryEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.TtsVoiceMode
import com.example.data.local.SituationHistoryEntity
import com.example.data.local.StudyLessonEntity
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.local.UserPreferences
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.CefrLevel
import com.example.data.model.GameMode
import com.example.data.model.GameType
import com.example.data.model.MemoryCategory
import com.example.data.model.PracticeCatalog
import com.example.data.model.ResponseMode
import com.example.data.model.RoastIntensity
import com.example.data.model.SeedCatalog
import com.example.data.model.StudySituation
import com.example.data.model.SupportedLanguages
import com.example.data.model.TutorReply
import com.example.data.remote.SupabaseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ChispaRepository(
    private val dao: ChispaDao,
    private val preferencesStore: PreferencesStore,
    val aiRepository: TutorAiRepository,
    val supabaseRepository: SupabaseRepository? = null,
) {
    val preferences: Flow<UserPreferences> = preferencesStore.preferences
    val languages: Flow<List<UserLanguageEntity>> = dao.observeLanguages()
    val activeLanguage: Flow<UserLanguageEntity?> = dao.observeActiveLanguage()
    val memories: Flow<List<TutorMemoryEntity>> = dao.observeMemories()

    fun observeLessons(languageCode: String): Flow<List<StudyLessonEntity>> =
        dao.observeLessons(languageCode)

    fun observeFlashcards(languageCode: String): Flow<List<FlashcardEntity>> =
        dao.observeFlashcards(languageCode)

    fun observeDueFlashcards(languageCode: String): Flow<List<FlashcardEntity>> =
        dao.observeDueFlashcards(languageCode, Sm2Algorithm.todayUtcEpochDay())

    fun observeConversations(languageCode: String): Flow<List<ConversationEntity>> =
        dao.observeConversations(languageCode)

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        dao.observeMessages(conversationId)

    fun observeGameSessions(languageCode: String): Flow<List<GameSessionEntity>> =
        dao.observeGameSessions(languageCode)

    fun observeGrammarTopics(languageCode: String): Flow<List<GrammarTopicEntity>> =
        dao.observeGrammarTopics(languageCode)

    fun observeGrammarSessions(languageCode: String): Flow<List<GrammarPracticeSessionEntity>> =
        dao.observeGrammarSessions(languageCode)

    fun observePhrasebook(languageCode: String): Flow<List<PhrasebookEntryEntity>> =
        dao.observePhrasebook(languageCode)

    fun observeSituationHistory(languageCode: String): Flow<List<SituationHistoryEntity>> =
        dao.observeSituationHistory(languageCode)

    /**
     * Ensures canonical default target language (en-GB) is seeded on first launch.
     */
    suspend fun ensureInitialized() {
        val active = dao.getActiveLanguage()
        if (active == null) {
            val defaultCode = SupportedLanguages.DEFAULT_TARGET_CODE
            addOrActivateLanguage(defaultCode, CefrLevel.A1)
        } else {
            ensurePracticeSeeds(active.code)
        }
    }

    suspend fun completeOnboarding(
        targetLanguageCode: String,
        cefrLevel: CefrLevel,
        roastIntensity: RoastIntensity,
        nativeLanguageCode: String,
    ) {
        preferencesStore.setNativeLanguage(nativeLanguageCode)
        preferencesStore.setRoastIntensity(roastIntensity)
        addOrActivateLanguage(targetLanguageCode, cefrLevel, rebuildPlan = true)
        preferencesStore.setOnboardingCompleted(true)
    }

    suspend fun addOrActivateLanguage(
        code: String,
        cefrLevel: CefrLevel = CefrLevel.A1,
        rebuildPlan: Boolean = false,
    ) {
        val canonical = SupportedLanguages.byCode(code).code
        dao.deactivateAllLanguages()
        val existing = dao.getLanguage(canonical)
        if (existing == null) {
            dao.upsertLanguage(
                UserLanguageEntity(
                    code = canonical,
                    cefrLevel = cefrLevel.code,
                    isActive = true,
                ),
            )
            seedPlanForLanguage(canonical, cefrLevel)
            seedStarterCardsIfEmpty(canonical)
            seedGrammarTopicsIfEmpty(canonical)
            seedPhrasebookIfEmpty(canonical)
        } else {
            val updated = if (rebuildPlan) {
                existing.copy(cefrLevel = cefrLevel.code, isActive = true)
            } else {
                existing.copy(isActive = true)
            }
            dao.upsertLanguage(updated)
            if (rebuildPlan || dao.countLessons(canonical) == 0) {
                seedPlanForLanguage(canonical, CefrLevel.fromCode(updated.cefrLevel))
            }
            seedStarterCardsIfEmpty(canonical)
            seedGrammarTopicsIfEmpty(canonical)
            seedPhrasebookIfEmpty(canonical)
        }
    }

    suspend fun setLanguageLevel(languageCode: String, level: CefrLevel) {
        val existing = dao.getLanguage(languageCode) ?: return
        val updated = existing.copy(cefrLevel = level.code)
        dao.upsertLanguage(updated)
        seedPlanForLanguage(languageCode, level)
        if (supabaseRepository?.currentUserId() != null) {
            supabaseRepository.saveLanguageProgress(updated)
        }
    }

    suspend fun toggleLessonCompleted(lesson: StudyLessonEntity) {
        val nextCompleted = !lesson.isCompleted
        dao.setLessonCompleted(lesson.id, nextCompleted)
        if (nextCompleted) {
            awardXpAndStreak(lesson.studyLanguageCode, 25)
        }
    }

    suspend fun reviewFlashcard(card: FlashcardEntity, quality: Int) {
        val today = Sm2Algorithm.todayUtcEpochDay()
        val sm2 = Sm2Algorithm.update(
            quality = quality,
            repetitions = card.repetitions,
            interval = card.interval,
            easeFactor = card.easeFactor,
            todayEpochDay = today,
        )
        dao.updateFlashcard(
            card.copy(
                interval = sm2.interval,
                repetitions = sm2.repetitions,
                easeFactor = sm2.easeFactor,
                nextReviewEpochDay = sm2.nextReviewEpochDay,
            ),
        )
        awardXpAndStreak(card.studyLanguageCode, if (quality >= 3) 8 else 3)
    }

    suspend fun addFlashcard(
        languageCode: String,
        word: String,
        definition: String,
        translation: String,
        exampleSentence: String,
        source: String = "manual",
    ) {
        val today = Sm2Algorithm.todayUtcEpochDay()
        dao.insertFlashcard(
            FlashcardEntity(
                studyLanguageCode = languageCode,
                word = word.trim(),
                definition = definition.trim(),
                translation = translation.trim(),
                exampleSentence = exampleSentence.trim(),
                source = source,
                nextReviewEpochDay = today,
            ),
        )
    }

    suspend fun toggleCardSuspended(card: FlashcardEntity) {
        dao.updateFlashcard(card.copy(suspended = !card.suspended))
    }

    suspend fun deleteFlashcard(cardId: Long) {
        dao.deleteFlashcard(cardId)
    }

    suspend fun generateAndSaveFlashcards(
        languageCode: String,
        topic: String,
        count: Int,
    ): Int {
        val prefs = preferencesStore.preferences.first()
        val lang = dao.getLanguage(languageCode)
        val level = CefrLevel.fromCode(lang?.cefrLevel ?: "A1")
        val drafts = aiRepository.generateFlashcards(
            topic = topic,
            count = count,
            targetLanguageCode = languageCode,
            nativeLanguageCode = prefs.nativeLanguage,
            cefrLevel = level,
        )
        val today = Sm2Algorithm.todayUtcEpochDay()
        val entities = drafts.map { draft ->
            FlashcardEntity(
                studyLanguageCode = languageCode,
                word = draft.word,
                definition = draft.definition,
                translation = draft.translation,
                exampleSentence = draft.exampleSentence,
                source = "ai_sample",
                nextReviewEpochDay = today,
            )
        }
        dao.insertFlashcards(entities)
        return entities.size
    }

    suspend fun createConversation(
        languageCode: String,
        title: String,
        source: String = "chat",
        situationId: String? = null,
    ): Long = dao.insertConversation(
        ConversationEntity(
            studyLanguageCode = languageCode,
            title = title.ifBlank { "Speaking Practice" },
            source = source,
            situationId = situationId,
        ),
    )

    suspend fun deleteConversation(conversationId: Long) {
        dao.deleteMessagesForConversation(conversationId)
        dao.deleteConversation(conversationId)
    }

    suspend fun sendTutorTurn(
        conversationId: Long?,
        languageCode: String,
        userText: String,
        source: String,
        situation: StudySituation?,
        grammarContext: ActiveGrammarVoiceContext? = null,
    ): Pair<Long, TutorReply> {
        val cleanText = userText.trim()
        val convId = conversationId ?: createConversation(
            languageCode = languageCode,
            title = situation?.title
                ?: grammarContext?.let { "Grammar · ${it.topicTitle}" }
                ?: cleanText.take(36).ifBlank { "Chispa Session" },
            source = source,
            situationId = situation?.id,
        )

        val now = System.currentTimeMillis()
        dao.insertMessage(
            MessageEntity(
                conversationId = convId,
                role = "user",
                content = cleanText,
                isPlaceholder = false,
                createdAt = now,
            ),
        )
        dao.touchConversation(convId, now)

        val prefs = preferencesStore.preferences.first()
        val langEntity = dao.getLanguage(languageCode)
        val level = CefrLevel.fromCode(langEntity?.cefrLevel ?: "A1")
        val recentMemories = dao.getRecentMemories()

        val reply = aiRepository.replyToMessage(
            userText = cleanText,
            targetLanguageCode = languageCode,
            nativeLanguageCode = prefs.nativeLanguage,
            cefrLevel = level,
            roastIntensity = prefs.roastIntensity,
            activeSituation = situation,
            memories = recentMemories,
            grammarContext = grammarContext,
            responseMode = prefs.responseMode,
        )

        dao.insertMessage(
            MessageEntity(
                conversationId = convId,
                role = "assistant",
                content = reply.spokenText,
                correction = reply.correction,
                roast = reply.roast,
                nextChallenge = reply.nextChallenge,
                isPlaceholder = reply.isPlaceholder,
                createdAt = System.currentTimeMillis(),
            ),
        )
        dao.touchConversation(convId, System.currentTimeMillis())
        awardXpAndStreak(languageCode, reply.xpAwarded)

        return convId to reply
    }

    /**
     * Streams a tutor turn for low-latency UI + progressive Kokoro synthesis.
     * Persists the assistant message and awards XP strictly once upon [TutorTurnEvent.Completed].
     */
    fun streamTutorTurn(
        conversationId: Long?,
        languageCode: String,
        userText: String,
        source: String,
        situation: StudySituation?,
        grammarContext: ActiveGrammarVoiceContext? = null,
        onConversationReady: (Long) -> Unit = {},
    ): Flow<TutorTurnEvent> = flow {
        val cleanText = userText.trim()
        val convId = conversationId ?: createConversation(
            languageCode = languageCode,
            title = situation?.title
                ?: grammarContext?.let { "Grammar · ${it.topicTitle}" }
                ?: cleanText.take(36).ifBlank { "Chispa Session" },
            source = source,
            situationId = situation?.id,
        )
        onConversationReady(convId)

        val now = System.currentTimeMillis()
        dao.insertMessage(
            MessageEntity(
                conversationId = convId,
                role = "user",
                content = cleanText,
                isPlaceholder = false,
                createdAt = now,
            ),
        )
        dao.touchConversation(convId, now)

        val prefs = preferencesStore.preferences.first()
        val langEntity = dao.getLanguage(languageCode)
        val level = CefrLevel.fromCode(langEntity?.cefrLevel ?: "A1")
        val recentMemories = dao.getRecentMemories()

        var persisted = false
        aiRepository.streamReplyToMessage(
            userText = cleanText,
            targetLanguageCode = languageCode,
            nativeLanguageCode = prefs.nativeLanguage,
            cefrLevel = level,
            roastIntensity = prefs.roastIntensity,
            activeSituation = situation,
            memories = recentMemories,
            grammarContext = grammarContext,
            responseMode = prefs.responseMode,
        ).collect { event ->
            if (event is TutorTurnEvent.Completed && !persisted) {
                persisted = true
                val reply = event.reply
                dao.insertMessage(
                    MessageEntity(
                        conversationId = convId,
                        role = "assistant",
                        content = reply.spokenText,
                        correction = reply.correction,
                        roast = reply.roast,
                        nextChallenge = reply.nextChallenge,
                        isPlaceholder = reply.isPlaceholder,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
                dao.touchConversation(convId, System.currentTimeMillis())
                awardXpAndStreak(languageCode, reply.xpAwarded)
            }
            emit(event)
        }
    }

    suspend fun addMemory(
        content: String,
        category: MemoryCategory,
        provenanceLanguageCode: String,
    ) {
        if (content.isBlank()) return
        val entity = TutorMemoryEntity(
            content = content.trim(),
            category = category.name,
            studyLanguageCode = provenanceLanguageCode,
        )
        val insertedId = dao.insertMemory(entity)
        if (supabaseRepository?.currentUserId() != null) {
            supabaseRepository.saveMemory(entity.copy(id = insertedId))
        }
    }

    suspend fun deleteMemory(memoryId: Long) {
        val existing = dao.getAllMemories().firstOrNull { it.id == memoryId }
        dao.deleteMemory(memoryId)
        if (existing != null && supabaseRepository?.currentUserId() != null) {
            supabaseRepository.deleteMemoryByContent(existing.content, existing.studyLanguageCode)
        }
    }

    suspend fun recordGameCompletion(
        languageCode: String,
        gameType: GameType,
        mode: GameMode,
        score: Int,
        maxScore: Int,
        detailsJson: String = "{}",
    ): Int {
        val today = formatUtcDate(System.currentTimeMillis())
        val lang = dao.getLanguage(languageCode)
        val level = lang?.cefrLevel ?: "A1"
        val earnedToday = dao.getDailyGameXp(languageCode, today)
        val xp = PracticeCatalog.calculateGameXp(score, earnedToday)
        val entity = GameSessionEntity(
            studyLanguageCode = languageCode,
            gameType = gameType.id,
            mode = mode.id,
            cefrLevel = level,
            score = score,
            maxScore = maxScore,
            xpAwarded = xp,
            utcDate = today,
            detailsJson = detailsJson,
        )
        dao.insertGameSession(entity)
        if (xp > 0) {
            awardXpAndStreak(languageCode, xp)
        }
        if (supabaseRepository?.currentUserId() != null) {
            supabaseRepository.saveGameSession(entity)
        }
        return xp
    }

    suspend fun recordGrammarPracticeSession(
        languageCode: String,
        topicSlug: String,
        topicTitle: String,
        cefrLevel: String,
        score: Int,
        totalQuestions: Int,
        answersJson: String = "[]",
    ) {
        val now = System.currentTimeMillis()
        val session = GrammarPracticeSessionEntity(
            studyLanguageCode = languageCode,
            topicSlug = topicSlug,
            topicTitle = topicTitle,
            cefrLevel = cefrLevel,
            score = score,
            totalQuestions = totalQuestions,
            answersJson = answersJson,
            createdAt = now,
        )
        dao.insertGrammarSession(session)

        val existing = dao.getGrammarTopic(languageCode, topicSlug)
        val updatedTopic = (existing ?: GrammarTopicEntity(
            studyLanguageCode = languageCode,
            slug = topicSlug,
            title = topicTitle,
            category = "Grammar",
            cefrLevel = cefrLevel,
            summary = "",
        )).let {
            it.copy(
                attemptsCount = it.attemptsCount + totalQuestions,
                correctCount = it.correctCount + score,
                completedSessions = it.completedSessions + 1,
                lastPracticedAt = now,
            )
        }
        dao.upsertGrammarTopic(updatedTopic)
        awardXpAndStreak(languageCode, 10 + score * 2)

        if (supabaseRepository?.currentUserId() != null) {
            supabaseRepository.saveGrammarSession(session)
            supabaseRepository.saveGrammarTopic(updatedTopic)
        }
    }

    suspend fun addPhrasebookEntry(
        languageCode: String,
        phrase: String,
        translation: String,
        category: String,
        note: String,
    ) {
        if (phrase.isBlank()) return
        val level = dao.getLanguage(languageCode)?.cefrLevel ?: "A1"
        val entry = PhrasebookEntryEntity(
            studyLanguageCode = languageCode,
            phrase = phrase.trim(),
            translation = translation.trim(),
            category = category.ifBlank { "Everyday" },
            note = note.trim(),
            cefrLevel = level,
        )
        dao.insertPhrasebookEntry(entry)
        if (supabaseRepository?.currentUserId() != null) {
            supabaseRepository.savePhrasebookEntry(entry)
        }
    }

    suspend fun deletePhrasebookEntry(id: Long) {
        val existing = dao.getAllPhrasebookEntries().firstOrNull { it.id == id }
        dao.deletePhrasebookEntry(id)
        if (existing != null && supabaseRepository?.currentUserId() != null) {
            supabaseRepository.deletePhrasebookEntry(existing.phrase, existing.studyLanguageCode)
        }
    }

    suspend fun recordSituationStarted(languageCode: String, situation: StudySituation): Long {
        val entry = SituationHistoryEntity(
            studyLanguageCode = languageCode,
            situationId = situation.id,
            situationTitle = situation.title,
            category = situation.category,
            turnsCount = 1,
        )
        val localId = dao.insertSituationHistory(entry)
        if (supabaseRepository?.currentUserId() != null) {
            supabaseRepository.saveSituationHistory(entry)
        }
        return localId
    }

    suspend fun ensurePracticeSeeds(languageCode: String) {
        seedGrammarTopicsIfEmpty(languageCode)
        seedPhrasebookIfEmpty(languageCode)
    }

    /**
     * Offline-first bidirectional sync for all 7 tables when authenticated.
     * Merges remote records into Room without deleting local data.
     */
    suspend fun syncWithCloud(): Result<String> {
        val remote = supabaseRepository
            ?: return Result.failure(IllegalStateException("Sincronização indisponível."))
        if (remote.currentUserId() == null) {
            return Result.failure(IllegalStateException("Entre na sua conta para sincronizar."))
        }

        // 1. Language Progress
        dao.getAllLanguages().forEach { remote.saveLanguageProgress(it) }
        remote.fetchAllLanguageProgress().onSuccess { rows ->
            for (row in rows) {
                val local = dao.getLanguage(row.languageCode)
                if (local == null) {
                    val canonical = SupportedLanguages.byCode(row.languageCode).code
                    dao.upsertLanguage(
                        UserLanguageEntity(
                            code = canonical,
                            cefrLevel = row.cefrLevel,
                            xpTotal = row.xpTotal,
                            streakDays = row.streakDays,
                            lastActiveDate = row.lastActiveDate,
                            isActive = false,
                        ),
                    )
                    seedPlanForLanguage(canonical, CefrLevel.fromCode(row.cefrLevel))
                    seedStarterCardsIfEmpty(canonical)
                    seedGrammarTopicsIfEmpty(canonical)
                    seedPhrasebookIfEmpty(canonical)
                } else {
                    val mergedXp = maxOf(local.xpTotal, row.xpTotal)
                    val mergedStreak = maxOf(local.streakDays, row.streakDays)
                    val mergedDate = listOfNotNull(local.lastActiveDate, row.lastActiveDate).maxOrNull()
                    if (mergedXp != local.xpTotal || mergedStreak != local.streakDays || mergedDate != local.lastActiveDate) {
                        dao.upsertLanguage(
                            local.copy(xpTotal = mergedXp, streakDays = mergedStreak, lastActiveDate = mergedDate),
                        )
                    }
                }
            }
        }

        // 2. Memories
        val localMemories = dao.getAllMemories()
        val memKeys = localMemories.map { "${it.studyLanguageCode}::${it.content.trim().lowercase()}" }.toMutableSet()
        localMemories.forEach { remote.saveMemory(it) }
        var importedMemories = 0
        remote.fetchMemories().onSuccess { rows ->
            for (row in rows) {
                val key = "${row.studyLanguageCode}::${row.content.trim().lowercase()}"
                if (memKeys.add(key)) {
                    dao.insertMemory(
                        TutorMemoryEntity(
                            content = row.content.trim(),
                            category = row.category,
                            studyLanguageCode = row.studyLanguageCode,
                            createdAt = row.createdAtEpochMs,
                        ),
                    )
                    importedMemories++
                }
            }
        }.onFailure { return Result.failure(it) }

        // 3. Game Sessions
        val localGames = dao.getAllGameSessions()
        val gameKeys = localGames.map { "${it.studyLanguageCode}::${it.gameType}::${it.createdAt}" }.toMutableSet()
        localGames.forEach { remote.saveGameSession(it) }
        remote.fetchGameSessions().onSuccess { rows ->
            for (row in rows) {
                val key = "${row.studyLanguageCode}::${row.gameType}::${row.createdAtEpochMs}"
                if (gameKeys.add(key)) {
                    dao.insertGameSession(
                        GameSessionEntity(
                            studyLanguageCode = row.studyLanguageCode,
                            gameType = row.gameType,
                            mode = row.mode,
                            cefrLevel = row.cefrLevel,
                            score = row.score,
                            maxScore = row.maxScore,
                            xpAwarded = row.xpAwarded,
                            utcDate = row.utcDate,
                            detailsJson = row.detailsJson,
                            createdAt = row.createdAtEpochMs,
                        ),
                    )
                }
            }
        }

        // 4. Grammar Topics & Practice Sessions
        dao.getAllGrammarTopics().forEach { remote.saveGrammarTopic(it) }
        remote.fetchGrammarTopics().onSuccess { rows ->
            for (row in rows) {
                val local = dao.getGrammarTopic(row.studyLanguageCode, row.slug)
                if (local == null) {
                    dao.upsertGrammarTopic(
                        GrammarTopicEntity(
                            studyLanguageCode = row.studyLanguageCode,
                            slug = row.slug,
                            title = row.title,
                            category = row.category,
                            cefrLevel = row.cefrLevel,
                            summary = row.summary,
                            attemptsCount = row.attemptsCount,
                            correctCount = row.correctCount,
                            completedSessions = row.completedSessions,
                            lastPracticedAt = row.lastPracticedAtEpochMs,
                        ),
                    )
                } else {
                    dao.upsertGrammarTopic(
                        local.copy(
                            attemptsCount = maxOf(local.attemptsCount, row.attemptsCount),
                            correctCount = maxOf(local.correctCount, row.correctCount),
                            completedSessions = maxOf(local.completedSessions, row.completedSessions),
                            lastPracticedAt = listOfNotNull(local.lastPracticedAt, row.lastPracticedAtEpochMs).maxOrNull(),
                        ),
                    )
                }
            }
        }
        val localGramSessions = dao.getAllGrammarSessions()
        val gramKeys = localGramSessions.map { "${it.studyLanguageCode}::${it.topicSlug}::${it.createdAt}" }.toMutableSet()
        localGramSessions.forEach { remote.saveGrammarSession(it) }
        remote.fetchGrammarSessions().onSuccess { rows ->
            for (row in rows) {
                val key = "${row.studyLanguageCode}::${row.topicSlug}::${row.createdAtEpochMs}"
                if (gramKeys.add(key)) {
                    dao.insertGrammarSession(
                        GrammarPracticeSessionEntity(
                            studyLanguageCode = row.studyLanguageCode,
                            topicSlug = row.topicSlug,
                            topicTitle = row.topicTitle,
                            cefrLevel = row.cefrLevel,
                            score = row.score,
                            totalQuestions = row.totalQuestions,
                            answersJson = row.answersJson,
                            createdAt = row.createdAtEpochMs,
                        ),
                    )
                }
            }
        }

        // 5. Phrasebook Entries
        val localPhrases = dao.getAllPhrasebookEntries()
        val phraseKeys = localPhrases.map { "${it.studyLanguageCode}::${it.phrase.trim().lowercase()}" }.toMutableSet()
        localPhrases.forEach { remote.savePhrasebookEntry(it) }
        remote.fetchPhrasebookEntries().onSuccess { rows ->
            for (row in rows) {
                val key = "${row.studyLanguageCode}::${row.phrase.trim().lowercase()}"
                if (phraseKeys.add(key)) {
                    dao.insertPhrasebookEntry(
                        PhrasebookEntryEntity(
                            studyLanguageCode = row.studyLanguageCode,
                            phrase = row.phrase,
                            translation = row.translation,
                            category = row.category,
                            note = row.note,
                            cefrLevel = row.cefrLevel,
                            createdAt = row.createdAtEpochMs,
                        ),
                    )
                }
            }
        }

        // 6. Situation History
        val localSituations = dao.getAllSituationHistory()
        val sitKeys = localSituations.map { "${it.studyLanguageCode}::${it.situationId}::${it.startedAt}" }.toMutableSet()
        localSituations.forEach { remote.saveSituationHistory(it) }
        remote.fetchSituationHistory().onSuccess { rows ->
            for (row in rows) {
                val key = "${row.studyLanguageCode}::${row.situationId}::${row.startedAtEpochMs}"
                if (sitKeys.add(key)) {
                    dao.insertSituationHistory(
                        SituationHistoryEntity(
                            studyLanguageCode = row.studyLanguageCode,
                            situationId = row.situationId,
                            situationTitle = row.situationTitle,
                            category = row.category,
                            turnsCount = row.turnsCount,
                            startedAt = row.startedAtEpochMs,
                        ),
                    )
                }
            }
        }

        return Result.success(
            if (importedMemories > 0) "Tudo sincronizado ($importedMemories novas memórias)"
            else "Tudo sincronizado com sucesso!",
        )
    }

    suspend fun setNativeLanguage(code: String) = preferencesStore.setNativeLanguage(code)
    suspend fun setRoastIntensity(intensity: RoastIntensity) = preferencesStore.setRoastIntensity(intensity)
    suspend fun setResponseMode(mode: ResponseMode) = preferencesStore.setResponseMode(mode)
    suspend fun setAutoSpeak(enabled: Boolean) = preferencesStore.setAutoSpeak(enabled)
    suspend fun setConversationMode(enabled: Boolean) = preferencesStore.setConversationMode(enabled)
    suspend fun setContinuousSilenceMs(value: Long) = preferencesStore.setContinuousSilenceMs(value)
    suspend fun setContinuousRestartDelayMs(value: Long) = preferencesStore.setContinuousRestartDelayMs(value)
    suspend fun setTtsVoiceMode(mode: TtsVoiceMode) = preferencesStore.setTtsVoiceMode(mode)
    suspend fun setKokoroVoiceId(languageCode: String, voiceId: String) =
        preferencesStore.setKokoroVoiceId(languageCode, voiceId)

    /**
     * Deterministic adaptive placement score matching FreeLingo's CEFR banding.
     */
    fun scorePlacement(answersByQuestionId: Map<String, String>): CefrLevel {
        val correctByLevel = mutableMapOf<CefrLevel, Int>()
        for (question in SeedCatalog.ASSESSMENT_BANK) {
            val selected = answersByQuestionId[question.id]
            if (selected != null && selected == question.correct) {
                correctByLevel[question.difficulty] = (correctByLevel[question.difficulty] ?: 0) + 1
            }
        }
        val totalCorrect = correctByLevel.values.sum()
        return when {
            totalCorrect >= 11 -> CefrLevel.C2
            totalCorrect >= 9 -> CefrLevel.C1
            totalCorrect >= 7 -> CefrLevel.B2
            totalCorrect >= 5 -> CefrLevel.B1
            totalCorrect >= 3 -> CefrLevel.A2
            else -> CefrLevel.A1
        }
    }

    private suspend fun awardXpAndStreak(languageCode: String, xpDelta: Int) {
        val existing = dao.getLanguage(languageCode) ?: return
        val todayStr = formatUtcDate(System.currentTimeMillis())
        val yesterdayStr = formatUtcDate(System.currentTimeMillis() - 86_400_000L)
        val newStreak = when (existing.lastActiveDate) {
            todayStr -> maxOf(1, existing.streakDays)
            yesterdayStr -> existing.streakDays + 1
            else -> 1
        }
        val updated = existing.copy(
            xpTotal = existing.xpTotal + xpDelta,
            streakDays = newStreak,
            lastActiveDate = todayStr,
        )
        dao.upsertLanguage(updated)
        if (supabaseRepository?.currentUserId() != null) {
            supabaseRepository.saveLanguageProgress(updated)
        }
    }

    private suspend fun seedPlanForLanguage(languageCode: String, level: CefrLevel) {
        dao.deleteLessonsForLanguage(languageCode)
        val templates = SeedCatalog.planTemplatesForLevel(level)
        val lessons = mutableListOf<StudyLessonEntity>()
        var dayCounter = 1
        for (unit in templates) {
            unit.objectives.forEachIndexed { idx, objective ->
                val type = unit.lessonTypes.getOrElse(idx) { "speaking" }
                lessons += StudyLessonEntity(
                    studyLanguageCode = languageCode,
                    week = unit.unitNumber,
                    day = dayCounter++,
                    unitTitle = "Unit ${unit.unitNumber} · ${unit.title}",
                    title = "${type.replaceFirstChar { it.uppercase() }}: $objective",
                    lessonType = type,
                    objectivesText = objective,
                    estimatedMinutes = if (type == "speaking") 10 else 15,
                    isCompleted = false,
                )
            }
        }
        dao.insertLessons(lessons)
    }

    private suspend fun seedStarterCardsIfEmpty(languageCode: String) {
        if (dao.countFlashcards(languageCode) > 0) return
        val today = Sm2Algorithm.todayUtcEpochDay()
        val starters = SeedCatalog.starterCardsFor(languageCode).map { draft ->
            FlashcardEntity(
                studyLanguageCode = languageCode,
                word = draft.word,
                definition = draft.definition,
                translation = draft.translation,
                exampleSentence = draft.exampleSentence,
                source = "starter",
                nextReviewEpochDay = today,
            )
        }
        dao.insertFlashcards(starters)
    }

    private suspend fun seedGrammarTopicsIfEmpty(languageCode: String) {
        if (dao.countGrammarTopics(languageCode) > 0) return
        val topics = PracticeCatalog.grammarTopics(languageCode).map { tpl ->
            GrammarTopicEntity(
                studyLanguageCode = languageCode,
                slug = tpl.slug,
                title = tpl.title,
                category = tpl.category,
                cefrLevel = tpl.cefrLevel.code,
                summary = tpl.summary,
            )
        }
        dao.insertGrammarTopics(topics)
    }

    private suspend fun seedPhrasebookIfEmpty(languageCode: String) {
        if (dao.countPhrasebook(languageCode) > 0) return
        val entries = PracticeCatalog.starterPhrasebook(languageCode).map { item ->
            PhrasebookEntryEntity(
                studyLanguageCode = languageCode,
                phrase = item.phrase,
                translation = item.translation,
                category = item.category,
                note = item.note,
                cefrLevel = item.cefrLevel,
            )
        }
        dao.insertPhrasebookEntries(entries)
    }

    private fun formatUtcDate(epochMillis: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("UTC")
        return formatter.format(Date(epochMillis))
    }
}
