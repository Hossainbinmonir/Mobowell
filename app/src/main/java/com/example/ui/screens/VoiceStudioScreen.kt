package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.AiMessageTone
import com.example.domain.AiOpState
import com.example.domain.CATEGORY_META
import com.example.domain.Category
import com.example.domain.GeminiTtsVoice
import com.example.domain.Language
import com.example.domain.MessageTemplate
import com.example.domain.Settings
import com.example.domain.VoiceAsset
import com.example.domain.VoicePackId
import com.example.domain.VoiceProfile
import com.example.domain.newUuid
import com.example.domain.nowIso
import com.example.domain.voiceMatchesLanguage
import com.example.ui.DeskWellUiState
import com.example.ui.components.DeskWellCard
import com.example.ui.components.PageHeader
import com.example.ui.theme.LocalDeskWellColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceStudioScreen(
    uiState: DeskWellUiState,
    scriptGenState: AiOpState<List<String>>,
    ttsGenState: AiOpState<VoiceAsset>,
    onPreviewPack: (VoicePackId, Category, Language, Float) -> Unit,
    onPreviewSpeech: (String, Language, String?, Float, Float, Float) -> Unit,
    onPreviewAudio: (String, Float) -> Unit,
    onStopVoice: () -> Unit,
    onSaveSettings: (Settings, String?) -> Unit,
    onImportAudio: (Uri) -> Unit,
    onRenameAudio: (String, String) -> Unit,
    onDeleteAudio: (String) -> Unit,
    onSaveTemplate: (MessageTemplate, String?) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onGenerateAiScripts: (Category, Language, AiMessageTone, String) -> Unit,
    onGenerateGeminiTts: (String, Language, GeminiTtsVoice, Category, String) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val s = uiState.settings

    var packCat by remember { mutableStateOf(Category.WALK) }
    var packLang by remember { mutableStateOf(Language.BN) }
    var ttsPreviewText by remember { mutableStateOf("Time to stand up and take a short walk.") }

    var msgCat by remember { mutableStateOf(Category.WALK) }
    var msgLang by remember { mutableStateOf(Language.EN) }
    var newTemplateText by remember { mutableStateOf("") }

    var renameTarget by remember { mutableStateOf<VoiceAsset?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<VoiceAsset?>(null) }

    var aiCat by remember { mutableStateOf(Category.WATER) }
    var aiLang by remember { mutableStateOf(Language.BN) }
    var aiTone by remember { mutableStateOf(AiMessageTone.GENTLE) }
    var aiTopic by remember { mutableStateOf("") }
    var geminiVoice by remember { mutableStateOf(GeminiTtsVoice.KORE) }
    var geminiTtsText by remember { mutableStateOf("পানি খাওয়ার সময় হয়েছে! এক গ্লাস পানি খেয়ে নিন।") }
    var geminiClipName by remember { mutableStateOf("") }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportAudio(uri)
    }

    val prof = s.voiceProfiles.firstOrNull { it.id == s.defaultVoiceProfileId } ?: s.voiceProfiles.firstOrNull()
    val saveProfile: (VoiceProfile) -> Unit = { updated ->
        val exists = s.voiceProfiles.any { it.id == updated.id }
        val list = if (exists) s.voiceProfiles.map { if (it.id == updated.id) updated else it } else s.voiceProfiles + updated
        onSaveSettings(s.copy(voiceProfiles = list, updatedAt = nowIso()), null)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                title = "Voice Studio",
                subtitle = "Bundled voices, system voices, your own recordings and the message library.",
            )
        }

        item {
            DeskWellCard(
                title = "Bundled voices",
                action = if (uiState.isVoicePlaying) {
                    {
                        TextButton(onClick = onStopVoice, modifier = Modifier.testTag("stop_voice_button")) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                } else null,
            ) {
                Text(
                    text = "Recorded with ElevenLabs and shipped inside the app, so they work offline. Choose a voice per reminder in its editor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "Reminder",
                        selectedLabel = CATEGORY_META[packCat]?.label ?: packCat.wire,
                        options = Category.entries.map { it to (CATEGORY_META[it]?.label ?: it.wire) },
                        onSelected = { packCat = it },
                        modifier = Modifier.weight(1f),
                    )
                    DropdownSelector(
                        label = "Language",
                        selectedLabel = if (packLang == Language.BN) "Bangla" else "English",
                        options = listOf(Language.BN to "Bangla", Language.EN to "English"),
                        onSelected = { packLang = it },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VoicePackId.entries.forEach { pack ->
                        OutlinedButton(
                            onClick = { onPreviewPack(pack, packCat, packLang, s.masterVolume) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("preview_pack_${pack.id}"),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(pack.label)
                        }
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "System voices (offline TTS)") {
                Text(
                    text = "Uses the voices installed on this device to read reminder messages. Voices are listed by name and language only; DeskWell doesn't guess gender." +
                        if (uiState.systemVoices.isEmpty()) " Using device default TTS voice." else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
                if (prof != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DropdownSelector(
                            label = "Profile",
                            selectedLabel = prof.name,
                            options = s.voiceProfiles.map { it.id to it.name },
                            onSelected = { id -> onSaveSettings(s.copy(defaultVoiceProfileId = id, updatedAt = nowIso()), null) },
                            modifier = Modifier.weight(1f),
                        )
                        DropdownSelector(
                            label = "Language",
                            selectedLabel = prof.language.displayLabel,
                            options = Language.entries.map { it to it.displayLabel },
                            onSelected = { lang -> saveProfile(prof.copy(language = lang, voiceName = null)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val matching = uiState.systemVoices.filter { voiceMatchesLanguage(it.lang, prof.language) }
                    val voiceOptions = listOf("" to "Automatic (first matching)") + matching.map { v ->
                        v.name to "${v.name} (${v.lang})${if (v.offline) "" else " – online"}"
                    }
                    DropdownSelector(
                        label = "Voice",
                        selectedLabel = prof.voiceName ?: "Automatic (first matching)",
                        options = voiceOptions,
                        onSelected = { name -> saveProfile(prof.copy(voiceName = name.ifBlank { null })) },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Rate ${String.format(Locale.US, "%.2f", prof.rate)}", style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
                    Slider(
                        value = prof.rate,
                        onValueChange = { saveProfile(prof.copy(rate = it)) },
                        valueRange = 0.5f..2.0f,
                    )
                    Text("Pitch ${String.format(Locale.US, "%.2f", prof.pitch)}", style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
                    Slider(
                        value = prof.pitch,
                        onValueChange = { saveProfile(prof.copy(pitch = it)) },
                        valueRange = 0.25f..2.0f,
                    )
                    Text("Volume ${String.format(Locale.US, "%.2f", prof.volume)}", style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
                    Slider(
                        value = prof.volume,
                        onValueChange = { saveProfile(prof.copy(volume = it)) },
                        valueRange = 0f..1.0f,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ttsPreviewText,
                            onValueChange = { ttsPreviewText = it },
                            label = { Text("Preview text") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                onPreviewSpeech(ttsPreviewText, prof.language, prof.voiceName, prof.rate, prof.pitch, prof.volume * s.masterVolume)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("tts_preview_button"),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Preview")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val newProf = VoiceProfile(
                                id = newUuid(),
                                name = "Profile ${s.voiceProfiles.size + 1}",
                            )
                            onSaveSettings(
                                s.copy(voiceProfiles = s.voiceProfiles + newProf, defaultVoiceProfileId = newProf.id, updatedAt = nowIso()),
                                "Voice profile added",
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New profile")
                    }
                }
            }
        }

        item {
            DeskWellCard(
                title = "My audio",
                action = {
                    OutlinedButton(
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("upload_audio_button"),
                    ) {
                        Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Upload")
                    }
                },
            ) {
                Text(
                    text = "Your own recordings, stored only on this device (max 15 MB each). Pick them in a reminder's voice setting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
                Spacer(Modifier.height(8.dp))
                if (uiState.voiceAssets.isEmpty()) {
                    Text("No audio yet.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                } else {
                    uiState.voiceAssets.forEachIndexed { idx, a ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(a.name, style = MaterialTheme.typography.bodyMedium, color = colors.fg)
                                Text("${a.bytes / 1024} KB", style = MaterialTheme.typography.labelSmall, color = colors.fgSubtle)
                            }
                            IconButton(
                                onClick = { onPreviewAudio(a.id, s.masterVolume) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = "Play ${a.name}")
                            }
                            IconButton(
                                onClick = {
                                    renameTarget = a
                                    renameText = a.name
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Rename ${a.name}")
                            }
                            IconButton(
                                onClick = { deleteTarget = a },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete ${a.name}")
                            }
                        }
                        if (idx < uiState.voiceAssets.lastIndex) HorizontalDivider(color = colors.line)
                    }
                }
            }
        }

        item {
            val isGeneratingScripts = scriptGenState is AiOpState.Loading
            val isGeneratingTts = ttsGenState is AiOpState.Loading
            DeskWellCard(
                title = "Gemini AI Script & Voice (TTS)",
                borderColor = colors.accent.copy(alpha = 0.35f),
            ) {
                Text(
                    text = "Generate personalized Bangla or English reminder messages and synthesize expressive Gemini TTS clips saved straight to My audio for offline alarm playback.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "Category",
                        selectedLabel = CATEGORY_META[aiCat]?.label ?: aiCat.wire,
                        options = Category.entries.map { it to (CATEGORY_META[it]?.label ?: it.wire) },
                        onSelected = { aiCat = it },
                        modifier = Modifier.weight(1f),
                    )
                    DropdownSelector(
                        label = "Language",
                        selectedLabel = aiLang.displayLabel,
                        options = listOf(Language.BN, Language.EN, Language.DE).map { it to it.displayLabel },
                        onSelected = { aiLang = it },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "Tone",
                        selectedLabel = aiTone.label,
                        options = AiMessageTone.entries.map { it to it.label },
                        onSelected = { aiTone = it },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = aiTopic,
                        onValueChange = { aiTopic = it.take(100) },
                        label = { Text("Focus/hint (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onGenerateAiScripts(aiCat, aiLang, aiTone, aiTopic) },
                    enabled = !isGeneratingScripts,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_generate_scripts_button"),
                ) {
                    if (isGeneratingScripts) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Writing scripts…")
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("Generate 3 AI scripts")
                    }
                }

                if (scriptGenState is AiOpState.Error) {
                    Spacer(Modifier.height(8.dp))
                    Text(scriptGenState.message, style = MaterialTheme.typography.bodySmall, color = colors.danger)
                } else if (scriptGenState is AiOpState.Success) {
                    Spacer(Modifier.height(10.dp))
                    scriptGenState.data.forEach { script ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surface2,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(script, style = MaterialTheme.typography.bodySmall, color = colors.fg)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { geminiTtsText = script }) {
                                        Text("Use for Gemini TTS")
                                    }
                                    TextButton(onClick = {
                                        val nextOrder = (uiState.templates.filter { it.category == aiCat && it.language == aiLang }.maxOfOrNull { it.order } ?: 0) + 1
                                        onSaveTemplate(
                                            MessageTemplate(
                                                id = newUuid(),
                                                category = aiCat,
                                                language = aiLang,
                                                text = script,
                                                order = nextOrder,
                                                builtIn = false,
                                            ),
                                            "Saved to Message Library",
                                        )
                                    }) {
                                        Text("Save to Library")
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = colors.line)
                Spacer(Modifier.height(12.dp))

                Text("Gemini Voice Synthesizer (saves offline audio clip)", style = MaterialTheme.typography.titleSmall, color = colors.fg)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "Gemini Voice",
                        selectedLabel = geminiVoice.label,
                        options = GeminiTtsVoice.entries.map { it to it.label },
                        onSelected = { geminiVoice = it },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = geminiClipName,
                        onValueChange = { geminiClipName = it.take(80) },
                        label = { Text("Clip name (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = geminiTtsText,
                    onValueChange = { geminiTtsText = it.take(400) },
                    label = { Text("Spoken reminder text (Bangla or English)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("gemini_tts_input"),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onGenerateGeminiTts(geminiTtsText, aiLang, geminiVoice, aiCat, geminiClipName) },
                    enabled = !isGeneratingTts && geminiTtsText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("gemini_tts_generate_button"),
                ) {
                    if (isGeneratingTts) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Synthesizing audio…")
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Generate & Save Offline Clip")
                    }
                }
                if (ttsGenState is AiOpState.Error) {
                    Spacer(Modifier.height(8.dp))
                    Text(ttsGenState.message, style = MaterialTheme.typography.bodySmall, color = colors.danger)
                }
            }
        }

        item {
            val items = uiState.templates
                .filter { it.category == msgCat && it.language == msgLang }
                .sortedBy { it.order }

            DeskWellCard(title = "Message library") {
                Text(
                    text = "Reminders without their own messages pick from here (shown in the popup and read by system voices).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "Category",
                        selectedLabel = CATEGORY_META[msgCat]?.label ?: msgCat.wire,
                        options = Category.entries.map { it to (CATEGORY_META[it]?.label ?: it.wire) },
                        onSelected = { msgCat = it },
                        modifier = Modifier.weight(1f),
                    )
                    DropdownSelector(
                        label = "Language",
                        selectedLabel = msgLang.displayLabel,
                        options = Language.entries.map { it to it.displayLabel },
                        onSelected = { msgLang = it },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (items.isEmpty()) {
                    Text("No messages for this category and language.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                } else {
                    items.forEachIndexed { idx, tpl ->
                        var edited by remember(tpl.id, tpl.text) { mutableStateOf(tpl.text) }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = edited,
                                onValueChange = { edited = it.take(500) },
                                modifier = Modifier.weight(1f),
                                trailingIcon = {
                                    if (edited.trim().isNotEmpty() && edited.trim() != tpl.text) {
                                        TextButton(onClick = { onSaveTemplate(tpl.copy(text = edited.trim()), "Saved") }) {
                                            Text("Save")
                                        }
                                    }
                                },
                            )
                            IconButton(
                                enabled = idx > 0,
                                onClick = {
                                    val other = items[idx - 1]
                                    onSaveTemplate(tpl.copy(order = other.order), null)
                                    onSaveTemplate(other.copy(order = if (tpl.order == other.order) tpl.order + 1 else tpl.order), null)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up")
                            }
                            IconButton(
                                enabled = idx < items.lastIndex,
                                onClick = {
                                    val other = items[idx + 1]
                                    onSaveTemplate(tpl.copy(order = other.order), null)
                                    onSaveTemplate(other.copy(order = if (tpl.order == other.order) tpl.order - 1 else tpl.order), null)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down")
                            }
                            IconButton(
                                onClick = { onDeleteTemplate(tpl.id) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete message")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTemplateText,
                        onValueChange = { newTemplateText = it.take(500) },
                        placeholder = { Text("New message…") },
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val trimmed = newTemplateText.trim()
                            if (trimmed.isNotEmpty()) {
                                val nextOrder = (items.lastOrNull()?.order ?: 0) + 1
                                onSaveTemplate(
                                    MessageTemplate(
                                        id = newUuid(),
                                        category = msgCat,
                                        language = msgLang,
                                        text = trimmed,
                                        order = nextOrder,
                                        builtIn = false,
                                    ),
                                    "Added",
                                )
                                newTemplateText = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }
    }

    renameTarget?.let { asset ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename audio") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(120) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameAudio(asset.id, renameText.trim())
                    renameTarget = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            },
        )
    }

    deleteTarget?.let { asset ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${asset.name}\"?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAudio(asset.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger, contentColor = Color.White),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}
