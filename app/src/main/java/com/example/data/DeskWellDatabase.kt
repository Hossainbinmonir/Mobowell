package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AppConfigEntity::class,
        ReminderEntity::class,
        MessageTemplateEntity::class,
        ReminderOccurrenceEntity::class,
        ReminderEventEntity::class,
        WaterEntryEntity::class,
        FocusSessionEntity::class,
        VoiceAssetEntity::class,
        AiChatMessageEntity::class,
        AiCoachSuggestionEntity::class,
        AiPostureReportEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class DeskWellDatabase : RoomDatabase() {
    abstract fun dao(): DeskWellDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_messages` (
                        `id` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `isError` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_chat_messages_createdAt` ON `ai_chat_messages` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_coach_suggestions` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `rationale` TEXT NOT NULL,
                        `actionKind` TEXT NOT NULL,
                        `targetReminderId` TEXT,
                        `targetCategory` TEXT,
                        `proposedIntervalMinutes` INTEGER,
                        `proposedFixedTime` TEXT,
                        `proposedWaterGoalMl` INTEGER,
                        `status` TEXT NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_coach_suggestions_createdAt` ON `ai_coach_suggestions` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_posture_reports` (
                        `id` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `score` INTEGER NOT NULL,
                        `findingsJson` TEXT NOT NULL,
                        `fixesJson` TEXT NOT NULL,
                        `recommendedCategory` TEXT,
                        `recommendedTip` TEXT,
                        `createdAt` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_posture_reports_createdAt` ON `ai_posture_reports` (`createdAt`)")
            }
        }

        fun build(context: Context): DeskWellDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                DeskWellDatabase::class.java,
                "deskwell.db",
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
