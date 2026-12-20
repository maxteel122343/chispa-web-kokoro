package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_languages")
data class UserLanguageEntity(
    @PrimaryKey val code: String,
    val cefrLevel: String = "A1",
    val planWeeks: Int = 8,
    val daysPerWeek: Int = 4,
    val currentDay: Int = 1,
    val xpTotal: Int = 0,
    val streakDays: Int = 0,
    val lastActiveDate: String? = null,
    val isActive: Boolean = false,
)

@Entity(
    tableName = "study_lessons",
    indices = [Index("studyLanguageCode")],
)
data class StudyLessonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val week: Int,
    val day: Int,
    val unitTitle: String,
    val title: String,
    val lessonType: String,
    val objectivesText: String,
    val estimatedMinutes: Int = 15,
    val isCompleted: Boolean = false,
)

@Entity(
    tableName = "flashcards",
    indices = [Index("studyLanguageCode")],
)
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val word: String,
    val definition: String,
    val translation: String,
    val exampleSentence: String,
    val source: String = "starter",
    val interval: Int = 0,
    val repetitions: Int = 0,
    val easeFactor: Double = 2.5,
    val nextReviewEpochDay: Long = 0L,
    val suspended: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "conversations",
    indices = [Index("studyLanguageCode")],
)
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val title: String,
    val source: String = "voice",
    val situationId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "messages",
    indices = [Index("conversationId")],
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String, // "user" | "assistant"
    val content: String,
    val correction: String = "",
    val roast: String = "",
    val nextChallenge: String = "",
    val isPlaceholder: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tutor_memories")
data class TutorMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val category: String, // RECURRING_ERROR | TOPIC | PROGRESS | PREFERENCE
    val studyLanguageCode: String, // provenance only; memories are global per user
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "game_sessions",
    indices = [Index("studyLanguageCode"), Index("createdAt")],
)
data class GameSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val gameType: String, // detective | sentence_order | vocabulary_pairs
    val mode: String = "free", // free | review | prepare
    val cefrLevel: String = "A1",
    val score: Int = 0,
    val maxScore: Int = 5,
    val xpAwarded: Int = 0,
    val utcDate: String = "",
    val detailsJson: String = "{}",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "grammar_topics",
    indices = [Index(value = ["studyLanguageCode", "slug"], unique = true)],
)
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

@Entity(
    tableName = "grammar_practice_sessions",
    indices = [Index("studyLanguageCode"), Index("topicSlug")],
)
data class GrammarPracticeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val topicSlug: String,
    val topicTitle: String,
    val cefrLevel: String,
    val score: Int,
    val totalQuestions: Int = 5,
    val answersJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "phrasebook_entries",
    indices = [Index("studyLanguageCode")],
)
data class PhrasebookEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val phrase: String,
    val translation: String,
    val category: String = "Everyday",
    val note: String = "",
    val cefrLevel: String = "A1",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "situation_history",
    indices = [Index("studyLanguageCode"), Index("situationId")],
)
data class SituationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studyLanguageCode: String,
    val situationId: String,
    val situationTitle: String,
    val category: String,
    val turnsCount: Int = 0,
    val startedAt: Long = System.currentTimeMillis(),
)
