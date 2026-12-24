package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
        ReaderDocumentHistoryEntity::class,
    ],
    version = 2,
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
    abstract fun readerDocumentHistoryDao(): ReaderDocumentHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: ChispaDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reader_document_history` (
                        `documentKey` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `pdfPageCount` INTEGER NOT NULL,
                        `totalSourceChars` INTEGER NOT NULL,
                        `charsPerPartLimit` INTEGER NOT NULL,
                        `targetLanguageCode` TEXT NOT NULL,
                        `partsJson` TEXT NOT NULL,
                        `translatedPartCount` INTEGER NOT NULL,
                        `totalPartCount` INTEGER NOT NULL,
                        `activeLineIndex` INTEGER NOT NULL,
                        `currentPageIndex` INTEGER NOT NULL,
                        `isBackedUp` INTEGER NOT NULL,
                        `lastBackedUpAtMs` INTEGER,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`documentKey`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): ChispaDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChispaDatabase::class.java,
                    "chispa_db.sqlite",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
