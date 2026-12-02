package com.example.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.security.MessageDigest

const val BACKUP_FORMAT = "deskwell-backup"
const val BACKUP_VERSION = 1

val deskWellJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = true
}

@Serializable
data class BackupHistory(
    val events: List<ReminderEvent>,
    val water: List<WaterEntry>,
    val focus: List<FocusSession>,
)

@Serializable
data class BackupAudioItem(
    val id: String,
    val name: String,
    val category: String = "General",
    val mime: String,
    val bytes: Long,
    val durationSec: Double? = null,
    val createdAt: String,
    val dataBase64: String,
)

@Serializable
data class BackupPayload(
    val format: String = BACKUP_FORMAT,
    val version: Int = BACKUP_VERSION,
    val createdAt: String,
    val app: String,
    val platform: String,
    val settings: Settings,
    val reminders: List<Reminder>,
    val templates: List<MessageTemplate>,
    val history: BackupHistory? = null,
    val audio: List<BackupAudioItem>? = null,
    val checksum: String = "",
)

data class BackupPreview(
    val ok: Boolean,
    val error: String? = null,
    val createdAt: String? = null,
    val platform: String? = null,
    val reminders: Int = 0,
    val templates: Int = 0,
    val events: Int = 0,
    val waterEntries: Int = 0,
    val audioFiles: Int = 0,
)

data class BackupParseResult(
    val backup: BackupPayload?,
    val preview: BackupPreview,
)

fun canonicalJson(element: JsonElement): String = when (element) {
    is JsonArray -> element.joinToString(prefix = "[", postfix = "]", separator = ",") { canonicalJson(it) }
    is JsonObject -> element.entries
        .sortedBy { it.key }
        .joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
            "${Json.encodeToString(k)}:${canonicalJson(v)}"
        }
    is JsonPrimitive -> element.toString()
    JsonNull -> "null"
}

fun sha256Hex(text: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

fun sealBackup(payloadWithoutChecksum: BackupPayload): BackupPayload {
    val jsonObj = deskWellJson.encodeToJsonElement(BackupPayload.serializer(), payloadWithoutChecksum) as JsonObject
    val stripped = JsonObject(jsonObj.filterKeys { it != "checksum" })
    val hash = sha256Hex(canonicalJson(stripped))
    return payloadWithoutChecksum.copy(checksum = hash)
}

fun parseBackup(text: String): BackupParseResult {
    val rawElement = runCatching { deskWellJson.parseToJsonElement(text) }.getOrNull()
        ?: return BackupParseResult(null, BackupPreview(ok = false, error = "The file is not valid JSON."))
    val rawObj = rawElement as? JsonObject
        ?: return BackupParseResult(null, BackupPreview(ok = false, error = "Not a valid DeskWell backup."))
    val parsed = runCatching { deskWellJson.decodeFromJsonElement(BackupPayload.serializer(), rawObj) }.getOrNull()
        ?: return BackupParseResult(null, BackupPreview(ok = false, error = "Not a valid DeskWell backup schema."))
    if (parsed.format != BACKUP_FORMAT || parsed.version != BACKUP_VERSION) {
        return BackupParseResult(null, BackupPreview(ok = false, error = "Unsupported DeskWell backup format or version."))
    }

    val strippedRaw = JsonObject(rawObj.filterKeys { it != "checksum" })
    val expected = sha256Hex(canonicalJson(strippedRaw))
    if (parsed.checksum != expected) {
        val parsedObj = deskWellJson.encodeToJsonElement(BackupPayload.serializer(), parsed) as JsonObject
        val strippedParsed = JsonObject(parsedObj.filterKeys { it != "checksum" })
        val alt = sha256Hex(canonicalJson(strippedParsed))
        if (parsed.checksum != alt) {
            return BackupParseResult(
                null,
                BackupPreview(ok = false, error = "Integrity check failed: the backup file was modified or is corrupt."),
            )
        }
    }

    return BackupParseResult(
        backup = parsed,
        preview = BackupPreview(
            ok = true,
            createdAt = parsed.createdAt,
            platform = parsed.platform,
            reminders = parsed.reminders.size,
            templates = parsed.templates.size,
            events = parsed.history?.events?.size ?: 0,
            waterEntries = parsed.history?.water?.size ?: 0,
            audioFiles = parsed.audio?.size ?: 0,
        ),
    )
}
