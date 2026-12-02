package com.example.domain

import kotlin.random.Random

object AudioLimits {
    const val MAX_BYTES = 15L * 1024L * 1024L
    val SUPPORTED_MIMES = setOf(
        "audio/mpeg", "audio/wav", "audio/x-wav", "audio/wave",
        "audio/ogg", "audio/mp4", "audio/x-m4a", "audio/aac", "audio/webm",
    )
}

data class VoiceDescriptor(
    val id: String,
    val name: String,
    val lang: String,
    val provider: String = "system",
    val offline: Boolean = true,
)

fun voiceMatchesLanguage(voiceLang: String, lang: Language): Boolean =
    voiceLang.lowercase().replace("_", "-").startsWith(lang.bcp47)

/** Sniff the audio container from the first bytes; returns a mime or null if unsupported. */
fun sniffAudio(head: ByteArray): String? {
    if (head.size < 4) return null
    fun s(offset: Int, str: String): Boolean {
        if (offset + str.length > head.size) return false
        return str.indices.all { i -> head[offset + i] == str[i].code.toByte() }
    }
    val b0 = head[0].toInt() and 0xFF
    val b1 = head[1].toInt() and 0xFF
    if (s(0, "ID3") || (b0 == 0xFF && (b1 and 0xE0) == 0xE0 && (b1 and 0x06) != 0)) {
        if ((b1 and 0x06) == 0) return "audio/aac"
        return "audio/mpeg"
    }
    if (b0 == 0xFF && (b1 and 0xF6) == 0xF0) return "audio/aac"
    if (s(0, "RIFF") && s(8, "WAVE")) return "audio/wav"
    if (s(0, "OggS")) return "audio/ogg"
    if (s(4, "ftyp")) return "audio/mp4"
    val b2 = head[2].toInt() and 0xFF
    val b3 = head[3].toInt() and 0xFF
    if (b0 == 0x1A && b1 == 0x45 && b2 == 0xDF && b3 == 0xA3) return "audio/webm"
    return null
}

fun packClipAssetPath(packId: VoicePackId, category: Category, language: Language): String {
    val lang = if (language in packId.languages) language else Language.EN
    return "voices/${packId.id}/${category.wire}-${lang.name.lowercase()}.mp3"
}

fun pickMessage(
    r: Reminder,
    templates: List<MessageTemplate>,
    random: Random = Random.Default,
): String {
    val own = r.messages.map { it.trim() }.filter { it.isNotEmpty() }
    if (own.isNotEmpty()) {
        return if (r.randomMessage) own[random.nextInt(own.size)] else own[0]
    }
    val lib = templates
        .filter { it.category == r.category && it.language == r.language }
        .sortedBy { it.order }
    val fallback = lib.ifEmpty {
        templates.filter { it.category == r.category && it.language == Language.EN }.sortedBy { it.order }
    }
    if (fallback.isEmpty()) return CATEGORY_META[r.category]?.title ?: r.name
    return if (r.randomMessage) fallback[random.nextInt(fallback.size)].text else fallback[0].text
}

fun pickAudio(
    voice: VoiceChoice,
    availableIds: Set<String>,
    random: Random = Random.Default,
): String? {
    val ids = voice.audioIds.filter { it in availableIds }
    if (ids.isEmpty()) return null
    return if (voice.randomAudio) ids[random.nextInt(ids.size)] else ids[0]
}

fun buildDelivery(
    r: Reminder,
    item: PlanItem,
    templates: List<MessageTemplate>,
    random: Random = Random.Default,
): Delivery = Delivery(
    occurrenceId = item.occurrenceId,
    reminderId = r.id,
    name = r.name,
    category = r.category,
    message = pickMessage(r, templates, random),
    scheduledAt = toIso(item.scheduledAt),
    delivery = r.delivery,
    voice = r.voice,
    language = r.language,
    snoozeOptions = r.snoozeOptions,
    priority = r.priority,
)
