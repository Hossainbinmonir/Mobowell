package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
    ],
    version = 1,
    exportSchema = false,
)
abstract class DeskWellDatabase : RoomDatabase() {
    abstract fun dao(): DeskWellDao

    companion object {
        fun build(context: Context): DeskWellDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                DeskWellDatabase::class.java,
                "deskwell.db",
            ).build()
    }
}
