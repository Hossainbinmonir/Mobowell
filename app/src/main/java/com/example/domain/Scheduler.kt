package com.example.domain

const val SEARCH_DAYS = 400
const val GRACE_MS = 90_000L

data class ScheduleContext(
    val zone: String,
    val settings: Settings,
)

fun activeProfile(settings: Settings): WorkProfile? {
    if (!settings.workEnabled) return null
    return settings.profiles.firstOrNull { it.id == settings.activeProfileId }
        ?: settings.profiles.firstOrNull()
}

private data class Effective(
    val days: List<Int>,
    val window: TimeWindow?,
    val breaks: List<TimeWindow>,
    val breakDays: List<Int>,
)

private fun effective(r: Reminder, ctx: ScheduleContext): Effective {
    val s = r.schedule
    if (s.window != null) {
        return Effective(s.days, s.window, emptyList(), emptyList())
    }
    val profile = if (s.useWorkHours) activeProfile(ctx.settings) else null
    if (profile != null) {
        return Effective(
            days = s.days.filter { it in profile.days },
            window = TimeWindow(profile.start, profile.end),
            breaks = profile.breaks.map { it.toTimeWindow() },
            breakDays = profile.days,
        )
    }
    return Effective(s.days, null, emptyList(), emptyList())
}

/** Local minutes (relative to [date] midnight, may exceed 1440) at which the reminder fires on that day. */
fun minutesForDay(r: Reminder, date: String, ctx: ScheduleContext): List<Int> {
    val s = r.schedule
    if (s.startDate != null && date < s.startDate) return emptyList()
    if (s.endDate != null && date > s.endDate) return emptyList()
    val wd = weekdayOf(date)
    val out = mutableListOf<Int>()
    when (s.type) {
        ScheduleType.ONCE -> {
            val onceAt = s.onceAt
            if (onceAt != null && onceAt.length >= 16 && onceAt.substring(0, 10) == date) {
                out.add(parseHm(onceAt.substring(11, 16)))
            }
        }
        ScheduleType.DATES -> {
            if (date in s.dates) {
                for (t in s.times) out.add(parseHm(t))
            }
        }
        ScheduleType.DAILY -> {
            if (wd in s.days) {
                for (t in s.times) out.add(parseHm(t))
            }
        }
        ScheduleType.INTERVAL -> {
            val eff = effective(r, ctx)
            if (wd in eff.days) {
                val (ws, we) = if (eff.window != null) windowBounds(eff.window) else (0 to DAY_MINUTES)
                val step = maxOf(1, s.intervalMinutes)
                var m = ws + step
                while (m <= we) {
                    out.add(m)
                    m += step
                }
            }
            if (wd in s.days) {
                for (t in s.times) out.add(parseHm(t))
            }
        }
    }
    return out.distinct().sorted()
}

/** Is this instant blocked by quiet hours or (for interval reminders) a work-profile break? */
fun isBlocked(r: Reminder, instantMillis: Long, ctx: ScheduleContext): Boolean {
    val p = localParts(instantMillis, ctx.zone)
    if (r.respectQuietHours) {
        for (q in ctx.settings.quietHours) {
            if (q.enabled && inRecurringWindow(p, TimeWindow(q.start, q.end), q.days)) return true
        }
    }
    if (r.schedule.type == ScheduleType.INTERVAL && r.schedule.window == null && r.schedule.useWorkHours) {
        val eff = effective(r, ctx)
        for (b in eff.breaks) {
            if (inRecurringWindow(p, b, eff.breakDays)) return true
        }
    }
    return false
}

/** Next natural occurrence strictly after [after] (epoch ms), or null if none within SEARCH_DAYS. */
fun nextOccurrence(
    r: Reminder,
    after: Long,
    ctx: ScheduleContext,
    skip: ((Long) -> Boolean)? = null,
): Long? {
    val startDate = addDays(localDate(after, ctx.zone), -1)
    var best: Long? = null
    for (i in 0 until SEARCH_DAYS) {
        val date = addDays(startDate, i)
        for (m in minutesForDay(r, date, ctx)) {
            val t = localToInstant(date, m, ctx.zone)
            if (t <= after) continue
            if (best != null && t >= best) continue
            if (isBlocked(r, t, ctx)) continue
            if (skip != null && skip(t)) continue
            best = t
        }
        if (best != null && best < startOfLocalDay(addDays(date, 1), ctx.zone)) break
    }
    return best
}

/** All natural occurrences in (from, to]. Used for catch-up summaries and schedule preview. */
fun occurrencesBetween(
    r: Reminder,
    from: Long,
    to: Long,
    ctx: ScheduleContext,
    limit: Int = 500,
): List<Long> {
    val out = mutableListOf<Long>()
    var cur = from
    while (out.size < limit) {
        val n = nextOccurrence(r, cur, ctx) ?: break
        if (n > to) break
        out.add(n)
        cur = n
    }
    return out
}

fun occurrenceId(reminderId: String, instantMillis: Long): String =
    "$reminderId@${toIso(instantMillis)}"

fun snoozeOccurrenceId(reminderId: String, untilIso: String): String =
    "$reminderId@snooze@$untilIso"

enum class PlanKind(val wire: String) {
    NATURAL("natural"),
    SNOOZE("snooze"),
    DEFERRED("deferred"),
}

data class PlanItem(
    val reminderId: String,
    val occurrenceId: String,
    val at: Long,
    val scheduledAt: Long,
    val kind: PlanKind,
)

data class Plan(
    val at: Long,
    val items: List<PlanItem>,
)

/** Next candidate for a single reminder, applying pause, mute-today, snooze and focus rules. */
fun candidateFor(
    r: Reminder,
    after: Long,
    ctx: ScheduleContext,
    state: RuntimeState,
    isDelivered: (String) -> Boolean = { false },
): PlanItem? {
    if (!r.enabled || r.delivery == DeliveryMode.DISABLED) return null
    if (state.pausedUntil == "indefinite") return null

    var floor = after
    val pausedUntil = state.pausedUntil?.let(::parseIso)
    if (pausedUntil != null && pausedUntil > floor) {
        floor = pausedUntil - 1
    }

    val muted = state.mutedToday[r.id]
    if (muted != null && muted == localDate(after, ctx.zone)) {
        floor = maxOf(floor, nextLocalMidnight(after, ctx.zone) - 1)
    }

    var snooze: PlanItem? = null
    val sIso = state.snoozes[r.id]
    if (sIso != null) {
        val s = parseIso(sIso)
        if (s != null && s > after) {
            val id = snoozeOccurrenceId(r.id, sIso)
            if (!isDelivered(id)) {
                snooze = PlanItem(
                    reminderId = r.id,
                    occurrenceId = id,
                    at = maxOf(s, floor + 1),
                    scheduledAt = s,
                    kind = PlanKind.SNOOZE,
                )
            }
            if (r.snoozePolicy == SnoozePolicy.WAIT) {
                floor = maxOf(floor, s)
            }
        }
    }

    val skip: (Long) -> Boolean = { t -> isDelivered(occurrenceId(r.id, t)) }
    var natural = nextOccurrence(r, floor, ctx, skip)

    val focus = state.focus
    val holds = focus != null && r.pauseInFocus && (focus.kind == FocusKind.FOCUS || focus.holdAll)
    val focusEnd = focus?.endsAt?.let(::parseIso) ?: 0L

    var naturalItem: PlanItem? = null
    if (natural != null) {
        if (holds && natural < focusEnd) {
            if (r.priority == Priority.IMPORTANT) {
                naturalItem = PlanItem(
                    reminderId = r.id,
                    occurrenceId = occurrenceId(r.id, natural),
                    at = focusEnd,
                    scheduledAt = natural,
                    kind = PlanKind.DEFERRED,
                )
            } else {
                natural = nextOccurrence(r, focusEnd - 1, ctx, skip)
            }
        }
        if (naturalItem == null && natural != null) {
            naturalItem = PlanItem(
                reminderId = r.id,
                occurrenceId = occurrenceId(r.id, natural),
                at = natural,
                scheduledAt = natural,
                kind = PlanKind.NATURAL,
            )
        }
    }
    if (snooze != null && holds && snooze.at < focusEnd) {
        snooze = snooze.copy(at = focusEnd)
    }

    if (snooze != null && naturalItem != null) {
        return if (snooze.at <= naturalItem.at) snooze else naturalItem
    }
    return snooze ?: naturalItem
}

/**
 * The next delivery: the earliest candidate across reminders, plus any grouped reminders due within the
 * same minute (60s).
 */
fun planNext(
    reminders: List<Reminder>,
    after: Long,
    ctx: ScheduleContext,
    state: RuntimeState,
    isDelivered: (String) -> Boolean = { false },
): Plan? {
    val cands = mutableListOf<Pair<Reminder, PlanItem>>()
    for (r in reminders) {
        val c = candidateFor(r, after, ctx, state, isDelivered)
        if (c != null) cands.add(r to c)
    }
    if (cands.isEmpty()) return null
    cands.sortWith(compareBy<Pair<Reminder, PlanItem>> { it.second.at }.thenBy { it.first.id })
    val first = cands[0]
    val items = mutableListOf(first.second)
    if (first.first.group) {
        for (x in cands.drop(1)) {
            if (x.first.group && x.second.at - first.second.at < 60_000L) {
                items.add(x.second)
            }
        }
    }
    return Plan(at = first.second.at, items = items)
}
