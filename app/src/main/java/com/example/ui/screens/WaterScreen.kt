package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.Category
import com.example.domain.Language
import com.example.domain.Reminder
import com.example.domain.Settings
import com.example.domain.VoicePackId
import com.example.domain.WaterUnit
import com.example.domain.formatTime
import com.example.domain.formatWater
import com.example.domain.localDate
import com.example.domain.nowIso
import com.example.domain.parseIso
import com.example.domain.summarizeDay
import com.example.domain.waterProgress
import com.example.domain.weekDates
import com.example.ui.DeskWellUiState
import com.example.ui.components.DeskWellCard
import com.example.ui.components.DeskWellProgressBar
import com.example.ui.components.PageHeader
import com.example.ui.theme.LocalDeskWellColors
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaterScreen(
    uiState: DeskWellUiState,
    onAddWater: (Int) -> Unit,
    onUndoWater: () -> Unit,
    onSaveSettings: (Settings, String?) -> Unit,
    onSaveReminder: (Reminder, String?) -> Unit,
    onDuplicateReminder: (Reminder) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onPreviewPack: (VoicePackId, Category, Language, Float) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    val w = uiState.settings.water
    val today = localDate(uiState.nowMillis, uiState.timeZone)
    val todaySummary = summarizeDay(today, uiState.timeZone, uiState.events, uiState.waterEntries, uiState.focusSessions, uiState.nowMillis)
    val total = todaySummary.waterMl
    val week = weekDates(today, uiState.settings.weekStart)
    val entries = uiState.waterEntries
        .filter { parseIso(it.at)?.let { ms -> localDate(ms, uiState.timeZone) == today } == true }
        .takeLast(12)
        .reversed()

    var customAmount by remember { mutableStateOf("300") }
    var goalText by remember(w.goalMl) { mutableStateOf(w.goalMl.toString()) }
    var glassText by remember(w.glassMl) { mutableStateOf(w.glassMl.toString()) }
    var containersText by remember(w.containers) { mutableStateOf(w.containers.joinToString(", ")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                title = "Water Tracker",
                subtitle = "Log what you drink. Goals are your own; DeskWell does not give medical advice.",
            )
        }

        item {
            DeskWellCard(title = "Today") {
                Text(
                    text = formatWater(total, w.unit, w.glassMl),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.fg,
                )
                Text(
                    text = "of ${formatWater(w.goalMl, w.unit, w.glassMl)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
                Spacer(Modifier.height(10.dp))
                DeskWellProgressBar(progress = waterProgress(total, w.goalMl))
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    w.containers.forEach { ml ->
                        OutlinedButton(
                            onClick = { onAddWater(ml) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("water_quick_$ml"),
                        ) {
                            Text("+$ml ml")
                        }
                    }
                    TextButton(
                        onClick = onUndoWater,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("water_undo_button"),
                    ) {
                        Icon(Icons.Outlined.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Undo last")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customAmount,
                        onValueChange = { customAmount = it },
                        label = { Text("Custom (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("water_custom_input"),
                    )
                    Button(
                        onClick = {
                            val v = customAmount.toIntOrNull()
                            if (v != null && v in 1..5000) onAddWater(v)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("water_custom_add_button"),
                    ) {
                        Text("Add")
                    }
                }
                if (entries.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    entries.forEach { e ->
                        val ms = parseIso(e.at) ?: 0L
                        Text(
                            text = "${formatTime(ms, uiState.timeZone, uiState.settings.timeFormat, false, is24h)} · ${e.ml} ml",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.fgMuted,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "This week") {
                Row(
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    week.forEach { d ->
                        val ml = summarizeDay(d, uiState.timeZone, uiState.events, uiState.waterEntries, uiState.focusSessions, uiState.nowMillis).waterMl
                        val pct = if (w.goalMl > 0) (ml.toFloat() / w.goalMl.toFloat()).coerceIn(0f, 1f) else 0f
                        val dayLabel = LocalDate.parse(d).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface2),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(pct)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.accent),
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = if (d == today) colors.accent else colors.fgMuted,
                            )
                        }
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "Goal & units") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = goalText,
                            onValueChange = { goalText = it },
                            label = { Text("Daily goal (ml)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = glassText,
                            onValueChange = { glassText = it },
                            label = { Text("Glass size (ml)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    DropdownSelector(
                        label = "Show as",
                        selectedLabel = w.unit.label,
                        options = WaterUnit.entries.map { it to it.label },
                        onSelected = { unit ->
                            onSaveSettings(uiState.settings.copy(water = w.copy(unit = unit), updatedAt = nowIso()), "Saved")
                        },
                    )
                    OutlinedTextField(
                        value = containersText,
                        onValueChange = { containersText = it },
                        label = { Text("Quick buttons (ml, comma separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val newGoal = goalText.toIntOrNull()?.coerceIn(0, 20000) ?: w.goalMl
                            val newGlass = glassText.toIntOrNull()?.coerceIn(50, 2000) ?: w.glassMl
                            val newContainers = containersText.split(Regex("[,\\s]+"))
                                .mapNotNull { it.toIntOrNull() }
                                .filter { it in 10..5000 }
                                .take(6)
                                .ifEmpty { w.containers }
                            onSaveSettings(
                                uiState.settings.copy(
                                    water = w.copy(goalMl = newGoal, glassMl = newGlass, containers = newContainers),
                                    updatedAt = nowIso(),
                                ),
                                "Water settings saved",
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text("Save water settings")
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "Water reminders") {
                ReminderListSection(
                    uiState = uiState,
                    filter = { it.category == Category.WATER },
                    onSaveReminder = onSaveReminder,
                    onDuplicateReminder = onDuplicateReminder,
                    onDeleteReminder = onDeleteReminder,
                    onPreviewPack = onPreviewPack,
                )
            }
        }
    }
}
