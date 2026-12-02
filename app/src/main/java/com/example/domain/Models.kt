package com.example.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Category(val wire: String) {
    @SerialName("water") WATER("water"),
    @SerialName("stand") STAND("stand"),
    @SerialName("walk") WALK("walk"),
    @SerialName("eyes") EYES("eyes"),
    @SerialName("stretch") STRETCH("stretch"),
    @SerialName("posture") POSTURE("posture"),
    @SerialName("breathing") BREATHING("breathing"),
    @SerialName("rest") REST("rest"),
    @SerialName("meal") MEAL("meal"),
    @SerialName("custom") CUSTOM("custom"),
}

@Serializable
enum class DeliveryMode(val label: String) {
    @SerialName("popup_voice") POPUP_VOICE("Popup + voice"),
    @SerialName("popup") POPUP("Popup only"),
    @SerialName("voice") VOICE("Voice only"),
    @SerialName("silent") SILENT("Silent (notification only)"),
    @SerialName("disabled") DISABLED("Disabled"),
}

@Serializable
enum class Language(val bcp47: String, val displayLabel: String) {
    @SerialName("en") EN("en", "English"),
    @SerialName("bn") BN("bn", "বাংলা (Bengali)"),
    @SerialName("de") DE("de", "Deutsch (German)"),
}

@Serializable
enum class ScheduleType(val label: String) {
    @SerialName("interval") INTERVAL("Repeat every N minutes"),
    @SerialName("daily") DAILY("Fixed times each day"),
    @SerialName("once") ONCE("One time"),
    @SerialName("dates") DATES("Specific dates"),
}

@Serializable
enum class VoiceMode {
    @SerialName("pack") PACK,
    @SerialName("tts") TTS,
    @SerialName("audio") AUDIO,
    @SerialName("none") NONE,
}

@Serializable
enum class VoicePackId(val id: String, val label: String, val gender: String, val languages: List<Language>) {
    @SerialName("akib") AKIB("akib", "Akib (male)", "male", listOf(Language.BN, Language.EN)),
    @SerialName("rimjhim") RIMJHIM("rimjhim", "Rimjhim (female)", "female", listOf(Language.BN, Language.EN)),
}

@Serializable
enum class SnoozePolicy {
    @SerialName("wait") WAIT,
    @SerialName("keep") KEEP,
}

@Serializable
enum class Priority {
    @SerialName("normal") NORMAL,
    @SerialName("important") IMPORTANT,
}

@Serializable
enum class ThemeMode(val label: String) {
    @SerialName("system") SYSTEM("System"),
    @SerialName("light") LIGHT("Light"),
    @SerialName("dark") DARK("Dark"),
}

@Serializable
enum class TimeFormat(val label: String) {
    @SerialName("system") SYSTEM("System"),
    @SerialName("12") H12("12-hour"),
    @SerialName("24") H24("24-hour"),
}

@Serializable
enum class CatchUpPolicy(val label: String) {
    @SerialName("skip") SKIP("Skip missed reminders quietly"),
    @SerialName("summary") SUMMARY("Show one short summary"),
}

@Serializable
enum class IdlePolicy(val label: String) {
    @SerialName("ignore") IGNORE("Keep reminding"),
    @SerialName("pause_all") PAUSE_ALL("Hold all reminders"),
    @SerialName("pause_normal") PAUSE_NORMAL("Hold normal reminders"),
}

@Serializable
enum class WaterUnit(val label: String) {
    @SerialName("ml") ML("Millilitres"),
    @SerialName("oz") OZ("Fluid ounces"),
    @SerialName("glass") GLASS("Glasses"),
}

@Serializable
enum class FocusKind {
    @SerialName("focus") FOCUS,
    @SerialName("meeting") MEETING,
}

@Serializable
enum class EventAction(val wire: String) {
    @SerialName("delivered") DELIVERED("delivered"),
    @SerialName("done") DONE("done"),
    @SerialName("snoozed") SNOOZED("snoozed"),
    @SerialName("skipped") SKIPPED("skipped"),
    @SerialName("muted_today") MUTED_TODAY("muted_today"),
    @SerialName("missed") MISSED("missed"),
    @SerialName("dismissed") DISMISSED("dismissed"),
}

@Serializable
data class TimeWindow(
    val start: String,
    val end: String,
)

@Serializable
data class BreakWindow(
    val name: String = "Break",
    val start: String,
    val end: String,
) {
    fun toTimeWindow() = TimeWindow(start, end)
}

@Serializable
data class Schedule(
    val type: ScheduleType = ScheduleType.INTERVAL,
    val intervalMinutes: Int = 30,
    val times: List<String> = emptyList(),
    val days: List<Int> = listOf(1, 2, 3, 4, 5),
    val dates: List<String> = emptyList(),
    val onceAt: String? = null,
    val window: TimeWindow? = null,
    val useWorkHours: Boolean = true,
    val startDate: String? = null,
    val endDate: String? = null,
)

@Serializable
data class VoiceChoice(
    val mode: VoiceMode = VoiceMode.PACK,
    val packId: VoicePackId = VoicePackId.AKIB,
    val profileId: String? = null,
    val audioIds: List<String> = emptyList(),
    val randomAudio: Boolean = false,
    val volume: Float = 1f,
)

@Serializable
data class Reminder(
    val id: String,
    val name: String,
    val category: Category,
    val messages: List<String> = emptyList(),
    val randomMessage: Boolean = true,
    val language: Language = Language.EN,
    val enabled: Boolean = true,
    val schedule: Schedule = Schedule(),
    val delivery: DeliveryMode = DeliveryMode.POPUP_VOICE,
    val voice: VoiceChoice = VoiceChoice(),
    val snoozeOptions: List<Int> = listOf(5, 10, 15),
    val snoozePolicy: SnoozePolicy = SnoozePolicy.WAIT,
    val priority: Priority = Priority.NORMAL,
    val respectQuietHours: Boolean = true,
    val group: Boolean = true,
    val pauseInFocus: Boolean = true,
    val createdAt: String = "",
    val updatedAt: String = "",
    val revision: Int = 0,
)

@Serializable
data class QuietHours(
    val id: String,
    val enabled: Boolean = true,
    val start: String = "22:30",
    val end: String = "07:00",
    val days: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
)

@Serializable
data class WorkProfile(
    val id: String,
    val name: String,
    val days: List<Int> = listOf(1, 2, 3, 4, 5),
    val start: String = "09:00",
    val end: String = "18:00",
    val breaks: List<BreakWindow> = emptyList(),
)

@Serializable
data class VoiceProfile(
    val id: String,
    val name: String,
    val language: Language = Language.EN,
    val voiceName: String? = null,
    val provider: String = "system",
    val rate: Float = 1f,
    val pitch: Float = 1f,
    val volume: Float = 1f,
)

@Serializable
data class MessageTemplate(
    val id: String,
    val category: Category,
    val language: Language,
    val text: String,
    val order: Int = 0,
    val builtIn: Boolean = false,
)

@Serializable
data class FocusDefaults(
    val pauseVoice: Boolean = true,
    val pausePopup: Boolean = false,
)

@Serializable
data class WaterSettings(
    val goalMl: Int = 2000,
    val unit: WaterUnit = WaterUnit.ML,
    val glassMl: Int = 250,
    val containers: List<Int> = listOf(150, 250, 500),
)

@Serializable
data class AutoBackupSettings(
    val enabled: Boolean = false,
    val keep: Int = 7,
)

@Serializable
data class Settings(
    val schemaVersion: Int = 1,
    val language: Language = Language.EN,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val timeFormat: TimeFormat = TimeFormat.SYSTEM,
    val weekStart: Int = 1,
    val workEnabled: Boolean = true,
    val activeProfileId: String = "office",
    val profiles: List<WorkProfile> = emptyList(),
    val quietHours: List<QuietHours> = emptyList(),
    val nativeNotifications: Boolean = true,
    val popupSeconds: Int = 60,
    val popupPosition: String = "bottom-right",
    val sound: Boolean = true,
    val masterVolume: Float = 0.9f,
    val defaultVoiceProfileId: String? = null,
    val voiceProfiles: List<VoiceProfile> = emptyList(),
    val catchUp: CatchUpPolicy = CatchUpPolicy.SKIP,
    val focusDefaults: FocusDefaults = FocusDefaults(),
    val idlePolicy: IdlePolicy = IdlePolicy.IGNORE,
    val idleMinutes: Int = 5,
    val water: WaterSettings = WaterSettings(),
    val autoBackup: AutoBackupSettings = AutoBackupSettings(),
    val lastSeenTimeZone: String? = null,
    val onboarded: Boolean = false,
    val updatedAt: String = "",
)

@Serializable
data class FocusState(
    val kind: FocusKind,
    val startedAt: String,
    val endsAt: String,
    val pauseVoice: Boolean,
    val pausePopup: Boolean,
    val holdAll: Boolean = false,
)

@Serializable
data class RuntimeState(
    val pausedUntil: String? = null,
    val focus: FocusState? = null,
    val snoozes: Map<String, String> = emptyMap(),
    val mutedToday: Map<String, String> = emptyMap(),
    val lastTickAt: String? = null,
)

@Serializable
data class ReminderEvent(
    val id: String,
    val occurrenceId: String,
    val reminderId: String,
    val category: Category,
    val action: EventAction,
    val scheduledAt: String,
    val at: String,
    val timeZone: String,
    val detail: String? = null,
)

@Serializable
data class WaterEntry(
    val id: String,
    val ml: Int,
    val at: String,
    val timeZone: String,
)

@Serializable
data class FocusSession(
    val id: String,
    val kind: FocusKind,
    val startedAt: String,
    val endsAt: String,
    val endedAt: String? = null,
)

@Serializable
data class VoiceAsset(
    val id: String,
    val name: String,
    val category: String = "General",
    val mime: String,
    val bytes: Long,
    val durationSec: Double? = null,
    val createdAt: String,
)

@Serializable
data class Delivery(
    val occurrenceId: String,
    val reminderId: String,
    val name: String,
    val category: Category,
    val message: String,
    val scheduledAt: String,
    val delivery: DeliveryMode,
    val voice: VoiceChoice,
    val language: Language,
    val snoozeOptions: List<Int>,
    val priority: Priority,
)

@Serializable
data class ActiveDelivery(
    val items: List<Delivery>,
    val showPopup: Boolean,
    val playVoice: Boolean,
    val createdAt: String,
)

data class NextPlanInfo(
    val atMillis: Long,
    val atIso: String,
    val names: List<String>,
)
