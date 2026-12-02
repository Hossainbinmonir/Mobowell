package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.domain.AiChatMessage
import com.example.domain.AiCoachInsightHeadline
import com.example.domain.AiCoachSuggestion
import com.example.domain.AiPostureReport
import com.example.domain.AiSuggestionActionKind
import com.example.domain.AiSuggestionStatus
import com.example.domain.AudioLimits
import com.example.domain.BackupAudioItem
import com.example.domain.BackupHistory
import com.example.domain.BackupPayload
import com.example.domain.Brand
import com.example.domain.Category
import com.example.domain.EventAction
import com.example.domain.FocusKind
import com.example.domain.FocusSession
import com.example.domain.FocusState
import com.example.domain.Language
import com.example.domain.MessageTemplate
import com.example.domain.Reminder
import com.example.domain.ReminderEvent
import com.example.domain.RuntimeState
import com.example.domain.Settings
import com.example.domain.VoiceAsset
import com.example.domain.WaterEntry
import com.example.domain.addDays
import com.example.domain.defaultReminders
import com.example.domain.defaultSettings
import com.example.domain.defaultTemplates
import com.example.domain.deskWellJson
import com.example.domain.localDate
import com.example.domain.newUuid
import com.example.domain.nowIso
import com.example.domain.sealBackup
import com.example.domain.sniffAudio
import com.example.domain.startOfLocalDay
import com.example.domain.systemTimeZone
import com.example.domain.toIso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class DeskWellRepository(
    private val context: Context,
    private val dao: DeskWellDao,
) {
    private val audioDir: File = File(context.filesDir, "audio").apply { mkdirs() }
    private val backupsDir: File = File(context.filesDir, "backups").apply { mkdirs() }

    val settingsFlow: Flow<Settings?> = dao.observeConfig(KEY_SETTINGS).map { raw ->
        raw?.let { runCatching { deskWellJson.decodeFromString(Settings.serializer(), it) }.getOrNull() }
    }

    val stateFlow: Flow<RuntimeState> = dao.observeConfig(KEY_STATE).map { raw ->
        raw?.let { runCatching { deskWellJson.decodeFromString(RuntimeState.serializer(), it) }.getOrNull() }
            ?: RuntimeState()
    }

    val remindersFlow: Flow<List<Reminder>> = dao.observeReminders().map { rows ->
        rows.mapNotNull { runCatching { deskWellJson.decodeFromString(Reminder.serializer(), it.json) }.getOrNull() }
            .sortedBy { it.createdAt }
    }

    val templatesFlow: Flow<List<MessageTemplate>> = dao.observeTemplates().map { rows ->
        rows.mapNotNull { it.toDomain() }
    }

    val voiceAssetsFlow: Flow<List<VoiceAsset>> = dao.observeVoiceAssets().map { rows ->
        rows.map { it.toDomain() }
    }

    fun observeEventsSince(sinceIso: String): Flow<List<ReminderEvent>> =
        dao.observeEventsSince(sinceIso).map { rows -> rows.mapNotNull { it.toDomain() } }

    fun observeWaterSince(sinceIso: String): Flow<List<WaterEntry>> =
        dao.observeWaterSince(sinceIso).map { rows -> rows.map { it.toDomain() } }

    fun observeFocusSince(sinceIso: String): Flow<List<FocusSession>> =
        dao.observeFocusSince(sinceIso).map { rows -> rows.mapNotNull { it.toDomain() } }

    val aiChatMessagesFlow: Flow<List<AiChatMessage>> = dao.observeAiChatMessages().map { rows ->
        rows.map { it.toDomain() }
    }

    val aiCoachSuggestionsFlow: Flow<List<AiCoachSuggestion>> = dao.observeAiCoachSuggestions().map { rows ->
        rows.map { it.toDomain() }
    }

    val aiPostureReportsFlow: Flow<List<AiPostureReport>> = dao.observeAiPostureReports().map { rows ->
        rows.map { it.toDomain() }
    }

    val aiInsightHeadlineFlow: Flow<AiCoachInsightHeadline?> = dao.observeConfig(KEY_AI_HEADLINE).map { raw ->
        raw?.let { runCatching { deskWellJson.decodeFromString(AiHeadlineCache.serializer(), it) }.getOrNull() }
            ?.let { AiCoachInsightHeadline(it.headline, it.body, it.updatedAt) }
    }

    suspend fun seedDefaultsIfNeeded() {
        if (dao.getConfig(KEY_SETTINGS) != null) return
        val now = nowIso()
        val settings = defaultSettings(now).copy(lastSeenTimeZone = systemTimeZone())
        saveSettings(settings)
        if (dao.listReminders().isEmpty()) {
            dao.upsertReminders(defaultReminders(now).map { it.toEntity() })
        }
        if (dao.listTemplates().isEmpty()) {
            dao.upsertTemplates(defaultTemplates().map { it.toEntity() })
        }
        if (dao.getConfig(KEY_STATE) == null) {
            saveState(RuntimeState())
        }
    }

    suspend fun getSettings(): Settings {
        val raw = dao.getConfig(KEY_SETTINGS)
        return raw?.let { runCatching { deskWellJson.decodeFromString(Settings.serializer(), it) }.getOrNull() }
            ?: defaultSettings(nowIso()).also { saveSettings(it) }
    }

    suspend fun saveSettings(settings: Settings) {
        val json = deskWellJson.encodeToString(Settings.serializer(), settings)
        dao.putConfig(AppConfigEntity(KEY_SETTINGS, json))
    }

    suspend fun getState(): RuntimeState {
        val raw = dao.getConfig(KEY_STATE)
        return raw?.let { runCatching { deskWellJson.decodeFromString(RuntimeState.serializer(), it) }.getOrNull() }
            ?: RuntimeState()
    }

    suspend fun saveState(state: RuntimeState) {
        val json = deskWellJson.encodeToString(RuntimeState.serializer(), state)
        dao.putConfig(AppConfigEntity(KEY_STATE, json))
    }

    suspend fun listReminders(): List<Reminder> =
        dao.listReminders().mapNotNull { runCatching { deskWellJson.decodeFromString(Reminder.serializer(), it.json) }.getOrNull() }

    suspend fun saveReminder(reminder: Reminder) {
        dao.upsertReminder(reminder.toEntity())
    }

    suspend fun deleteReminder(id: String) {
        dao.deleteReminder(id)
    }

    suspend fun listTemplates(): List<MessageTemplate> =
        dao.listTemplates().mapNotNull { it.toDomain() }

    suspend fun saveTemplate(template: MessageTemplate) {
        dao.upsertTemplate(template.toEntity())
    }

    suspend fun deleteTemplate(id: String) {
        dao.deleteTemplate(id)
    }

    suspend fun deliveredSince(sinceIso: String): Set<String> =
        dao.deliveredSince(sinceIso).toHashSet()

    suspend fun recordOccurrenceIfFresh(
        occurrenceId: String,
        reminderId: String,
        scheduledAt: String,
        timeZone: String,
        status: String,
    ): Boolean {
        val rowId = dao.insertOccurrenceIgnore(
            ReminderOccurrenceEntity(
                occurrenceId = occurrenceId,
                reminderId = reminderId,
                scheduledAt = scheduledAt,
                timeZone = timeZone,
                status = status,
            ),
        )
        return rowId != -1L
    }

    suspend fun updateOccurrenceStatus(occurrenceId: String, status: String) {
        dao.updateOccurrenceStatus(occurrenceId, status)
    }

    suspend fun addEvent(event: ReminderEvent) {
        dao.insertEventIgnore(event.toEntity())
    }

    suspend fun addWater(ml: Int, zone: String = systemTimeZone()) {
        val clamped = ml.coerceIn(1, 5000)
        dao.insertWater(
            WaterEntryEntity(
                id = newUuid(),
                ml = clamped,
                at = nowIso(),
                timeZone = zone,
            ),
        )
    }

    suspend fun undoLatestWaterToday(zone: String = systemTimeZone()): Boolean {
        val now = System.currentTimeMillis()
        val today = localDate(now, zone)
        val startMs = startOfLocalDay(today, zone)
        val endMs = startOfLocalDay(addDays(today, 1), zone)
        val latest = dao.latestWaterInRange(toIso(startMs), toIso(endMs)) ?: return false
        dao.deleteWater(latest.id)
        return true
    }

    suspend fun startFocus(
        kind: FocusKind,
        minutes: Int,
        pauseVoice: Boolean,
        pausePopup: Boolean,
        holdAll: Boolean,
    ): FocusState {
        val nowMs = System.currentTimeMillis()
        val endsAtMs = nowMs + minutes.coerceIn(1, 480) * 60_000L
        val startedAt = toIso(nowMs)
        val endsAt = toIso(endsAtMs)
        dao.endOpenFocusSessions(startedAt)
        dao.upsertFocus(
            FocusSessionEntity(
                id = newUuid(),
                kind = if (kind == FocusKind.FOCUS) "focus" else "meeting",
                startedAt = startedAt,
                endsAt = endsAt,
                endedAt = null,
            ),
        )
        val focusState = FocusState(
            kind = kind,
            startedAt = startedAt,
            endsAt = endsAt,
            pauseVoice = pauseVoice,
            pausePopup = pausePopup,
            holdAll = holdAll,
        )
        val state = getState().copy(focus = focusState)
        saveState(state)
        return focusState
    }

    suspend fun stopFocus(endedAt: String = nowIso()) {
        dao.endOpenFocusSessions(endedAt)
        val state = getState()
        if (state.focus != null) {
            saveState(state.copy(focus = null))
        }
    }

    suspend fun clearAllHistory() {
        dao.clearAllHistory()
    }

    suspend fun listAudioAssets(): List<VoiceAsset> =
        dao.listVoiceAssets().map { it.toDomain() }

    suspend fun importAudioFromUri(uri: Uri, displayName: String, category: String = "General"): VoiceAsset =
        withContext(Dispatchers.IO) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = input.readBytes()
                if (buffer.size.toLong() > AudioLimits.MAX_BYTES) {
                    throw IllegalArgumentException("Audio file is larger than 15 MB.")
                }
                buffer
            } ?: throw IllegalArgumentException("Could not open selected audio file.")

            val mime = sniffAudio(bytes)
                ?: throw IllegalArgumentException("Unsupported audio file (use MP3, WAV, OGG, M4A, AAC, or WebM).")
            val id = newUuid()
            val fileName = "$id.${extForMime(mime)}"
            File(audioDir, fileName).writeBytes(bytes)
            val entity = VoiceAssetEntity(
                id = id,
                name = displayName.take(120).ifBlank { "Audio" },
                category = category,
                mime = mime,
                bytes = bytes.size.toLong(),
                durationSec = null,
                createdAt = nowIso(),
                fileName = fileName,
            )
            dao.upsertVoiceAsset(entity)
            entity.toDomain()
        }

    suspend fun importAudioBytes(id: String, name: String, category: String, mime: String, bytes: ByteArray) =
        withContext(Dispatchers.IO) {
            val fileName = "$id.${extForMime(mime)}"
            File(audioDir, fileName).writeBytes(bytes)
            dao.upsertVoiceAsset(
                VoiceAssetEntity(
                    id = id,
                    name = name.take(120).ifBlank { "Audio" },
                    category = category,
                    mime = mime,
                    bytes = bytes.size.toLong(),
                    durationSec = null,
                    createdAt = nowIso(),
                    fileName = fileName,
                ),
            )
        }

    suspend fun renameAudioAsset(id: String, newName: String) {
        dao.renameVoiceAsset(id, newName.take(120).trim())
    }

    suspend fun deleteAudioAsset(id: String) {
        val asset = dao.getVoiceAsset(id) ?: return
        withContext(Dispatchers.IO) {
            File(audioDir, asset.fileName).delete()
        }
        dao.deleteVoiceAsset(id)
    }

    suspend fun getAudioFile(id: String): File? = withContext(Dispatchers.IO) {
        val asset = dao.getVoiceAsset(id) ?: return@withContext null
        val file = File(audioDir, asset.fileName)
        if (file.exists()) file else null
    }

    suspend fun buildBackup(withHistory: Boolean, withAudio: Boolean): BackupPayload = withContext(Dispatchers.IO) {
        val settings = getSettings()
        val reminders = listReminders()
        val templates = listTemplates()
        val history = if (withHistory) {
            BackupHistory(
                events = dao.listAllEvents().mapNotNull { it.toDomain() },
                water = dao.listAllWater().map { it.toDomain() },
                focus = dao.listAllFocus().mapNotNull { it.toDomain() },
            )
        } else {
            null
        }
        val audio = if (withAudio) {
            dao.listVoiceAssets().mapNotNull { asset ->
                val f = File(audioDir, asset.fileName)
                if (!f.exists()) null
                else BackupAudioItem(
                    id = asset.id,
                    name = asset.name,
                    category = asset.category,
                    mime = asset.mime,
                    bytes = asset.bytes,
                    durationSec = asset.durationSec,
                    createdAt = asset.createdAt,
                    dataBase64 = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP),
                )
            }
        } else {
            null
        }
        sealBackup(
            BackupPayload(
                createdAt = nowIso(),
                app = "${Brand.NAME} ${Brand.VERSION}",
                platform = "desktop",
                settings = settings,
                reminders = reminders,
                templates = templates,
                history = history,
                audio = audio,
            ),
        )
    }

    suspend fun restoreBackup(backup: BackupPayload) = withContext(Dispatchers.IO) {
        // Save a safety copy of current data before replacing anything.
        val safety = buildBackup(withHistory = true, withAudio = false)
        val safetyName = "safety-${safety.createdAt.replace(':', '-').replace('.', '-')}.json"
        writeBackupFile(safetyName, deskWellJson.encodeToString(BackupPayload.serializer(), safety), keep = 14)

        for (a in backup.audio.orEmpty()) {
            val bytes = Base64.decode(a.dataBase64, Base64.DEFAULT)
            importAudioBytes(a.id, a.name, a.category, a.mime, bytes)
        }
        val settingsJson = deskWellJson.encodeToString(Settings.serializer(), backup.settings)
        dao.importAll(
            settingsConfig = AppConfigEntity(KEY_SETTINGS, settingsJson),
            reminders = backup.reminders.map { it.toEntity() },
            templates = backup.templates.map { it.toEntity() },
            events = backup.history?.events?.map { it.toEntity() },
            water = backup.history?.water?.map { it.toEntity() },
            focus = backup.history?.focus?.map { it.toEntity() },
        )
    }

    suspend fun writeBackupFile(name: String, jsonText: String, keep: Int) = withContext(Dispatchers.IO) {
        File(backupsDir, name).writeText(jsonText, Charsets.UTF_8)
        val autoFiles = backupsDir.listFiles { f -> f.isFile && f.name.startsWith("auto-") }
            ?.sortedByDescending { it.name }
            .orEmpty()
        autoFiles.drop(keep).forEach { it.delete() }
    }

    suspend fun listBackupFiles(): List<String> = withContext(Dispatchers.IO) {
        backupsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.map { it.name }
            ?.sortedDescending()
            .orEmpty()
    }

    suspend fun runAutoBackupIfDue() {
        val s = getSettings()
        if (!s.autoBackup.enabled) return
        val zone = systemTimeZone()
        val name = "auto-${localDate(System.currentTimeMillis(), zone)}.json"
        if (File(backupsDir, name).exists()) return
        val payload = buildBackup(withHistory = true, withAudio = false)
        writeBackupFile(name, deskWellJson.encodeToString(BackupPayload.serializer(), payload), keep = s.autoBackup.keep)
    }

    suspend fun buildHistoryCsv(): String = withContext(Dispatchers.IO) {
        val names = listReminders().associate { it.id to it.name }
        val rows = mutableListOf(listOf("at", "time_zone", "reminder", "category", "action", "scheduled_at"))
        for (e in dao.listAllEvents()) {
            rows.add(listOf(e.at, e.timeZone, names[e.reminderId] ?: e.reminderId, e.category, e.action, e.scheduledAt))
        }
        for (w in dao.listAllWater()) {
            rows.add(listOf(w.at, w.timeZone, "Water log", "water", "${w.ml} ml", ""))
        }
        rows.joinToString("\n") { row ->
            row.joinToString(",") { cell -> "\"${cell.replace("\"", "\"\"")}\"" }
        }
    }

    private fun extForMime(mime: String): String = when (mime) {
        "audio/mpeg" -> "mp3"
        "audio/wav", "audio/x-wav", "audio/wave" -> "wav"
        "audio/ogg" -> "ogg"
        "audio/mp4", "audio/x-m4a" -> "m4a"
        "audio/aac" -> "aac"
        "audio/webm" -> "webm"
        else -> "bin"
    }

    suspend fun saveAiChatMessage(message: AiChatMessage) {
        dao.upsertAiChatMessage(message.toEntity())
    }

    suspend fun clearAiChat() {
        dao.clearAiChatMessages()
    }

    suspend fun saveAiInsightHeadline(headline: AiCoachInsightHeadline) {
        val json = deskWellJson.encodeToString(
            AiHeadlineCache.serializer(),
            AiHeadlineCache(headline.headline, headline.body, headline.updatedAt),
        )
        dao.putConfig(AppConfigEntity(KEY_AI_HEADLINE, json))
    }

    suspend fun replacePendingAiSuggestions(suggestions: List<AiCoachSuggestion>) {
        dao.clearPendingAiSuggestions()
        if (suggestions.isNotEmpty()) {
            dao.upsertAiCoachSuggestions(suggestions.map { it.toEntity() })
        }
    }

    suspend fun dismissAiSuggestion(id: String) {
        dao.updateAiSuggestionStatus(id, AiSuggestionStatus.DISMISSED.wire)
    }

    suspend fun applyAiSuggestion(suggestion: AiCoachSuggestion): String {
        val now = nowIso()
        val message = when (suggestion.actionKind) {
            AiSuggestionActionKind.ADJUST_INTERVAL -> {
                val mins = suggestion.proposedIntervalMinutes?.coerceIn(5, 240)
                val target = suggestion.targetReminderId?.let { id -> listReminders().firstOrNull { it.id == id } }
                    ?: suggestion.targetCategory?.let { cat -> listReminders().firstOrNull { it.category == cat } }
                if (target != null && mins != null) {
                    saveReminder(
                        target.copy(
                            enabled = true,
                            schedule = target.schedule.copy(intervalMinutes = mins),
                            updatedAt = now,
                            revision = target.revision + 1,
                        ),
                    )
                    "Updated ${target.name} to every $mins min"
                } else {
                    "Marked suggestion applied"
                }
            }
            AiSuggestionActionKind.ADJUST_WATER_GOAL -> {
                val goal = suggestion.proposedWaterGoalMl?.coerceIn(500, 6000)
                if (goal != null) {
                    val s = getSettings()
                    saveSettings(s.copy(water = s.water.copy(goalMl = goal), updatedAt = now))
                    "Updated daily water goal to $goal ml"
                } else {
                    "Marked suggestion applied"
                }
            }
            AiSuggestionActionKind.ENABLE_REMINDER -> {
                val target = suggestion.targetReminderId?.let { id -> listReminders().firstOrNull { it.id == id } }
                    ?: suggestion.targetCategory?.let { cat -> listReminders().firstOrNull { it.category == cat } }
                if (target != null) {
                    saveReminder(
                        target.copy(
                            enabled = true,
                            updatedAt = now,
                            revision = target.revision + 1,
                        ),
                    )
                    "Enabled ${target.name}"
                } else {
                    "Marked suggestion applied"
                }
            }
            AiSuggestionActionKind.GENERAL_TIP -> "Suggestion noted"
        }
        dao.updateAiSuggestionStatus(suggestion.id, AiSuggestionStatus.APPLIED.wire)
        return message
    }

    suspend fun saveAiPostureReport(report: AiPostureReport) {
        dao.insertAiPostureReport(report.toEntity())
    }

    suspend fun saveGeneratedVoiceClip(
        name: String,
        category: Category,
        mime: String,
        bytes: ByteArray,
    ): VoiceAsset = withContext(Dispatchers.IO) {
        val id = newUuid()
        val fileName = "$id.${extForMime(mime)}"
        File(audioDir, fileName).writeBytes(bytes)
        val entity = VoiceAssetEntity(
            id = id,
            name = name.take(120).ifBlank { "Gemini Voice" },
            category = category.name,
            mime = mime,
            bytes = bytes.size.toLong(),
            durationSec = null,
            createdAt = nowIso(),
            fileName = fileName,
        )
        dao.upsertVoiceAsset(entity)
        entity.toDomain()
    }

    companion object {
        const val KEY_SETTINGS = "settings"
        const val KEY_STATE = "state"
        const val KEY_AI_HEADLINE = "ai_headline"
    }
}

@kotlinx.serialization.Serializable
private data class AiHeadlineCache(
    val headline: String,
    val body: String,
    val updatedAt: String,
)

private fun Reminder.toEntity(): ReminderEntity = ReminderEntity(
    id = id,
    name = name,
    category = category.wire,
    enabled = enabled,
    json = deskWellJson.encodeToString(Reminder.serializer(), this),
    updatedAt = updatedAt,
)

private fun MessageTemplate.toEntity(): MessageTemplateEntity = MessageTemplateEntity(
    id = id,
    category = category.wire,
    language = language.name.lowercase(),
    text = text,
    sortOrder = order,
    builtIn = builtIn,
)

private fun MessageTemplateEntity.toDomain(): MessageTemplate? {
    val cat = Category.entries.firstOrNull { it.wire == category } ?: return null
    val lang = Language.entries.firstOrNull { it.name.equals(language, ignoreCase = true) } ?: Language.EN
    return MessageTemplate(
        id = id,
        category = cat,
        language = lang,
        text = text,
        order = sortOrder,
        builtIn = builtIn,
    )
}

private fun ReminderEvent.toEntity(): ReminderEventEntity = ReminderEventEntity(
    id = id,
    occurrenceId = occurrenceId,
    reminderId = reminderId,
    category = category.wire,
    action = action.wire,
    scheduledAt = scheduledAt,
    at = at,
    timeZone = timeZone,
    detail = detail,
)

private fun ReminderEventEntity.toDomain(): ReminderEvent? {
    val cat = Category.entries.firstOrNull { it.wire == category } ?: Category.CUSTOM
    val act = EventAction.entries.firstOrNull { it.wire == action } ?: return null
    return ReminderEvent(
        id = id,
        occurrenceId = occurrenceId,
        reminderId = reminderId,
        category = cat,
        action = act,
        scheduledAt = scheduledAt,
        at = at,
        timeZone = timeZone,
        detail = detail,
    )
}

private fun WaterEntry.toEntity(): WaterEntryEntity = WaterEntryEntity(
    id = id,
    ml = ml,
    at = at,
    timeZone = timeZone,
)

private fun WaterEntryEntity.toDomain(): WaterEntry = WaterEntry(
    id = id,
    ml = ml,
    at = at,
    timeZone = timeZone,
)

private fun FocusSession.toEntity(): FocusSessionEntity = FocusSessionEntity(
    id = id,
    kind = if (kind == FocusKind.MEETING) "meeting" else "focus",
    startedAt = startedAt,
    endsAt = endsAt,
    endedAt = endedAt,
)

private fun FocusSessionEntity.toDomain(): FocusSession = FocusSession(
    id = id,
    kind = if (kind == "meeting") FocusKind.MEETING else FocusKind.FOCUS,
    startedAt = startedAt,
    endsAt = endsAt,
    endedAt = endedAt,
)

private fun VoiceAssetEntity.toDomain(): VoiceAsset = VoiceAsset(
    id = id,
    name = name,
    category = category,
    mime = mime,
    bytes = bytes,
    durationSec = durationSec,
    createdAt = createdAt,
)

private fun AiChatMessage.toEntity(): AiChatMessageEntity = AiChatMessageEntity(
    id = id,
    role = role,
    text = text,
    language = language.name.lowercase(),
    createdAt = createdAt,
    isError = isError,
)

private fun AiChatMessageEntity.toDomain(): AiChatMessage = AiChatMessage(
    id = id,
    role = role,
    text = text,
    language = Language.entries.firstOrNull { it.name.equals(language, ignoreCase = true) } ?: Language.EN,
    createdAt = createdAt,
    isError = isError,
)

private fun AiCoachSuggestion.toEntity(): AiCoachSuggestionEntity = AiCoachSuggestionEntity(
    id = id,
    title = title,
    summary = summary,
    rationale = rationale,
    actionKind = actionKind.wire,
    targetReminderId = targetReminderId,
    targetCategory = targetCategory?.wire,
    proposedIntervalMinutes = proposedIntervalMinutes,
    proposedFixedTime = proposedFixedTime,
    proposedWaterGoalMl = proposedWaterGoalMl,
    status = status.wire,
    createdAt = createdAt,
)

private fun AiCoachSuggestionEntity.toDomain(): AiCoachSuggestion = AiCoachSuggestion(
    id = id,
    title = title,
    summary = summary,
    rationale = rationale,
    actionKind = AiSuggestionActionKind.entries.firstOrNull { it.wire == actionKind }
        ?: AiSuggestionActionKind.GENERAL_TIP,
    targetReminderId = targetReminderId,
    targetCategory = targetCategory?.let { wire -> Category.entries.firstOrNull { it.wire == wire } },
    proposedIntervalMinutes = proposedIntervalMinutes,
    proposedFixedTime = proposedFixedTime,
    proposedWaterGoalMl = proposedWaterGoalMl,
    status = AiSuggestionStatus.entries.firstOrNull { it.wire == status } ?: AiSuggestionStatus.PENDING,
    createdAt = createdAt,
)

private fun AiPostureReport.toEntity(): AiPostureReportEntity = AiPostureReportEntity(
    id = id,
    summary = summary,
    score = score,
    findingsJson = deskWellJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.serializer<String>()), findings),
    fixesJson = deskWellJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.serializer<String>()), fixes),
    recommendedCategory = recommendedCategory?.wire,
    recommendedTip = recommendedTip,
    createdAt = createdAt,
)

private fun AiPostureReportEntity.toDomain(): AiPostureReport {
    val listSer = kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.serializer<String>())
    return AiPostureReport(
        id = id,
        summary = summary,
        score = score,
        findings = runCatching { deskWellJson.decodeFromString(listSer, findingsJson) }.getOrDefault(emptyList()),
        fixes = runCatching { deskWellJson.decodeFromString(listSer, fixesJson) }.getOrDefault(emptyList()),
        recommendedCategory = recommendedCategory?.let { wire -> Category.entries.firstOrNull { it.wire == wire } },
        recommendedTip = recommendedTip,
        createdAt = createdAt,
    )
}
