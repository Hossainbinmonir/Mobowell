package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.BackupParseResult
import com.example.domain.BackupPayload
import com.example.domain.Brand
import com.example.domain.CatchUpPolicy
import com.example.domain.Language
import com.example.domain.Settings
import com.example.domain.ThemeMode
import com.example.domain.TimeFormat
import com.example.domain.localDate
import com.example.domain.nowIso
import com.example.ui.DeskWellUiState
import com.example.ui.components.DeskWellCard
import com.example.ui.components.PageHeader
import com.example.ui.components.ToggleRow
import com.example.ui.theme.LocalDeskWellColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: DeskWellUiState,
    onSaveSettings: (Settings, String?) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val context = LocalContext.current
    val s = uiState.settings
    var popupSecondsText by remember(s.popupSeconds) { mutableStateOf(s.popupSeconds.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(title = "Settings")
        }

        item {
            DeskWellCard(title = "General") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DropdownSelector(
                            label = "Default language",
                            selectedLabel = s.language.displayLabel,
                            options = Language.entries.map { it to it.displayLabel },
                            onSelected = { onSaveSettings(s.copy(language = it, updatedAt = nowIso()), "Saved") },
                            modifier = Modifier.weight(1f),
                        )
                        DropdownSelector(
                            label = "Theme",
                            selectedLabel = s.theme.label,
                            options = ThemeMode.entries.map { it to it.label },
                            onSelected = { onSaveSettings(s.copy(theme = it, updatedAt = nowIso()), "Theme updated") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DropdownSelector(
                            label = "Time format",
                            selectedLabel = s.timeFormat.label,
                            options = TimeFormat.entries.map { it to it.label },
                            onSelected = { onSaveSettings(s.copy(timeFormat = it, updatedAt = nowIso()), "Saved") },
                            modifier = Modifier.weight(1f),
                        )
                        val weekOptions = listOf(1 to "Monday", 6 to "Saturday", 7 to "Sunday")
                        DropdownSelector(
                            label = "Week starts on",
                            selectedLabel = weekOptions.firstOrNull { it.first == s.weekStart }?.second ?: "Monday",
                            options = weekOptions,
                            onSelected = { onSaveSettings(s.copy(weekStart = it, updatedAt = nowIso()), "Saved") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = "Timezone: ${uiState.timeZone} (from this device; change it in system settings).",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.fgSubtle,
                    )
                }
            }
        }

        item {
            DeskWellCard(title = "Popups & notifications") {
                ToggleRow(
                    label = "Also show a system notification",
                    checked = s.nativeNotifications,
                    onCheckedChange = { onSaveSettings(s.copy(nativeNotifications = it, updatedAt = nowIso()), null) },
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = popupSecondsText,
                        onValueChange = { popupSecondsText = it },
                        label = { Text("Hide popup after (sec, 0 = never)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            val sec = (popupSecondsText.toIntOrNull() ?: s.popupSeconds).coerceIn(0, 3600)
                            popupSecondsText = sec.toString()
                            onSaveSettings(s.copy(popupSeconds = sec, updatedAt = nowIso()), "Saved")
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text("Apply")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Master volume ${(s.masterVolume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.fgMuted,
                )
                Slider(
                    value = s.masterVolume,
                    onValueChange = { onSaveSettings(s.copy(masterVolume = it, updatedAt = nowIso()), null) },
                    valueRange = 0f..1f,
                )
                DropdownSelector(
                    label = "After the device was asleep or off",
                    selectedLabel = s.catchUp.label,
                    options = CatchUpPolicy.entries.map { it to it.label },
                    onSelected = { onSaveSettings(s.copy(catchUp = it, updatedAt = nowIso()), "Saved") },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "DeskWell never fires a burst of old reminders.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.fgSubtle,
                )
            }
        }

        item {
            DeskWellCard(title = "About") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.deskwell_logo),
                        contentDescription = "DeskWell logo",
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${Brand.NAME} v${Brand.VERSION}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.fg,
                        )
                        Text(
                            text = Brand.TAGLINE,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.fgMuted,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Made by ${Brand.AUTHOR}", style = MaterialTheme.typography.bodyMedium, color = colors.fg)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Brand.AUTHOR_LINKEDIN))) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("LinkedIn")
                    }
                    OutlinedButton(
                        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Brand.REPOSITORY))) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Source code")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Free and open source under the ${Brand.LICENSE} license. Bundled voices were generated with ElevenLabs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Brand.DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
            }
        }
    }
}

@Composable
fun BackupScreen(
    uiState: DeskWellUiState,
    pendingRestore: BackupParseResult?,
    onExportBackup: (Uri, Boolean, Boolean) -> Unit,
    onLoadBackupUri: (Uri) -> Unit,
    onConfirmRestore: (BackupPayload) -> Unit,
    onDismissPendingRestore: () -> Unit,
    onSaveSettings: (Settings, String?) -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val s = uiState.settings
    var withHistory by remember { mutableStateOf(true) }
    var withAudio by remember { mutableStateOf(true) }

    val today = localDate(uiState.nowMillis, uiState.timeZone)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackup(uri, withHistory, withAudio)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onLoadBackupUri(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                title = "Backup & Sync",
                subtitle = "Your data stays on this device unless you export it.",
            )
        }

        item {
            DeskWellCard(title = "Export") {
                ToggleRow(label = "Include history", checked = withHistory, onCheckedChange = { withHistory = it })
                ToggleRow(label = "Include uploaded audio", checked = withAudio, onCheckedChange = { withAudio = it })
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { exportLauncher.launch("deskwell-backup-$today.json") },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("export_backup_button"),
                ) {
                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export backup")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "A JSON file with a SHA-256 checksum. Compatible across DeskWell desktop, Chrome extension, and Android.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.fgSubtle,
                )
            }
        }

        item {
            DeskWellCard(title = "Restore") {
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("choose_backup_button"),
                ) {
                    Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Choose backup file")
                }

                if (pendingRestore != null) {
                    Spacer(Modifier.height(12.dp))
                    val p = pendingRestore.preview
                    if (!p.ok || pendingRestore.backup == null) {
                        Text(
                            text = p.error ?: "Invalid backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.danger,
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surface2,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Backup from ${p.createdAt}", style = MaterialTheme.typography.titleSmall, color = colors.fg)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${p.reminders} reminders, ${p.templates} messages\n${p.events} history events, ${p.waterEntries} water entries\n${p.audioFiles} audio files · made on ${p.platform}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.fgMuted,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Restoring replaces your current settings, reminders and messages${if (pendingRestore.backup.history != null) " and history" else ""}. A safety copy is saved first.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.fg,
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onConfirmRestore(pendingRestore.backup) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Text("Restore")
                                    }
                                    OutlinedButton(
                                        onClick = onDismissPendingRestore,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "Automatic backups") {
                ToggleRow(
                    label = "Back up automatically once a day",
                    checked = s.autoBackup.enabled,
                    onCheckedChange = {
                        onSaveSettings(s.copy(autoBackup = s.autoBackup.copy(enabled = it), updatedAt = nowIso()), null)
                    },
                )
                Text(
                    text = "Keeps the newest ${s.autoBackup.keep} copies (without audio) in the app's backups folder.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.fgSubtle,
                )
                if (uiState.backupFiles.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    uiState.backupFiles.take(10).forEach { fname ->
                        Text(fname, style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                    }
                }
            }
        }

        item {
            DeskWellCard(title = "Sync") {
                Surface(shape = RoundedCornerShape(6.dp), color = colors.surface3) {
                    Text(
                        text = "Local only",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.fg,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Cloud sync is not available in this version. Move data between devices with export and restore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
            }
        }
    }
}

private data class MoreMenuItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val routeTag: String,
    val onClick: () -> Unit,
)

@Composable
fun MoreHubScreen(
    onOpenFocus: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenMovement: () -> Unit,
    onOpenEyeCare: () -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBackup: () -> Unit,
) {
    val colors = LocalDeskWellColors.current
    val items = listOf(
        MoreMenuItem("Focus & Meeting Mode", "Temporarily hold or mute reminders while focusing", Icons.Outlined.Psychology, "nav_focus", onOpenFocus),
        MoreMenuItem("Schedule", "Work hours, breaks, quiet hours & 24h preview", Icons.Outlined.CalendarMonth, "nav_schedule", onOpenSchedule),
        MoreMenuItem("Movement & Exercises", "Guided desk stretches and movement timers", Icons.Outlined.DirectionsRun, "nav_movement", onOpenMovement),
        MoreMenuItem("Eye Care", "20-20-20 break timer, blink & palming", Icons.Outlined.Visibility, "nav_eyecare", onOpenEyeCare),
        MoreMenuItem("Voice Studio", "Akib & Rimjhim packs, Gemini TTS & audio library", Icons.Outlined.Mic, "nav_voice", onOpenVoiceStudio),
        MoreMenuItem("History & Analytics", "Habit stats, daily chart & CSV export", Icons.Outlined.BarChart, "nav_history", onOpenHistory),
        MoreMenuItem("Settings", "Theme, language, time format & notifications", Icons.Outlined.Settings, "nav_settings", onOpenSettings),
        MoreMenuItem("Backup & Sync", "Export/restore SHA-256 JSON backups", Icons.Outlined.CloudDownload, "nav_backup", onOpenBackup),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            PageHeader(
                title = "More",
                subtitle = "Schedule, wellness exercises, voice studio, analytics, and settings.",
            )
        }
        item {
            DeskWellCard {
                items.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = item.onClick)
                            .padding(vertical = 10.dp)
                            .testTag(item.routeTag),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(item.icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium), color = colors.fg)
                            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.fgMuted)
                        }
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = colors.fgSubtle)
                    }
                    if (idx < items.lastIndex) HorizontalDivider(color = colors.line)
                }
            }
        }
    }
}
