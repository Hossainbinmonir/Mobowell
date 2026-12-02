package com.example.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

const val MINUTE_MS = 60_000L
const val DAY_MINUTES = 24 * 60

private val ISO_INSTANT_MILLIS = DateTimeFormatter.ISO_INSTANT

fun systemTimeZone(): String = runCatching { ZoneId.systemDefault().id }.getOrDefault("UTC")

fun nowIso(epochMillis: Long = System.currentTimeMillis()): String =
    ISO_INSTANT_MILLIS.format(Instant.ofEpochMilli(epochMillis))

fun toIso(instantMillis: Long): String = nowIso(instantMillis)

fun parseIso(iso: String): Long? = runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull()

private val HM_REGEX = Regex("^([01]\\d|2[0-4]):[0-5]\\d$")
private val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
private val DATE_TIME_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}$")

fun isValidHm(hm: String): Boolean = HM_REGEX.matches(hm)
fun isValidLocalDate(date: String): Boolean = DATE_REGEX.matches(date) && runCatching { LocalDate.parse(date) }.isSuccess
fun isValidLocalDateTime(dt: String): Boolean = DATE_TIME_REGEX.matches(dt)

fun parseHm(hm: String): Int {
    val parts = hm.split(":")
    return parts[0].toInt() * 60 + parts[1].toInt()
}

fun formatHm(minutes: Int): String {
    val m = ((minutes % DAY_MINUTES) + DAY_MINUTES) % DAY_MINUTES
    return "%02d:%02d".format(Locale.US, m / 60, m % 60)
}

fun addDays(date: String, days: Int): String =
    LocalDate.parse(date).plusDays(days.toLong()).toString()

/** ISO weekday (1 = Monday ... 7 = Sunday). */
fun weekdayOf(date: String): Int =
    LocalDate.parse(date).dayOfWeek.value

/**
 * Convert local calendar date + minutes after its midnight (may exceed a day) into epoch ms.
 * Mirrors Luxon DST behavior:
 * - Spring-forward gap moves forward by the gap (java.time default).
 * - Fall-back overlap resolves to the later instant (.withLaterOffsetAtOverlap()).
 */
fun localToInstant(date: String, minutes: Int, zone: String): Long {
    val dayOffset = Math.floorDiv(minutes, DAY_MINUTES)
    val m = Math.floorMod(minutes, DAY_MINUTES)
    val d = LocalDate.parse(date).plusDays(dayOffset.toLong())
    val ldt = LocalDateTime.of(d, LocalTime.of(m / 60, m % 60))
    val zoneId = ZoneId.of(zone)
    return ZonedDateTime.of(ldt, zoneId).withLaterOffsetAtOverlap().toInstant().toEpochMilli()
}

data class LocalParts(
    val date: String,
    val minutes: Int,
    val weekday: Int,
)

fun localParts(instantMillis: Long, zone: String): LocalParts {
    val zdt = Instant.ofEpochMilli(instantMillis).atZone(ZoneId.of(zone))
    return LocalParts(
        date = zdt.toLocalDate().toString(),
        minutes = zdt.hour * 60 + zdt.minute,
        weekday = zdt.dayOfWeek.value,
    )
}

fun localDate(instantMillis: Long, zone: String): String =
    Instant.ofEpochMilli(instantMillis).atZone(ZoneId.of(zone)).toLocalDate().toString()

fun nextLocalMidnight(instantMillis: Long, zone: String): Long {
    val z = ZoneId.of(zone)
    return Instant.ofEpochMilli(instantMillis).atZone(z).toLocalDate().plusDays(1).atStartOfDay(z).toInstant().toEpochMilli()
}

fun startOfLocalDay(date: String, zone: String): Long =
    LocalDate.parse(date).atStartOfDay(ZoneId.of(zone)).toInstant().toEpochMilli()

/** Window bounds in minutes relative to its start day. end > start always (crossing windows end > 1440). */
fun windowBounds(w: TimeWindow): Pair<Int, Int> {
    val s = parseHm(w.start)
    var e = parseHm(w.end)
    if (e <= s) e += DAY_MINUTES
    return s to e
}

/**
 * True if a local moment falls inside a recurring window that applies on [days].
 * Crossing-midnight windows belong to the day they start on.
 */
fun inRecurringWindow(p: LocalParts, w: TimeWindow, days: List<Int>): Boolean {
    val (s, e) = windowBounds(w)
    if (p.weekday in days && p.minutes >= s && p.minutes < e) return true
    if (e > DAY_MINUTES) {
        val prev = if (p.weekday == 1) 7 else p.weekday - 1
        if (prev in days && p.minutes + DAY_MINUTES >= s && p.minutes + DAY_MINUTES < e) return true
    }
    return false
}

fun formatTime(
    instantMillis: Long,
    zone: String,
    pref: TimeFormat,
    withSeconds: Boolean = false,
    systemIs24Hour: Boolean = false,
): String {
    val use24 = when (pref) {
        TimeFormat.H24 -> true
        TimeFormat.H12 -> false
        TimeFormat.SYSTEM -> systemIs24Hour
    }
    val pattern = when {
        use24 && withSeconds -> "HH:mm:ss"
        use24 -> "HH:mm"
        withSeconds -> "h:mm:ss a"
        else -> "h:mm a"
    }
    val zdt = Instant.ofEpochMilli(instantMillis).atZone(ZoneId.of(zone))
    return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(zdt)
}

fun formatFullDate(instantMillis: Long, zone: String): String {
    val zdt = Instant.ofEpochMilli(instantMillis).atZone(ZoneId.of(zone))
    return DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault()).format(zdt)
}

fun formatCountdown(ms: Long): String {
    if (ms <= 0) return "now"
    val totalMin = ceil(ms.toDouble() / MINUTE_MS).toInt()
    if (totalMin < 60) return "$totalMin min"
    val h = totalMin / 60
    val m = totalMin % 60
    if (h < 24) return if (m > 0) "$h h $m min" else "$h h"
    val d = h / 24
    return "$d d ${h % 24} h"
}
