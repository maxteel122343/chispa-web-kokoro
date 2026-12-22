package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserLanguageEntity::class,
        StudyLessonEntity::class,
        FlashcardEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        TutorMemoryEntity::class,
        GameSessionEntity::class,
        GrammarTopicEntity::class,
        GrammarPracticeSessionEntity::class,
        PhrasebookEntryEntity::class,
        SituationHistoryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ChispaDatabase : RoomDatabase() {
    abstract fun userLanguageDao(): UserLanguageDao
    abstract fun studyLessonDao(): StudyLessonDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun tutorMemoryDao(): TutorMemoryDao
    abstract fun gameSessionDao(): GameSessionDao
    abstract fun grammarTopicDao(): GrammarTopicDao
    abstract fun grammarPracticeSessionDao(): GrammarPracticeSessionDao
    abstract fun phrasebookDao(): PhrasebookDao
    abstract fun situationHistoryDao(): SituationHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: ChispaDatabase? = null

        fun getInstance(context: Context): ChispaDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChispaDatabase::class.java,
                    "chispa_db.sqlite",
                ).build().also { INSTANCE = it }
            }
    }
}
