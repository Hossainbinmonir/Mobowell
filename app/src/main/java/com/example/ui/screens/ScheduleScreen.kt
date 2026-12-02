package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.BreakWindow
import com.example.domain.DeliveryMode
import com.example.domain.QuietHours
import com.example.domain.ScheduleContext
import com.example.domain.Settings
import com.example.domain.WorkProfile
import com.example.domain.formatTime
import com.example.domain.localDate
import com.example.domain.newUuid
import com.example.domain.nowIso
import com.example.domain.occurrencesBetween
import com.example.ui.DeskWellUiState
import com.example.ui.components.DayPickerRow
import com.example.ui.components.DeskWellCard
import com.example.ui.components.PageHeader
import com.example.ui.components.TimePickerChip
import com.example.ui.components.ToggleRow
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalDeskWellColors

@Composable
fun ScheduleScreen(
    uiState: DeskWellUiState,
    onSaveSettings: (Settings, String?) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    var draft by remember(uiState.settings.updatedAt) { mutableStateOf<Settings?>(null) }
    val s = draft ?: uiState.settings
    val dirty = draft != null

    fun update(transform: (Settings) -> Settings) {
        draft = transform(s)
    }

    val profile = s.profiles.firstOrNull { it.id == s.activeProfileId } ?: s.profiles.firstOrNull()
    val ctx = ScheduleContext(uiState.timeZone, s)
    val horizon = uiState.nowMillis + 24L * 3600_000L
    val upcoming = uiState.reminders
        .filter { it.enabled && it.delivery != DeliveryMode.DISABLED }
        .flatMap { r -> occurrencesBetween(r, uiState.nowMillis, horizon, ctx, 50).map { t -> r to t } }
        .sortedBy { it.second }
        .take(24)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                title = "Schedule",
                subtitle = "All times use this device's clock and timezone (${uiState.timeZone}).",
            )
            if (dirty) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { draft = null },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text("Discard")
                    }
                    Button(
                        onClick = {
                            onSaveSettings(s.copy(updatedAt = nowIso()), "Schedule saved")
                            draft = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("save_schedule_button"),
                    ) {
                        Text("Save changes")
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "Work hours") {
                ToggleRow(
                    label = "Use work hours",
                    description = "Interval reminders without their own window run only inside these hours.",
                    checked = s.workEnabled,
                    onCheckedChange = { v -> update { it.copy(workEnabled = v) } },
                )
                Spacer(Modifier.height(8.dp))
                DropdownSelector(
                    label = "Active profile",
                    selectedLabel = profile?.name ?: "None",
                    options = s.profiles.map { it.id to it.name },
                    onSelected = { id -> update { it.copy(activeProfileId = id) } },
                )

                if (profile != null) {
                    val setProfile: (WorkProfile) -> Unit = { updated ->
                        update { st -> st.copy(profiles = st.profiles.map { if (it.id == updated.id) updated else it }) }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = profile.name,
                        onValueChange = { name -> setProfile(profile.copy(name = name.take(40))) },
                        label = { Text("Profile name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    DayPickerRow(
                        selectedDays = profile.days,
                        onChange = { days -> setProfile(profile.copy(days = days)) },
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimePickerChip(
                            label = "Start",
                            hm = profile.start,
                            onTimeSelected = { setProfile(profile.copy(start = it)) },
                            modifier = Modifier.weight(1f),
                        )
                        TimePickerChip(
                            label = "End (earlier = night shift)",
                            hm = profile.end,
                            onTimeSelected = { setProfile(profile.copy(end = it)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Breaks (no interval reminders)", style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
                    Spacer(Modifier.height(6.dp))
                    profile.breaks.forEachIndexed { idx, brk ->
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = brk.name,
                                    onValueChange = { name ->
                                        setProfile(profile.copy(breaks = profile.breaks.mapIndexed { j, b -> if (j == idx) b.copy(name = name) else b }))
                                    },
                                    label = { Text("Break name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        setProfile(profile.copy(breaks = profile.breaks.filterIndexed { j, _ -> j != idx }))
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Remove break", tint = colors.fgMuted)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TimePickerChip(
                                    label = "From",
                                    hm = brk.start,
                                    onTimeSelected = { start ->
                                        setProfile(profile.copy(breaks = profile.breaks.mapIndexed { j, b -> if (j == idx) b.copy(start = start) else b }))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                TimePickerChip(
                                    label = "Until",
                                    hm = brk.end,
                                    onTimeSelected = { end ->
                                        setProfile(profile.copy(breaks = profile.breaks.mapIndexed { j, b -> if (j == idx) b.copy(end = end) else b }))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                setProfile(profile.copy(breaks = profile.breaks + BreakWindow("Break", "13:00", "14:00")))
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add break")
                        }
                        OutlinedButton(
                            onClick = {
                                val id = newUuid()
                                val np = WorkProfile(id = id, name = "New profile")
                                update { it.copy(profiles = it.profiles + np, activeProfileId = id) }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New profile")
                        }
                    }
                    if (s.profiles.size > 1) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val remaining = s.profiles.filter { it.id != profile.id }
                                update { it.copy(profiles = remaining, activeProfileId = remaining.first().id) }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text("Delete profile")
                        }
                    }
                }
            }
        }

        item {
            DeskWellCard(
                title = "Quiet hours",
                action = { Text("No reminders at all", style = MaterialTheme.typography.labelSmall, color = colors.fgSubtle) },
            ) {
                s.quietHours.forEach { q ->
                    val setQuiet: (QuietHours) -> Unit = { updated ->
                        update { st -> st.copy(quietHours = st.quietHours.map { if (it.id == updated.id) updated else it }) }
                    }
                    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                            TimePickerChip(
                                label = "From",
                                hm = q.start,
                                onTimeSelected = { setQuiet(q.copy(start = it)) },
                                modifier = Modifier.weight(1f),
                            )
                            TimePickerChip(
                                label = "Until",
                                hm = q.end,
                                onTimeSelected = { setQuiet(q.copy(end = it)) },
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { update { st -> st.copy(quietHours = st.quietHours.filter { it.id != q.id }) } },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Remove quiet hours", tint = colors.fgMuted)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        DayPickerRow(selectedDays = q.days, onChange = { setQuiet(q.copy(days = it)) })
                        ToggleRow(label = "Enabled", checked = q.enabled, onCheckedChange = { setQuiet(q.copy(enabled = it)) })
                        HorizontalDivider(color = colors.line)
                    }
                }
                OutlinedButton(
                    onClick = {
                        update { st ->
                            st.copy(quietHours = st.quietHours + QuietHours(id = newUuid(), enabled = true, start = "22:00", end = "07:00"))
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add quiet hours")
                }
            }
        }

        item {
            DeskWellCard(
                title = "Next 24 hours",
                action = if (dirty) {
                    { Text("Includes unsaved changes", style = MaterialTheme.typography.labelSmall, color = colors.accent) }
                } else null,
            ) {
                if (upcoming.isEmpty()) {
                    Text("Nothing scheduled in the next 24 hours.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                } else {
                    val today = localDate(uiState.nowMillis, uiState.timeZone)
                    upcoming.forEach { (r, t) ->
                        val day = if (localDate(t, uiState.timeZone) == today) "Today" else "Tomorrow"
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$day ${formatTime(t, uiState.timeZone, s.timeFormat, false, is24h)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.fgMuted,
                                modifier = Modifier.width(120.dp),
                            )
                            Icon(categoryIcon(r.category), contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = r.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Pause, focus mode and snoozes can move or skip these. Reminders due within a minute of each other are grouped.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.fgSubtle,
                )
            }
        }
    }
}
