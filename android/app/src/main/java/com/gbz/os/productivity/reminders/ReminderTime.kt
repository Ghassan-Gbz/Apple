package com.gbz.os.productivity.reminders

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

data class ParsedReminder(val title: String, val triggerAt: Long?)

/** Pure natural-language reminder parsing (English). Fully unit-tested with a fixed clock. */
object ReminderTime {
    private val relative = Regex("""\bin\s+(half an?|an?|\d{1,3})\s*(minutes?|mins?|hours?|hrs?|days?)\b""")
    private val dayWord = Regex("""\b(tomorrow|tonight|today)\b""")
    private val atTime = Regex("""\bat\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""")
    private val ampmTime = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""")
    private val clockTime = Regex("""\b(\d{1,2}):(\d{2})\b""")
    private val prefix = Regex(
        """^\s*(please\s+)?(can you\s+|could you\s+|would you\s+)?((set|add|create|make)\s+(a\s+|an\s+|new\s+)?(new\s+)?)?(reminder|remind me|remind)\b\s*(to|about|that|for)?\s*""",
    )

    fun parse(text: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): ParsedReminder {
        var s = " " + text.lowercase().replace("p.m.", "pm").replace("a.m.", "am").trim() + " "
        val nowZ: ZonedDateTime = Instant.ofEpochMilli(now).atZone(zone)
        var trigger: ZonedDateTime? = null
        var day: String? = null

        relative.find(s)?.let { m ->
            val g1 = m.groupValues[1]
            val unit = m.groupValues[2]
            val minutes: Long = when {
                g1.startsWith("half") -> 30L
                g1 == "a" || g1 == "an" -> unitToMinutes(unit, 1)
                else -> unitToMinutes(unit, g1.toLong())
            }
            trigger = nowZ.plusMinutes(minutes).withSecond(0).withNano(0)
            s = s.replaceRange(m.range, " ")
        }

        if (trigger == null) {
            dayWord.find(s)?.let { m -> day = m.groupValues[1]; s = s.replaceRange(m.range, " ") }

            var hour: Int? = null
            var minute = 0
            var meridiem: String? = null
            var explicitAt = false
            val m1 = atTime.find(s)
            val m2 = if (m1 == null) ampmTime.find(s) else null
            val m3 = if (m1 == null && m2 == null) clockTime.find(s) else null
            val hit = m1 ?: m2 ?: m3
            if (hit != null) {
                hour = hit.groupValues[1].toIntOrNull()
                minute = hit.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
                meridiem = if (m3 == null) hit.groupValues[3].takeIf { it.isNotEmpty() } else null
                explicitAt = m1 != null
                s = s.replaceRange(hit.range, " ")
            }

            if (hour != null && hour in 0..23 && minute in 0..59) {
                var h = hour
                if (meridiem == "pm" && h < 12) h += 12
                if (meridiem == "am" && h == 12) h = 0
                var candidate = nowZ.withHour(h).withMinute(minute).withSecond(0).withNano(0)
                if (day == "tomorrow") candidate = candidate.plusDays(1)
                if (day == "tonight" && h < 12 && meridiem == null) candidate = candidate.withHour(h + 12)
                if (candidate.toInstant().toEpochMilli() <= now && day != "tomorrow") {
                    // "at 5" with no am/pm: try the pm reading later today before rolling over to tomorrow
                    val pmReading = if (meridiem == null && h in 1..11) candidate.withHour(h + 12) else null
                    candidate = if (pmReading != null && pmReading.toInstant().toEpochMilli() > now) pmReading else candidate.plusDays(1)
                }
                trigger = candidate
            } else if (explicitAt) {
                trigger = null
            } else if (day == "tomorrow") {
                trigger = nowZ.plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0)
            } else if (day == "tonight") {
                trigger = nowZ.withHour(20).withMinute(0).withSecond(0).withNano(0)
                    .let { if (it.toInstant().toEpochMilli() <= now) it.plusDays(1) else it }
            }
        }

        var title = s.replace(Regex("\\s+"), " ").trim()
        title = prefix.replaceFirst(title, "").trim()
        title = title.trim { it == ',' || it == '.' || it == '-' || it == ' ' }
        title = title.removePrefix("to ").trim()
        title = if (title.isBlank()) "Reminder" else title.replaceFirstChar { it.uppercase() }
        return ParsedReminder(title, trigger?.toInstant()?.toEpochMilli())
    }

    private fun unitToMinutes(unit: String, amount: Long): Long = when {
        unit.startsWith("min") -> amount
        unit.startsWith("h") -> amount * 60
        else -> amount * 24 * 60
    }
}
