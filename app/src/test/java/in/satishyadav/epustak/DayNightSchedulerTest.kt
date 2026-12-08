package `in`.satishyadav.epustak

import `in`.satishyadav.epustak.core.time.DayNightScheduleCalculator
import `in`.satishyadav.epustak.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DayNightSchedulerTest {

    @Test
    fun `day hours 06_00 to 17_59 evaluate to day mode`() {
        assertFalse(DayNightScheduleCalculator.isNightTime(LocalTime.of(6, 0)))
        assertFalse(DayNightScheduleCalculator.isNightTime(LocalTime.of(12, 30)))
        assertFalse(DayNightScheduleCalculator.isNightTime(LocalTime.of(17, 59)))
    }

    @Test
    fun `night hours 18_00 to 05_59 evaluate to night mode`() {
        assertTrue(DayNightScheduleCalculator.isNightTime(LocalTime.of(18, 0)))
        assertTrue(DayNightScheduleCalculator.isNightTime(LocalTime.of(23, 59)))
        assertTrue(DayNightScheduleCalculator.isNightTime(LocalTime.of(0, 0)))
        assertTrue(DayNightScheduleCalculator.isNightTime(LocalTime.of(5, 59)))
    }

    @Test
    fun `nextBoundary targets 06_00 and 18_00 accurately`() {
        val zone = ZoneId.of("UTC")
        val daySample = ZonedDateTime.of(LocalDate.of(2026, 12, 8), LocalTime.of(10, 0), zone)
        assertEquals(
            ZonedDateTime.of(LocalDate.of(2026, 12, 8), LocalTime.of(18, 0), zone),
            DayNightScheduleCalculator.nextBoundary(daySample)
        )

        val lateNight = ZonedDateTime.of(LocalDate.of(2026, 12, 8), LocalTime.of(22, 15), zone)
        assertEquals(
            ZonedDateTime.of(LocalDate.of(2026, 12, 9), LocalTime.of(6, 0), zone),
            DayNightScheduleCalculator.nextBoundary(lateNight)
        )

        val earlyMorning = ZonedDateTime.of(LocalDate.of(2026, 12, 8), LocalTime.of(4, 30), zone)
        assertEquals(
            ZonedDateTime.of(LocalDate.of(2026, 12, 8), LocalTime.of(6, 0), zone),
            DayNightScheduleCalculator.nextBoundary(earlyMorning)
        )
    }

    @Test
    fun `manual overrides take precedence over auto schedule`() {
        assertTrue(DayNightScheduleCalculator.resolveIsNight(ThemeMode.AUTO, scheduledIsNight = true))
        assertFalse(DayNightScheduleCalculator.resolveIsNight(ThemeMode.AUTO, scheduledIsNight = false))
        assertFalse(DayNightScheduleCalculator.resolveIsNight(ThemeMode.DAY, scheduledIsNight = true))
        assertTrue(DayNightScheduleCalculator.resolveIsNight(ThemeMode.NIGHT, scheduledIsNight = false))
    }
}
