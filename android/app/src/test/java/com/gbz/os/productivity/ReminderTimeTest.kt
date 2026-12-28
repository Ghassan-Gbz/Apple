package com.gbz.os.productivity

import com.gbz.os.productivity.reminders.ReminderTime
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderTimeTest {
    private val zone = ZoneId.of("UTC")
    private val now = ZonedDateTime.of(2025, 3, 10, 14, 0, 0, 0, zone) // Monday 14:00
    private fun ms(z: ZonedDateTime) = z.toInstant().toEpochMilli()
    private fun parse(t: String) = ReminderTime.parse(t, ms(now), zone)

    @Test fun relativeMinutes() {
        val r = parse("remind me to call mom in 30 minutes")
        assertEquals("Call mom", r.title)
        assertEquals(ms(now.plusMinutes(30)), r.triggerAt)
    }

    @Test fun relativeHoursAndDays() {
        assertEquals(ms(now.plusHours(2)), parse("remind me to stretch in 2 hours").triggerAt)
        assertEquals(ms(now.plusDays(1)), parse("remind me about rent in 1 day").triggerAt)
        assertEquals(ms(now.plusHours(1)), parse("remind me to sleep in an hour").triggerAt)
        assertEquals(ms(now.plusMinutes(30)), parse("remind me to eat in half an hour").triggerAt)
    }

    @Test fun tomorrowAtTime() {
        val r = parse("remind me to submit the report tomorrow at 9 am")
        assertEquals("Submit the report", r.title)
        assertEquals(ms(ZonedDateTime.of(2025, 3, 11, 9, 0, 0, 0, zone)), r.triggerAt)
    }

    @Test fun tomorrowDefaultsToNineAm() {
        assertEquals(ms(ZonedDateTime.of(2025, 3, 11, 9, 0, 0, 0, zone)), parse("remind me to buy milk tomorrow").triggerAt)
    }

    @Test fun pastClockTimeRollsToNextDay() {
        assertEquals(ms(ZonedDateTime.of(2025, 3, 11, 9, 0, 0, 0, zone)), parse("remind me to run at 9 am").triggerAt)
    }

    @Test fun laterTodayWithPm() {
        assertEquals(ms(ZonedDateTime.of(2025, 3, 10, 17, 30, 0, 0, zone)), parse("remind me to leave at 5:30 pm").triggerAt)
        assertEquals(ms(ZonedDateTime.of(2025, 3, 10, 18, 0, 0, 0, zone)), parse("remind me to call at 18:00").triggerAt)
    }

    @Test fun missingTimeIsNull() {
        val r = parse("remind me to water plants")
        assertNull(r.triggerAt)
        assertEquals("Water plants", r.title)
    }

    @Test fun emptyTitleFallsBack() {
        assertEquals("Reminder", parse("set a reminder in 10 minutes").title)
    }
}
