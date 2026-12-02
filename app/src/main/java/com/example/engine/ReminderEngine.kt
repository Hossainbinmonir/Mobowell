package com.example.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.DeskWellRepository
import com.example.domain.ActiveDelivery
import com.example.domain.CatchUpPolicy
import com.example.domain.Category
import com.example.domain.Delivery
import com.example.domain.DeliveryMode
import com.example.domain.EventAction
import com.example.domain.FocusKind
import com.example.domain.GRACE_MS
import com.example.domain.NextPlanInfo
import com.example.domain.Plan
import com.example.domain.PlanKind
import com.example.domain.Reminder
import com.example.domain.ReminderEvent
import com.example.domain.ScheduleContext
import com.example.domain.Settings
import com.example.domain.buildDelivery
import com.example.domain.localDate
import com.example.domain.newUuid
import com.example.domain.occurrencesBetween
import com.example.domain.parseIso
import com.example.domain.planNext
import com.example.domain.systemTimeZone
import com.example.domain.toIso
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ReminderEngine(
    private val context: Context,
    private val repository: DeskWellRepository,
    private val voicePlayer: VoicePlayer,
    private val notifications: ReminderNotifications,
) {
    private val mutex = Mutex()

    private val _activeDelivery = MutableStateFlow<ActiveDelivery?>(null)
    val activeDelivery: StateFlow<ActiveDelivery?> = _activeDelivery.asStateFlow()

    private val _nextPlan = MutableStateFlow<NextPlanInfo?>(null)
    val nextPlan: StateFlow<NextPlanInfo?> = _nextPlan.asStateFlow()

    private val _timezoneNotice = MutableStateFlow<String?>(null)
    val timezoneNotice: StateFlow<String?> = _timezoneNotice.asStateFlow()

    fun dismissTimezoneNotice() {
        _timezoneNotice.value = null
    }

    suspend fun tick() {
        val deliveryEffects = mutex.withLock { tickLocked() }
        if (deliveryEffects != null) {
            val (active, settings, nativeNotify) = deliveryEffects
            if (nativeNotify) {
                notifications.showReminderNotification(active)
            }
            if (active.playVoice) {
                for (d in active.items) {
                    if (d.delivery == DeliveryMode.POPUP_VOICE || d.delivery == DeliveryMode.VOICE) {
                        voicePlayer.playDelivery(d, settings)
                    }
                }
            }
        }
    }

    private suspend fun tickLocked(): Triple<ActiveDelivery, Settings, Boolean>? {
        repository.seedDefaultsIfNeeded()
        val now = System.currentTimeMillis()
        val zone = systemTimeZone()
        var settings = repository.getSettings()
        var state = repository.getState()
        val reminders = repository.listReminders()
        val templates = repository.listTemplates()

        // 1. Timezone change detection
        val lastTz = settings.lastSeenTimeZone
        if (lastTz != zone) {
            if (lastTz != null) {
                _timezoneNotice.value = "Timezone changed from $lastTz to $zone. Schedule updated."
                notifications.showStatusNotification(
                    "DeskWell",
                    "Your timezone changed. DeskWell updated your local schedule.",
                )
            }
            settings = settings.copy(lastSeenTimeZone = zone)
            repository.saveSettings(settings)
        }

        // 2. Expire focus & pause; prune stale snoozes and previous-day muted entries
        val focus = state.focus
        if (focus != null) {
            val endsAt = parseIso(focus.endsAt)
            if (endsAt == null || endsAt <= now) {
                repository.stopFocus(toIso(now))
                state = repository.getState()
                notifications.showStatusNotification(
                    "Focus finished",
                    "Nice work. Your reminders are back on schedule.",
                )
            }
        }

        val pausedUntil = state.pausedUntil
        if (pausedUntil != null && pausedUntil != "indefinite") {
            val pMs = parseIso(pausedUntil)
            if (pMs == null || pMs <= now) {
                state = state.copy(pausedUntil = null)
            }
        }

        val filteredSnoozes = state.snoozes.filterValues { iso ->
            val t = parseIso(iso)
            t != null && t > now - GRACE_MS
        }
        val today = localDate(now, zone)
        val filteredMuted = state.mutedToday.filterValues { it == today }

        // 3. Welcome-back summary after device sleep / idle gap (> 10 min)
        val lastTick = state.lastTickAt?.let(::parseIso)
        if (lastTick != null && now - lastTick > AWAY_MS &&
            settings.catchUp == CatchUpPolicy.SUMMARY &&
            state.pausedUntil == null
        ) {
            val ctx = ScheduleContext(zone, settings)
            val missedCount = reminders
                .filter { it.enabled }
                .sumOf { occurrencesBetween(it, lastTick, now - GRACE_MS, ctx, 50).size }
            if (missedCount > 0) {
                notifications.showStatusNotification(
                    "Welcome back",
                    "$missedCount reminder(s) were skipped while you were away. Your schedule continues from now.",
                )
            }
        }

        state = state.copy(
            snoozes = filteredSnoozes,
            mutedToday = filteredMuted,
            lastTickAt = toIso(now),
        )
        repository.saveState(state)

        // 4. Plan next occurrence (from now - GRACE_MS, never replaying old backlog)
        val deliveredIds = repository.deliveredSince(toIso(now - 2 * 86_400_000L))
        val ctx = ScheduleContext(zone, settings)
        val plan = planNext(reminders, now - GRACE_MS, ctx, state) { id -> id in deliveredIds }

        if (plan == null) {
            _nextPlan.value = null
            cancelAlarm()
            return null
        }

        if (plan.at <= now) {
            val activeTriple = deliverPlan(plan, reminders, templates, settings, state, zone, now)
            // Recompute subsequent occurrence for countdown + alarm
            val updatedDelivered = repository.deliveredSince(toIso(now - 2 * 86_400_000L))
            val updatedState = repository.getState()
            val following = planNext(reminders, now, ctx, updatedState) { id -> id in updatedDelivered }
            updateNextAndScheduleAlarm(following, reminders, now)
            return activeTriple
        } else {
            updateNextAndScheduleAlarm(plan, reminders, now)
            return null
        }
    }

    private suspend fun deliverPlan(
        plan: Plan,
        reminders: List<Reminder>,
        templates: List<com.example.domain.MessageTemplate>,
        settings: Settings,
        initialState: com.example.domain.RuntimeState,
        zone: String,
        now: Long,
    ): Triple<ActiveDelivery, Settings, Boolean>? {
        var state = initialState
        val newDeliveries = mutableListOf<Delivery>()

        for (item in plan.items) {
            val r = reminders.firstOrNull { it.id == item.reminderId } ?: continue
            val fresh = repository.recordOccurrenceIfFresh(
                occurrenceId = item.occurrenceId,
                reminderId = r.id,
                scheduledAt = toIso(item.scheduledAt),
                timeZone = zone,
                status = "delivered",
            )
            if (item.kind == PlanKind.SNOOZE) {
                state = state.copy(snoozes = state.snoozes - r.id)
            }
            if (!fresh) continue

            val detail = when (item.kind) {
                PlanKind.DEFERRED -> "deferred by focus"
                PlanKind.SNOOZE -> "after snooze"
                PlanKind.NATURAL -> null
            }
            repository.addEvent(
                ReminderEvent(
                    id = newUuid(),
                    occurrenceId = item.occurrenceId,
                    reminderId = r.id,
                    category = r.category,
                    action = EventAction.DELIVERED,
                    scheduledAt = toIso(item.scheduledAt),
                    at = toIso(now),
                    timeZone = zone,
                    detail = detail,
                ),
            )
            newDeliveries.add(buildDelivery(r, item, templates))
        }
        repository.saveState(state)
        if (newDeliveries.isEmpty()) return null

        val focus = state.focus
        val wantsPopup = newDeliveries.any { it.delivery == DeliveryMode.POPUP_VOICE || it.delivery == DeliveryMode.POPUP }
        val wantsVoice = newDeliveries.any { it.delivery == DeliveryMode.POPUP_VOICE || it.delivery == DeliveryMode.VOICE }
        val showPopup = wantsPopup && !(focus?.pausePopup ?: false)
        val playVoice = wantsVoice && !(focus?.pauseVoice ?: false)
        val wantsNative = settings.nativeNotifications &&
            newDeliveries.any { it.delivery != DeliveryMode.VOICE && it.delivery != DeliveryMode.DISABLED }

        val merged = _activeDelivery.value?.items.orEmpty()
            .filterNot { existing -> newDeliveries.any { it.reminderId == existing.reminderId } } + newDeliveries

        val active = ActiveDelivery(
            items = merged,
            showPopup = showPopup,
            playVoice = playVoice,
            createdAt = toIso(now),
        )
        _activeDelivery.value = if (showPopup) active else _activeDelivery.value
        return Triple(active, settings, wantsNative)
    }

    private fun updateNextAndScheduleAlarm(plan: Plan?, reminders: List<Reminder>, now: Long) {
        if (plan == null) {
            _nextPlan.value = null
            cancelAlarm()
            return
        }
        val names = plan.items.mapNotNull { item ->
            reminders.firstOrNull { it.id == item.reminderId }?.name
        }
        _nextPlan.value = NextPlanInfo(
            atMillis = plan.at,
            atIso = toIso(plan.at),
            names = names,
        )
        scheduleAlarmAt(maxOf(now + 1000L, plan.at))
    }

    private fun scheduleAlarmAt(triggerAtMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun cancelAlarm() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_ALARM,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pi != null) am.cancel(pi)
    }

    suspend fun act(
        occurrenceId: String,
        reminderId: String,
        action: EventAction,
        snoozeMinutes: Int? = null,
    ) {
        mutex.withLock {
            val now = System.currentTimeMillis()
            val zone = systemTimeZone()
            val reminders = repository.listReminders()
            val reminder = reminders.firstOrNull { it.id == reminderId }
            var state = repository.getState()
            val active = _activeDelivery.value
            val deliveryItem = active?.items?.firstOrNull { it.occurrenceId == occurrenceId }

            repository.updateOccurrenceStatus(occurrenceId, action.wire)
            repository.addEvent(
                ReminderEvent(
                    id = newUuid(),
                    occurrenceId = occurrenceId,
                    reminderId = reminderId,
                    category = reminder?.category ?: deliveryItem?.category ?: Category.CUSTOM,
                    action = action,
                    scheduledAt = deliveryItem?.scheduledAt ?: toIso(now),
                    at = toIso(now),
                    timeZone = zone,
                    detail = snoozeMinutes?.let { "$it min" },
                ),
            )

            when (action) {
                EventAction.SNOOZED -> {
                    val mins = (snoozeMinutes ?: reminder?.snoozeOptions?.firstOrNull() ?: 5).coerceIn(1, 240)
                    val untilIso = toIso(now + mins * 60_000L)
                    state = state.copy(snoozes = state.snoozes + (reminderId to untilIso))
                }
                EventAction.MUTED_TODAY -> {
                    state = state.copy(mutedToday = state.mutedToday + (reminderId to localDate(now, zone)))
                }
                else -> Unit
            }
            repository.saveState(state)

            if (active != null) {
                val remaining = active.items.filterNot { it.occurrenceId == occurrenceId }
                _activeDelivery.value = if (remaining.isEmpty()) null else active.copy(items = remaining)
                if (remaining.isEmpty()) {
                    notifications.cancelReminderNotification()
                    voicePlayer.stop()
                }
            }
        }
        tick()
    }

    suspend fun dismissPopup() {
        mutex.withLock {
            _activeDelivery.value = null
            notifications.cancelReminderNotification()
            voicePlayer.stop()
        }
    }

    suspend fun setPause(pausedUntil: String?) {
        mutex.withLock {
            val state = repository.getState()
            repository.saveState(state.copy(pausedUntil = pausedUntil))
        }
        tick()
    }

    suspend fun startFocus(kind: FocusKind, minutes: Int, pauseVoice: Boolean, pausePopup: Boolean, holdAll: Boolean) {
        mutex.withLock {
            repository.startFocus(kind, minutes, pauseVoice, pausePopup, holdAll)
        }
        tick()
    }

    suspend fun stopFocus() {
        mutex.withLock {
            repository.stopFocus()
        }
        tick()
    }

    suspend fun testVoice() {
        val settings = repository.getSettings()
        val reminders = repository.listReminders()
        val r = reminders.firstOrNull { it.enabled && it.voice.mode != com.example.domain.VoiceMode.NONE }
            ?: reminders.firstOrNull()
        val templates = repository.listTemplates()
        if (r != null) {
            val msg = com.example.domain.pickMessage(r, templates)
            val d = Delivery(
                occurrenceId = "test-${newUuid()}",
                reminderId = r.id,
                name = r.name,
                category = r.category,
                message = msg,
                scheduledAt = toIso(System.currentTimeMillis()),
                delivery = DeliveryMode.VOICE,
                voice = r.voice,
                language = r.language,
                snoozeOptions = r.snoozeOptions,
                priority = r.priority,
            )
            voicePlayer.playDelivery(d, settings)
        }
    }

    companion object {
        private const val REQUEST_ALARM = 5100
        private const val AWAY_MS = 10L * 60_000L
    }
}
