package com.example

import com.example.domain.BackupPayload
import com.example.domain.Category
import com.example.domain.CoachAnalysisDto
import com.example.domain.FocusKind
import com.example.domain.FocusState
import com.example.domain.PlanKind
import com.example.domain.PostureAnalysisDto
import com.example.domain.Priority
import com.example.domain.QuietHours
import com.example.domain.Reminder
import com.example.domain.RuntimeState
import com.example.domain.Schedule
import com.example.domain.ScheduleContext
import com.example.domain.ScheduleType
import com.example.domain.ScriptBatchDto
import com.example.domain.Settings
import com.example.domain.TimeWindow
import com.example.domain.WorkProfile
import com.example.domain.candidateFor
import com.example.domain.defaultReminders
import com.example.domain.defaultSettings
import com.example.domain.defaultTemplates
import com.example.domain.deskWellJson
import com.example.domain.parseBackup
import com.example.domain.parseIso
import com.example.domain.sealBackup
import com.example.domain.sniffAudio
import com.example.domain.toIso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulerFixtureTest {

    private val baseSettings = defaultSettings("2026-11-21T00:00:00Z").copy(
        workEnabled = true,
        activeProfileId = "office",
        profiles = listOf(
            WorkProfile(
                id = "office",
                name = "Office",
                days = listOf(1, 2, 3, 4, 5),
                start = "09:00",
                end = "18:00",
                breaks = listOf(com.example.domain.BreakWindow("Lunch", "13:00", "14:00")),
            ),
            WorkProfile(
                id = "night",
                name = "Night",
                days = listOf(1, 2, 3, 4, 5),
                start = "22:00",
                end = "06:00",
                breaks = emptyList(),
            ),
        ),
        quietHours = emptyList(),
    )

    private fun baseReminder(
        schedule: Schedule,
        enabled: Boolean = true,
        priority: Priority = Priority.NORMAL,
        respectQuietHours: Boolean = true,
        pauseInFocus: Boolean = true,
    ) = Reminder(
        id = "r1",
        name = "Test",
        category = Category.WATER,
        enabled = enabled,
        schedule = schedule,
        priority = priority,
        respectQuietHours = respectQuietHours,
        pauseInFocus = pauseInFocus,
        createdAt = "2026-11-21T00:00:00Z",
        updatedAt = "2026-11-21T00:00:00Z",
    )

    private fun assertCase(
        zone: String,
        afterIso: String,
        reminder: Reminder,
        expectedIso: String?,
        settings: Settings = baseSettings,
        state: RuntimeState = RuntimeState(),
        delivered: Set<String> = emptySet(),
        expectedKind: PlanKind? = null,
    ) {
        val after = parseIso(afterIso)!!
        val item = candidateFor(reminder, after, ScheduleContext(zone, settings), state) { it in delivered }
        if (expectedIso == null) {
            assertNull("Expected null for $afterIso in $zone", item)
        } else {
            assertNotNull("Expected $expectedIso for $afterIso in $zone", item)
            assertEquals(parseIso(expectedIso), item!!.at)
            if (expectedKind != null) assertEquals(expectedKind, item.kind)
        }
    }

    @Test
    fun `interval inside work hours and breaks and weekends`() {
        // 1. Asia/Dhaka (+06:00)
        assertCase(
            "Asia/Dhaka",
            "2026-11-23T03:10:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 30)),
            "2026-11-23T03:30:00Z",
        )
        // 2. Europe/Berlin (+01:00) before work starts
        assertCase(
            "Europe/Berlin",
            "2026-11-23T05:00:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 30)),
            "2026-11-23T08:30:00Z",
        )
        // 3. Friday evening skips weekend
        assertCase(
            "Europe/Berlin",
            "2026-11-27T17:30:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 60)),
            "2026-11-30T09:00:00Z",
        )
        // 4. Skips lunch break
        assertCase(
            "UTC",
            "2026-11-23T12:31:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 30)),
            "2026-11-23T14:00:00Z",
        )
        // 5. Own window ignores work hours
        assertCase(
            "UTC",
            "2026-11-28T10:05:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 20, days = listOf(6, 7), window = TimeWindow("10:00", "12:00"))),
            "2026-11-28T10:20:00Z",
        )
        // 6. All day when work hours disabled
        assertCase(
            "UTC",
            "2026-11-28T23:50:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 45, days = listOf(1, 2, 3, 4, 5, 6, 7), useWorkHours = false)),
            "2026-11-29T00:00:00Z",
        )
    }

    @Test
    fun `night shift crossing midnight`() {
        val nightSettings = baseSettings.copy(activeProfileId = "night")
        assertCase(
            "UTC",
            "2026-11-24T00:10:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 60)),
            "2026-11-24T01:00:00Z",
            settings = nightSettings,
        )
        assertCase(
            "UTC",
            "2026-11-28T03:30:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 60)),
            "2026-11-28T04:00:00Z",
            settings = nightSettings,
        )
        assertCase(
            "UTC",
            "2026-11-29T01:30:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 60)),
            "2026-11-30T23:00:00Z",
            settings = nightSettings,
        )
    }

    @Test
    fun `dst spring forward and fall back rules`() {
        val daily1030 = baseReminder(Schedule(type = ScheduleType.DAILY, times = listOf("10:30"), days = listOf(1, 2, 3, 4, 5, 6, 7), useWorkHours = false))
        assertCase("Europe/Berlin", "2026-10-23T09:00:00Z", daily1030, "2026-10-24T08:30:00Z")
        assertCase("Europe/Berlin", "2026-10-24T09:00:00Z", daily1030, "2026-10-25T09:30:00Z")

        // Spring-forward gap 02:30 -> 03:30 CEST = 01:30Z
        assertCase(
            "Europe/Berlin",
            "2026-03-28T12:00:00Z",
            baseReminder(Schedule(type = ScheduleType.DAILY, times = listOf("02:30"), days = listOf(1, 2, 3, 4, 5, 6, 7), useWorkHours = false)),
            "2026-03-29T01:30:00Z",
        )
        // Fall-back overlap 01:30 resolves to later instant (EST = 06:30Z)
        assertCase(
            "America/New_York",
            "2026-10-31T12:00:00Z",
            baseReminder(Schedule(type = ScheduleType.DAILY, times = listOf("01:30"), days = listOf(1, 2, 3, 4, 5, 6, 7), useWorkHours = false)),
            "2026-11-01T06:30:00Z",
        )
    }

    @Test
    fun `once dates quiet hours pause snooze focus and dedupe`() {
        assertCase(
            "Asia/Dhaka",
            "2026-11-21T00:00:00Z",
            baseReminder(Schedule(type = ScheduleType.ONCE, onceAt = "2026-12-01T15:45")),
            "2026-12-01T09:45:00Z",
        )
        assertCase(
            "UTC",
            "2026-12-02T00:00:00Z",
            baseReminder(Schedule(type = ScheduleType.ONCE, onceAt = "2026-12-01T15:45")),
            null,
        )
        assertCase(
            "UTC",
            "2026-11-21T00:00:00Z",
            baseReminder(Schedule(type = ScheduleType.DATES, dates = listOf("2026-12-24", "2026-12-10"), times = listOf("08:00", "16:00"))),
            "2026-12-10T08:00:00Z",
        )
        val quiet = baseSettings.copy(quietHours = listOf(QuietHours("q", true, "22:30", "07:00", listOf(1, 2, 3, 4, 5, 6, 7))))
        assertCase(
            "UTC",
            "2026-11-23T22:10:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 60, days = listOf(1, 2, 3, 4, 5, 6, 7), useWorkHours = false)),
            "2026-11-24T07:00:00Z",
            settings = quiet,
        )
        assertCase(
            "UTC",
            "2026-11-23T22:10:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 60, days = listOf(1, 2, 3, 4, 5, 6, 7), useWorkHours = false), respectQuietHours = false),
            "2026-11-23T23:00:00Z",
            settings = quiet,
        )
        assertCase(
            "UTC",
            "2026-11-23T09:31:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 30)),
            "2026-11-23T09:40:00Z",
            state = RuntimeState(snoozes = mapOf("r1" to "2026-11-23T09:40:00Z")),
            expectedKind = PlanKind.SNOOZE,
        )
        val focus = FocusState(FocusKind.FOCUS, "2026-11-23T10:00:00Z", "2026-11-23T10:50:00Z", true, true, false)
        assertCase(
            "UTC",
            "2026-11-23T10:01:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 20)),
            "2026-11-23T11:00:00Z",
            state = RuntimeState(focus = focus),
            expectedKind = PlanKind.NATURAL,
        )
        assertCase(
            "UTC",
            "2026-11-23T10:01:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 20), priority = Priority.IMPORTANT),
            "2026-11-23T10:50:00Z",
            state = RuntimeState(focus = focus),
            expectedKind = PlanKind.DEFERRED,
        )
        assertCase(
            "UTC",
            "2026-11-23T09:59:00Z",
            baseReminder(Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 30)),
            "2026-11-23T10:30:00Z",
            delivered = setOf("r1@2026-11-23T10:00:00.000Z", "r1@2026-11-23T10:00:00Z"),
        )
    }

    @Test
    fun `backup sealing and checksum verification round trip`() {
        val now = toIso(1_795_000_000_000L)
        val sealed = sealBackup(
            BackupPayload(
                createdAt = now,
                app = "DeskWell 0.1.0",
                platform = "desktop",
                settings = defaultSettings(now),
                reminders = defaultReminders(now),
                templates = defaultTemplates(),
                history = null,
                audio = null,
            ),
        )
        val text = deskWellJson.encodeToString(BackupPayload.serializer(), sealed)
        val parsed = parseBackup(text)
        assertTrue(parsed.preview.ok)
        assertEquals(7, parsed.preview.reminders)

        val tampered = text.replace("Eye rest (20-20-20)", "Tampered")
        val bad = parseBackup(tampered)
        assertNull(bad.backup)
        assertTrue(bad.preview.error?.contains("Integrity check failed") == true)
    }

    @Test
    fun `audio header sniffing`() {
        assertEquals("audio/mpeg", sniffAudio(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 0)))
        assertEquals("audio/ogg", sniffAudio(byteArrayOf('O'.code.toByte(), 'g'.code.toByte(), 'g'.code.toByte(), 'S'.code.toByte())))
        assertNull(sniffAudio(byteArrayOf(0, 1, 2, 3)))
    }

    @Test
    fun `ai structured dto decoding handles Bangla and optional fields`() {
        val coachJson = """
            {
              "insightHeadline": "আজকের পানি ও চোখ বিশ্রাম ভালো চলছে",
              "insightBody": "গতকালের তুলনায় আপনি বেশি বিরতি নিয়েছেন।",
              "suggestions": [
                {
                  "title": "চোখের বিরতি ২৫ মিনিট করুন",
                  "summary": "২০ মিনিট -> ২৫ মিনিট",
                  "rationale": "সাম্প্রতিক স্নুজ কমাতে এটি সাহায্য করবে।",
                  "actionKind": "ADJUST_INTERVAL",
                  "targetReminderId": "r-eyes",
                  "targetCategory": "eyes",
                  "proposedIntervalMinutes": 25
                }
              ]
            }
        """.trimIndent()
        val coach = deskWellJson.decodeFromString(CoachAnalysisDto.serializer(), coachJson)
        assertEquals(1, coach.suggestions.size)
        assertEquals(25, coach.suggestions.first().proposedIntervalMinutes)
        assertNull(coach.suggestions.first().proposedWaterGoalMl)

        val postureJson = """
            {
              "postureScore": 82,
              "summary": "Good monitor height, slight glare from side window.",
              "findings": ["Monitor top near eye level", "Side glare visible"],
              "fixes": ["Tilt screen slightly", "Enable 20-20-20 reminder"],
              "recommendedCategory": "eyes"
            }
        """.trimIndent()
        val posture = deskWellJson.decodeFromString(PostureAnalysisDto.serializer(), postureJson)
        assertEquals(82, posture.postureScore)
        assertEquals("eyes", posture.recommendedCategory)
        assertNull(posture.recommendedTip)

        val scriptsJson = """{"scripts":["এক গ্লাস পানি খেয়ে নিন।","চোখকে ২০ সেকেন্ড বিশ্রাম দিন।"]}"""
        val batch = deskWellJson.decodeFromString(ScriptBatchDto.serializer(), scriptsJson)
        assertEquals(2, batch.scripts.size)
    }
}
