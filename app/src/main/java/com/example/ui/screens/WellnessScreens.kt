package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.Category
import com.example.domain.Language
import com.example.domain.Reminder
import com.example.domain.VoicePackId
import com.example.ui.DeskWellUiState
import com.example.ui.components.DeskWellCard
import com.example.ui.components.GuidedTimerControl
import com.example.ui.components.PageHeader
import com.example.ui.theme.LocalDeskWellColors

private data class DeskExercise(
    val name: String,
    val seconds: Int,
    val steps: String,
)

private val EXERCISES = listOf(
    DeskExercise("Neck release", 30, "Sit tall. Slowly tilt your ear toward one shoulder, hold, then switch sides. Move gently and stop if anything hurts."),
    DeskExercise("Shoulder rolls", 30, "Roll your shoulders slowly backwards ten times, then forwards ten times."),
    DeskExercise("Upper-back stretch", 30, "Clasp your hands in front of you, round your upper back and push your hands away. Breathe slowly."),
    DeskExercise("Wrist & finger stretch", 30, "Extend one arm, palm up, and gently pull the fingers back with the other hand. Switch hands."),
    DeskExercise("Seated twist", 30, "Sit tall, place one hand on the opposite knee and gently turn your upper body. Switch sides."),
    DeskExercise("Calf raises", 45, "Stand behind your chair, hold the back for balance, rise onto your toes and lower slowly."),
    DeskExercise("Walk break", 120, "Walk around the room or to get water. Look at something far away while you walk."),
)

@Composable
fun MovementScreen(
    uiState: DeskWellUiState,
    onToast: (String) -> Unit,
    onSaveReminder: (Reminder, String?) -> Unit,
    onDuplicateReminder: (Reminder) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onPreviewPack: (VoicePackId, Category, Language, Float) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val movementCategories = setOf(
        Category.STAND,
        Category.WALK,
        Category.STRETCH,
        Category.POSTURE,
        Category.BREATHING,
        Category.REST,
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                title = "Movement & Exercises",
                subtitle = "Short, gentle routines. Listen to your body and skip anything uncomfortable.",
            )
        }

        item {
            DeskWellCard(title = "Quick routines") {
                EXERCISES.forEachIndexed { idx, ex ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(ex.name, style = MaterialTheme.typography.titleSmall, color = colors.fg)
                        Spacer(Modifier.height(2.dp))
                        Text(ex.steps, style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                        Spacer(Modifier.height(8.dp))
                        GuidedTimerControl(
                            seconds = ex.seconds,
                            label = ex.name,
                            onDone = { onToast("${ex.name} finished") },
                        )
                    }
                    if (idx < EXERCISES.lastIndex) {
                        HorizontalDivider(color = colors.line)
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "Movement reminders") {
                ReminderListSection(
                    uiState = uiState,
                    filter = { it.category in movementCategories },
                    onSaveReminder = onSaveReminder,
                    onDuplicateReminder = onDuplicateReminder,
                    onDeleteReminder = onDeleteReminder,
                    onPreviewPack = onPreviewPack,
                )
            }
        }
    }
}

@Composable
fun EyeCareScreen(
    uiState: DeskWellUiState,
    onToast: (String) -> Unit,
    onSaveReminder: (Reminder, String?) -> Unit,
    onDuplicateReminder: (Reminder) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onPreviewPack: (VoicePackId, Category, Language, Float) -> Unit,
) {
    val colors = LocalDeskWellColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                title = "Eye Care",
                subtitle = "Regular screen breaks. Not a substitute for an eye test; see an optician if you have symptoms.",
            )
        }

        item {
            DeskWellCard(title = "20-20-20 break") {
                Text(
                    text = "A popular habit: every 20 minutes, look at something about 20 feet (6 metres) away for 20 seconds.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.fgMuted,
                )
                Spacer(Modifier.height(12.dp))
                GuidedTimerControl(
                    seconds = 20,
                    label = "20 second eye break",
                    onDone = { onToast("Eye break finished") },
                )
            }
        }

        item {
            DeskWellCard(title = "Other quick ideas") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text("Blink break", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.fg)
                        Text("Blink slowly ten times.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                        Spacer(Modifier.height(6.dp))
                        GuidedTimerControl(seconds = 15, label = "Blink break", onDone = { onToast("Blink break finished") })
                    }
                    HorizontalDivider(color = colors.line)
                    Column {
                        Text("Palming", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.fg)
                        Text("Rub your hands warm, cup them over closed eyes and breathe.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                        Spacer(Modifier.height(6.dp))
                        GuidedTimerControl(seconds = 30, label = "Palming", onDone = { onToast("Palming finished") })
                    }
                    HorizontalDivider(color = colors.line)
                    Column {
                        Text("Screen check", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.fg)
                        Text("Keep the screen about an arm's length away with the top near eye level, and reduce glare.", style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "Eye reminders") {
                ReminderListSection(
                    uiState = uiState,
                    filter = { it.category == Category.EYES },
                    onSaveReminder = onSaveReminder,
                    onDuplicateReminder = onDuplicateReminder,
                    onDeleteReminder = onDeleteReminder,
                    onPreviewPack = onPreviewPack,
                )
            }
        }
    }
}
