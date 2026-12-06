package app.campusdesk.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFmt {
    private val clock = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val day = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US)

    fun formatDue(iso: String, zone: ZoneId = ZoneId.systemDefault(), now: Instant = Instant.now()): String {
        val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return iso
        val whenLocal = instant.atZone(zone)
        val today = now.atZone(zone).toLocalDate()
        val date = whenLocal.toLocalDate()
        val label = when (date) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            today.minusDays(1) -> "Yesterday"
            else -> day.format(whenLocal)
        }
        return "$label · ${clock.format(whenLocal)}"
    }

    fun formatUpdated(iso: String, zone: ZoneId = ZoneId.systemDefault()): String {
        val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return iso
        val whenLocal = instant.atZone(zone)
        return "${day.format(whenLocal)} · ${clock.format(whenLocal)}"
    }

    fun isOverdue(iso: String, now: Instant = Instant.now()): Boolean =
        runCatching { Instant.parse(iso).isBefore(now) }.getOrDefault(false)

    /** Material date picker speaks UTC midnights. Keep the calendar day, then apply local time. */
    fun datePickerMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun dateFromPicker(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    fun toInstant(date: LocalDate, hour: Int, minute: Int, zone: ZoneId = ZoneId.systemDefault()): Instant =
        LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(zone).toInstant()

    fun greeting(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Still at the desk"
    }
}
