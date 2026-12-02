package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.domain.Category
import com.example.domain.formatHm
import com.example.domain.parseHm
import com.example.ui.theme.LocalDeskWellColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneOffset

fun categoryIcon(category: Category): ImageVector = when (category) {
    Category.WATER -> Icons.Outlined.WaterDrop
    Category.STAND -> Icons.Outlined.ArrowUpward
    Category.WALK -> Icons.Outlined.DirectionsWalk
    Category.EYES -> Icons.Outlined.Visibility
    Category.STRETCH -> Icons.Outlined.SelfImprovement
    Category.POSTURE -> Icons.Outlined.AccessibilityNew
    Category.BREATHING -> Icons.Outlined.Air
    Category.REST -> Icons.Outlined.Coffee
    Category.MEAL -> Icons.Outlined.Restaurant
    Category.CUSTOM -> Icons.Outlined.Notifications
}

@Composable
fun DeskWellCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    action: (@Composable () -> Unit)? = null,
    borderColor: Color? = null,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalDeskWellColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor ?: colors.surface,
        border = BorderStroke(1.dp, borderColor ?: colors.line),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null || action != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (title != null) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.fg,
                        )
                    }
                    if (action != null) action()
                }
            }
            content()
        }
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    sub: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeskWellColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.fgMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sub != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.fgSubtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = LocalDeskWellColors.current
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.fg,
                )
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.fgMuted,
                    )
                }
            }
            if (action != null) {
                Spacer(modifier = Modifier.width(12.dp))
                action()
            }
        }
    }
}

@Composable
fun DeskWellProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeskWellColors.current
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        color = colors.accent,
        trackColor = colors.surface3,
        strokeCap = StrokeCap.Round,
    )
}

@Composable
fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String? = null,
    testTag: String? = null,
) {
    val colors = LocalDeskWellColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.fg)
            if (description != null) {
                Text(text = description, style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private val WEEKDAY_LABELS = listOf(
    1 to "Mon",
    2 to "Tue",
    3 to "Wed",
    4 to "Thu",
    5 to "Fri",
    6 to "Sat",
    7 to "Sun",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayPickerRow(
    selectedDays: List<Int>,
    onChange: (List<Int>) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        WEEKDAY_LABELS.forEach { (day, label) ->
            val selected = day in selectedDays
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.accent else colors.surface2)
                    .border(
                        width = 1.dp,
                        color = if (selected) colors.accent else colors.line,
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable {
                        val updated = if (selected) {
                            selectedDays - day
                        } else {
                            (selectedDays + day).distinct().sorted()
                        }
                        onChange(updated)
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) Color.White else colors.fgMuted,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerChip(
    label: String,
    hm: String,
    onTimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeskWellColors.current
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedButton(
            onClick = { showDialog = true },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        ) {
            Text(text = hm, color = colors.fg)
        }
    }

    if (showDialog) {
        val total = runCatching { parseHm(hm) }.getOrDefault(9 * 60)
        val state = rememberTimePickerState(
            initialHour = (total / 60).coerceIn(0, 23),
            initialMinute = (total % 60).coerceIn(0, 59),
            is24Hour = true,
        )
        Dialog(onDismissRequest = { showDialog = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = label, style = MaterialTheme.typography.titleMedium, color = colors.fg)
                    Spacer(modifier = Modifier.height(16.dp))
                    TimePicker(state = state)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showDialog = false }) { Text("Cancel") }
                        Button(onClick = {
                            onTimeSelected(formatHm(state.hour * 60 + state.minute))
                            showDialog = false
                        }) {
                            Text("OK")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerChip(
    label: String,
    date: String?,
    onDateSelected: (String?) -> Unit,
    allowClear: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeskWellColors.current
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedButton(
            onClick = { showDialog = true },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        ) {
            Text(text = date ?: "Not set", color = if (date != null) colors.fg else colors.fgSubtle)
        }
    }

    if (showDialog) {
        val initialMs = date?.let {
            runCatching { java.time.LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMs)
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    val ms = state.selectedDateMillis
                    if (ms != null) {
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        onDateSelected(d)
                    }
                    showDialog = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                Row {
                    if (allowClear && date != null) {
                        TextButton(onClick = {
                            onDateSelected(null)
                            showDialog = false
                        }) {
                            Text("Clear")
                        }
                    }
                    TextButton(onClick = { showDialog = false }) { Text("Cancel") }
                }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun GuidedTimerControl(
    seconds: Int,
    label: String,
    onDone: (() -> Unit)? = null,
) {
    val colors = LocalDeskWellColors.current
    var running by remember(seconds, label) { mutableStateOf(false) }
    var remaining by remember(seconds, label) { mutableIntStateOf(seconds) }

    LaunchedEffect(running) {
        while (running && remaining > 0) {
            delay(1000L)
            remaining -= 1
            if (remaining <= 0) {
                running = false
                onDone?.invoke()
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "${remaining}s",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (running) colors.accent else colors.fgMuted,
        )
        Button(
            onClick = {
                if (remaining <= 0) remaining = seconds
                running = !running
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (running) colors.surface2 else colors.accent,
                contentColor = if (running) colors.fg else Color.White,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
            Text(
                text = when {
                    running -> "Pause"
                    remaining < seconds && remaining > 0 -> "Resume"
                    remaining == 0 -> "Restart"
                    else -> "Start ${seconds}s"
                },
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (remaining != seconds && !running) {
            TextButton(onClick = { remaining = seconds }) {
                Text("Reset", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
