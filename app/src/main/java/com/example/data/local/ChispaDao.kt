package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChispaDao {
    // ── User Languages ──────────────────────────────────────────────────────
    @Query("SELECT * FROM user_languages ORDER BY isActive DESC, code ASC")
    fun observeLanguages(): Flow<List<UserLanguageEntity>>

    @Query("SELECT * FROM user_languages WHERE isActive = 1 LIMIT 1")
    fun observeActiveLanguage(): Flow<UserLanguageEntity?>

    @Query("SELECT * FROM user_languages WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveLanguage(): UserLanguageEntity?

    @Query("SELECT * FROM user_languages WHERE code = :code LIMIT 1")
    suspend fun getLanguage(code: String): UserLanguageEntity?

    @Query("SELECT * FROM user_languages ORDER BY code ASC")
    suspend fun getAllLanguages(): List<UserLanguageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLanguage(language: UserLanguageEntity)

    @Query("UPDATE user_languages SET isActive = 0")
    suspend fun deactivateAllLanguages()

    @Query("UPDATE user_languages SET isActive = 1 WHERE code = :code")
    suspend fun activateLanguage(code: String)

    // ── Study Lessons ───────────────────────────────────────────────────────
    @Query("SELECT * FROM study_lessons WHERE studyLanguageCode = :code ORDER BY week ASC, day ASC, id ASC")
    fun observeLessons(code: String): Flow<List<StudyLessonEntity>>

    @Query("SELECT COUNT(*) FROM study_lessons WHERE studyLanguageCode = :code")
    suspend fun countLessons(code: String): Int

    @Query("DELETE FROM study_lessons WHERE studyLanguageCode = :code")
    suspend fun deleteLessonsForLanguage(code: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(lessons: List<StudyLessonEntity>)

    @Query("UPDATE study_lessons SET isCompleted = :completed WHERE id = :id")
    suspend fun setLessonCompleted(id: Long, completed: Boolean)

    // ── Flashcards ──────────────────────────────────────────────────────────
    @Query("SELECT * FROM flashcards WHERE studyLanguageCode = :code ORDER BY createdAt DESC")
    fun observeFlashcards(code: String): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards WHERE studyLanguageCode = :code AND suspended = 0 AND nextReviewEpochDay <= :todayEpochDay ORDER BY nextReviewEpochDay ASC, id ASC")
    fun observeDueFlashcards(code: String, todayEpochDay: Long): Flow<List<FlashcardEntity>>

    @Query("SELECT COUNT(*) FROM flashcards WHERE studyLanguageCode = :code")
    suspend fun countFlashcards(code: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlashcard(card: FlashcardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlashcards(cards: List<FlashcardEntity>)

    @Update
    suspend fun updateFlashcard(card: FlashcardEntity)

    @Query("DELETE FROM flashcards WHERE id = :id")
    suspend fun deleteFlashcard(id: Long)

    // ── Conversations & Messages ────────────────────────────────────────────
    @Query("SELECT * FROM conversations WHERE studyLanguageCode = :code ORDER BY updatedAt DESC")
    fun observeConversations(code: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversation(id: Long): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Query("UPDATE conversations SET updatedAt = :timestamp WHERE id = :id")
    suspend fun touchConversation(id: Long, timestamp: Long)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(conversationId: Long)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: Long)

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC, id ASC")
    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC, id ASC")
    suspend fun getMessages(conversationId: Long): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity): Long

    // ── Global Tutor Memories ───────────────────────────────────────────────
    @Query("SELECT * FROM tutor_memories ORDER BY createdAt DESC")
    fun observeMemories(): Flow<List<TutorMemoryEntity>>

    @Query("SELECT * FROM tutor_memories ORDER BY createdAt DESC LIMIT 12")
    suspend fun getRecentMemories(): List<TutorMemoryEntity>

    @Query("SELECT * FROM tutor_memories ORDER BY createdAt DESC")
    suspend fun getAllMemories(): List<TutorMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: TutorMemoryEntity): Long

    @Query("DELETE FROM tutor_memories WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    // ── Game Sessions ───────────────────────────────────────────────────────
    @Query("SELECT * FROM game_sessions WHERE studyLanguageCode = :code ORDER BY createdAt DESC")
    fun observeGameSessions(code: String): Flow<List<GameSessionEntity>>

    @Query("SELECT * FROM game_sessions ORDER BY createdAt DESC")
    suspend fun getAllGameSessions(): List<GameSessionEntity>

    @Query("SELECT COALESCE(SUM(xpAwarded), 0) FROM game_sessions WHERE studyLanguageCode = :code AND utcDate = :utcDate")
    suspend fun getDailyGameXp(code: String, utcDate: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGameSession(session: GameSessionEntity): Long

    // ── Grammar Topics & Practice Sessions ──────────────────────────────────
    @Query("SELECT * FROM grammar_topics WHERE studyLanguageCode = :code ORDER BY cefrLevel ASC, title ASC")
    fun observeGrammarTopics(code: String): Flow<List<GrammarTopicEntity>>

    @Query("SELECT * FROM grammar_topics WHERE studyLanguageCode = :code AND slug = :slug LIMIT 1")
    suspend fun getGrammarTopic(code: String, slug: String): GrammarTopicEntity?

    @Query("SELECT * FROM grammar_topics ORDER BY studyLanguageCode ASC, slug ASC")
    suspend fun getAllGrammarTopics(): List<GrammarTopicEntity>

    @Query("SELECT COUNT(*) FROM grammar_topics WHERE studyLanguageCode = :code")
    suspend fun countGrammarTopics(code: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGrammarTopic(topic: GrammarTopicEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGrammarTopics(topics: List<GrammarTopicEntity>)

    @Query("SELECT * FROM grammar_practice_sessions WHERE studyLanguageCode = :code ORDER BY createdAt DESC")
    fun observeGrammarSessions(code: String): Flow<List<GrammarPracticeSessionEntity>>

    @Query("SELECT * FROM grammar_practice_sessions ORDER BY createdAt DESC")
    suspend fun getAllGrammarSessions(): List<GrammarPracticeSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrammarSession(session: GrammarPracticeSessionEntity): Long

    // ── Phrasebook ──────────────────────────────────────────────────────────
    @Query("SELECT * FROM phrasebook_entries WHERE studyLanguageCode = :code ORDER BY createdAt DESC")
    fun observePhrasebook(code: String): Flow<List<PhrasebookEntryEntity>>

    @Query("SELECT * FROM phrasebook_entries ORDER BY createdAt DESC")
    suspend fun getAllPhrasebookEntries(): List<PhrasebookEntryEntity>

    @Query("SELECT COUNT(*) FROM phrasebook_entries WHERE studyLanguageCode = :code")
    suspend fun countPhrasebook(code: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhrasebookEntry(entry: PhrasebookEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPhrasebookEntries(entries: List<PhrasebookEntryEntity>)

    @Query("DELETE FROM phrasebook_entries WHERE id = :id")
    suspend fun deletePhrasebookEntry(id: Long)

    // ── Situation History ───────────────────────────────────────────────────
    @Query("SELECT * FROM situation_history WHERE studyLanguageCode = :code ORDER BY startedAt DESC")
    fun observeSituationHistory(code: String): Flow<List<SituationHistoryEntity>>

    @Query("SELECT * FROM situation_history ORDER BY startedAt DESC")
    suspend fun getAllSituationHistory(): List<SituationHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSituationHistory(entry: SituationHistoryEntity): Long

    @Query("UPDATE situation_history SET turnsCount = turnsCount + 1 WHERE id = :id")
    suspend fun incrementSituationTurns(id: Long)
}
