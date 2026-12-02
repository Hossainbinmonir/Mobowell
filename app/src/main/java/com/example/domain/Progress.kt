package com.example.domain

import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

data class DaySummary(
    val date: String,
    val delivered: Int,
    val done: Int,
    val snoozed: Int,
    val skipped: Int,
    val waterMl: Int,
    val doneByCategory: Map<Category, Int>,
    val focusMinutes: Int,
    val completion: Float?,
)

fun summarizeDay(
    date: String,
    zone: String,
    events: List<ReminderEvent>,
    water: List<WaterEntry>,
    focus: List<FocusSession> = emptyList(),
    nowMillis: Long = System.currentTimeMillis(),
): DaySummary {
    var delivered = 0
    var done = 0
    var snoozed = 0
    var skipped = 0
    val byCat = mutableMapOf<Category, Int>()

    for (e in events) {
        val atMs = parseIso(e.at) ?: continue
        if (localDate(atMs, zone) != date) continue
        when (e.action) {
            EventAction.DELIVERED -> delivered++
            EventAction.DONE -> {
                done++
                byCat[e.category] = (byCat[e.category] ?: 0) + 1
            }
            EventAction.SNOOZED -> snoozed++
            EventAction.SKIPPED, EventAction.MUTED_TODAY -> skipped++
            EventAction.MISSED, EventAction.DISMISSED -> Unit
        }
    }

    var waterMl = 0
    for (w in water) {
        val atMs = parseIso(w.at) ?: continue
        if (localDate(atMs, zone) == date) waterMl += w.ml
    }

    var focusMinutes = 0
    for (f in focus) {
        val startMs = parseIso(f.startedAt) ?: continue
        if (localDate(startMs, zone) != date) continue
        val endMs = parseIso(f.endedAt ?: f.endsAt) ?: continue
        val effectiveEnd = min(endMs, nowMillis)
        focusMinutes += maxOf(0, ((effectiveEnd - startMs) / 60_000.0).roundToInt())
    }

    val completion = if (delivered > 0) min(1f, done.toFloat() / delivered.toFloat()) else null
    return DaySummary(
        date = date,
        delivered = delivered,
        done = done,
        snoozed = snoozed,
        skipped = skipped,
        waterMl = waterMl,
        doneByCategory = byCat,
        focusMinutes = focusMinutes,
        completion = completion,
    )
}

fun weekDates(date: String, weekStart: Int): List<String> {
    val wd = weekdayOf(date)
    val back = (wd - weekStart + 7) % 7
    val first = addDays(date, -back)
    return (0 until 7).map { i -> addDays(first, i) }
}

fun waterProgress(totalMl: Int, goalMl: Int): Float {
    if (goalMl <= 0) return 0f
    return min(1f, totalMl.toFloat() / goalMl.toFloat())
}

fun formatWater(ml: Int, unit: WaterUnit, glassMl: Int): String = when (unit) {
    WaterUnit.OZ -> String.format(Locale.US, "%.1f oz", ml / 29.5735)
    WaterUnit.GLASS -> String.format(Locale.US, "%.1f glasses", ml.toDouble() / maxOf(1, glassMl))
    WaterUnit.ML -> "$ml ml"
}
