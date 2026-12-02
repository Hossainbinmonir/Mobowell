package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import com.example.domain.AiChatMessage
import com.example.domain.AiCoachInsightHeadline
import com.example.domain.AiCoachSuggestion
import com.example.domain.AiMessageTone
import com.example.domain.AiPostureReport
import com.example.domain.AiSuggestionActionKind
import com.example.domain.AiSuggestionStatus
import com.example.domain.CATEGORY_META
import com.example.domain.Category
import com.example.domain.CoachAnalysisDto
import com.example.domain.DaySummary
import com.example.domain.EventAction
import com.example.domain.GeminiTtsVoice
import com.example.domain.Language
import com.example.domain.PostureAnalysisDto
import com.example.domain.Reminder
import com.example.domain.ReminderEvent
import com.example.domain.ScheduleType
import com.example.domain.ScriptBatchDto
import com.example.domain.Settings
import com.example.domain.deskWellJson
import com.example.domain.newUuid
import com.example.domain.nowIso
import com.example.domain.sniffAudio
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG = "DeskWellAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val TTS_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class CoachResult(
    val headline: AiCoachInsightHeadline,
    val suggestions: List<AiCoachSuggestion>,
)

data class GeneratedAudioResult(
    val mime: String,
    val bytes: ByteArray,
)

class DeskWellAiService(
    private val context: Context,
) {
    private val coachSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "insightHeadline" to Schema.string(description = "Short headline summarizing user's desk wellness today"),
                "insightBody" to Schema.string(description = "Concise 1-2 sentence insight based on hydration, completions, snoozes, and work hours"),
                "suggestions" to Schema.array(
                    description = "Up to 3 actionable schedule/goal proposals requiring user approval before applying",
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Actionable short suggestion title"),
                            "summary" to Schema.string(description = "Before -> after preview summary"),
                            "rationale" to Schema.string(description = "Why this adjustment helps based on recent patterns"),
                            "actionKind" to Schema.enumeration(
                                values = listOf("ADJUST_INTERVAL", "ADJUST_WATER_GOAL", "ENABLE_REMINDER", "GENERAL_TIP"),
                                description = "Type of change to apply when user confirms",
                            ),
                            "targetReminderId" to Schema.string(description = "Exact ID of reminder to modify, if applicable", nullable = true),
                            "targetCategory" to Schema.string(description = "Category wire key (water, eyes, walk, stand, stretch, posture, breathing, rest, meal, custom)", nullable = true),
                            "proposedIntervalMinutes" to Schema.integer(description = "Suggested interval in minutes (5..240) if ADJUST_INTERVAL", nullable = true),
                            "proposedWaterGoalMl" to Schema.integer(description = "Suggested daily water goal in ml (500..6000) if ADJUST_WATER_GOAL", nullable = true),
                        ),
                        optionalProperties = listOf("targetReminderId", "targetCategory", "proposedIntervalMinutes", "proposedWaterGoalMl"),
                    ),
                ),
            ),
        )
    }

    private val postureSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "postureScore" to Schema.integer(description = "Ergonomics & eye comfort score from 0 to 100"),
                "summary" to Schema.string(description = "Short overall assessment of desk posture / monitor setup / lighting"),
                "findings" to Schema.array(
                    items = Schema.string(),
                    description = "Up to 4 concrete visual observations from the photo",
                ),
                "fixes" to Schema.array(
                    items = Schema.string(),
                    description = "Up to 4 practical ergonomics or eye-care steps to improve right now",
                ),
                "recommendedCategory" to Schema.string(
                    description = "Best matching DeskWell category wire (posture, eyes, stretch, stand, rest)",
                    nullable = true,
                ),
                "recommendedTip" to Schema.string(
                    description = "Optional one-sentence reminder habit suggestion",
                    nullable = true,
                ),
            ),
            optionalProperties = listOf("recommendedCategory", "recommendedTip"),
        )
    }

    private val scriptBatchSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "scripts" to Schema.array(
                    items = Schema.string(),
                    description = "3 short, natural spoken reminder variations ready for popup text and TTS playback",
                ),
            ),
        )
    }

    private val chatSystemInstruction by lazy {
        content {
            text(
                "You are DeskWell AI Coach, a friendly, concise wellness assistant for desk workers. " +
                    "Respond naturally in the language requested by the user (Bangla or English; keep Bangla warm and natural using standard Bengali script). " +
                    "Keep advice practical, ergonomic, and concise. Include a brief reminder that DeskWell offers general wellness guidance rather than medical diagnosis when health symptoms are mentioned.",
            )
        }
    }

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val primaryCoachModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, coachSchema)
    }

    private val fallbackCoachModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, coachSchema)
    }

    private val primaryPostureModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, postureSchema)
    }

    private val fallbackPostureModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, postureSchema)
    }

    private val primaryScriptModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, scriptBatchSchema)
    }

    private val fallbackScriptModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, scriptBatchSchema)
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = chatSystemInstruction,
        )

    private fun createJsonModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeScheduleAndInsights(
        settings: Settings,
        reminders: List<Reminder>,
        summary: DaySummary,
        recentEvents: List<ReminderEvent>,
        language: Language,
    ): CoachResult {
        val contextPrompt = buildCoachPrompt(settings, reminders, summary, recentEvents, language)
        val rawJson = runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(contextPrompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        if (rawJson.isBlank()) {
            error("AI Coach returned an empty response.")
        }
        val dto = deskWellJson.decodeFromString(CoachAnalysisDto.serializer(), rawJson)
        val now = nowIso()
        val suggestions = dto.suggestions.take(3).map { s ->
            val kind = AiSuggestionActionKind.entries.firstOrNull { it.wire == s.actionKind }
                ?: AiSuggestionActionKind.GENERAL_TIP
            val validReminderId = s.targetReminderId?.takeIf { id -> reminders.any { it.id == id } }
            val cat = s.targetCategory?.let { wire -> Category.entries.firstOrNull { it.wire == wire } }
                ?: validReminderId?.let { id -> reminders.firstOrNull { it.id == id }?.category }
            AiCoachSuggestion(
                id = newUuid(),
                title = s.title.trim().take(120),
                summary = s.summary.trim().take(240),
                rationale = s.rationale.trim().take(400),
                actionKind = kind,
                targetReminderId = validReminderId,
                targetCategory = cat,
                proposedIntervalMinutes = s.proposedIntervalMinutes?.coerceIn(5, 240),
                proposedWaterGoalMl = s.proposedWaterGoalMl?.coerceIn(500, 6000),
                status = AiSuggestionStatus.PENDING,
                createdAt = now,
            )
        }
        return CoachResult(
            headline = AiCoachInsightHeadline(
                headline = dto.insightHeadline.trim(),
                body = dto.insightBody.trim(),
                updatedAt = now,
            ),
            suggestions = suggestions,
        )
    }

    suspend fun streamChatReply(
        history: List<AiChatMessage>,
        userMessage: String,
        language: Language,
        settings: Settings,
        reminders: List<Reminder>,
        summary: DaySummary,
        onStreamChunk: (String) -> Unit,
    ): String {
        val langLabel = when (language) {
            Language.BN -> "Bangla (বাংলা)"
            Language.DE -> "German"
            Language.EN -> "English"
        }
        val contextHeader = buildString {
            appendLine("[Live DeskWell User Snapshot]")
            appendLine("Preferred response language: $langLabel")
            appendLine("Today's water: ${summary.waterMl} ml / ${settings.water.goalMl} ml")
            appendLine("Today's reminders: ${summary.done} done, ${summary.snoozed} snoozed, ${summary.skipped} skipped")
            appendLine("Today's focus: ${summary.focusMinutes} min")
            appendLine(
                "Active reminders: " + reminders.filter { it.enabled }.joinToString("; ") { r ->
                    val sched = when (r.schedule.type) {
                        ScheduleType.INTERVAL -> "every ${r.schedule.intervalMinutes}m"
                        ScheduleType.DAILY -> r.schedule.times.joinToString(",")
                        ScheduleType.ONCE -> "once"
                        ScheduleType.DATES -> "dates"
                    }
                    "${r.name} (${r.category.wire}, $sched)"
                },
            )
        }

        val chatHistory: List<Content> = buildList {
            add(content("user") { text(contextHeader) })
            add(content("model") { text("Understood. I have your DeskWell context and will respond in $langLabel.") })
            history.filter { !it.isError && it.text.isNotBlank() }.takeLast(14).forEach { msg ->
                add(content(msg.role) { text(msg.text) })
            }
        }

        val fullReply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onStreamChunk(sb.toString())
                }
            }
            sb.toString()
        }
        if (fullReply.isBlank()) {
            error("Model returned an empty response.")
        }
        return fullReply.trim()
    }

    suspend fun generateReminderScripts(
        category: Category,
        language: Language,
        tone: AiMessageTone,
        customTopic: String,
    ): List<String> {
        val catLabel = CATEGORY_META[category]?.title ?: category.wire
        val langName = when (language) {
            Language.BN -> "Bangla (standard Bengali script)"
            Language.DE -> "German"
            Language.EN -> "English"
        }
        val prompt = buildString {
            appendLine("Generate 3 short spoken reminder messages for a desk wellness app called DeskWell.")
            appendLine("Category: $catLabel")
            appendLine("Language: $langName")
            appendLine("Tone: ${tone.label} (${tone.description})")
            if (customTopic.isNotBlank()) {
                appendLine("Custom note/focus: ${customTopic.trim()}")
            }
            appendLine("Each message must be 1–2 concise sentences (max 160 characters), natural when read aloud by voice TTS, with no markdown or emojis.")
        }

        val rawJson = runWithFallback(primaryScriptModel, fallbackScriptModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        if (rawJson.isBlank()) error("Model returned empty scripts.")
        val dto = deskWellJson.decodeFromString(ScriptBatchDto.serializer(), rawJson)
        return dto.scripts.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeVoiceAudio(
        text: String,
        language: Language,
        voice: GeminiTtsVoice,
    ): GeneratedAudioResult = withContext(Dispatchers.IO) {
        val model = Firebase.ai.generativeModel(
            modelName = TTS_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(voice.voiceName),
                )
            },
        )
        val langInstruction = when (language) {
            Language.BN -> "Read aloud warmly and clearly in Bangla: "
            Language.DE -> "Read aloud warmly and clearly in German: "
            Language.EN -> "Read aloud warmly and clearly in English: "
        }
        val response = withTimeout(TTS_TIMEOUT_MS) {
            model.generateContent(langInstruction + text.trim())
        }
        val inlinePart = response.candidates.firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.firstOrNull()
            ?: error("Gemini TTS did not return audio data.")

        val rawBytes = inlinePart.inlineData
        if (rawBytes.isEmpty()) error("Gemini TTS returned empty audio.")
        wrapAsPlayableAudio(rawBytes, inlinePart.mimeType)
    }

    suspend fun analyzeDeskPhoto(
        uri: Uri,
        language: Language,
        note: String,
    ): AiPostureReport {
        val bitmap = withContext(Dispatchers.IO) { decodeScaledBitmap(uri, maxDim = 1024) }
            ?: error("Could not read selected image.")
        val langName = when (language) {
            Language.BN -> "Bangla (বাংলা)"
            Language.DE -> "German"
            Language.EN -> "English"
        }
        val promptContent = content {
            image(bitmap)
            text(
                buildString {
                    appendLine("Analyze this workspace, monitor setup, lighting, or desk posture photo for desk ergonomics and eye health.")
                    appendLine("Respond in $langName.")
                    if (note.isNotBlank()) {
                        appendLine("User note: ${note.trim()}")
                    }
                    appendLine("Give a realistic posture/ergonomics score (0-100), a short summary, up to 4 visual findings, up to 4 practical fixes, and optionally the best matching DeskWell reminder category (posture, eyes, stretch, stand, rest) with a one-sentence tip.")
                },
            )
        }
        val rawJson = runWithFallback(primaryPostureModel, fallbackPostureModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        if (rawJson.isBlank()) error("Photo analysis returned an empty response.")
        val dto = deskWellJson.decodeFromString(PostureAnalysisDto.serializer(), rawJson)
        val cat = dto.recommendedCategory?.let { wire -> Category.entries.firstOrNull { it.wire == wire } }
        return AiPostureReport(
            id = newUuid(),
            summary = dto.summary.trim(),
            score = dto.postureScore.coerceIn(0, 100),
            findings = dto.findings.map { it.trim() }.filter { it.isNotEmpty() }.take(4),
            fixes = dto.fixes.map { it.trim() }.filter { it.isNotEmpty() }.take(4),
            recommendedCategory = cat,
            recommendedTip = dto.recommendedTip?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = nowIso(),
        )
    }

    private fun buildCoachPrompt(
        settings: Settings,
        reminders: List<Reminder>,
        summary: DaySummary,
        recentEvents: List<ReminderEvent>,
        language: Language,
    ): String {
        val langName = when (language) {
            Language.BN -> "Bangla (বাংলা)"
            Language.DE -> "German"
            Language.EN -> "English"
        }
        val countsByReminder = recentEvents.groupBy { it.reminderId }
        return buildString {
            appendLine("Analyze this DeskWell user's desk wellness patterns and propose up to 3 helpful, non-intrusive schedule/goal suggestions.")
            appendLine("Respond in $langName (all titles, summaries, rationales, headline, and body must be in $langName).")
            appendLine("Today summary: water=${summary.waterMl}ml / goal=${settings.water.goalMl}ml, done=${summary.done}, snoozed=${summary.snoozed}, skipped=${summary.skipped}, focus=${summary.focusMinutes}min.")
            appendLine("Current reminders:")
            reminders.forEach { r ->
                val evs = countsByReminder[r.id].orEmpty()
                val doneCnt = evs.count { it.action == EventAction.DONE }
                val snoozeCnt = evs.count { it.action == EventAction.SNOOZED }
                val skipCnt = evs.count { it.action == EventAction.SKIPPED }
                val sched = when (r.schedule.type) {
                    ScheduleType.INTERVAL -> "interval=${r.schedule.intervalMinutes}m"
                    ScheduleType.DAILY -> "daily=${r.schedule.times.joinToString(",")}"
                    ScheduleType.ONCE -> "once"
                    ScheduleType.DATES -> "dates"
                }
                appendLine("- id=${r.id}, name=${r.name}, cat=${r.category.wire}, enabled=${r.enabled}, $sched, 30d(done=$doneCnt, snoozed=$snoozeCnt, skipped=$skipCnt)")
            }
            appendLine("Rules:")
            appendLine("- Only use ADJUST_INTERVAL if targetReminderId has an interval schedule (set proposedIntervalMinutes between 10 and 180).")
            appendLine("- Only use ADJUST_WATER_GOAL if changing daily water goal (set proposedWaterGoalMl between 1000 and 5000).")
            appendLine("- Only use ENABLE_REMINDER if targetReminderId is currently disabled.")
            appendLine("- Use GENERAL_TIP for purely behavioral tips.")
        }
    }

    private fun wrapAsPlayableAudio(rawBytes: ByteArray, mimeType: String?): GeneratedAudioResult {
        val sniffed = sniffAudio(rawBytes)
        if (sniffed != null) {
            return GeneratedAudioResult(mime = sniffed, bytes = rawBytes)
        }
        // Raw 16-bit mono PCM (e.g. audio/L16;rate=24000) -> wrap in standard RIFF/WAV header for MediaPlayer.
        val sampleRate = Regex("rate=(\\d+)").find(mimeType.orEmpty())
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 96000)
            ?: 24000
        val wavBytes = pcm16ToWav(rawBytes, sampleRate = sampleRate, channels = 1)
        return GeneratedAudioResult(mime = "audio/wav", bytes = wavBytes)
    }

    private fun pcm16ToWav(pcm: ByteArray, sampleRate: Int, channels: Int): ByteArray {
        val byteRate = sampleRate * channels * 2
        val totalDataLen = pcm.size + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk size
            putShort(1.toShort()) // AudioFormat = 1 (PCM)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * 2).toShort()) // BlockAlign
            putShort(16.toShort()) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcm.size)
        }.array()
        return ByteArrayOutputStream(44 + pcm.size).apply {
            write(header)
            write(pcm)
        }.toByteArray()
    }

    private fun decodeScaledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val w = boundsOpts.outWidth
        val h = boundsOpts.outHeight
        if (w <= 0 || h <= 0) return null

        var sampleSize = 1
        while (w / sampleSize > maxDim * 2 || h / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val maxSide = maxOf(decoded.width, decoded.height)
        if (maxSide <= maxDim) return decoded
        val scale = maxDim.toFloat() / maxSide.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    }
}
