package com.example.data.repository

import com.example.data.local.ChispaDatabase
import com.example.data.local.ConversationEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.GameSessionEntity
import com.example.data.local.GrammarPracticeSessionEntity
import com.example.data.local.GrammarTopicEntity
import com.example.data.local.MessageEntity
import com.example.data.local.PhrasebookEntryEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.SituationHistoryEntity
import com.example.data.local.StudyLessonEntity
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.ActiveGrammarVoiceContext
import com.example.data.model.CefrLevel
import com.example.data.model.DEFAULT_TARGET_CODE
import com.example.data.model.GameMode
import com.example.data.model.GameType
import com.example.data.model.MemoryCategory
import com.example.data.model.RoastIntensity
import com.example.data.model.Sm2Algorithm
import com.example.data.model.StudySituation
import com.example.data.model.TutorReply
import com.example.data.model.UserPreferences
import com.example.data.model.formatUtcDate
import com.example.data.seed.PracticeCatalog
import com.example.data.seed.SeedCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

class ChispaRepository(
    private val db: ChispaDatabase,
    val preferencesStore: PreferencesStore,
) {
    val readerDocumentHistoryDao = db.readerDocumentHistoryDao()
    val languagesFlow: Flow<List<UserLanguageEntity>> = db.userLanguageDao().observeAll()
    val memoriesFlow: Flow<List<TutorMemoryEntity>> = db.tutorMemoryDao().observeAll()
    val preferencesFlow: Flow<UserPreferences> = preferencesStore.preferencesFlow

    fun observeLessons(lang: String): Flow<List<StudyLessonEntity>> =
        db.studyLessonDao().observeForLanguage(lang)

    fun observeFlashcards(lang: String): Flow<List<FlashcardEntity>> =
        db.flashcardDao().observeForLanguage(lang)

    fun observeConversations(lang: String): Flow<List<ConversationEntity>> =
        db.conversationDao().observeForLanguage(lang)

    fun observeMessages(convId: Long): Flow<List<MessageEntity>> =
        db.messageDao().observeForConversation(convId)

    fun observeGameSessions(lang: String): Flow<List<GameSessionEntity>> =
        db.gameSessionDao().observeForLanguage(lang)

    fun observeGrammarTopics(lang: String): Flow<List<GrammarTopicEntity>> =
        db.grammarTopicDao().observeForLanguage(lang)

    fun observeGrammarSessions(lang: String): Flow<List<GrammarPracticeSessionEntity>> =
        db.grammarPracticeSessionDao().observeForLanguage(lang)

    fun observePhrasebook(lang: String): Flow<List<PhrasebookEntryEntity>> =
        db.phrasebookDao().observeForLanguage(lang)

    fun observeSituationHistory(lang: String): Flow<List<SituationHistoryEntity>> =
        db.situationHistoryDao().observeForLanguage(lang)

    suspend fun ensureInitialized() {
        val active = db.userLanguageDao().getActive()
        if (active == null) {
            val all = db.userLanguageDao().getAll()
            val target = all.firstOrNull() ?: UserLanguageEntity(
                code = DEFAULT_TARGET_CODE,
                cefrLevel = CefrLevel.A1.code,
                isActive = true,
            ).also { db.userLanguageDao().upsert(it) }
            if (!target.isActive) {
                db.userLanguageDao().setActive(target.code)
            }
            ensureSeedsForLanguage(target.code, CefrLevel.fromCode(target.cefrLevel))
        } else {
            ensureSeedsForLanguage(active.code, CefrLevel.fromCode(active.cefrLevel))
        }
    }

    suspend fun getActiveLanguage(): UserLanguageEntity {
        ensureInitialized()
        return db.userLanguageDao().getActive() ?: UserLanguageEntity(
            code = DEFAULT_TARGET_CODE,
            cefrLevel = CefrLevel.A1.code,
            isActive = true,
        )
    }

    suspend fun completeOnboarding(
        targetCode: String,
        level: CefrLevel,
        intensity: RoastIntensity,
        nativeCode: String,
    ) {
        preferencesStore.completeOnboarding(nativeCode, intensity)
        db.userLanguageDao().deactivateAll()
        val existing = db.userLanguageDao().getByCode(targetCode)
        val updated = (existing ?: UserLanguageEntity(code = targetCode, cefrLevel = level.code))
            .copy(cefrLevel = level.code, isActive = true)
        db.userLanguageDao().upsert(updated)
        db.studyLessonDao().deleteForLanguage(targetCode)
        db.studyLessonDao().insertAll(buildPlanLessons(targetCode, level))
        ensureSeedsForLanguage(targetCode, level)
    }

    suspend fun switchOrAddLanguage(code: String) {
        db.userLanguageDao().deactivateAll()
        val existing = db.userLanguageDao().getByCode(code)
        val target = (existing ?: UserLanguageEntity(code = code, cefrLevel = CefrLevel.A1.code))
            .copy(isActive = true)
        db.userLanguageDao().upsert(target)
        ensureSeedsForLanguage(code, CefrLevel.fromCode(target.cefrLevel))
    }

    private suspend fun ensureSeedsForLanguage(languageCode: String, level: CefrLevel) {
        if (db.studyLessonDao().countForLanguage(languageCode) == 0) {
            db.studyLessonDao().insertAll(buildPlanLessons(languageCode, level))
        }
        val today = Sm2Algorithm.todayUtcEpochDay()
        if (db.flashcardDao().countForLanguage(languageCode) == 0) {
            val cards = SeedCatalog.starterCardsFor(languageCode).map { draft ->
                FlashcardEntity(
                    studyLanguageCode = languageCode,
                    word = draft.word,
                    definition = draft.definition,
                    translation = draft.translation,
                    exampleSentence = draft.exampleSentence,
                    source = "starter",
                    interval = 0,
                    repetitions = 0,
                    easeFactor = 2.5,
                    nextReviewEpochDay = today,
                    suspended = false,
                    createdAt = System.currentTimeMillis(),
                )
            }
            db.flashcardDao().insertAll(cards)
        }
        if (db.grammarTopicDao().countForLanguage(languageCode) == 0) {
            val topics = PracticeCatalog.grammarTopics().map { tpl ->
                GrammarTopicEntity(
                    studyLanguageCode = languageCode,
                    slug = tpl.slug,
                    title = tpl.title,
                    category = tpl.category,
                    cefrLevel = tpl.cefrLevel.code,
                    summary = tpl.summary,
                )
            }
            db.grammarTopicDao().insertAll(topics)
        }
        if (db.phrasebookDao().countForLanguage(languageCode) == 0) {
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
            db.phrasebookDao().insertAll(entries)
        }
    }

    private fun buildPlanLessons(languageCode: String, level: CefrLevel): List<StudyLessonEntity> {
        val templates = SeedCatalog.planTemplatesForLevel(level)
        var day = 1
        return buildList {
            for (unit in templates) {
                unit.objectives.forEachIndexed { idx, objective ->
                    val lessonType = unit.lessonTypes.getOrNull(idx) ?: "speaking"
                    val capType = lessonType.replaceFirstChar { it.uppercase() }
                    add(
                        StudyLessonEntity(
                            studyLanguageCode = languageCode,
                            week = unit.unitNumber,
                            day = day++,
                            unitTitle = "Unit ${unit.unitNumber} · ${unit.title}",
                            title = "$capType: $objective",
                            lessonType = lessonType,
                            objectivesText = objective,
                            estimatedMinutes = if (lessonType == "speaking") 10 else 15,
                            isCompleted = false,
                        ),
                    )
                }
            }
        }
    }

    suspend fun awardXpAndStreak(languageCode: String, xpDelta: Int) {
        if (xpDelta <= 0) return
        val lang = db.userLanguageDao().getByCode(languageCode) ?: return
        val today = formatUtcDate(System.currentTimeMillis())
        val yesterday = formatUtcDate(System.currentTimeMillis() - 86_400_000L)
        val newStreak = when (lang.lastActiveDate) {
            today -> maxOf(1, lang.streakDays)
            yesterday -> lang.streakDays + 1
            else -> 1
        }
        db.userLanguageDao().upsert(
            lang.copy(
                xpTotal = lang.xpTotal + xpDelta,
                streakDays = newStreak,
                lastActiveDate = today,
            ),
        )
        preferencesStore.addSpendableXp(xpDelta)
    }

    suspend fun updateCefrLevel(languageCode: String, level: CefrLevel) {
        val lang = db.userLanguageDao().getByCode(languageCode) ?: return
        if (lang.cefrLevel != level.code) {
            db.userLanguageDao().upsert(lang.copy(cefrLevel = level.code))
        }
    }

    suspend fun getRecentMessages(conversationId: Long, limit: Int = 8): List<MessageEntity> =
        db.messageDao().getRecent(conversationId, limit).reversed()

    suspend fun getRecentMemories(limit: Int = 16): List<TutorMemoryEntity> =
        db.tutorMemoryDao().getRecent(limit)

    suspend fun getExpressionMemories(languageCode: String, limit: Int = 12): List<String> =
        coroutineScope {
            val phrasesDeferred = async {
                db.phrasebookDao().getRecent(languageCode, limit)
                    .map { entry ->
                        if (entry.translation.isNotBlank()) "\"${entry.phrase}\" (${entry.translation})" else "\"${entry.phrase}\""
                    }
            }
            val cardsDeferred = async {
                db.flashcardDao().getRecent(languageCode, limit)
                    .map { card ->
                        val label = card.word.trim()
                        val hint = card.translation.trim().takeIf { it.isNotEmpty() && !it.equals("Salvo do tutor", ignoreCase = true) }
                        if (hint != null) "\"$label\" ($hint)" else "\"$label\""
                    }
            }
            (phrasesDeferred.await() + cardsDeferred.await()).distinctBy { it.lowercase() }.take(limit)
        }

    suspend fun persistTutorTurn(
        conversationId: Long?,
        languageCode: String,
        userText: String,
        source: String,
        situation: StudySituation?,
        grammarContext: ActiveGrammarVoiceContext?,
        reply: TutorReply,
    ): Long {
        val now = System.currentTimeMillis()
        val existing = conversationId?.let { db.conversationDao().getById(it) }
        val convId = if (existing == null) {
            val title = situation?.title
                ?: grammarContext?.let { "Grammar · ${it.topicTitle}" }
                ?: userText.trim().take(36).ifEmpty { "Chispa Session" }
            db.conversationDao().insert(
                ConversationEntity(
                    studyLanguageCode = languageCode,
                    title = title,
                    source = source,
                    situationId = situation?.id,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        } else {
            db.conversationDao().update(existing.copy(updatedAt = now))
            existing.id
        }
        db.messageDao().insert(
            MessageEntity(
                conversationId = convId,
                role = "user",
                content = userText.trim(),
                createdAt = now,
            ),
        )
        db.messageDao().insert(
            MessageEntity(
                conversationId = convId,
                role = "assistant",
                content = reply.spokenText,
                correction = reply.correction,
                roast = reply.roast,
                nextChallenge = reply.nextChallenge,
                isPlaceholder = reply.isPlaceholder,
                createdAt = now + 1,
            ),
        )
        autoSaveExpressionMemory(languageCode, reply)
        awardXpAndStreak(languageCode, reply.xpAwarded)
        return convId
    }

    private suspend fun autoSaveExpressionMemory(languageCode: String, reply: TutorReply) {
        val suggested = reply.suggestedPhrase.trim().take(96)
        if (suggested.length < 3) return
        val wrong = reply.wrongPhrase.trim().take(64)
        val memoryText = if (wrong.isNotEmpty() && !wrong.equals(suggested, ignoreCase = true)) {
            "Expressão: \"$wrong\" -> \"$suggested\""
        } else {
            "Expressão: \"$suggested\""
        }
        val category = if (wrong.isNotEmpty()) MemoryCategory.RECURRING_ERROR else MemoryCategory.PROGRESS
        if (db.tutorMemoryDao().countByContent(memoryText) == 0) {
            db.tutorMemoryDao().insert(
                TutorMemoryEntity(
                    content = memoryText,
                    category = category.name,
                    studyLanguageCode = languageCode,
                ),
            )
        }
    }

    suspend fun createNewChat(languageCode: String): Long {
        val now = System.currentTimeMillis()
        return db.conversationDao().insert(
            ConversationEntity(
                studyLanguageCode = languageCode,
                title = "New Chat",
                source = "chat",
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun deleteConversation(convId: Long) {
        db.messageDao().deleteForConversation(convId)
        db.conversationDao().deleteById(convId)
    }

    suspend fun toggleLessonCompleted(lesson: StudyLessonEntity) {
        val nextCompleted = !lesson.isCompleted
        db.studyLessonDao().update(lesson.copy(isCompleted = nextCompleted))
        if (nextCompleted) {
            awardXpAndStreak(lesson.studyLanguageCode, 25)
        }
    }

    suspend fun completePlacementTest(languageCode: String, answers: Map<String, String>): CefrLevel {
        val level = SeedCatalog.scorePlacement(answers)
        val lang = db.userLanguageDao().getByCode(languageCode)
        if (lang != null) {
            db.userLanguageDao().upsert(lang.copy(cefrLevel = level.code))
        }
        db.studyLessonDao().deleteForLanguage(languageCode)
        db.studyLessonDao().insertAll(buildPlanLessons(languageCode, level))
        return level
    }

    suspend fun reviewCard(card: FlashcardEntity, quality: Int) {
        val sm2 = Sm2Algorithm.update(
            quality = quality,
            repetitions = card.repetitions,
            interval = card.interval,
            easeFactor = card.easeFactor,
        )
        db.flashcardDao().update(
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
        if (word.isBlank()) return
        db.flashcardDao().insert(
            FlashcardEntity(
                studyLanguageCode = languageCode,
                word = word.trim(),
                definition = definition.trim(),
                translation = translation.trim(),
                exampleSentence = exampleSentence.trim(),
                source = source,
                nextReviewEpochDay = Sm2Algorithm.todayUtcEpochDay(),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun addGeneratedFlashcards(languageCode: String, drafts: List<com.example.data.model.GeneratedCardDraft>, isPlaceholder: Boolean) {
        val today = Sm2Algorithm.todayUtcEpochDay()
        val now = System.currentTimeMillis()
        db.flashcardDao().insertAll(
            drafts.mapIndexed { idx, draft ->
                FlashcardEntity(
                    studyLanguageCode = languageCode,
                    word = draft.word,
                    definition = draft.definition,
                    translation = draft.translation,
                    exampleSentence = draft.exampleSentence,
                    source = if (isPlaceholder) "ai_sample" else "ai",
                    nextReviewEpochDay = today,
                    createdAt = now + idx,
                )
            },
        )
    }

    suspend fun toggleCardSuspended(card: FlashcardEntity) {
        db.flashcardDao().update(card.copy(suspended = !card.suspended))
    }

    suspend fun deleteCard(id: Long) {
        db.flashcardDao().deleteById(id)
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
        val earnedToday = db.gameSessionDao().getDailyXp(languageCode, today)
        val awarded = PracticeCatalog.calculateGameXp(score, earnedToday)
        val lang = db.userLanguageDao().getByCode(languageCode)
        db.gameSessionDao().insert(
            GameSessionEntity(
                studyLanguageCode = languageCode,
                gameType = gameType.id,
                mode = mode.id,
                cefrLevel = lang?.cefrLevel ?: CefrLevel.A1.code,
                score = score,
                maxScore = maxScore,
                xpAwarded = awarded,
                utcDate = today,
                detailsJson = detailsJson,
            ),
        )
        if (awarded > 0) {
            awardXpAndStreak(languageCode, awarded)
        }
        return awarded
    }

    suspend fun recordGrammarPractice(
        languageCode: String,
        topicSlug: String,
        topicTitle: String,
        cefrLevel: CefrLevel,
        score: Int,
        totalQuestions: Int,
    ) {
        val now = System.currentTimeMillis()
        db.grammarPracticeSessionDao().insert(
            GrammarPracticeSessionEntity(
                studyLanguageCode = languageCode,
                topicSlug = topicSlug,
                topicTitle = topicTitle,
                cefrLevel = cefrLevel.code,
                score = score,
                totalQuestions = totalQuestions,
                createdAt = now,
            ),
        )
        val existing = db.grammarTopicDao().getBySlug(languageCode, topicSlug)
        if (existing == null) {
            db.grammarTopicDao().insert(
                GrammarTopicEntity(
                    studyLanguageCode = languageCode,
                    slug = topicSlug,
                    title = topicTitle,
                    category = "Grammar",
                    cefrLevel = cefrLevel.code,
                    summary = "",
                    attemptsCount = totalQuestions,
                    correctCount = score,
                    completedSessions = 1,
                    lastPracticedAt = now,
                ),
            )
        } else {
            db.grammarTopicDao().update(
                existing.copy(
                    attemptsCount = existing.attemptsCount + totalQuestions,
                    correctCount = existing.correctCount + score,
                    completedSessions = existing.completedSessions + 1,
                    lastPracticedAt = now,
                ),
            )
        }
        awardXpAndStreak(languageCode, 10 + score * 2)
    }

    suspend fun addPhrasebookEntry(
        languageCode: String,
        phrase: String,
        translation: String,
        category: String,
        note: String,
    ) {
        if (phrase.isBlank()) return
        val level = db.userLanguageDao().getByCode(languageCode)?.cefrLevel ?: CefrLevel.A1.code
        db.phrasebookDao().insert(
            PhrasebookEntryEntity(
                studyLanguageCode = languageCode,
                phrase = phrase.trim(),
                translation = translation.trim(),
                category = category.trim().ifEmpty { "Everyday" },
                note = note.trim(),
                cefrLevel = level,
            ),
        )
    }

    suspend fun deletePhrasebookEntry(id: Long) {
        db.phrasebookDao().deleteById(id)
    }

    suspend fun addMemory(languageCode: String, content: String, category: MemoryCategory) {
        if (content.isBlank()) return
        db.tutorMemoryDao().insert(
            TutorMemoryEntity(
                content = content.trim(),
                category = category.name,
                studyLanguageCode = languageCode,
            ),
        )
    }

    suspend fun deleteMemory(id: Long) {
        db.tutorMemoryDao().deleteById(id)
    }

    suspend fun recordSituationStart(languageCode: String, situation: StudySituation) {
        db.situationHistoryDao().insert(
            SituationHistoryEntity(
                studyLanguageCode = languageCode,
                situationId = situation.id,
                situationTitle = situation.title,
                category = situation.category,
                turnsCount = 1,
            ),
        )
    }

    suspend fun getSyncSnapshot(activeLang: String): SyncPayload = SyncPayload(
        languages = db.userLanguageDao().getAll(),
        memories = db.tutorMemoryDao().getRecent(50),
        gameSessions = db.gameSessionDao().getRecentForSync(activeLang),
        grammarTopics = db.grammarTopicDao().getAll(),
        phrasebookEntries = db.phrasebookDao().getRecentForSync(),
        situationHistory = db.situationHistoryDao().getRecentForSync(),
    )

    data class SyncPayload(
        val languages: List<UserLanguageEntity>,
        val memories: List<TutorMemoryEntity>,
        val gameSessions: List<GameSessionEntity>,
        val grammarTopics: List<GrammarTopicEntity>,
        val phrasebookEntries: List<PhrasebookEntryEntity>,
        val situationHistory: List<SituationHistoryEntity>,
    )
}
