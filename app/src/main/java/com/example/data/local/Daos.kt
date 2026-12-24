package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserLanguageDao {
    @Query("SELECT * FROM user_languages ORDER BY isActive DESC, code ASC")
    fun observeAll(): Flow<List<UserLanguageEntity>>

    @Query("SELECT * FROM user_languages")
    suspend fun getAll(): List<UserLanguageEntity>

    @Query("SELECT * FROM user_languages WHERE code = :code LIMIT 1")
    suspend fun getByCode(code: String): UserLanguageEntity?

    @Query("SELECT * FROM user_languages WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): UserLanguageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: UserLanguageEntity)

    @Query("UPDATE user_languages SET isActive = 0")
    suspend fun deactivateAll()

    @Query("UPDATE user_languages SET isActive = (code = :code)")
    suspend fun setActive(code: String)
}

@Dao
interface StudyLessonDao {
    @Query("SELECT * FROM study_lessons WHERE studyLanguageCode = :lang ORDER BY day ASC")
    fun observeForLanguage(lang: String): Flow<List<StudyLessonEntity>>

    @Query("SELECT COUNT(*) FROM study_lessons WHERE studyLanguageCode = :lang")
    suspend fun countForLanguage(lang: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<StudyLessonEntity>)

    @Update
    suspend fun update(lesson: StudyLessonEntity)

    @Query("DELETE FROM study_lessons WHERE studyLanguageCode = :lang")
    suspend fun deleteForLanguage(lang: String)
}

@Dao
interface FlashcardDao {
    @Query("SELECT * FROM flashcards WHERE studyLanguageCode = :lang ORDER BY createdAt DESC")
    fun observeForLanguage(lang: String): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards WHERE studyLanguageCode = :lang AND suspended = 0 ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecent(lang: String, limit: Int = 12): List<FlashcardEntity>

    @Query("SELECT COUNT(*) FROM flashcards WHERE studyLanguageCode = :lang")
    suspend fun countForLanguage(lang: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(card: FlashcardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cards: List<FlashcardEntity>)

    @Update
    suspend fun update(card: FlashcardEntity)

    @Query("DELETE FROM flashcards WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations WHERE studyLanguageCode = :lang ORDER BY updatedAt DESC")
    fun observeForLanguage(lang: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conv: ConversationEntity): Long

    @Update
    suspend fun update(conv: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :convId ORDER BY createdAt ASC")
    fun observeForConversation(convId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :convId ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecent(convId: Long, limit: Int): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity): Long

    @Query("DELETE FROM messages WHERE conversationId = :convId")
    suspend fun deleteForConversation(convId: Long)
}

@Dao
interface TutorMemoryDao {
    @Query("SELECT * FROM tutor_memories ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TutorMemoryEntity>>

    @Query("SELECT * FROM tutor_memories ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 10): List<TutorMemoryEntity>

    @Query("SELECT COUNT(*) FROM tutor_memories WHERE LOWER(content) = LOWER(:content)")
    suspend fun countByContent(content: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memory: TutorMemoryEntity): Long

    @Query("DELETE FROM tutor_memories WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface GameSessionDao {
    @Query("SELECT * FROM game_sessions WHERE studyLanguageCode = :lang ORDER BY createdAt DESC")
    fun observeForLanguage(lang: String): Flow<List<GameSessionEntity>>

    @Query("SELECT COALESCE(SUM(xpAwarded), 0) FROM game_sessions WHERE studyLanguageCode = :lang AND utcDate = :utcDate")
    suspend fun getDailyXp(lang: String, utcDate: String): Int

    @Query("SELECT * FROM game_sessions WHERE studyLanguageCode = :lang ORDER BY createdAt DESC LIMIT 20")
    suspend fun getRecentForSync(lang: String): List<GameSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: GameSessionEntity): Long
}

@Dao
interface GrammarTopicDao {
    @Query("SELECT * FROM grammar_topics WHERE studyLanguageCode = :lang ORDER BY id ASC")
    fun observeForLanguage(lang: String): Flow<List<GrammarTopicEntity>>

    @Query("SELECT COUNT(*) FROM grammar_topics WHERE studyLanguageCode = :lang")
    suspend fun countForLanguage(lang: String): Int

    @Query("SELECT * FROM grammar_topics WHERE studyLanguageCode = :lang AND slug = :slug LIMIT 1")
    suspend fun getBySlug(lang: String, slug: String): GrammarTopicEntity?

    @Query("SELECT * FROM grammar_topics")
    suspend fun getAll(): List<GrammarTopicEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(topic: GrammarTopicEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(topics: List<GrammarTopicEntity>)

    @Update
    suspend fun update(topic: GrammarTopicEntity)
}

@Dao
interface GrammarPracticeSessionDao {
    @Query("SELECT * FROM grammar_sessions WHERE studyLanguageCode = :lang ORDER BY createdAt DESC")
    fun observeForLanguage(lang: String): Flow<List<GrammarPracticeSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: GrammarPracticeSessionEntity): Long
}

@Dao
interface PhrasebookDao {
    @Query("SELECT * FROM phrasebook_entries WHERE studyLanguageCode = :lang ORDER BY createdAt DESC")
    fun observeForLanguage(lang: String): Flow<List<PhrasebookEntryEntity>>

    @Query("SELECT * FROM phrasebook_entries WHERE studyLanguageCode = :lang ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecent(lang: String, limit: Int = 12): List<PhrasebookEntryEntity>

    @Query("SELECT COUNT(*) FROM phrasebook_entries WHERE studyLanguageCode = :lang")
    suspend fun countForLanguage(lang: String): Int

    @Query("SELECT * FROM phrasebook_entries ORDER BY createdAt DESC LIMIT 30")
    suspend fun getRecentForSync(): List<PhrasebookEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: PhrasebookEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<PhrasebookEntryEntity>)

    @Query("DELETE FROM phrasebook_entries WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SituationHistoryDao {
    @Query("SELECT * FROM situation_history WHERE studyLanguageCode = :lang ORDER BY startedAt DESC")
    fun observeForLanguage(lang: String): Flow<List<SituationHistoryEntity>>

    @Query("SELECT * FROM situation_history ORDER BY startedAt DESC LIMIT 20")
    suspend fun getRecentForSync(): List<SituationHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SituationHistoryEntity): Long
}

data class ReaderDocumentHistorySummary(
    val documentKey: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val pdfPageCount: Int,
    val totalSourceChars: Int,
    val charsPerPartLimit: Int,
    val targetLanguageCode: String,
    val translatedPartCount: Int,
    val totalPartCount: Int,
    val activeLineIndex: Int,
    val currentPageIndex: Int,
    val isBackedUp: Boolean,
    val lastBackedUpAtMs: Long?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Dao
interface ReaderDocumentHistoryDao {
    @Query(
        "SELECT documentKey, fileName, fileSizeBytes, pdfPageCount, totalSourceChars, " +
            "charsPerPartLimit, targetLanguageCode, translatedPartCount, totalPartCount, " +
            "activeLineIndex, currentPageIndex, isBackedUp, lastBackedUpAtMs, createdAtMs, updatedAtMs " +
            "FROM reader_document_history ORDER BY updatedAtMs DESC",
    )
    fun observeSummaries(): Flow<List<ReaderDocumentHistorySummary>>

    @Query("SELECT * FROM reader_document_history ORDER BY updatedAtMs DESC")
    suspend fun getAll(): List<ReaderDocumentHistoryEntity>

    @Query("SELECT * FROM reader_document_history WHERE documentKey = :documentKey LIMIT 1")
    suspend fun getByKey(documentKey: String): ReaderDocumentHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(doc: ReaderDocumentHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(docs: List<ReaderDocumentHistoryEntity>)

    @Query(
        "UPDATE reader_document_history SET activeLineIndex = :activeLineIndex, currentPageIndex = :currentPageIndex WHERE documentKey = :documentKey",
    )
    suspend fun updatePosition(documentKey: String, activeLineIndex: Int, currentPageIndex: Int)

    @Query("DELETE FROM reader_document_history WHERE documentKey = :documentKey")
    suspend fun deleteByKey(documentKey: String)

    @Query(
        "UPDATE reader_document_history SET isBackedUp = 1, lastBackedUpAtMs = :backedUpAtMs WHERE documentKey = :documentKey",
    )
    suspend fun markBackedUp(documentKey: String, backedUpAtMs: Long)
}
