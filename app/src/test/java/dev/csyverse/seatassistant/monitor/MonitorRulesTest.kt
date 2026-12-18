package dev.csyverse.seatassistant.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class MonitorRulesTest {
    private val now = LocalDateTime.of(2026, 12, 17, 12, 10, 0)

    private fun config(
        date: LocalDate = now.toLocalDate().plusDays(1),
        start: Int = 9 * 60,
        end: Int = 12 * 60,
        interval: Int = 60,
        venueId: Int = 1,
        regionId: Int = 101,
        seatId: Int = 1002,
    ) = MonitorConfig(
        venueId = venueId,
        venueName = "文峰图书馆",
        regionId = regionId,
        regionName = "5F / 5FA",
        seatId = seatId,
        seatNumber = "W-Z5090",
        date = date,
        startMinutes = start,
        endMinutes = end,
        intervalSeconds = interval,
    )

    @Test
    fun defaultConfigForTomorrowIsValid() {
        val default = config(date = now.toLocalDate().plusDays(1))
        assertNull(MonitorRules.validateConfig(default, now))
        assertEquals(60, default.intervalSeconds)
        assertEquals(540, default.startMinutes)
        assertEquals(720, default.endMinutes)
    }

    @Test
    fun dateWindowAllowsTodayThroughDayAfterTomorrowOnly() {
        val today = now.toLocalDate()
        assertNull(MonitorRules.validateConfig(config(date = today.plusDays(1)), now))
        assertNull(MonitorRules.validateConfig(config(date = today.plusDays(2)), now))
        // Today 12:10 is checked separately; a future today range is valid.
        assertNull(MonitorRules.validateConfig(config(date = today, start = 13 * 60, end = 15 * 60), now))
        assertEquals(
            MonitorValidationError.DATE_OUT_OF_RANGE,
            MonitorRules.validateConfig(config(date = today.minusDays(1)), now),
        )
        assertEquals(
            MonitorValidationError.DATE_OUT_OF_RANGE,
            MonitorRules.validateConfig(config(date = today.plusDays(3)), now),
        )
    }

    @Test
    fun todaySlotsMustStartStrictlyAfterCurrentTime() {
        val today = now.toLocalDate()
        val atNoonTen = LocalDateTime.of(2026, 12, 17, 12, 10, 0)
        assertEquals(12 * 60 + 30, MonitorRules.earliestStartForToday(atNoonTen))
        assertFalse(12 * 60 in MonitorRules.availableStartMinutes(today, atNoonTen))

        val exactlyNoon = LocalDateTime.of(2026, 12, 17, 12, 0, 0)
        assertEquals(12 * 60 + 30, MonitorRules.earliestStartForToday(exactlyNoon))

        val beforeOpen = LocalDateTime.of(2026, 12, 17, 7, 30, 0)
        assertEquals(8 * 60, MonitorRules.earliestStartForToday(beforeOpen))
    }

    @Test
    fun lastPossibleTodaySlotAndEmptyEveningBoundary() {
        val today = now.toLocalDate()
        val at2129 = LocalDateTime.of(2026, 12, 17, 21, 29, 59)
        assertEquals(21 * 60 + 30, MonitorRules.earliestStartForToday(at2129))
        assertNull(MonitorRules.validateConfig(config(date = today, start = 21 * 60 + 30, end = 22 * 60), at2129))

        val at2130 = LocalDateTime.of(2026, 12, 17, 21, 30, 0)
        assertNull(MonitorRules.earliestStartForToday(at2130))
        assertTrue(MonitorRules.availableStartMinutes(today, at2130).isEmpty())
    }

    @Test
    fun endTimesMustBeLaterThanStartAndWithinClosing() {
        assertEquals(
            listOf(13 * 60, 13 * 60 + 30, 14 * 60),
            MonitorRules.availableEndMinutes(12 * 60 + 30).take(3),
        )
        assertTrue(22 * 60 + 30 !in MonitorRules.availableEndMinutes(12 * 60))
        assertEquals(
            MonitorValidationError.END_NOT_AFTER_START,
            MonitorRules.validateConfig(config(start = 12 * 60, end = 12 * 60), now),
        )
        assertEquals(
            MonitorValidationError.OUTSIDE_OPENING_HOURS,
            MonitorRules.validateConfig(config(start = 7 * 60, end = 9 * 60), now),
        )
        assertEquals(
            MonitorValidationError.OUTSIDE_OPENING_HOURS,
            MonitorRules.validateConfig(config(start = 21 * 60, end = 22 * 60 + 30), now),
        )
        assertEquals(
            MonitorValidationError.NOT_ALIGNED,
            MonitorRules.validateConfig(config(start = 9 * 60 + 15, end = 12 * 60), now),
        )
    }

    @Test
    fun pastStartTodayIsRejected() {
        val error = MonitorRules.validateConfig(
            config(date = now.toLocalDate(), start = 9 * 60, end = 12 * 60),
            now,
        )
        assertEquals(MonitorValidationError.START_IN_PAST, error)
    }

    @Test
    fun intervalBoundsAreOneToSixHundredSeconds() {
        assertNull(MonitorRules.validateConfig(config(interval = 1), now))
        assertNull(MonitorRules.validateConfig(config(interval = 30), now))
        assertNull(MonitorRules.validateConfig(config(interval = 600), now))
        assertEquals(
            MonitorValidationError.INTERVAL_OUT_OF_RANGE,
            MonitorRules.validateConfig(config(interval = 0), now),
        )
        assertEquals(
            MonitorValidationError.INTERVAL_OUT_OF_RANGE,
            MonitorRules.validateConfig(config(interval = 601), now),
        )
    }

    @Test
    fun targetIdentifiersAreValidated() {
        assertEquals(
            MonitorValidationError.SEAT_REQUIRED,
            MonitorRules.validateConfig(config(seatId = 0), now),
        )
        assertEquals(
            MonitorValidationError.INVALID_TARGET,
            MonitorRules.validateConfig(config(regionId = 0), now),
        )
    }

    @Test
    fun switchingToTodayShiftsExpiredRangeToNextSlotAndKeepsDuration() {
        val adjusted = MonitorRules.adjustTimeForDate(
            date = now.toLocalDate(),
            preferredStart = 9 * 60,
            preferredEnd = 12 * 60,
            now = now,
        )
        assertEquals(TimeAdjustment(12 * 60 + 30, 15 * 60 + 30, true), adjusted)
    }

    @Test
    fun eveningShiftCapsEndAtClosingTime() {
        val evening = LocalDateTime.of(2026, 12, 17, 20, 15, 0)
        val adjusted = MonitorRules.adjustTimeForDate(
            date = evening.toLocalDate(),
            preferredStart = 9 * 60,
            preferredEnd = 12 * 60,
            now = evening,
        )
        assertEquals(TimeAdjustment(20 * 60 + 30, 22 * 60, true), adjusted)
    }

    @Test
    fun futureTodayRangeAndTomorrowRangeRemainUnchanged() {
        val unchangedToday = MonitorRules.adjustTimeForDate(
            date = now.toLocalDate(),
            preferredStart = 14 * 60,
            preferredEnd = 16 * 60,
            now = now,
        )
        assertEquals(TimeAdjustment(14 * 60, 16 * 60, false), unchangedToday)

        val tomorrow = now.toLocalDate().plusDays(1)
        val unchangedTomorrow = MonitorRules.adjustTimeForDate(
            date = tomorrow,
            preferredStart = 9 * 60,
            preferredEnd = 12 * 60,
            now = now,
        )
        assertEquals(TimeAdjustment(9 * 60, 12 * 60, false), unchangedTomorrow)
    }

    @Test
    fun noTimeAdjustmentWhenTodayHasNoSlotsLeft() {
        val late = LocalDateTime.of(2026, 12, 17, 21, 30, 0)
        assertNull(
            MonitorRules.adjustTimeForDate(
                date = late.toLocalDate(),
                preferredStart = 9 * 60,
                preferredEnd = 12 * 60,
                now = late,
            ),
        )
    }

    @Test
    fun mockProviderFindsOnlyTheRequestedSeatInItsRegion() {
        assertEquals(MonitorResult.AVAILABLE, MockMonitorData.check(seatId = 1002, regionId = 101))
        assertEquals(MonitorResult.UNAVAILABLE, MockMonitorData.check(seatId = 1001, regionId = 101))
        assertEquals(MonitorResult.UNKNOWN, MockMonitorData.check(seatId = 1002, regionId = 102))
        assertEquals(MonitorResult.UNKNOWN, MockMonitorData.check(seatId = 9999, regionId = 101))
    }

    @Test
    fun intervalOverlapMatchesLeftClosedRightOpenRules() {
        assertTrue(MonitorRules.intervalsOverlap(12 * 60, 18 * 60, 17 * 60, 19 * 60))
        assertTrue(MonitorRules.intervalsOverlap(12 * 60, 18 * 60, 13 * 60, 15 * 60))
        assertFalse(MonitorRules.intervalsOverlap(12 * 60, 18 * 60, 18 * 60, 20 * 60))
        assertFalse(MonitorRules.intervalsOverlap(12 * 60, 18 * 60, 9 * 60, 12 * 60))
        assertFalse(MonitorRules.intervalsOverlap(12 * 60, 18 * 60, 9 * 60, 11 * 60))
    }

    @Test
    fun targetExpiryTriggersAtExactScheduledStartAndAfter() {
        val today = LocalDate.of(2026, 12, 18)
        val target = config(date = today, start = 14 * 60, end = 22 * 60)
        assertFalse(MonitorRules.isTargetStartReached(target, LocalDateTime.of(2026, 12, 18, 13, 59, 59)))
        assertTrue(MonitorRules.isTargetStartReached(target, LocalDateTime.of(2026, 12, 18, 14, 0, 0)))
        assertTrue(MonitorRules.isTargetStartReached(target, LocalDateTime.of(2026, 12, 18, 14, 0, 1)))
        assertFalse(MonitorRules.isTargetStartReached(target, LocalDateTime.of(2026, 12, 17, 14, 0, 0)))
        assertTrue(MonitorRules.isTargetStartReached(target, LocalDateTime.of(2026, 12, 19, 14, 0, 0)))
    }

    @Test
    fun targetStartEpochUsesLocalCalendarTime() {
        val target = config(date = LocalDate.of(2026, 12, 18), start = 14 * 60, end = 22 * 60)
        assertEquals(
            Instant.parse("2026-12-18T06:00:00Z").toEpochMilli(),
            MonitorRules.targetStartEpochMillis(target, ZoneId.of("Asia/Shanghai")),
        )
        assertEquals(
            Instant.parse("2026-12-18T14:00:00Z").toEpochMilli(),
            MonitorRules.targetStartEpochMillis(target, ZoneId.of("UTC")),
        )
    }
}
