package com.example.ui.screens

import android.text.format.DateFormat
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.FocusKind
import com.example.domain.Settings
import com.example.domain.formatCountdown
import com.example.domain.formatTime
import com.example.domain.nowIso
import com.example.domain.parseIso
import com.example.ui.DeskWellUiState
import com.example.ui.components.DeskWellCard
import com.example.ui.components.PageHeader
import com.example.ui.components.ToggleRow
import com.example.ui.theme.LocalDeskWellColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    uiState: DeskWellUiState,
    onStartFocus: (FocusKind, Int, Boolean, Boolean, Boolean) -> Unit,
    onStopFocus: () -> Unit,
    onSaveSettings: (Settings, String?) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    val s = uiState.settings
    val focus = uiState.state.focus

    var minutes by remember { mutableIntStateOf(25) }
    var minutesText by remember { mutableStateOf("25") }
    var holdAll by remember { mutableStateOf(false) }

    val recentSessions = uiState.focusSessions.reversed().take(10)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                title = "Focus & Breaks",
                subtitle = "Hold normal reminders while you concentrate or are in a meeting.",
            )
        }

        item {
            val cardTitle = when {
                focus == null -> "Start a session"
                focus.kind == FocusKind.FOCUS -> "Focus mode is on"
                else -> "Meeting mode is on"
            }
            DeskWellCard(title = cardTitle) {
                if (focus != null) {
                    val endsMs = parseIso(focus.endsAt) ?: uiState.nowMillis
                    Text(
                        text = formatCountdown(endsMs - uiState.nowMillis),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.fg,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Ends at ${formatTime(endsMs, uiState.timeZone, s.timeFormat, false, is24h)}. Important reminders are held until then.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.fgMuted,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onStopFocus,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("end_focus_button"),
                    ) {
                        Text("End now")
                    }
                } else {
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { txt ->
                            minutesText = txt
                            txt.toIntOrNull()?.let { minutes = it.coerceIn(1, 480) }
                        },
                        label = { Text("Minutes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("focus_minutes_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(15, 25, 45, 60, 90).forEach { m ->
                            if (m == minutes) {
                                Button(
                                    onClick = {
                                        minutes = m
                                        minutesText = m.toString()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("focus_preset_$m"),
                                ) {
                                    Text("$m")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        minutes = m
                                        minutesText = m.toString()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("focus_preset_$m"),
                                ) {
                                    Text("$m")
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(
                        label = "Meeting mode: hold all reminders",
                        description = "Off = important reminders still come through.",
                        checked = holdAll,
                        onCheckedChange = { holdAll = it },
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onStartFocus(
                                    FocusKind.FOCUS,
                                    minutes,
                                    s.focusDefaults.pauseVoice,
                                    s.focusDefaults.pausePopup,
                                    false,
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("start_focus_button"),
                        ) {
                            Icon(Icons.Outlined.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start focus")
                        }
                        OutlinedButton(
                            onClick = {
                                onStartFocus(
                                    FocusKind.MEETING,
                                    minutes,
                                    s.focusDefaults.pauseVoice,
                                    s.focusDefaults.pausePopup,
                                    holdAll,
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("start_meeting_button"),
                        ) {
                            Icon(Icons.Outlined.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Meeting")
                        }
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "While focusing") {
                ToggleRow(
                    label = "Mute voice",
                    checked = s.focusDefaults.pauseVoice,
                    onCheckedChange = { v ->
                        onSaveSettings(s.copy(focusDefaults = s.focusDefaults.copy(pauseVoice = v), updatedAt = nowIso()), null)
                    },
                )
                ToggleRow(
                    label = "Hide popups (notification only)",
                    checked = s.focusDefaults.pausePopup,
                    onCheckedChange = { v ->
                        onSaveSettings(s.copy(focusDefaults = s.focusDefaults.copy(pausePopup = v), updatedAt = nowIso()), null)
                    },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Normal reminders due during focus are skipped (no backlog). Important ones are delivered once when focus ends.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.fgSubtle,
                )
            }
        }

        item {
            DeskWellCard(title = "Recent sessions") {
                if (recentSessions.isEmpty()) {
                    Text("No sessions in the last 7 days.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                } else {
                    val dateFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
                    recentSessions.forEachIndexed { idx, x ->
                        val startMs = parseIso(x.startedAt) ?: 0L
                        val endMs = parseIso(x.endedAt ?: x.endsAt) ?: startMs
                        val mins = maxOf(0, ((endMs - startMs) / 60_000.0).roundToInt())
                        val dStr = dateFmt.format(Instant.ofEpochMilli(startMs).atZone(ZoneId.of(uiState.timeZone)))
                        val tStr = formatTime(startMs, uiState.timeZone, s.timeFormat, false, is24h)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = x.kind.name.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.fg,
                                modifier = Modifier.width(80.dp),
                            )
                            Text(
                                text = "$dStr $tStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.fgMuted,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "$mins min",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.fgMuted,
                            )
                        }
                        if (idx < recentSessions.lastIndex) HorizontalDivider(color = colors.line)
                    }
                }
            }
        }
    }
}
