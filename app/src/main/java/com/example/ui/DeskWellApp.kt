package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.domain.ActiveDelivery
import com.example.domain.Brand
import com.example.domain.CATEGORY_META
import com.example.domain.EventAction
import com.example.domain.nowIso
import com.example.ui.components.categoryIcon
import com.example.ui.screens.AiCoachScreen
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.EyeCareScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.MovementScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.screens.WaterScreen
import com.example.ui.theme.DeskWellTheme
import com.example.ui.theme.LocalDeskWellColors
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable object OverviewRoute
@Serializable object RemindersRoute
@Serializable object AiCoachRoute
@Serializable object WaterRoute
@Serializable object FocusRoute
@Serializable object MoreRoute
@Serializable object ScheduleRoute
@Serializable object MovementRoute
@Serializable object EyeCareRoute
@Serializable object VoiceStudioRoute
@Serializable object HistoryRoute
@Serializable object SettingsRoute
@Serializable object BackupRoute

private data class TopTab(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val tag: String,
)

private val COMPACT_TABS = listOf(
    TopTab(OverviewRoute, "Overview", Icons.Outlined.Dashboard, "tab_overview"),
    TopTab(RemindersRoute, "Reminders", Icons.Outlined.Notifications, "tab_reminders"),
    TopTab(AiCoachRoute, "AI Coach", Icons.Outlined.AutoAwesome, "tab_ai_coach"),
    TopTab(WaterRoute, "Water", Icons.Outlined.WaterDrop, "tab_water"),
    TopTab(MoreRoute, "More", Icons.Outlined.Apps, "tab_more"),
)

private val RAIL_ITEMS = listOf(
    TopTab(OverviewRoute, "Overview", Icons.Outlined.Dashboard, "rail_overview"),
    TopTab(AiCoachRoute, "AI Coach", Icons.Outlined.AutoAwesome, "rail_ai_coach"),
    TopTab(RemindersRoute, "Reminders", Icons.Outlined.Notifications, "rail_reminders"),
    TopTab(ScheduleRoute, "Schedule", Icons.Outlined.CalendarMonth, "rail_schedule"),
    TopTab(WaterRoute, "Water", Icons.Outlined.WaterDrop, "rail_water"),
    TopTab(MovementRoute, "Movement", Icons.Outlined.DirectionsRun, "rail_movement"),
    TopTab(EyeCareRoute, "Eye Care", Icons.Outlined.Visibility, "rail_eyecare"),
    TopTab(VoiceStudioRoute, "Voice", Icons.Outlined.Mic, "rail_voice"),
    TopTab(FocusRoute, "Focus", Icons.Outlined.Psychology, "rail_focus"),
    TopTab(HistoryRoute, "History", Icons.Outlined.BarChart, "rail_history"),
    TopTab(SettingsRoute, "Settings", Icons.Outlined.Settings, "rail_settings"),
    TopTab(BackupRoute, "Backup", Icons.Outlined.CloudDownload, "rail_backup"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeskWellApp(
    viewModel: DeskWellViewModel,
    widthSizeClass: WindowWidthSizeClass,
    notificationPermissionMissing: Boolean,
    onRequestNotificationPermission: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    val coachState by viewModel.coachState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val scriptGenState by viewModel.scriptGenState.collectAsStateWithLifecycle()
    val ttsGenState by viewModel.ttsGenState.collectAsStateWithLifecycle()
    val postureState by viewModel.postureState.collectAsStateWithLifecycle()

    DeskWellTheme(themeMode = uiState.settings.theme) {
        val colors = LocalDeskWellColors.current
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDest = navBackStackEntry?.destination
        val snackbarHostState = remember { SnackbarHostState() }
        val useRail = widthSizeClass != WindowWidthSizeClass.Compact

        LaunchedEffect(toast) {
            val msg = toast
            if (msg != null) {
                snackbarHostState.showSnackbar(msg)
                viewModel.clearToast()
            }
        }

        val navigateTop: (Any) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        val isSecondaryOnCompact = !useRail && (
            currentDest?.hasRoute(FocusRoute::class) == true ||
                currentDest?.hasRoute(ScheduleRoute::class) == true ||
                currentDest?.hasRoute(MovementRoute::class) == true ||
                currentDest?.hasRoute(EyeCareRoute::class) == true ||
                currentDest?.hasRoute(VoiceStudioRoute::class) == true ||
                currentDest?.hasRoute(HistoryRoute::class) == true ||
                currentDest?.hasRoute(SettingsRoute::class) == true ||
                currentDest?.hasRoute(BackupRoute::class) == true
            )

        Scaffold(
            containerColor = colors.bg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (isSecondaryOnCompact) {
                    val title = when {
                        currentDest?.hasRoute(FocusRoute::class) == true -> "Focus & Meeting Mode"
                        currentDest?.hasRoute(ScheduleRoute::class) == true -> "Schedule"
                        currentDest?.hasRoute(MovementRoute::class) == true -> "Movement & Exercises"
                        currentDest?.hasRoute(EyeCareRoute::class) == true -> "Eye Care"
                        currentDest?.hasRoute(VoiceStudioRoute::class) == true -> "Voice Studio"
                        currentDest?.hasRoute(HistoryRoute::class) == true -> "History & Analytics"
                        currentDest?.hasRoute(SettingsRoute::class) == true -> "Settings"
                        currentDest?.hasRoute(BackupRoute::class) == true -> "Backup & Sync"
                        else -> Brand.NAME
                    }
                    TopAppBar(
                        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
                        navigationIcon = {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = colors.surface,
                            titleContentColor = colors.fg,
                        ),
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = colors.surface) {
                        COMPACT_TABS.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true ||
                                (tab.route == MoreRoute && isSecondaryOnCompact)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 11.sp,
                                    )
                                },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = colors.surface,
                        modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState()),
                        header = {
                            Image(
                                painter = painterResource(id = R.drawable.deskwell_logo),
                                contentDescription = Brand.NAME,
                                modifier = Modifier
                                    .padding(vertical = 12.dp)
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        },
                    ) {
                        RAIL_ITEMS.forEach { item ->
                            val selected = currentDest?.hasRoute(item.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.tag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 840.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        uiState.timezoneNotice?.let { notice ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.accent.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(notice, style = MaterialTheme.typography.bodySmall, color = colors.fg, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { viewModel.dismissTimezoneNotice() }) { Text("Dismiss") }
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = OverviewRoute,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            composable<OverviewRoute> {
                                OverviewScreen(
                                    uiState = uiState,
                                    coachState = coachState,
                                    onPauseResume = {
                                        if (uiState.state.pausedUntil != null) {
                                            viewModel.setPause(null, "Resumed")
                                        } else {
                                            viewModel.setPause("indefinite", "Paused")
                                        }
                                    },
                                    onNavigateFocus = { navigateTop(FocusRoute) },
                                    onNavigateReminders = { navigateTop(RemindersRoute) },
                                    onNavigateSchedule = { navController.navigate(ScheduleRoute) },
                                    onNavigateAiCoach = { navigateTop(AiCoachRoute) },
                                    onRefreshCoach = { lang -> viewModel.refreshCoachInsights(lang) },
                                    onApplySuggestion = { s -> viewModel.applyCoachSuggestion(s) },
                                    onDismissSuggestion = { id -> viewModel.dismissCoachSuggestion(id) },
                                    onAddWater = { ml -> viewModel.addWater(ml) },
                                    onTestVoice = { viewModel.testVoice() },
                                    onDismissWelcome = {
                                        viewModel.saveSettings(uiState.settings.copy(onboarded = true, updatedAt = nowIso()))
                                    },
                                    notificationPermissionMissing = notificationPermissionMissing,
                                    onRequestNotificationPermission = onRequestNotificationPermission,
                                )
                            }
                            composable<AiCoachRoute> {
                                AiCoachScreen(
                                    uiState = uiState,
                                    coachState = coachState,
                                    chatState = chatState,
                                    postureState = postureState,
                                    onRefreshCoach = { lang -> viewModel.refreshCoachInsights(lang) },
                                    onApplySuggestion = { s -> viewModel.applyCoachSuggestion(s) },
                                    onDismissSuggestion = { id -> viewModel.dismissCoachSuggestion(id) },
                                    onSendChat = { msg, lang -> viewModel.sendAiChatMessage(msg, lang) },
                                    onClearChat = { viewModel.clearAiChat() },
                                    onSpeakText = { txt, lang -> viewModel.speakText(txt, lang) },
                                    onStopVoice = { viewModel.stopVoice() },
                                    onAnalyzePhoto = { uri, lang, note -> viewModel.analyzeDeskPhoto(uri, lang, note) },
                                    onEnableRecommendedCategory = { cat -> viewModel.enableOrFocusCategory(cat) },
                                    onToast = { viewModel.showToast(it) },
                                )
                            }
                            composable<RemindersRoute> {
                                RemindersScreen(
                                    uiState = uiState,
                                    onSaveReminder = { r, msg -> viewModel.saveReminder(r, msg) },
                                    onDuplicateReminder = { r -> viewModel.duplicateReminder(r) },
                                    onDeleteReminder = { id -> viewModel.deleteReminder(id) },
                                    onPreviewPack = { p, c, l, v -> viewModel.previewPack(p, c, l, v) },
                                    onGenerateAiScripts = { cat, lang -> viewModel.generateReminderScriptsDirect(cat, lang) },
                                )
                            }
                            composable<WaterRoute> {
                                WaterScreen(
                                    uiState = uiState,
                                    onAddWater = { ml -> viewModel.addWater(ml) },
                                    onUndoWater = { viewModel.undoWater() },
                                    onSaveSettings = { s, msg -> viewModel.saveSettings(s, msg) },
                                    onSaveReminder = { r, msg -> viewModel.saveReminder(r, msg) },
                                    onDuplicateReminder = { r -> viewModel.duplicateReminder(r) },
                                    onDeleteReminder = { id -> viewModel.deleteReminder(id) },
                                    onPreviewPack = { p, c, l, v -> viewModel.previewPack(p, c, l, v) },
                                )
                            }
                            composable<FocusRoute> {
                                FocusScreen(
                                    uiState = uiState,
                                    onStartFocus = { kind, mins, pv, pp, ha -> viewModel.startFocus(kind, mins, pv, pp, ha) },
                                    onStopFocus = { viewModel.stopFocus() },
                                    onSaveSettings = { s, msg -> viewModel.saveSettings(s, msg) },
                                )
                            }
                            composable<MoreRoute> {
                                MoreHubScreen(
                                    onOpenFocus = { navController.navigate(FocusRoute) },
                                    onOpenSchedule = { navController.navigate(ScheduleRoute) },
                                    onOpenMovement = { navController.navigate(MovementRoute) },
                                    onOpenEyeCare = { navController.navigate(EyeCareRoute) },
                                    onOpenVoiceStudio = { navController.navigate(VoiceStudioRoute) },
                                    onOpenHistory = { navController.navigate(HistoryRoute) },
                                    onOpenSettings = { navController.navigate(SettingsRoute) },
                                    onOpenBackup = { navController.navigate(BackupRoute) },
                                )
                            }
                            composable<ScheduleRoute> {
                                ScheduleScreen(
                                    uiState = uiState,
                                    onSaveSettings = { s, msg -> viewModel.saveSettings(s, msg) },
                                )
                            }
                            composable<MovementRoute> {
                                MovementScreen(
                                    uiState = uiState,
                                    onToast = { viewModel.showToast(it) },
                                    onSaveReminder = { r, msg -> viewModel.saveReminder(r, msg) },
                                    onDuplicateReminder = { r -> viewModel.duplicateReminder(r) },
                                    onDeleteReminder = { id -> viewModel.deleteReminder(id) },
                                    onPreviewPack = { p, c, l, v -> viewModel.previewPack(p, c, l, v) },
                                )
                            }
                            composable<EyeCareRoute> {
                                EyeCareScreen(
                                    uiState = uiState,
                                    onToast = { viewModel.showToast(it) },
                                    onSaveReminder = { r, msg -> viewModel.saveReminder(r, msg) },
                                    onDuplicateReminder = { r -> viewModel.duplicateReminder(r) },
                                    onDeleteReminder = { id -> viewModel.deleteReminder(id) },
                                    onPreviewPack = { p, c, l, v -> viewModel.previewPack(p, c, l, v) },
                                )
                            }
                            composable<VoiceStudioRoute> {
                                VoiceStudioScreen(
                                    uiState = uiState,
                                    scriptGenState = scriptGenState,
                                    ttsGenState = ttsGenState,
                                    onPreviewPack = { p, c, l, v -> viewModel.previewPack(p, c, l, v) },
                                    onPreviewSpeech = { t, l, vn, r, p, v -> viewModel.previewSpeech(t, l, vn, r, p, v) },
                                    onPreviewAudio = { id, v -> viewModel.previewAudioAsset(id, v) },
                                    onStopVoice = { viewModel.stopVoice() },
                                    onSaveSettings = { s, msg -> viewModel.saveSettings(s, msg) },
                                    onImportAudio = { uri -> viewModel.importAudio(uri) },
                                    onRenameAudio = { id, name -> viewModel.renameAudio(id, name) },
                                    onDeleteAudio = { id -> viewModel.deleteAudio(id) },
                                    onSaveTemplate = { tpl, msg -> viewModel.saveTemplate(tpl, msg) },
                                    onDeleteTemplate = { id -> viewModel.deleteTemplate(id) },
                                    onGenerateAiScripts = { cat, lang, tone, topic -> viewModel.generateAiScripts(cat, lang, tone, topic) },
                                    onGenerateGeminiTts = { txt, lang, v, cat, name -> viewModel.generateAndSaveGeminiTts(txt, lang, v, cat, name) },
                                )
                            }
                            composable<HistoryRoute> {
                                HistoryScreen(
                                    uiState = uiState,
                                    onExportCsv = { uri -> viewModel.exportCsvToUri(uri) },
                                    onClearHistory = { viewModel.clearHistory() },
                                )
                            }
                            composable<SettingsRoute> {
                                SettingsScreen(
                                    uiState = uiState,
                                    onSaveSettings = { s, msg -> viewModel.saveSettings(s, msg) },
                                )
                            }
                            composable<BackupRoute> {
                                BackupScreen(
                                    uiState = uiState,
                                    pendingRestore = pendingRestore,
                                    onExportBackup = { uri, wh, wa -> viewModel.exportBackupToUri(uri, wh, wa) },
                                    onLoadBackupUri = { uri -> viewModel.loadBackupForPreview(uri) },
                                    onConfirmRestore = { b -> viewModel.confirmRestore(b) },
                                    onDismissPendingRestore = { viewModel.clearPendingRestore() },
                                    onSaveSettings = { s, msg -> viewModel.saveSettings(s, msg) },
                                )
                            }
                        }
                    }
                }
            }
        }

        val active = uiState.activeDelivery
        if (active != null && active.showPopup && active.items.isNotEmpty()) {
            ReminderPopupDialog(
                active = active,
                autoHideSeconds = uiState.settings.popupSeconds,
                onAction = { occId, remId, act, mins -> viewModel.actOnDelivery(occId, remId, act, mins) },
                onStopAndClose = { viewModel.dismissPopup() },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderPopupDialog(
    active: ActiveDelivery,
    autoHideSeconds: Int,
    onAction: (String, String, EventAction, Int?) -> Unit,
    onStopAndClose: () -> Unit,
) {
    val colors = LocalDeskWellColors.current
    var secondsLeft by remember(active.createdAt, autoHideSeconds) { mutableIntStateOf(autoHideSeconds) }

    LaunchedEffect(active.createdAt, autoHideSeconds) {
        if (autoHideSeconds <= 0) return@LaunchedEffect
        secondsLeft = autoHideSeconds
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
        onStopAndClose()
    }

    Dialog(onDismissRequest = onStopAndClose) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.bg,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                active.items.forEach { d ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.line),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(d.category),
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = CATEGORY_META[d.category]?.title ?: "Reminder",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.fgMuted,
                                    )
                                    Text(
                                        text = d.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.fg,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = d.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.fgMuted,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onAction(d.occurrenceId, d.reminderId, EventAction.DONE, null) },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("popup_done_${d.reminderId}"),
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Done")
                                }
                                d.snoozeOptions.forEach { m ->
                                    OutlinedButton(
                                        onClick = { onAction(d.occurrenceId, d.reminderId, EventAction.SNOOZED, m) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("${m}m")
                                    }
                                }
                                TextButton(
                                    onClick = { onAction(d.occurrenceId, d.reminderId, EventAction.SKIPPED, null) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Outlined.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Skip")
                                }
                                TextButton(
                                    onClick = { onAction(d.occurrenceId, d.reminderId, EventAction.MUTED_TODAY, null) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Outlined.NotificationsOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Not today")
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onStopAndClose) {
                        Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop voice & close", style = MaterialTheme.typography.labelSmall)
                    }
                    if (autoHideSeconds > 0) {
                        Text(
                            text = "Hides in ${maxOf(0, secondsLeft)} s",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.fgSubtle,
                        )
                    }
                }
            }
        }
    }
}
