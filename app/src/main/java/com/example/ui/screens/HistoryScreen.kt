package com.example.ui.screens

import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CATEGORY_META
import com.example.domain.EventAction
import com.example.domain.addDays
import com.example.domain.formatTime
import com.example.domain.formatWater
import com.example.domain.localDate
import com.example.domain.parseIso
import com.example.domain.summarizeDay
import com.example.ui.DeskWellUiState
import com.example.ui.components.DeskWellCard
import com.example.ui.components.PageHeader
import com.example.ui.components.StatCard
import com.example.ui.theme.LocalDeskWellColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    uiState: DeskWellUiState,
    onExportCsv: (Uri) -> Unit,
    onClearHistory: () -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val context = LocalContext.current
    val is24h = DateFormat.is24HourFormat(context)
    var days by remember { mutableIntStateOf(7) }
    var confirmClear by remember { mutableStateOf(false) }

    val today = localDate(uiState.nowMillis, uiState.timeZone)
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) onExportCsv(uri)
    }

    val dates = (0 until days).map { i -> addDays(today, -(days - 1 - i)) }
    val sums = dates.map { d ->
        summarizeDay(d, uiState.timeZone, uiState.events, uiState.waterEntries, uiState.focusSessions, uiState.nowMillis)
    }
    val totDelivered = sums.sumOf { it.delivered }
    val totDone = sums.sumOf { it.done }
    val totSnoozed = sums.sumOf { it.snoozed }
    val totWater = sums.sumOf { it.waterMl }
    val totFocus = sums.sumOf { it.focusMinutes }
    val maxDelivered = maxOf(1, sums.maxOfOrNull { it.delivered } ?: 1)

    val names = uiState.reminders.associate { it.id to it.name }
    val recentEvents = uiState.events.filter { it.action != EventAction.DELIVERED }.reversed().take(50)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                title = "History & Analytics",
                subtitle = "Habit counts only. Completion is done ÷ delivered; it is not a health score.",
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(7 to "Last 7 days", 14 to "Last 14 days", 30 to "Last 30 days").forEach { (d, label) ->
                    if (days == d) {
                        Button(
                            onClick = { days = d },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(label)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { days = d },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(label)
                        }
                    }
                }
                OutlinedButton(
                    onClick = { csvLauncher.launch("deskwell-history-$today.csv") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("export_csv_button"),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CSV")
                }
            }
        }

        item {
            val pctSub = if (totDelivered > 0) "${((totDone.toFloat() / totDelivered) * 100).roundToInt()}% completion" else null
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Delivered", totDelivered.toString(), modifier = Modifier.weight(1f))
                    StatCard("Done", totDone.toString(), sub = pctSub, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Snoozed", totSnoozed.toString(), modifier = Modifier.weight(1f))
                    StatCard("Water", formatWater(totWater, uiState.settings.water.unit, uiState.settings.water.glassMl), modifier = Modifier.weight(1f))
                    StatCard("Focus", "$totFocus min", modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            DeskWellCard(title = "Per day") {
                Row(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    sums.forEach { s ->
                        val delFrac = (s.delivered.toFloat() / maxDelivered.toFloat()).coerceIn(0f, 1f)
                        val doneFrac = (s.done.toFloat() / maxDelivered.toFloat()).coerceIn(0f, 1f)
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(delFrac)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(colors.surface3),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(doneFrac)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(colors.accent),
                                )
                            }
                            if (days <= 14 || s.date.endsWith("01") || s.date.endsWith("05") || s.date.endsWith("10") || s.date.endsWith("15") || s.date.endsWith("20") || s.date.endsWith("25")) {
                                Spacer(Modifier.height(4.dp))
                                Text(s.date.takeLast(2), style = MaterialTheme.typography.labelSmall, color = colors.fgMuted)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).background(colors.accent, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(6.dp))
                        Text("Done", style = MaterialTheme.typography.labelSmall, color = colors.fgMuted)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).background(colors.surface3, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(6.dp))
                        Text("Delivered", style = MaterialTheme.typography.labelSmall, color = colors.fgMuted)
                    }
                }
            }
        }

        item {
            DeskWellCard(
                title = "Recent actions",
                action = {
                    OutlinedButton(
                        onClick = { confirmClear = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("clear_history_button"),
                    ) {
                        Text("Clear history")
                    }
                },
            ) {
                if (recentEvents.isEmpty()) {
                    Text("No actions yet.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                } else {
                    recentEvents.forEachIndexed { idx, e ->
                        val ms = parseIso(e.at) ?: 0L
                        val label = names[e.reminderId] ?: CATEGORY_META[e.category]?.label ?: e.category.wire
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${e.at.substring(5, 10)} ${formatTime(ms, uiState.timeZone, uiState.settings.timeFormat, false, is24h)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.fgMuted,
                                modifier = Modifier.width(105.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = e.action.wire.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.fgMuted,
                            )
                        }
                        if (idx < recentEvents.lastIndex) HorizontalDivider(color = colors.line)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear history?") },
            text = { Text("Delete all reminder history, water logs and focus sessions? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger, contentColor = Color.White),
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            },
        )
    }
}
