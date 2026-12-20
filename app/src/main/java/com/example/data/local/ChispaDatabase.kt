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
    ],
    version = 2,
    exportSchema = false,
)
abstract class ChispaDatabase : RoomDatabase() {
    abstract fun dao(): ChispaDao

    companion object {
        @Volatile
        private var instance: ChispaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `game_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `studyLanguageCode` TEXT NOT NULL,
                        `gameType` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `cefrLevel` TEXT NOT NULL,
                        `score` INTEGER NOT NULL,
                        `maxScore` INTEGER NOT NULL,
                        `xpAwarded` INTEGER NOT NULL,
                        `utcDate` TEXT NOT NULL,
                        `detailsJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_game_sessions_studyLanguageCode` ON `game_sessions` (`studyLanguageCode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_game_sessions_createdAt` ON `game_sessions` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grammar_topics` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `studyLanguageCode` TEXT NOT NULL,
                        `slug` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `cefrLevel` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `attemptsCount` INTEGER NOT NULL,
                        `correctCount` INTEGER NOT NULL,
                        `completedSessions` INTEGER NOT NULL,
                        `lastPracticedAt` INTEGER
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_grammar_topics_studyLanguageCode_slug` ON `grammar_topics` (`studyLanguageCode`, `slug`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grammar_practice_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `studyLanguageCode` TEXT NOT NULL,
                        `topicSlug` TEXT NOT NULL,
                        `topicTitle` TEXT NOT NULL,
                        `cefrLevel` TEXT NOT NULL,
                        `score` INTEGER NOT NULL,
                        `totalQuestions` INTEGER NOT NULL,
                        `answersJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grammar_practice_sessions_studyLanguageCode` ON `grammar_practice_sessions` (`studyLanguageCode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grammar_practice_sessions_topicSlug` ON `grammar_practice_sessions` (`topicSlug`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `phrasebook_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `studyLanguageCode` TEXT NOT NULL,
                        `phrase` TEXT NOT NULL,
                        `translation` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `cefrLevel` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_phrasebook_entries_studyLanguageCode` ON `phrasebook_entries` (`studyLanguageCode`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `situation_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `studyLanguageCode` TEXT NOT NULL,
                        `situationId` TEXT NOT NULL,
                        `situationTitle` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `turnsCount` INTEGER NOT NULL,
                        `startedAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_situation_history_studyLanguageCode` ON `situation_history` (`studyLanguageCode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_situation_history_situationId` ON `situation_history` (`situationId`)")
            }
        }

        fun getInstance(context: Context): ChispaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChispaDatabase::class.java,
                    "chispa_local.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
