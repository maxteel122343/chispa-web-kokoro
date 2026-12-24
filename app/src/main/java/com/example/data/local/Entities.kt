package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_languages")
data class UserLanguageEntity(
    @PrimaryKey val code: String,
    val cefrLevel: String,
    val planWeeks: Int = 8,
    val daysPerWeek: Int = 4,
    val currentDay: Int = 1,
    val xpTotal: Int = 0,
    val streakDays: Int = 0,
    val lastActiveDate: String? = null,
    val isActive: Boolean = false,
)

@Entity(tableName = "study_lessons")
data class StudyLessonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val week: Int,
    val day: Int,
    val unitTitle: String,
    val title: String,
    val lessonType: String,
    val objectivesText: String,
    val estimatedMinutes: Int,
    val isCompleted: Boolean = false,
)

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val word: String,
    val definition: String,
    val translation: String,
    val exampleSentence: String,
    val source: String = "manual",
    val interval: Int = 0,
    val repetitions: Int = 0,
    val easeFactor: Double = 2.5,
    val nextReviewEpochDay: Long = 0,
    val suspended: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val title: String,
    val source: String = "chat",
    val situationId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String,
    val content: String,
    val correction: String = "",
    val roast: String = "",
    val nextChallenge: String = "",
    val isPlaceholder: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tutor_memories")
data class TutorMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val category: String,
    val studyLanguageCode: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "game_sessions")
data class GameSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val gameType: String,
    val mode: String,
    val cefrLevel: String,
    val score: Int,
    val maxScore: Int,
    val xpAwarded: Int,
    val utcDate: String,
    val detailsJson: String = "{}",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "grammar_topics")
data class GrammarTopicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val slug: String,
    val title: String,
    val category: String,
    val cefrLevel: String,
    val summary: String,
    val attemptsCount: Int = 0,
    val correctCount: Int = 0,
    val completedSessions: Int = 0,
    val lastPracticedAt: Long? = null,
)

@Entity(tableName = "grammar_sessions")
data class GrammarPracticeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val topicSlug: String,
    val topicTitle: String,
    val cefrLevel: String,
    val score: Int,
    val totalQuestions: Int,
    val answersJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "phrasebook_entries")
data class PhrasebookEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val phrase: String,
    val translation: String,
    val category: String,
    val note: String,
    val cefrLevel: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "situation_history")
data class SituationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val situationId: String,
    val situationTitle: String,
    val category: String,
    val turnsCount: Int = 1,
    val startedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "reader_document_history")
data class ReaderDocumentHistoryEntity(
    @PrimaryKey val documentKey: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val pdfPageCount: Int,
    val totalSourceChars: Int,
    val charsPerPartLimit: Int,
    val targetLanguageCode: String,
    val partsJson: String,
    val translatedPartCount: Int,
    val totalPartCount: Int,
    val activeLineIndex: Int = 0,
    val currentPageIndex: Int = 0,
    val isBackedUp: Boolean = false,
    val lastBackedUpAtMs: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)
