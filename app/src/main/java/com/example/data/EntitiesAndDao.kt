package com.example.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "app_config")
data class AppConfigEntity(
    @PrimaryKey val key: String,
    val json: String,
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val enabled: Boolean,
    val json: String,
    val updatedAt: String,
)

@Entity(tableName = "message_templates")
data class MessageTemplateEntity(
    @PrimaryKey val id: String,
    val category: String,
    val language: String,
    val text: String,
    val sortOrder: Int,
    val builtIn: Boolean,
)

@Entity(tableName = "reminder_occurrences")
data class ReminderOccurrenceEntity(
    @PrimaryKey val occurrenceId: String,
    val reminderId: String,
    val scheduledAt: String,
    val timeZone: String,
    val status: String,
)

@Entity(
    tableName = "reminder_events",
    indices = [
        Index(value = ["at"]),
        Index(value = ["occurrenceId", "action"], unique = true),
    ],
)
data class ReminderEventEntity(
    @PrimaryKey val id: String,
    val occurrenceId: String,
    val reminderId: String,
    val category: String,
    val action: String,
    val scheduledAt: String,
    val at: String,
    val timeZone: String,
    val detail: String?,
)

@Entity(tableName = "water_entries", indices = [Index(value = ["at"])])
data class WaterEntryEntity(
    @PrimaryKey val id: String,
    val ml: Int,
    val at: String,
    val timeZone: String,
)

@Entity(tableName = "focus_sessions", indices = [Index(value = ["startedAt"])])
data class FocusSessionEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val startedAt: String,
    val endsAt: String,
    val endedAt: String?,
)

@Entity(tableName = "voice_assets")
data class VoiceAssetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val mime: String,
    val bytes: Long,
    val durationSec: Double?,
    val createdAt: String,
    val fileName: String,
)

@Entity(tableName = "ai_chat_messages", indices = [Index(value = ["createdAt"])])
data class AiChatMessageEntity(
    @PrimaryKey val id: String,
    val role: String,
    val text: String,
    val language: String,
    val createdAt: String,
    val isError: Boolean = false,
)

@Entity(tableName = "ai_coach_suggestions", indices = [Index(value = ["createdAt"])])
data class AiCoachSuggestionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String,
    val rationale: String,
    val actionKind: String,
    val targetReminderId: String?,
    val targetCategory: String?,
    val proposedIntervalMinutes: Int?,
    val proposedFixedTime: String?,
    val proposedWaterGoalMl: Int?,
    val status: String,
    val createdAt: String,
)

@Entity(tableName = "ai_posture_reports", indices = [Index(value = ["createdAt"])])
data class AiPostureReportEntity(
    @PrimaryKey val id: String,
    val summary: String,
    val score: Int,
    val findingsJson: String,
    val fixesJson: String,
    val recommendedCategory: String?,
    val recommendedTip: String?,
    val createdAt: String,
)

@Dao
interface DeskWellDao {
    @Query("SELECT json FROM app_config WHERE `key` = :key")
    fun observeConfig(key: String): Flow<String?>

    @Query("SELECT json FROM app_config WHERE `key` = :key")
    suspend fun getConfig(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putConfig(entity: AppConfigEntity)

    @Query("SELECT * FROM reminders")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun listReminders(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(entity: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminders(entities: List<ReminderEntity>)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: String)

    @Query("DELETE FROM reminders")
    suspend fun clearReminders()

    @Query("SELECT * FROM message_templates ORDER BY sortOrder ASC")
    fun observeTemplates(): Flow<List<MessageTemplateEntity>>

    @Query("SELECT * FROM message_templates ORDER BY sortOrder ASC")
    suspend fun listTemplates(): List<MessageTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(entity: MessageTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplates(entities: List<MessageTemplateEntity>)

    @Query("DELETE FROM message_templates WHERE id = :id")
    suspend fun deleteTemplate(id: String)

    @Query("DELETE FROM message_templates")
    suspend fun clearTemplates()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOccurrenceIgnore(entity: ReminderOccurrenceEntity): Long

    @Query("UPDATE reminder_occurrences SET status = :status WHERE occurrenceId = :occurrenceId")
    suspend fun updateOccurrenceStatus(occurrenceId: String, status: String)

    @Query("SELECT occurrenceId FROM reminder_occurrences WHERE scheduledAt >= :sinceIso")
    suspend fun deliveredSince(sinceIso: String): List<String>

    @Query("SELECT * FROM reminder_events WHERE at >= :sinceIso ORDER BY at ASC")
    fun observeEventsSince(sinceIso: String): Flow<List<ReminderEventEntity>>

    @Query("SELECT * FROM reminder_events ORDER BY at ASC")
    suspend fun listAllEvents(): List<ReminderEventEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEventIgnore(entity: ReminderEventEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEventsIgnore(entities: List<ReminderEventEntity>)

    @Query("DELETE FROM reminder_events")
    suspend fun clearEvents()

    @Query("DELETE FROM reminder_occurrences")
    suspend fun clearOccurrences()

    @Query("SELECT * FROM water_entries WHERE at >= :sinceIso ORDER BY at ASC")
    fun observeWaterSince(sinceIso: String): Flow<List<WaterEntryEntity>>

    @Query("SELECT * FROM water_entries ORDER BY at ASC")
    suspend fun listAllWater(): List<WaterEntryEntity>

    @Query("SELECT * FROM water_entries WHERE at >= :dayStartIso AND at < :dayEndIso ORDER BY at DESC LIMIT 1")
    suspend fun latestWaterInRange(dayStartIso: String, dayEndIso: String): WaterEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWater(entity: WaterEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaters(entities: List<WaterEntryEntity>)

    @Query("DELETE FROM water_entries WHERE id = :id")
    suspend fun deleteWater(id: String)

    @Query("DELETE FROM water_entries")
    suspend fun clearWater()

    @Query("SELECT * FROM focus_sessions WHERE startedAt >= :sinceIso ORDER BY startedAt ASC")
    fun observeFocusSince(sinceIso: String): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startedAt ASC")
    suspend fun listAllFocus(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFocus(entity: FocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSessions(entities: List<FocusSessionEntity>)

    @Query("UPDATE focus_sessions SET endedAt = :endedAt WHERE endedAt IS NULL")
    suspend fun endOpenFocusSessions(endedAt: String)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearFocus()

    @Query("SELECT * FROM voice_assets ORDER BY createdAt DESC")
    fun observeVoiceAssets(): Flow<List<VoiceAssetEntity>>

    @Query("SELECT * FROM voice_assets ORDER BY createdAt DESC")
    suspend fun listVoiceAssets(): List<VoiceAssetEntity>

    @Query("SELECT * FROM voice_assets WHERE id = :id")
    suspend fun getVoiceAsset(id: String): VoiceAssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVoiceAsset(entity: VoiceAssetEntity)

    @Query("UPDATE voice_assets SET name = :name WHERE id = :id")
    suspend fun renameVoiceAsset(id: String, name: String)

    @Query("DELETE FROM voice_assets WHERE id = :id")
    suspend fun deleteVoiceAsset(id: String)

    @Transaction
    suspend fun clearAllHistory() {
        clearEvents()
        clearOccurrences()
        clearWater()
        clearFocus()
    }

    @Transaction
    suspend fun importAll(
        settingsConfig: AppConfigEntity,
        reminders: List<ReminderEntity>,
        templates: List<MessageTemplateEntity>,
        events: List<ReminderEventEntity>?,
        water: List<WaterEntryEntity>?,
        focus: List<FocusSessionEntity>?,
    ) {
        putConfig(settingsConfig)
        clearReminders()
        upsertReminders(reminders)
        clearTemplates()
        upsertTemplates(templates)
        if (events != null && water != null && focus != null) {
            clearEvents()
            clearOccurrences()
            clearWater()
            clearFocus()
            insertEventsIgnore(events)
            insertWaters(water)
            insertFocusSessions(focus)
        }
    }

    @Query("SELECT * FROM ai_chat_messages ORDER BY createdAt ASC")
    fun observeAiChatMessages(): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages ORDER BY createdAt ASC")
    suspend fun listAiChatMessages(): List<AiChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiChatMessage(entity: AiChatMessageEntity)

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAiChatMessages()

    @Query("SELECT * FROM ai_coach_suggestions ORDER BY createdAt DESC")
    fun observeAiCoachSuggestions(): Flow<List<AiCoachSuggestionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiCoachSuggestions(entities: List<AiCoachSuggestionEntity>)

    @Query("UPDATE ai_coach_suggestions SET status = :status WHERE id = :id")
    suspend fun updateAiSuggestionStatus(id: String, status: String)

    @Query("DELETE FROM ai_coach_suggestions WHERE status = 'PENDING'")
    suspend fun clearPendingAiSuggestions()

    @Query("SELECT * FROM ai_posture_reports ORDER BY createdAt DESC LIMIT 10")
    fun observeAiPostureReports(): Flow<List<AiPostureReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiPostureReport(entity: AiPostureReportEntity)
}
