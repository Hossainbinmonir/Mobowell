package com.example.domain

import kotlinx.serialization.Serializable

enum class AiSuggestionStatus(val wire: String) {
    PENDING("PENDING"),
    APPLIED("APPLIED"),
    DISMISSED("DISMISSED"),
}

enum class AiSuggestionActionKind(val wire: String) {
    ADJUST_INTERVAL("ADJUST_INTERVAL"),
    ADJUST_WATER_GOAL("ADJUST_WATER_GOAL"),
    ENABLE_REMINDER("ENABLE_REMINDER"),
    GENERAL_TIP("GENERAL_TIP"),
}

enum class AiMessageTone(val label: String, val description: String) {
    GENTLE("Gentle", "Warm, calm and encouraging"),
    ENERGETIC("Energetic", "Upbeat and motivating"),
    MINIMAL("Minimal", "Short and to the point"),
    HUMOROUS("Light & Friendly", "Playful desk humor"),
}

enum class GeminiTtsVoice(val voiceName: String, val label: String, val styleHint: String) {
    KORE("Kore", "Kore (Warm)", "Calm & clear"),
    PUCK("Puck", "Puck (Upbeat)", "Friendly & energetic"),
    AOEDE("Aoede", "Aoede (Soft)", "Gentle & soothing"),
    ZEPHYR("Zephyr", "Zephyr (Crisp)", "Balanced & natural"),
}

data class AiChatMessage(
    val id: String,
    val role: String, // "user" | "model"
    val text: String,
    val language: Language,
    val createdAt: String,
    val isError: Boolean = false,
)

data class AiCoachSuggestion(
    val id: String,
    val title: String,
    val summary: String,
    val rationale: String,
    val actionKind: AiSuggestionActionKind,
    val targetReminderId: String? = null,
    val targetCategory: Category? = null,
    val proposedIntervalMinutes: Int? = null,
    val proposedFixedTime: String? = null,
    val proposedWaterGoalMl: Int? = null,
    val status: AiSuggestionStatus = AiSuggestionStatus.PENDING,
    val createdAt: String,
)

data class AiPostureReport(
    val id: String,
    val summary: String,
    val score: Int,
    val findings: List<String>,
    val fixes: List<String>,
    val recommendedCategory: Category? = null,
    val recommendedTip: String? = null,
    val createdAt: String,
)

data class AiCoachInsightHeadline(
    val headline: String,
    val body: String,
    val updatedAt: String,
)

sealed interface AiOpState<out T> {
    data object Idle : AiOpState<Nothing>
    data object Loading : AiOpState<Nothing>
    data class Streaming(val partialText: String) : AiOpState<Nothing>
    data class Success<T>(val data: T) : AiOpState<T>
    data class Error(val message: String) : AiOpState<Nothing>
}

@Serializable
data class CoachSuggestionDto(
    val title: String,
    val summary: String,
    val rationale: String,
    val actionKind: String,
    val targetReminderId: String? = null,
    val targetCategory: String? = null,
    val proposedIntervalMinutes: Int? = null,
    val proposedWaterGoalMl: Int? = null,
)

@Serializable
data class CoachAnalysisDto(
    val insightHeadline: String,
    val insightBody: String,
    val suggestions: List<CoachSuggestionDto> = emptyList(),
)

@Serializable
data class PostureAnalysisDto(
    val postureScore: Int,
    val summary: String,
    val findings: List<String> = emptyList(),
    val fixes: List<String> = emptyList(),
    val recommendedCategory: String? = null,
    val recommendedTip: String? = null,
)

@Serializable
data class ScriptBatchDto(
    val scripts: List<String> = emptyList(),
)
