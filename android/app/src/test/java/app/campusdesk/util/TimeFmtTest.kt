package app.campusdesk.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class TimeFmtTest {
    private val karachi = ZoneId.of("Asia/Karachi")
    private val now = Instant.parse("2026-03-10T12:00:00Z")

    @Test
    fun labelsTheSameDayInKarachi() {
        val due = Instant.parse("2026-03-10T14:30:00Z")
        assertEquals("Today · 7:30 PM", TimeFmt.formatDue(due.toString(), karachi, now))
    }

    @Test
    fun labelsTomorrowAndYesterday() {
        val tomorrow = Instant.parse("2026-03-11T04:00:00Z")
        val yesterday = Instant.parse("2026-03-09T04:00:00Z")
        assertEquals("Tomorrow · 9:00 AM", TimeFmt.formatDue(tomorrow.toString(), karachi, now))
        assertEquals("Yesterday · 9:00 AM", TimeFmt.formatDue(yesterday.toString(), karachi, now))
    }

    @Test
    fun overdueIsStrictlyBeforeNow() {
        assertTrue(TimeFmt.isOverdue("2026-03-10T11:59:00Z", now))
        assertFalse(TimeFmt.isOverdue("2026-03-10T12:00:00Z", now))
    }

    @Test
    fun datePickerRoundTripKeepsTheCalendarDay() {
        val date = LocalDate.of(2026, 5, 2)
        val back = TimeFmt.dateFromPicker(TimeFmt.datePickerMillis(date))
        assertEquals(date, back)
        val instant = TimeFmt.toInstant(date, 17, 0, karachi)
        assertEquals("2026-05-02T12:00:00Z", instant.toString())
    }
}
