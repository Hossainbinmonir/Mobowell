package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.domain.AiChatMessage
import com.example.domain.AiCoachSuggestion
import com.example.domain.AiOpState
import com.example.domain.AiPostureReport
import com.example.domain.AiSuggestionActionKind
import com.example.domain.AiSuggestionStatus
import com.example.domain.CATEGORY_META
import com.example.domain.Category
import com.example.domain.Language
import com.example.engine.CoachResult
import com.example.ui.DeskWellUiState
import com.example.ui.components.DeskWellCard
import com.example.ui.components.PageHeader
import com.example.ui.theme.LocalDeskWellColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private enum class AiCoachTab(val label: String) {
    COACH("Coach"),
    CHAT("Chat"),
    POSTURE("Posture"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCoachScreen(
    uiState: DeskWellUiState,
    coachState: AiOpState<CoachResult>,
    chatState: AiOpState<String>,
    postureState: AiOpState<AiPostureReport>,
    onRefreshCoach: (Language) -> Unit,
    onApplySuggestion: (AiCoachSuggestion) -> Unit,
    onDismissSuggestion: (String) -> Unit,
    onSendChat: (String, Language) -> Unit,
    onClearChat: () -> Unit,
    onSpeakText: (String, Language) -> Unit,
    onStopVoice: () -> Unit,
    onAnalyzePhoto: (Uri, Language, String) -> Unit,
    onEnableRecommendedCategory: (Category) -> Unit,
    onToast: (String) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    var activeTab by rememberSaveable { mutableStateOf(AiCoachTab.COACH) }
    var aiLang by rememberSaveable(uiState.settings.language) {
        mutableStateOf(
            if (uiState.settings.language == Language.BN) Language.BN else Language.EN,
        )
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PageHeader(
            title = "AI Wellness Coach",
            subtitle = "Schedule coaching, bilingual Bangla & English Q&A, and desk posture checks.",
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            AiCoachTab.entries.forEachIndexed { idx, tab ->
                SegmentedButton(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = AiCoachTab.entries.size),
                    modifier = Modifier.testTag("ai_tab_${tab.name.lowercase()}"),
                ) {
                    Text(
                        text = tab.label,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Response language:",
                style = MaterialTheme.typography.labelMedium,
                color = colors.fgMuted,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            FilterChip(
                selected = aiLang == Language.BN,
                onClick = { aiLang = Language.BN },
                label = { Text("বাংলা (Bangla)", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("ai_lang_bn"),
            )
            FilterChip(
                selected = aiLang == Language.EN,
                onClick = { aiLang = Language.EN },
                label = { Text("English", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("ai_lang_en"),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                AiCoachTab.COACH -> CoachInsightsTab(
                    uiState = uiState,
                    coachState = coachState,
                    aiLang = aiLang,
                    onRefreshCoach = onRefreshCoach,
                    onApplySuggestion = onApplySuggestion,
                    onDismissSuggestion = onDismissSuggestion,
                )
                AiCoachTab.CHAT -> WellnessChatTab(
                    uiState = uiState,
                    chatState = chatState,
                    aiLang = aiLang,
                    onSendChat = onSendChat,
                    onClearChat = onClearChat,
                    onSpeakText = onSpeakText,
                    onStopVoice = onStopVoice,
                )
                AiCoachTab.POSTURE -> PosturePhotoCheckTab(
                    uiState = uiState,
                    postureState = postureState,
                    aiLang = aiLang,
                    onAnalyzePhoto = onAnalyzePhoto,
                    onEnableRecommendedCategory = onEnableRecommendedCategory,
                    onToast = onToast,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoachInsightsTab(
    uiState: DeskWellUiState,
    coachState: AiOpState<CoachResult>,
    aiLang: Language,
    onRefreshCoach: (Language) -> Unit,
    onApplySuggestion: (AiCoachSuggestion) -> Unit,
    onDismissSuggestion: (String) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val pending = uiState.aiSuggestions.filter { it.status == AiSuggestionStatus.PENDING }
    val resolved = uiState.aiSuggestions.filter { it.status != AiSuggestionStatus.PENDING }.take(5)
    val headline = uiState.aiInsightHeadline
    val isLoading = coachState is AiOpState.Loading

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                color = colors.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.accent.copy(alpha = 0.12f),
                                    colors.surface,
                                ),
                            ),
                        )
                        .padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = headline?.headline ?: if (aiLang == Language.BN) {
                                "আপনার রুটিন বিশ্লেষণ করুন"
                            } else {
                                "Smart Routine Analysis"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.fg,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = headline?.body ?: if (aiLang == Language.BN) {
                            "পানি খাওয়া, রিমাইন্ডার সম্পন্ন ও স্নুজ প্যাটার্ন বিশ্লেষণ করে AI আপনাকে সময় সমন্বয়ের পরামর্শ দেবে—আপনার অনুমতি ছাড়া কিছুই বদলাবে না।"
                        } else {
                            "Gemini reviews your water intake, completed breaks, and snooze habits to suggest schedule improvements. Nothing changes unless you tap Apply."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.fgMuted,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onRefreshCoach(aiLang) },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_analyze_routine_button"),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (aiLang == Language.BN) "বিশ্লেষণ চলছে…" else "Analyzing…")
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (aiLang == Language.BN) "রুটিন বিশ্লেষণ করুন" else "Analyze my routine")
                        }
                    }

                    if (coachState is AiOpState.Error) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.danger.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = coachState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.danger,
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                            )
                        }
                    }
                }
            }
        }

        if (pending.isNotEmpty()) {
            item {
                Text(
                    text = if (aiLang == Language.BN) "প্রস্তাবিত পরিবর্তন (অনুমতির অপেক্ষায়)" else "Suggested adjustments (awaiting approval)",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.fg,
                )
            }
            items(pending, key = { it.id }) { s ->
                DeskWellCard(
                    title = s.title,
                    borderColor = colors.accent.copy(alpha = 0.3f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.accent.copy(alpha = 0.1f),
                    ) {
                        Text(
                            text = s.summary,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = s.rationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.fgMuted,
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onApplySuggestion(s) },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("apply_suggestion_${s.id}"),
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (s.actionKind == AiSuggestionActionKind.GENERAL_TIP) {
                                    if (aiLang == Language.BN) "বুঝেছি" else "Got it"
                                } else {
                                    if (aiLang == Language.BN) "প্রয়োগ করুন" else "Apply"
                                },
                            )
                        }
                        OutlinedButton(
                            onClick = { onDismissSuggestion(s.id) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("dismiss_suggestion_${s.id}"),
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (aiLang == Language.BN) "বাতিল" else "Dismiss")
                        }
                    }
                }
            }
        }

        if (resolved.isNotEmpty()) {
            item {
                DeskWellCard(title = if (aiLang == Language.BN) "সাম্প্রতিক সিদ্ধান্ত" else "Recent coach actions") {
                    resolved.forEachIndexed { idx, s ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.title, style = MaterialTheme.typography.bodySmall, color = colors.fg)
                                Text(s.summary, style = MaterialTheme.typography.labelSmall, color = colors.fgSubtle)
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (s.status == AiSuggestionStatus.APPLIED) colors.ok.copy(alpha = 0.14f) else colors.surface2,
                            ) {
                                Text(
                                    text = s.status.wire,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (s.status == AiSuggestionStatus.APPLIED) colors.ok else colors.fgMuted,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (idx < resolved.lastIndex) HorizontalDivider(color = colors.line)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WellnessChatTab(
    uiState: DeskWellUiState,
    chatState: AiOpState<String>,
    aiLang: Language,
    onSendChat: (String, Language) -> Unit,
    onClearChat: () -> Unit,
    onSpeakText: (String, Language) -> Unit,
    onStopVoice: () -> Unit,
) {
    val colors = LocalDeskWellColors.current
    var input by rememberSaveable { mutableStateOf("") }
    val isBusy = chatState is AiOpState.Loading || chatState is AiOpState.Streaming

    val quickPrompts = if (aiLang == Language.BN) {
        listOf(
            "আজ আমার পানি ও ব্রেকের অবস্থা কেমন?",
            "২ মিনিটের ঘাড় ও পিঠের স্ট্রেচ বলো",
            "চোখের ক্লান্তি কমাতে কী করবো?",
        )
    } else {
        listOf(
            "How is my water & break progress today?",
            "Suggest a 2-minute desk neck stretch",
            "How can I reduce eye strain right now?",
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (aiLang == Language.BN) "বাংলা ও ইংরেজি ওয়েলনেস চ্যাট" else "Bilingual Wellness Chat",
                style = MaterialTheme.typography.titleSmall,
                color = colors.fg,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (uiState.isVoicePlaying) {
                    TextButton(onClick = onStopVoice) {
                        Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop voice")
                    }
                }
                if (uiState.aiChatMessages.isNotEmpty()) {
                    TextButton(onClick = onClearChat, modifier = Modifier.testTag("ai_clear_chat_button")) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (uiState.aiChatMessages.isEmpty() && chatState !is AiOpState.Streaming && chatState !is AiOpState.Loading) {
                item {
                    DeskWellCard(
                        title = if (aiLang == Language.BN) "শুরু করতে নিচের যেকোনো প্রশ্ন ট্যাপ করুন" else "Ask anything about desk wellness",
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickPrompts.forEach { prompt ->
                                OutlinedButton(
                                    onClick = { onSendChat(prompt, aiLang) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Text(prompt, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            items(uiState.aiChatMessages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    onSpeak = { onSpeakText(msg.text, msg.language) },
                )
            }

            if (chatState is AiOpState.Loading) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.3f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (aiLang == Language.BN) "চিন্তা করছি…" else "Thinking…",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.fgMuted,
                            )
                        }
                    }
                }
            } else if (chatState is AiOpState.Streaming) {
                item {
                    ChatBubble(
                        message = AiChatMessage(
                            id = "streaming",
                            role = "model",
                            text = chatState.partialText,
                            language = aiLang,
                            createdAt = "",
                        ),
                        onSpeak = null,
                    )
                }
            }

            if (chatState is AiOpState.Error) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.danger.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = chatState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.danger,
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(600) },
                placeholder = {
                    Text(
                        if (aiLang == Language.BN) "বাংলা বা ইংরেজিতে লিখুন…" else "Ask in English or বাংলা…",
                    )
                },
                maxLines = 3,
                modifier = Modifier.weight(1f).testTag("ai_chat_input"),
            )
            Button(
                onClick = {
                    val toSend = input.trim()
                    if (toSend.isNotEmpty()) {
                        input = ""
                        onSendChat(toSend, aiLang)
                    }
                },
                enabled = !isBusy && input.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_chat_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: AiChatMessage,
    onSpeak: (() -> Unit)?,
) {
    val colors = LocalDeskWellColors.current
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isUser) colors.accent else colors.surface,
            border = if (isUser) null else BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth(0.92f),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) Color.White else colors.fg,
                )
                if (!isUser && onSpeak != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = onSpeak) {
                            Icon(Icons.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Read aloud", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PosturePhotoCheckTab(
    uiState: DeskWellUiState,
    postureState: AiOpState<AiPostureReport>,
    aiLang: Language,
    onAnalyzePhoto: (Uri, Language, String) -> Unit,
    onEnableRecommendedCategory: (Category) -> Unit,
    onToast: (String) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val context = LocalContext.current

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var previewBitmap by remember(selectedUri) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(selectedUri) {
        val uri = selectedUri
        previewBitmap = if (uri == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                }.getOrNull()
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) selectedUri = uri
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && pendingCameraUri != null) {
            selectedUri = pendingCameraUri
        }
    }

    val launchCamera: () -> Unit = {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "desk_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            onToast("Camera permission denied. You can still pick a photo from gallery.")
        }
    }

    val isAnalyzing = postureState is AiOpState.Loading
    val latestReport = uiState.aiPostureReports.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DeskWellCard(
                title = if (aiLang == Language.BN) "ডেস্ক পশ্চার ও আই-কেয়ার ফটো চেক" else "Desk Posture & Eye-Care Photo Check",
            ) {
                Text(
                    text = if (aiLang == Language.BN) {
                        "আপনার ডেস্ক সেটআপ বা বসার ভঙ্গির একটি ছবি দিন—AI মনিটরের উচ্চতা, আলো ও বসার পজিশন পরীক্ষা করে পরামর্শ দেবে।"
                    } else {
                        "Pick or capture a photo of your desk setup or sitting posture. Gemini checks monitor height, lighting glare, and neck/back ergonomics."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_pick_photo_button"),
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (aiLang == Language.BN) "ছবি বাছাই করুন" else "Pick photo")
                    }
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) launchCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_take_photo_button"),
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (aiLang == Language.BN) "ক্যামেরা" else "Take photo")
                    }
                }

                AnimatedVisibility(visible = previewBitmap != null) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Selected workspace photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(240) },
                    label = {
                        Text(if (aiLang == Language.BN) "অতিরিক্ত নোট (ঐচ্ছিক)" else "Optional note (e.g. neck feels stiff)")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val uri = selectedUri
                        if (uri != null) onAnalyzePhoto(uri, aiLang, note)
                    },
                    enabled = selectedUri != null && !isAnalyzing,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_analyze_photo_button"),
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (aiLang == Language.BN) "বিশ্লেষণ হচ্ছে…" else "Analyzing photo…")
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (aiLang == Language.BN) "ছবি বিশ্লেষণ করুন" else "Analyze ergonomics")
                    }
                }

                if (postureState is AiOpState.Error) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.danger.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = postureState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.danger,
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                        )
                    }
                }
            }
        }

        if (latestReport != null) {
            item {
                PostureReportCard(
                    report = latestReport,
                    onEnableRecommendedCategory = onEnableRecommendedCategory,
                )
            }
        }
    }
}

@Composable
private fun PostureReportCard(
    report: AiPostureReport,
    onEnableRecommendedCategory: (Category) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val scoreColor = when {
        report.score >= 75 -> colors.ok
        report.score >= 50 -> colors.accent
        else -> colors.danger
    }

    DeskWellCard(
        title = "Latest Ergonomics Report",
        action = {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = scoreColor.copy(alpha = 0.14f),
            ) {
                Text(
                    text = "Score ${report.score}/100",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scoreColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        },
    ) {
        Text(report.summary, style = MaterialTheme.typography.bodyMedium, color = colors.fg)
        if (report.findings.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Observations", style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
            Spacer(Modifier.height(4.dp))
            report.findings.forEach { f ->
                Text("• $f", style = MaterialTheme.typography.bodySmall, color = colors.fg)
            }
        }
        if (report.fixes.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Recommended Fixes", style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
            Spacer(Modifier.height(4.dp))
            report.fixes.forEach { fix ->
                Text("✓ $fix", style = MaterialTheme.typography.bodySmall, color = colors.ok)
            }
        }
        val recCat = report.recommendedCategory
        if (recCat != null || report.recommendedTip != null) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.line)
            Spacer(Modifier.height(10.dp))
            report.recommendedTip?.let { tip ->
                Text(tip, style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                Spacer(Modifier.height(8.dp))
            }
            if (recCat != null) {
                OutlinedButton(
                    onClick = { onEnableRecommendedCategory(recCat) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text("Check ${CATEGORY_META[recCat]?.label ?: recCat.wire} reminder")
                }
            }
        }
    }
}
