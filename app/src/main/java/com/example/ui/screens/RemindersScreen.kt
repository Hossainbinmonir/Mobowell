package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.CATEGORY_META
import com.example.domain.Category
import com.example.domain.DeliveryMode
import com.example.domain.Language
import com.example.domain.Priority
import com.example.domain.Reminder
import com.example.domain.ScheduleContext
import com.example.domain.ScheduleType
import com.example.domain.SnoozePolicy
import com.example.domain.TimeWindow
import com.example.domain.VoiceMode
import com.example.domain.VoicePackId
import com.example.domain.formatTime
import com.example.domain.newReminder
import com.example.domain.newUuid
import com.example.domain.nextOccurrence
import com.example.domain.nowIso
import com.example.ui.DeskWellUiState
import com.example.ui.components.DatePickerChip
import com.example.ui.components.DayPickerRow
import com.example.ui.components.DeskWellCard
import com.example.ui.components.PageHeader
import com.example.ui.components.TimePickerChip
import com.example.ui.components.ToggleRow
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalDeskWellColors
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

fun scheduleSummary(r: Reminder): String {
    val s = r.schedule
    val days = when {
        s.days.size == 7 -> "every day"
        s.days.size == 5 && 6 !in s.days && 7 !in s.days -> "weekdays"
        else -> "${s.days.size} days/week"
    }
    return when (s.type) {
        ScheduleType.INTERVAL -> {
            val win = s.window?.let { "${it.start}–${it.end}" }
                ?: if (s.useWorkHours) "work hours" else "all day"
            "Every ${s.intervalMinutes} min · $win · $days"
        }
        ScheduleType.DAILY -> "At ${s.times.joinToString(", ").ifEmpty { "—" }} · $days"
        ScheduleType.ONCE -> "Once at ${s.onceAt?.replace('T', ' ') ?: "—"}"
        ScheduleType.DATES -> "${s.dates.size} date(s) at ${s.times.joinToString(", ").ifEmpty { "—" }}"
    }
}

@Composable
fun RemindersScreen(
    uiState: DeskWellUiState,
    onSaveReminder: (Reminder, String?) -> Unit,
    onDuplicateReminder: (Reminder) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onPreviewPack: (VoicePackId, Category, Language, Float) -> Unit,
    onGenerateAiScripts: (suspend (Category, Language) -> Result<List<String>>)? = null,
) {
    val colors = LocalDeskWellColors.current
    var editorState by remember { mutableStateOf<Pair<Reminder, Boolean>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            PageHeader(
                title = "Reminders",
                subtitle = "Every reminder is editable. Defaults are friendly starting points, not medical advice.",
                action = {
                    Button(
                        onClick = {
                            val r = newReminder(now = nowIso(), id = newUuid(), name = "My reminder", category = Category.CUSTOM)
                            editorState = r to true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("new_reminder_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                },
            )
        }

        items(uiState.reminders, key = { it.id }) { r ->
            ReminderRowCard(
                reminder = r,
                uiState = uiState,
                onToggle = { enabled ->
                    onSaveReminder(
                        r.copy(enabled = enabled, updatedAt = nowIso(), revision = r.revision + 1),
                        null,
                    )
                },
                onEdit = { editorState = r to false },
                onDuplicate = { onDuplicateReminder(r) },
                onDelete = { onDeleteReminder(r.id) },
            )
        }
    }

    editorState?.let { (initial, isNew) ->
        ReminderEditorSheet(
            initial = initial,
            isNew = isNew,
            uiState = uiState,
            onDismiss = { editorState = null },
            onSave = { saved ->
                onSaveReminder(saved, if (isNew) "Reminder created" else "Saved")
                editorState = null
            },
            onPreviewPack = onPreviewPack,
            onGenerateAiScripts = onGenerateAiScripts,
        )
    }
}

@Composable
fun ReminderListSection(
    uiState: DeskWellUiState,
    filter: (Reminder) -> Boolean,
    onSaveReminder: (Reminder, String?) -> Unit,
    onDuplicateReminder: (Reminder) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onPreviewPack: (VoicePackId, Category, Language, Float) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val filtered = uiState.reminders.filter(filter)
    var editorState by remember { mutableStateOf<Pair<Reminder, Boolean>?>(null) }

    if (filtered.isEmpty()) {
        Text("No reminders here yet.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filtered.forEach { r ->
                ReminderRowCard(
                    reminder = r,
                    uiState = uiState,
                    onToggle = { enabled ->
                        onSaveReminder(
                            r.copy(enabled = enabled, updatedAt = nowIso(), revision = r.revision + 1),
                            null,
                        )
                    },
                    onEdit = { editorState = r to false },
                    onDuplicate = { onDuplicateReminder(r) },
                    onDelete = { onDeleteReminder(r.id) },
                )
            }
        }
    }

    editorState?.let { (initial, isNew) ->
        ReminderEditorSheet(
            initial = initial,
            isNew = isNew,
            uiState = uiState,
            onDismiss = { editorState = null },
            onSave = { saved ->
                onSaveReminder(saved, "Saved")
                editorState = null
            },
            onPreviewPack = onPreviewPack,
        )
    }
}

@Composable
fun ReminderRowCard(
    reminder: Reminder,
    uiState: DeskWellUiState,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    val ctx = ScheduleContext(uiState.timeZone, uiState.settings)
    val next = if (reminder.enabled && reminder.delivery != DeliveryMode.DISABLED) {
        nextOccurrence(reminder, uiState.nowMillis, ctx)
    } else null
    var confirmDelete by remember { mutableStateOf(false) }

    DeskWellCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = categoryIcon(reminder.category),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.fg,
                )
                val nextText = next?.let { " · next ${formatTime(it, uiState.timeZone, uiState.settings.timeFormat, false, is24h)}" }.orEmpty()
                Text(
                    text = "${scheduleSummary(reminder)} · ${reminder.delivery.label}$nextText",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
            }
            Switch(
                checked = reminder.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("toggle_reminder_${reminder.id}"),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_reminder_${reminder.id}")) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit ${reminder.name}", tint = colors.fgMuted)
            }
            IconButton(onClick = onDuplicate, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate ${reminder.name}", tint = colors.fgMuted)
            }
            IconButton(onClick = { confirmDelete = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete ${reminder.name}", tint = colors.fgMuted)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${reminder.name}\"?") },
            text = { Text("Its history stays.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger, contentColor = Color.White),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderEditorSheet(
    initial: Reminder,
    isNew: Boolean,
    uiState: DeskWellUiState,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit,
    onPreviewPack: (VoicePackId, Category, Language, Float) -> Unit,
    onGenerateAiScripts: (suspend (Category, Language) -> Result<List<String>>)? = null,
) {
    val colors = LocalDeskWellColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var r by remember(initial.id) { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    var snoozeText by remember(initial.id) { mutableStateOf(initial.snoozeOptions.joinToString(", ")) }
    var intervalText by remember(initial.id) { mutableStateOf(initial.schedule.intervalMinutes.toString()) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.bg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (isNew) "New reminder" else "Edit \"${initial.name}\"",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.fg,
            )

            OutlinedTextField(
                value = r.name,
                onValueChange = { r = r.copy(name = it.take(80)) },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("editor_name_input"),
            )

            DropdownSelector(
                label = "Category",
                selectedLabel = CATEGORY_META[r.category]?.label ?: r.category.wire,
                options = Category.entries.map { it to (CATEGORY_META[it]?.label ?: it.wire) },
                onSelected = { r = r.copy(category = it) },
            )

            DeskWellCard(title = "When") {
                val s = r.schedule
                DropdownSelector(
                    label = "Schedule type",
                    selectedLabel = s.type.label,
                    options = ScheduleType.entries.map { it to it.label },
                    onSelected = { r = r.copy(schedule = s.copy(type = it)) },
                )
                Spacer(Modifier.height(10.dp))

                if (s.type == ScheduleType.INTERVAL) {
                    OutlinedTextField(
                        value = intervalText,
                        onValueChange = { txt ->
                            intervalText = txt
                            val mins = txt.toIntOrNull()?.coerceIn(1, 1440)
                            if (mins != null) r = r.copy(schedule = s.copy(intervalMinutes = mins))
                        },
                        label = { Text("Every (minutes)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (s.type == ScheduleType.ONCE) {
                    val curDate = s.onceAt?.take(10)
                    val curTime = s.onceAt?.drop(11)?.take(5) ?: "12:00"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatePickerChip(
                            label = "Date",
                            date = curDate,
                            allowClear = false,
                            onDateSelected = { d ->
                                if (d != null) r = r.copy(schedule = s.copy(onceAt = "${d}T$curTime"))
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TimePickerChip(
                            label = "Time",
                            hm = curTime,
                            onTimeSelected = { hm ->
                                val d = curDate ?: com.example.domain.localDate(uiState.nowMillis, uiState.timeZone)
                                r = r.copy(schedule = s.copy(onceAt = "${d}T$hm"))
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (s.type == ScheduleType.DAILY || s.type == ScheduleType.DATES) {
                    Text("Times", style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        s.times.forEach { t ->
                            Surface(shape = RoundedCornerShape(999.dp), color = colors.surface2) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                ) {
                                    Text(t, style = MaterialTheme.typography.labelMedium, color = colors.fg)
                                    IconButton(
                                        onClick = { r = r.copy(schedule = s.copy(times = s.times - t)) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Remove $t", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TimePickerChip(
                        label = "Add time",
                        hm = "12:00",
                        onTimeSelected = { hm ->
                            if (hm !in s.times) r = r.copy(schedule = s.copy(times = (s.times + hm).sorted()))
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (s.type == ScheduleType.DATES) {
                    Text("Dates", style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        s.dates.forEach { d ->
                            Surface(shape = RoundedCornerShape(999.dp), color = colors.surface2) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                ) {
                                    Text(d, style = MaterialTheme.typography.labelMedium, color = colors.fg)
                                    IconButton(
                                        onClick = { r = r.copy(schedule = s.copy(dates = s.dates - d)) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Remove $d", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    DatePickerChip(
                        label = "Add date",
                        date = null,
                        allowClear = false,
                        onDateSelected = { d ->
                            if (d != null && d !in s.dates) r = r.copy(schedule = s.copy(dates = (s.dates + d).sorted()))
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (s.type == ScheduleType.INTERVAL || s.type == ScheduleType.DAILY) {
                    Text("Days", style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
                    Spacer(Modifier.height(6.dp))
                    DayPickerRow(
                        selectedDays = s.days,
                        onChange = { days -> r = r.copy(schedule = s.copy(days = days)) },
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (s.type == ScheduleType.INTERVAL) {
                    ToggleRow(
                        label = "Own time window",
                        description = when {
                            s.window != null -> null
                            s.useWorkHours -> "Uses your active work profile (breaks excluded)."
                            else -> "Runs all day on active days."
                        },
                        checked = s.window != null,
                        onCheckedChange = { useOwn ->
                            r = r.copy(
                                schedule = s.copy(
                                    window = if (useOwn) TimeWindow("09:00", "17:00") else null,
                                ),
                            )
                        },
                    )
                    if (s.window != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TimePickerChip(
                                label = "From",
                                hm = s.window.start,
                                onTimeSelected = { r = r.copy(schedule = s.copy(window = s.window.copy(start = it))) },
                                modifier = Modifier.weight(1f),
                            )
                            TimePickerChip(
                                label = "Until",
                                hm = s.window.end,
                                onTimeSelected = { r = r.copy(schedule = s.copy(window = s.window.copy(end = it))) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        ToggleRow(
                            label = "Only during work hours",
                            checked = s.useWorkHours,
                            onCheckedChange = { r = r.copy(schedule = s.copy(useWorkHours = it)) },
                        )
                    }
                }

                if (s.type != ScheduleType.ONCE) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatePickerChip(
                            label = "Start date (optional)",
                            date = s.startDate,
                            onDateSelected = { r = r.copy(schedule = s.copy(startDate = it)) },
                            modifier = Modifier.weight(1f),
                        )
                        DatePickerChip(
                            label = "End date (optional)",
                            date = s.endDate,
                            onDateSelected = { r = r.copy(schedule = s.copy(endDate = it)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            DeskWellCard(title = "How") {
                DropdownSelector(
                    label = "Delivery",
                    selectedLabel = r.delivery.label,
                    options = DeliveryMode.entries.map { it to it.label },
                    onSelected = { r = r.copy(delivery = it) },
                )
                Spacer(Modifier.height(10.dp))
                DropdownSelector(
                    label = "Language",
                    selectedLabel = r.language.displayLabel,
                    options = Language.entries.map { it to it.displayLabel },
                    onSelected = { r = r.copy(language = it) },
                )
                Spacer(Modifier.height(10.dp))

                val voiceOptions = listOf(
                    "pack:akib" to "Akib (male) – bundled voice",
                    "pack:rimjhim" to "Rimjhim (female) – bundled voice",
                    "tts" to "System voice (reads the message)",
                    "audio" to "My uploaded audio",
                    "none" to "No voice",
                )
                val currentVoiceKey = when (r.voice.mode) {
                    VoiceMode.PACK -> "pack:${r.voice.packId.id}"
                    VoiceMode.TTS -> "tts"
                    VoiceMode.AUDIO -> "audio"
                    VoiceMode.NONE -> "none"
                }
                DropdownSelector(
                    label = "Voice",
                    selectedLabel = voiceOptions.firstOrNull { it.first == currentVoiceKey }?.second ?: "Voice",
                    options = voiceOptions,
                    onSelected = { key ->
                        val updatedVoice = when (key) {
                            "pack:akib" -> r.voice.copy(mode = VoiceMode.PACK, packId = VoicePackId.AKIB)
                            "pack:rimjhim" -> r.voice.copy(mode = VoiceMode.PACK, packId = VoicePackId.RIMJHIM)
                            "tts" -> r.voice.copy(mode = VoiceMode.TTS)
                            "audio" -> r.voice.copy(mode = VoiceMode.AUDIO)
                            else -> r.voice.copy(mode = VoiceMode.NONE)
                        }
                        r = r.copy(voice = updatedVoice)
                    },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Volume ${(r.voice.volume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.fgMuted,
                )
                Slider(
                    value = r.voice.volume,
                    onValueChange = { r = r.copy(voice = r.voice.volume.let { _ -> r.voice.copy(volume = it) }) },
                    valueRange = 0f..1f,
                )

                if (r.voice.mode == VoiceMode.PACK) {
                    OutlinedButton(
                        onClick = { onPreviewPack(r.voice.packId, r.category, r.language, r.voice.volume) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Preview voice")
                    }
                }

                if (r.voice.mode == VoiceMode.TTS) {
                    Spacer(Modifier.height(8.dp))
                    val profiles = uiState.settings.voiceProfiles
                    val profileOptions = listOf("" to "Default profile") + profiles.map { it.id to it.name }
                    val selectedProfileLabel = profileOptions.firstOrNull { it.first == (r.voice.profileId ?: "") }?.second ?: "Default profile"
                    DropdownSelector(
                        label = "Voice profile",
                        selectedLabel = selectedProfileLabel,
                        options = profileOptions,
                        onSelected = { id -> r = r.copy(voice = r.voice.copy(profileId = id.ifBlank { null })) },
                    )
                }

                if (r.voice.mode == VoiceMode.AUDIO) {
                    Spacer(Modifier.height(8.dp))
                    if (uiState.voiceAssets.isEmpty()) {
                        Text("No audio uploaded yet. Add files in Voice Studio.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                    } else {
                        uiState.voiceAssets.forEach { asset ->
                            val checked = asset.id in r.voice.audioIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val nextIds = if (checked) r.voice.audioIds - asset.id else r.voice.audioIds + asset.id
                                        r = r.copy(voice = r.voice.copy(audioIds = nextIds))
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Spacer(Modifier.width(6.dp))
                                Text(asset.name, style = MaterialTheme.typography.bodyMedium, color = colors.fg)
                            }
                        }
                        if (r.voice.audioIds.size > 1) {
                            ToggleRow(
                                label = "Pick one at random each time",
                                checked = r.voice.randomAudio,
                                onCheckedChange = { r = r.copy(voice = r.voice.copy(randomAudio = it)) },
                            )
                        }
                    }
                }
            }

            DeskWellCard(
                title = "Messages",
                action = { Text("Empty = use message library", style = MaterialTheme.typography.labelSmall, color = colors.fgSubtle) },
            ) {
                r.messages.forEachIndexed { idx, msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = msg,
                            onValueChange = { updated ->
                                r = r.copy(messages = r.messages.mapIndexed { j, x -> if (j == idx) updated.take(500) else x })
                            },
                            singleLine = false,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { r = r.copy(messages = r.messages.filterIndexed { j, _ -> j != idx }) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Remove message")
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { r = r.copy(messages = r.messages + "") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add message")
                    }
                    if (onGenerateAiScripts != null) {
                        OutlinedButton(
                            onClick = {
                                aiLoading = true
                                aiError = null
                                scope.launch {
                                    val res = onGenerateAiScripts(r.category, r.language)
                                    aiLoading = false
                                    res.onSuccess { scripts ->
                                        val merged = (r.messages.filter { it.isNotBlank() } + scripts).distinct()
                                        r = r.copy(messages = merged, randomMessage = merged.size > 1)
                                    }.onFailure { err ->
                                        aiError = err.localizedMessage ?: "Failed to generate AI messages."
                                    }
                                }
                            },
                            enabled = !aiLoading,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_ai_suggest_messages"),
                        ) {
                            if (aiLoading) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Writing…")
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.accent)
                                Spacer(Modifier.width(6.dp))
                                Text("AI Suggest")
                            }
                        }
                    }
                }
                aiError?.let { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = colors.danger)
                }
                if (r.messages.size > 1) {
                    ToggleRow(
                        label = "Random message each time",
                        checked = r.randomMessage,
                        onCheckedChange = { r = r.copy(randomMessage = it) },
                    )
                }
            }

            DeskWellCard(title = "Behaviour") {
                OutlinedTextField(
                    value = snoozeText,
                    onValueChange = { txt ->
                        snoozeText = txt
                        val parsed = txt.split(Regex("[,\\s]+"))
                            .mapNotNull { it.toIntOrNull() }
                            .filter { it in 1..240 }
                            .distinct()
                            .take(5)
                        if (parsed.isNotEmpty()) r = r.copy(snoozeOptions = parsed)
                    },
                    label = { Text("Snooze options (minutes, comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                ToggleRow(
                    label = "Wait for snooze before next reminder",
                    description = "Off = the regular schedule continues while snoozed.",
                    checked = r.snoozePolicy == SnoozePolicy.WAIT,
                    onCheckedChange = { r = r.copy(snoozePolicy = if (it) SnoozePolicy.WAIT else SnoozePolicy.KEEP) },
                )
                ToggleRow(
                    label = "Important",
                    description = "Important reminders are held until focus ends instead of being skipped.",
                    checked = r.priority == Priority.IMPORTANT,
                    onCheckedChange = { r = r.copy(priority = if (it) Priority.IMPORTANT else Priority.NORMAL) },
                )
                ToggleRow(
                    label = "Respect quiet hours",
                    checked = r.respectQuietHours,
                    onCheckedChange = { r = r.copy(respectQuietHours = it) },
                )
                ToggleRow(
                    label = "Pause during focus mode",
                    checked = r.pauseInFocus,
                    onCheckedChange = { r = r.copy(pauseInFocus = it) },
                )
                ToggleRow(
                    label = "Group with reminders due at the same time",
                    checked = r.group,
                    onCheckedChange = { r = r.copy(group = it) },
                )
            }

            error?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.danger)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text("Cancel")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val cleaned = r.copy(
                            name = r.name.trim(),
                            messages = r.messages.map { it.trim() }.filter { it.isNotEmpty() },
                            updatedAt = nowIso(),
                            revision = if (isNew) 0 else r.revision + 1,
                        )
                        val s = cleaned.schedule
                        error = when {
                            cleaned.name.isEmpty() -> "Enter a reminder name."
                            (s.type == ScheduleType.DAILY || s.type == ScheduleType.DATES) && s.times.isEmpty() -> "Add at least one time."
                            s.type == ScheduleType.ONCE && s.onceAt.isNullOrBlank() -> "Pick a date and time."
                            s.type == ScheduleType.DATES && s.dates.isEmpty() -> "Add at least one date."
                            (s.type == ScheduleType.INTERVAL || s.type == ScheduleType.DAILY) && s.days.isEmpty() -> "Pick at least one day."
                            else -> null
                        }
                        if (error == null) onSave(cleaned)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_save_button"),
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DropdownSelector(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelected(value)
                        expanded = false
                    },
                )
            }
        }
    }
}
