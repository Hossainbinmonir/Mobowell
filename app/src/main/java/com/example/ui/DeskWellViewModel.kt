package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DeskWellApplication
import com.example.domain.ActiveDelivery
import com.example.domain.AiChatMessage
import com.example.domain.AiCoachInsightHeadline
import com.example.domain.AiCoachSuggestion
import com.example.domain.AiMessageTone
import com.example.domain.AiOpState
import com.example.domain.AiPostureReport
import com.example.domain.BackupParseResult
import com.example.domain.BackupPayload
import com.example.domain.Category
import com.example.domain.EventAction
import com.example.domain.FocusKind
import com.example.domain.FocusSession
import com.example.domain.GeminiTtsVoice
import com.example.domain.Language
import com.example.domain.MessageTemplate
import com.example.domain.NextPlanInfo
import com.example.domain.Reminder
import com.example.domain.ReminderEvent
import com.example.domain.RuntimeState
import com.example.domain.Settings
import com.example.domain.VoiceAsset
import com.example.domain.VoiceDescriptor
import com.example.domain.VoicePackId
import com.example.domain.WaterEntry
import com.example.domain.addDays
import com.example.domain.defaultSettings
import com.example.domain.deskWellJson
import com.example.domain.localDate
import com.example.domain.newUuid
import com.example.domain.nowIso
import com.example.domain.parseBackup
import com.example.domain.startOfLocalDay
import com.example.domain.summarizeDay
import com.example.domain.systemTimeZone
import com.example.domain.toIso
import com.example.engine.CoachResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "DeskWellViewModel"

data class DeskWellUiState(
    val settings: Settings = defaultSettings(nowIso()),
    val state: RuntimeState = RuntimeState(),
    val reminders: List<Reminder> = emptyList(),
    val templates: List<MessageTemplate> = emptyList(),
    val voiceAssets: List<VoiceAsset> = emptyList(),
    val events: List<ReminderEvent> = emptyList(),
    val waterEntries: List<WaterEntry> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    val activeDelivery: ActiveDelivery? = null,
    val nextPlan: NextPlanInfo? = null,
    val timezoneNotice: String? = null,
    val isVoicePlaying: Boolean = false,
    val nowMillis: Long = System.currentTimeMillis(),
    val timeZone: String = systemTimeZone(),
    val backupFiles: List<String> = emptyList(),
    val systemVoices: List<VoiceDescriptor> = emptyList(),
    val aiChatMessages: List<AiChatMessage> = emptyList(),
    val aiSuggestions: List<AiCoachSuggestion> = emptyList(),
    val aiPostureReports: List<AiPostureReport> = emptyList(),
    val aiInsightHeadline: AiCoachInsightHeadline? = null,
    val loaded: Boolean = false,
)

class DeskWellViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DeskWellApplication
    private val repo = app.repository
    private val engine = app.engine
    private val voice = app.voicePlayer
    private val aiService = app.aiService

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private val _backupFiles = MutableStateFlow<List<String>>(emptyList())
    private val _systemVoices = MutableStateFlow<List<VoiceDescriptor>>(emptyList())
    private val _pendingRestore = MutableStateFlow<BackupParseResult?>(null)
    val pendingRestore: StateFlow<BackupParseResult?> = _pendingRestore.asStateFlow()

    private val _coachState = MutableStateFlow<AiOpState<CoachResult>>(AiOpState.Idle)
    val coachState: StateFlow<AiOpState<CoachResult>> = _coachState.asStateFlow()

    private val _chatState = MutableStateFlow<AiOpState<String>>(AiOpState.Idle)
    val chatState: StateFlow<AiOpState<String>> = _chatState.asStateFlow()

    private val _scriptGenState = MutableStateFlow<AiOpState<List<String>>>(AiOpState.Idle)
    val scriptGenState: StateFlow<AiOpState<List<String>>> = _scriptGenState.asStateFlow()

    private val _ttsGenState = MutableStateFlow<AiOpState<VoiceAsset>>(AiOpState.Idle)
    val ttsGenState: StateFlow<AiOpState<VoiceAsset>> = _ttsGenState.asStateFlow()

    private val _postureState = MutableStateFlow<AiOpState<AiPostureReport>>(AiOpState.Idle)
    val postureState: StateFlow<AiOpState<AiPostureReport>> = _postureState.asStateFlow()

    private val historySinceIso: String = run {
        val zone = systemTimeZone()
        val startDate = addDays(localDate(System.currentTimeMillis(), zone), -30)
        toIso(startOfLocalDay(startDate, zone))
    }

    private val coreDataFlow = combine(
        repo.settingsFlow,
        repo.stateFlow,
        repo.remindersFlow,
        repo.templatesFlow,
        repo.voiceAssetsFlow,
    ) { settings, state, reminders, templates, assets ->
        CoreBundle(settings, state, reminders, templates, assets)
    }

    private val historyDataFlow = combine(
        repo.observeEventsSince(historySinceIso),
        repo.observeWaterSince(historySinceIso),
        repo.observeFocusSince(historySinceIso),
    ) { events, water, focus ->
        HistoryBundle(events, water, focus)
    }

    private val engineFlow = combine(
        engine.activeDelivery,
        engine.nextPlan,
        engine.timezoneNotice,
        voice.playing,
        _nowMillis,
    ) { active, next, tzNotice, playing, now ->
        EngineBundle(active, next, tzNotice, playing, now)
    }

    private val aiDataFlow = combine(
        repo.aiChatMessagesFlow,
        repo.aiCoachSuggestionsFlow,
        repo.aiPostureReportsFlow,
        repo.aiInsightHeadlineFlow,
    ) { chat, suggestions, reports, headline ->
        AiBundle(chat, suggestions, reports, headline)
    }

    private val auxFlow = combine(
        _backupFiles,
        _systemVoices,
        aiDataFlow,
    ) { backups, sysVoices, ai ->
        AuxBundle(backups, sysVoices, ai)
    }

    val uiState: StateFlow<DeskWellUiState> = combine(
        coreDataFlow,
        historyDataFlow,
        engineFlow,
        auxFlow,
    ) { core, hist, eng, aux ->
        DeskWellUiState(
            settings = core.settings ?: defaultSettings(nowIso(eng.now)),
            state = core.state,
            reminders = core.reminders,
            templates = core.templates,
            voiceAssets = core.assets,
            events = hist.events,
            waterEntries = hist.water,
            focusSessions = hist.focus,
            activeDelivery = eng.active,
            nextPlan = eng.next,
            timezoneNotice = eng.tzNotice,
            isVoicePlaying = eng.playing,
            nowMillis = eng.now,
            timeZone = systemTimeZone(),
            backupFiles = aux.backups,
            systemVoices = aux.sysVoices,
            aiChatMessages = aux.ai.chat,
            aiSuggestions = aux.ai.suggestions,
            aiPostureReports = aux.ai.reports,
            aiInsightHeadline = aux.ai.headline,
            loaded = core.settings != null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DeskWellUiState(),
    )

    init {
        viewModelScope.launch {
            repo.seedDefaultsIfNeeded()
            engine.tick()
            refreshBackupFiles()
        }
        viewModelScope.launch {
            _systemVoices.value = voice.getSystemVoices()
        }
        viewModelScope.launch {
            while (true) {
                _nowMillis.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    fun showToast(msg: String) {
        _toast.value = msg
    }

    fun clearToast() {
        _toast.value = null
    }

    fun refreshBackupFiles() {
        viewModelScope.launch {
            _backupFiles.value = repo.listBackupFiles()
        }
    }

    fun refreshSystemVoices() {
        viewModelScope.launch {
            _systemVoices.value = voice.getSystemVoices()
        }
    }

    fun saveSettings(settings: Settings, message: String? = null) {
        viewModelScope.launch {
            repo.saveSettings(settings.copy(updatedAt = nowIso()))
            engine.tick()
            if (message != null) showToast(message)
        }
    }

    fun saveReminder(reminder: Reminder, message: String? = null) {
        viewModelScope.launch {
            repo.saveReminder(reminder)
            engine.tick()
            if (message != null) showToast(message)
        }
    }

    fun duplicateReminder(r: Reminder) {
        val now = nowIso()
        saveReminder(
            r.copy(
                id = newUuid(),
                name = "${r.name} (copy)".take(80),
                createdAt = now,
                updatedAt = now,
                revision = 0,
            ),
            message = "Duplicated",
        )
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch {
            repo.deleteReminder(id)
            engine.tick()
            showToast("Deleted")
        }
    }

    fun addWater(ml: Int) {
        viewModelScope.launch {
            repo.addWater(ml, systemTimeZone())
            showToast("+$ml ml")
        }
    }

    fun undoWater() {
        viewModelScope.launch {
            val ok = repo.undoLatestWaterToday(systemTimeZone())
            showToast(if (ok) "Removed last entry" else "Nothing to undo today")
        }
    }

    fun setPause(pausedUntil: String?, toastMessage: String) {
        viewModelScope.launch {
            engine.setPause(pausedUntil)
            showToast(toastMessage)
        }
    }

    fun startFocus(kind: FocusKind, minutes: Int, pauseVoice: Boolean, pausePopup: Boolean, holdAll: Boolean) {
        viewModelScope.launch {
            engine.startFocus(kind, minutes, pauseVoice, pausePopup, holdAll)
            val label = if (kind == FocusKind.FOCUS) "Focus" else "Meeting mode"
            showToast("$label for $minutes min")
        }
    }

    fun stopFocus() {
        viewModelScope.launch {
            engine.stopFocus()
            showToast("Session ended")
        }
    }

    fun actOnDelivery(occurrenceId: String, reminderId: String, action: EventAction, snoozeMinutes: Int? = null) {
        viewModelScope.launch {
            engine.act(occurrenceId, reminderId, action, snoozeMinutes)
            val msg = when (action) {
                EventAction.DONE -> "Nice! Marked done."
                EventAction.SNOOZED -> "Snoozed ${snoozeMinutes ?: 5} min"
                EventAction.SKIPPED -> "Skipped"
                EventAction.MUTED_TODAY -> "Muted for today"
                else -> null
            }
            if (msg != null) showToast(msg)
        }
    }

    fun dismissPopup() {
        viewModelScope.launch {
            engine.dismissPopup()
        }
    }

    fun testVoice() {
        viewModelScope.launch {
            engine.testVoice()
        }
    }

    fun previewPack(packId: VoicePackId, category: Category, language: Language, volume: Float) {
        voice.previewPack(packId, category, language, volume)
    }

    fun previewSpeech(text: String, language: Language, voiceName: String?, rate: Float, pitch: Float, volume: Float) {
        voice.previewSpeech(text, language, voiceName, rate, pitch, volume)
    }

    fun previewAudioAsset(assetId: String, volume: Float) {
        voice.previewAudioAsset(assetId, volume)
    }

    fun stopVoice() {
        voice.stop()
    }

    fun importAudio(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val name = resolveDisplayName(uri).replace(Regex("\\.[^.]+$"), "").ifBlank { "Audio" }
                repo.importAudioFromUri(uri, name)
            }.onSuccess {
                showToast("Imported ${it.name}")
            }.onFailure {
                showToast(it.message ?: "Failed to import audio")
            }
        }
    }

    fun renameAudio(id: String, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repo.renameAudioAsset(id, newName)
            showToast("Renamed")
        }
    }

    fun deleteAudio(id: String) {
        viewModelScope.launch {
            repo.deleteAudioAsset(id)
            showToast("Deleted")
        }
    }

    fun saveTemplate(template: MessageTemplate, toastMsg: String? = "Saved") {
        viewModelScope.launch {
            repo.saveTemplate(template)
            if (toastMsg != null) showToast(toastMsg)
        }
    }

    fun deleteTemplate(id: String) {
        viewModelScope.launch {
            repo.deleteTemplate(id)
            showToast("Deleted")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearAllHistory()
            showToast("History cleared")
        }
    }

    fun dismissTimezoneNotice() {
        engine.dismissTimezoneNotice()
    }

    // --- AI Coach, Chat, Scripts, TTS & Desk Photo Check ---

    fun refreshCoachInsights(language: Language) {
        val snap = uiState.value
        val today = localDate(snap.nowMillis, snap.timeZone)
        val summary = summarizeDay(
            date = today,
            zone = snap.timeZone,
            events = snap.events,
            water = snap.waterEntries,
            focus = snap.focusSessions,
            nowMillis = snap.nowMillis,
        )
        viewModelScope.launch {
            _coachState.value = AiOpState.Loading
            try {
                val result = aiService.analyzeScheduleAndInsights(
                    settings = snap.settings,
                    reminders = snap.reminders,
                    summary = summary,
                    recentEvents = snap.events,
                    language = language,
                )
                repo.saveAiInsightHeadline(result.headline)
                repo.replacePendingAiSuggestions(result.suggestions)
                _coachState.value = AiOpState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Coach analysis timed out", e)
                _coachState.value = AiOpState.Error("Coach analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coach analysis failed", e)
                _coachState.value = AiOpState.Error(e.localizedMessage ?: "Failed to analyze schedule.")
            }
        }
    }

    fun applyCoachSuggestion(suggestion: AiCoachSuggestion) {
        viewModelScope.launch {
            val msg = repo.applyAiSuggestion(suggestion)
            engine.tick()
            showToast(msg)
        }
    }

    fun dismissCoachSuggestion(id: String) {
        viewModelScope.launch {
            repo.dismissAiSuggestion(id)
            showToast("Dismissed")
        }
    }

    fun enableOrFocusCategory(category: Category) {
        viewModelScope.launch {
            val existing = repo.listReminders().firstOrNull { it.category == category }
            if (existing != null) {
                if (!existing.enabled) {
                    repo.saveReminder(
                        existing.copy(
                            enabled = true,
                            updatedAt = nowIso(),
                            revision = existing.revision + 1,
                        ),
                    )
                    engine.tick()
                    showToast("Enabled ${existing.name}")
                } else {
                    showToast("${existing.name} is already active")
                }
            } else {
                showToast("Create a ${category.wire} reminder in Reminders tab")
            }
        }
    }

    fun sendAiChatMessage(text: String, language: Language) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val snap = uiState.value
        val today = localDate(snap.nowMillis, snap.timeZone)
        val summary = summarizeDay(
            date = today,
            zone = snap.timeZone,
            events = snap.events,
            water = snap.waterEntries,
            focus = snap.focusSessions,
            nowMillis = snap.nowMillis,
        )
        viewModelScope.launch {
            val historySnapshot = snap.aiChatMessages
            val userMsg = AiChatMessage(
                id = newUuid(),
                role = "user",
                text = trimmed,
                language = language,
                createdAt = nowIso(),
            )
            repo.saveAiChatMessage(userMsg)
            _chatState.value = AiOpState.Loading
            try {
                val reply = aiService.streamChatReply(
                    history = historySnapshot,
                    userMessage = trimmed,
                    language = language,
                    settings = snap.settings,
                    reminders = snap.reminders,
                    summary = summary,
                    onStreamChunk = { partial ->
                        _chatState.value = AiOpState.Streaming(partial)
                    },
                )
                repo.saveAiChatMessage(
                    AiChatMessage(
                        id = newUuid(),
                        role = "model",
                        text = reply,
                        language = language,
                        createdAt = nowIso(),
                    ),
                )
                _chatState.value = AiOpState.Success(reply)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _chatState.value = AiOpState.Error("Chat response timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _chatState.value = AiOpState.Error(e.localizedMessage ?: "Failed to get AI response.")
            }
        }
    }

    fun clearAiChat() {
        viewModelScope.launch {
            repo.clearAiChat()
            _chatState.value = AiOpState.Idle
            showToast("Chat cleared")
        }
    }

    fun speakText(text: String, language: Language) {
        val s = uiState.value.settings
        val prof = s.voiceProfiles.firstOrNull { it.id == s.defaultVoiceProfileId } ?: s.voiceProfiles.firstOrNull()
        voice.previewSpeech(
            text = text,
            language = language,
            voiceName = prof?.voiceName,
            rate = prof?.rate ?: 1f,
            pitch = prof?.pitch ?: 1f,
            volume = ((prof?.volume ?: 1f) * s.masterVolume).coerceIn(0f, 1f),
        )
    }

    fun generateAiScripts(category: Category, language: Language, tone: AiMessageTone, customTopic: String) {
        viewModelScope.launch {
            _scriptGenState.value = AiOpState.Loading
            try {
                val scripts = aiService.generateReminderScripts(category, language, tone, customTopic)
                _scriptGenState.value = AiOpState.Success(scripts)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Script generation timed out", e)
                _scriptGenState.value = AiOpState.Error("Script generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Script generation failed", e)
                _scriptGenState.value = AiOpState.Error(e.localizedMessage ?: "Failed to generate scripts.")
            }
        }
    }

    suspend fun generateReminderScriptsDirect(category: Category, language: Language): Result<List<String>> =
        try {
            val scripts = aiService.generateReminderScripts(
                category = category,
                language = language,
                tone = AiMessageTone.GENTLE,
                customTopic = "",
            )
            Result.success(scripts)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Editor script generation timed out", e)
            Result.failure(Exception("AI request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Editor script generation failed", e)
            Result.failure(e)
        }

    fun generateAndSaveGeminiTts(
        text: String,
        language: Language,
        geminiVoice: GeminiTtsVoice,
        category: Category,
        clipName: String,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            showToast("Enter text for Gemini TTS first")
            return
        }
        viewModelScope.launch {
            _ttsGenState.value = AiOpState.Loading
            try {
                val audio = aiService.synthesizeVoiceAudio(trimmed, language, geminiVoice)
                val finalName = clipName.trim().ifBlank {
                    "Gemini ${geminiVoice.voiceName} · ${category.wire}"
                }
                val asset = repo.saveGeneratedVoiceClip(
                    name = finalName,
                    category = category,
                    mime = audio.mime,
                    bytes = audio.bytes,
                )
                _ttsGenState.value = AiOpState.Success(asset)
                voice.previewAudioAsset(asset.id, uiState.value.settings.masterVolume)
                showToast("Saved offline voice clip: ${asset.name}")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini TTS timed out", e)
                _ttsGenState.value = AiOpState.Error("Gemini TTS timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS failed", e)
                _ttsGenState.value = AiOpState.Error(e.localizedMessage ?: "Failed to generate Gemini voice.")
            }
        }
    }

    fun analyzeDeskPhoto(uri: Uri, language: Language, note: String) {
        viewModelScope.launch {
            _postureState.value = AiOpState.Loading
            try {
                val report = aiService.analyzeDeskPhoto(uri, language, note)
                repo.saveAiPostureReport(report)
                _postureState.value = AiOpState.Success(report)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Desk photo analysis timed out", e)
                _postureState.value = AiOpState.Error("Photo analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Desk photo analysis failed", e)
                _postureState.value = AiOpState.Error(e.localizedMessage ?: "Failed to analyze desk photo.")
            }
        }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val csv = repo.buildHistoryCsv()
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output file")
                }
            }.onSuccess {
                showToast("CSV exported")
            }.onFailure {
                showToast(it.message ?: "Export failed")
            }
        }
    }

    fun exportBackupToUri(uri: Uri, withHistory: Boolean, withAudio: Boolean) {
        viewModelScope.launch {
            runCatching {
                val payload = repo.buildBackup(withHistory, withAudio)
                val jsonText = deskWellJson.encodeToString(BackupPayload.serializer(), payload)
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonText.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output file")
                }
            }.onSuccess {
                showToast("Backup saved")
            }.onFailure {
                showToast(it.message ?: "Backup failed")
            }
        }
    }

    fun loadBackupForPreview(uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }
            if (text == null) {
                _pendingRestore.value = BackupParseResult(
                    null,
                    com.example.domain.BackupPreview(ok = false, error = "Could not read selected file."),
                )
            } else {
                _pendingRestore.value = parseBackup(text)
            }
        }
    }

    fun clearPendingRestore() {
        _pendingRestore.value = null
    }

    fun confirmRestore(backup: BackupPayload) {
        viewModelScope.launch {
            runCatching {
                repo.restoreBackup(backup)
                engine.tick()
                refreshBackupFiles()
            }.onSuccess {
                _pendingRestore.value = null
                showToast("Backup restored. A safety copy of your previous data was saved first.")
            }.onFailure {
                showToast(it.message ?: "Restore failed")
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx) ?: "Audio"
            }
        }
        return uri.lastPathSegment ?: "Audio"
    }

    private data class CoreBundle(
        val settings: Settings?,
        val state: RuntimeState,
        val reminders: List<Reminder>,
        val templates: List<MessageTemplate>,
        val assets: List<VoiceAsset>,
    )

    private data class HistoryBundle(
        val events: List<ReminderEvent>,
        val water: List<WaterEntry>,
        val focus: List<FocusSession>,
    )

    private data class EngineBundle(
        val active: ActiveDelivery?,
        val next: NextPlanInfo?,
        val tzNotice: String?,
        val playing: Boolean,
        val now: Long,
    )

    private data class AiBundle(
        val chat: List<AiChatMessage>,
        val suggestions: List<AiCoachSuggestion>,
        val reports: List<AiPostureReport>,
        val headline: AiCoachInsightHeadline?,
    )

    private data class AuxBundle(
        val backups: List<String>,
        val sysVoices: List<VoiceDescriptor>,
        val ai: AiBundle,
    )
}
