package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DeskWellApplication
import com.example.domain.ActiveDelivery
import com.example.domain.BackupParseResult
import com.example.domain.BackupPayload
import com.example.domain.Category
import com.example.domain.EventAction
import com.example.domain.FocusKind
import com.example.domain.FocusSession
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
import com.example.domain.systemTimeZone
import com.example.domain.toIso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val loaded: Boolean = false,
)

class DeskWellViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DeskWellApplication
    private val repo = app.repository
    private val engine = app.engine
    private val voice = app.voicePlayer

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private val _backupFiles = MutableStateFlow<List<String>>(emptyList())
    private val _systemVoices = MutableStateFlow<List<VoiceDescriptor>>(emptyList())
    private val _pendingRestore = MutableStateFlow<BackupParseResult?>(null)
    val pendingRestore: StateFlow<BackupParseResult?> = _pendingRestore.asStateFlow()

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

    val uiState: StateFlow<DeskWellUiState> = combine(
        coreDataFlow,
        historyDataFlow,
        engineFlow,
        _backupFiles,
        _systemVoices,
    ) { core, hist, eng, backups, sysVoices ->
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
            backupFiles = backups,
            systemVoices = sysVoices,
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
}
