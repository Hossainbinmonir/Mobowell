package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AiCoachSuggestion
import com.example.domain.AiOpState
import com.example.domain.AiSuggestionActionKind
import com.example.domain.AiSuggestionStatus
import com.example.domain.Brand
import com.example.domain.CATEGORY_META
import com.example.domain.Category
import com.example.domain.Language
import com.example.domain.ScheduleType
import com.example.domain.formatCountdown
import com.example.domain.formatFullDate
import com.example.domain.formatTime
import com.example.domain.formatWater
import com.example.domain.localDate
import com.example.domain.nowIso
import com.example.domain.summarizeDay
import com.example.domain.waterProgress
import com.example.engine.CoachResult
import com.example.ui.DeskWellUiState
import com.example.ui.components.DeskWellCard
import com.example.ui.components.DeskWellProgressBar
import com.example.ui.components.PageHeader
import com.example.ui.components.StatCard
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalDeskWellColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverviewScreen(
    uiState: DeskWellUiState,
    coachState: AiOpState<CoachResult>,
    onPauseResume: () -> Unit,
    onNavigateFocus: () -> Unit,
    onNavigateReminders: () -> Unit,
    onNavigateSchedule: () -> Unit,
    onNavigateAiCoach: () -> Unit,
    onRefreshCoach: (Language) -> Unit,
    onApplySuggestion: (AiCoachSuggestion) -> Unit,
    onDismissSuggestion: (String) -> Unit,
    onAddWater: (Int) -> Unit,
    onTestVoice: () -> Unit,
    onDismissWelcome: () -> Unit,
    notificationPermissionMissing: Boolean,
    onRequestNotificationPermission: () -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    val s = uiState.settings
    val paused = uiState.state.pausedUntil != null
    val today = localDate(uiState.nowMillis, uiState.timeZone)
    val summary = summarizeDay(
        date = today,
        zone = uiState.timeZone,
        events = uiState.events,
        water = uiState.waterEntries,
        focus = uiState.focusSessions,
        nowMillis = uiState.nowMillis,
    )
    val enabledReminders = uiState.reminders.filter { it.enabled }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                title = formatTime(uiState.nowMillis, uiState.timeZone, s.timeFormat, withSeconds = true, systemIs24Hour = is24h),
                subtitle = "${formatFullDate(uiState.nowMillis, uiState.timeZone)} · ${uiState.timeZone}",
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (paused) {
                    Button(
                        onClick = onPauseResume,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("resume_all_button"),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Resume reminders")
                    }
                } else {
                    OutlinedButton(
                        onClick = onPauseResume,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("pause_all_button"),
                    ) {
                        Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pause all")
                    }
                }
                OutlinedButton(
                    onClick = onNavigateFocus,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("overview_focus_button"),
                ) {
                    Icon(Icons.Outlined.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Focus")
                }
            }
        }

        if (notificationPermissionMissing) {
            item {
                DeskWellCard(
                    title = "Enable notifications",
                    borderColor = colors.accent.copy(alpha = 0.4f),
                    containerColor = colors.accent.copy(alpha = 0.08f),
                ) {
                    Text(
                        text = "Allow notifications so DeskWell can remind you for water, movement, and eye breaks even when the app is in the background.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.fgMuted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRequestNotificationPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("grant_notifications_button"),
                    ) {
                        Text("Allow notifications")
                    }
                }
            }
        }

        if (!s.onboarded) {
            item {
                DeskWellCard(
                    title = "Welcome to ${Brand.NAME}",
                    borderColor = colors.accent.copy(alpha = 0.4f),
                    containerColor = colors.accent.copy(alpha = 0.06f),
                ) {
                    Text(
                        text = "DeskWell is already running with gentle starter reminders during your work hours (eye rest every 20 min, move every 30 min, stretch, water and lunch). Voice reminders use the bundled Akib (male) voice; switch to Rimjhim (female), a system voice or your own recordings in Voice Studio. Everything stays on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.fgMuted,
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onDismissWelcome,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("welcome_got_it_button"),
                        ) {
                            Text("Got it")
                        }
                        OutlinedButton(
                            onClick = onNavigateSchedule,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("welcome_work_hours_button"),
                        ) {
                            Text("Set my work hours")
                        }
                        OutlinedButton(
                            onClick = onTestVoice,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("welcome_test_voice_button"),
                        ) {
                            Icon(Icons.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play test voice")
                        }
                    }
                }
            }
        }

        item {
            val next = uiState.nextPlan
            val nextVal = if (next != null && !paused) formatCountdown(next.atMillis - uiState.nowMillis) else "—"
            val nextSub = when {
                paused -> "Paused"
                next != null -> next.names.joinToString(" + ")
                else -> "Nothing scheduled"
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        label = "Next reminder",
                        value = nextVal,
                        sub = nextSub,
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        label = "Completed today",
                        value = summary.done.toString(),
                        sub = "${summary.delivered} delivered · ${summary.snoozed} snoozed",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        label = "Water",
                        value = formatWater(summary.waterMl, s.water.unit, s.water.glassMl),
                        sub = "Goal ${formatWater(s.water.goalMl, s.water.unit, s.water.glassMl)}",
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        label = "Focus today",
                        value = "${summary.focusMinutes} min",
                        sub = if (uiState.state.focus != null) "In progress" else "—",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            val topPending = uiState.aiSuggestions.firstOrNull { it.status == AiSuggestionStatus.PENDING }
            val headline = uiState.aiInsightHeadline
            val isAnalyzing = coachState is AiOpState.Loading
            DeskWellCard(
                title = headline?.headline ?: "AI Wellness Coach",
                borderColor = colors.accent.copy(alpha = 0.35f),
                containerColor = colors.accent.copy(alpha = 0.06f),
                action = {
                    TextButton(
                        onClick = onNavigateAiCoach,
                        modifier = Modifier.testTag("overview_open_ai_coach"),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Open Coach", color = colors.accent)
                    }
                },
            ) {
                Text(
                    text = headline?.body
                        ?: "Analyze your water logs, snoozes, and breaks to get personalized Bangla or English schedule suggestions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
                if (topPending != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.line),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            Text(topPending.title, style = MaterialTheme.typography.titleSmall, color = colors.fg)
                            Spacer(Modifier.height(2.dp))
                            Text(topPending.summary, style = MaterialTheme.typography.labelMedium, color = colors.accent)
                            Spacer(Modifier.height(4.dp))
                            Text(topPending.rationale, style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onApplySuggestion(topPending) },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("overview_apply_ai_suggestion"),
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (topPending.actionKind == AiSuggestionActionKind.GENERAL_TIP) "Got it" else "Apply")
                                }
                                OutlinedButton(
                                    onClick = { onDismissSuggestion(topPending.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("overview_dismiss_ai_suggestion"),
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            onRefreshCoach(if (s.language == Language.BN) Language.BN else Language.EN)
                        },
                        enabled = !isAnalyzing,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("overview_refresh_ai_coach"),
                    ) {
                        Text(if (isAnalyzing) "Analyzing…" else "Get smart insight")
                    }
                }
                if (coachState is AiOpState.Error) {
                    Spacer(Modifier.height(8.dp))
                    Text(coachState.message, style = MaterialTheme.typography.bodySmall, color = colors.danger)
                }
            }
        }

        item {
            DeskWellCard(title = "Water") {
                DeskWellProgressBar(progress = waterProgress(summary.waterMl, s.water.goalMl))
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    s.water.containers.forEach { ml ->
                        OutlinedButton(
                            onClick = { onAddWater(ml) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("overview_add_water_$ml"),
                        ) {
                            Text("+$ml ml")
                        }
                    }
                }
            }
        }

        item {
            DeskWellCard(
                title = "Active reminders",
                action = {
                    TextButton(onClick = onNavigateReminders, modifier = Modifier.testTag("overview_manage_reminders")) {
                        Text("Manage", color = colors.accent)
                    }
                },
            ) {
                if (enabledReminders.isEmpty()) {
                    Text("No reminders enabled.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                } else {
                    enabledReminders.take(6).forEachIndexed { idx, r ->
                        val sched = when (r.schedule.type) {
                            ScheduleType.INTERVAL -> "every ${r.schedule.intervalMinutes} min"
                            ScheduleType.DAILY -> r.schedule.times.joinToString(", ")
                            ScheduleType.ONCE -> "once"
                            ScheduleType.DATES -> "${r.schedule.dates.size} date(s)"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = categoryIcon(r.category),
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = r.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = sched,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.fgMuted,
                            )
                        }
                        if (idx < enabledReminders.take(6).lastIndex) {
                            HorizontalDivider(color = colors.line)
                        }
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "Today by category") {
                if (summary.doneByCategory.isEmpty()) {
                    Text("Complete a reminder to see it here.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        summary.doneByCategory.forEach { (cat, count) ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.surface2,
                            ) {
                                Text(
                                    text = "${CATEGORY_META[cat]?.label ?: cat.wire}: $count",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.fg,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "About") {
                Text(
                    text = Brand.DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
            }
        }
    }
}
