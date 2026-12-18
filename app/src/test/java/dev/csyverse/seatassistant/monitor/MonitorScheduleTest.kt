package dev.csyverse.seatassistant.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitorScheduleTest {
    @Test
    fun normalDelayUsesConfiguredIntervalWithinAllowedRange() {
        assertEquals(1, MonitorSchedule.delaySeconds(1, 0))
        assertEquals(5, MonitorSchedule.delaySeconds(5, 0))
        assertEquals(10, MonitorSchedule.delaySeconds(10, 0))
        assertEquals(30, MonitorSchedule.delaySeconds(30, 0))
        assertEquals(60, MonitorSchedule.delaySeconds(60, 0))
        assertEquals(600, MonitorSchedule.delaySeconds(600, 0))
        assertEquals(1, MonitorSchedule.delaySeconds(0, 0))
        assertEquals(600, MonitorSchedule.delaySeconds(9999, 0))
    }

    @Test
    fun consecutiveFailuresDoubleDelayAndCapAtTenMinutes() {
        assertEquals(60, MonitorSchedule.delaySeconds(30, 1))
        assertEquals(120, MonitorSchedule.delaySeconds(30, 2))
        assertEquals(240, MonitorSchedule.delaySeconds(30, 3))
        assertEquals(480, MonitorSchedule.delaySeconds(30, 4))
        assertEquals(600, MonitorSchedule.delaySeconds(30, 5))
        assertEquals(600, MonitorSchedule.delaySeconds(30, 20))
        assertEquals(600, MonitorSchedule.delaySeconds(600, 1))
    }

    @Test
    fun oneSecondIntervalAlsoBacksOffExponentiallyToCap() {
        assertEquals(2, MonitorSchedule.delaySeconds(1, 1))
        assertEquals(4, MonitorSchedule.delaySeconds(1, 2))
        assertEquals(8, MonitorSchedule.delaySeconds(1, 3))
        assertEquals(512, MonitorSchedule.delaySeconds(1, 9))
        assertEquals(600, MonitorSchedule.delaySeconds(1, 10))
    }

    @Test
    fun rateLimitPauseThresholdIsFiveConsecutiveResponses() {
        assertFalse(MonitorSchedule.shouldPauseForRateLimit(0))
        assertFalse(MonitorSchedule.shouldPauseForRateLimit(4))
        assertTrue(MonitorSchedule.shouldPauseForRateLimit(5))
        assertTrue(MonitorSchedule.shouldPauseForRateLimit(6))
    }

    @Test
    fun availabilityAlertOnlyFiresOnTransitionToAvailable() {
        assertTrue(MonitorSchedule.shouldNotifyAvailability(null, MonitorResult.AVAILABLE))
        assertTrue(MonitorSchedule.shouldNotifyAvailability(MonitorResult.UNAVAILABLE, MonitorResult.AVAILABLE))
        assertTrue(MonitorSchedule.shouldNotifyAvailability(MonitorResult.UNKNOWN, MonitorResult.AVAILABLE))
        assertFalse(MonitorSchedule.shouldNotifyAvailability(MonitorResult.AVAILABLE, MonitorResult.AVAILABLE))
        assertFalse(MonitorSchedule.shouldNotifyAvailability(MonitorResult.AVAILABLE, MonitorResult.UNAVAILABLE))
        assertFalse(MonitorSchedule.shouldNotifyAvailability(MonitorResult.UNAVAILABLE, MonitorResult.UNAVAILABLE))
        assertFalse(MonitorSchedule.shouldNotifyAvailability(MonitorResult.UNAVAILABLE, MonitorResult.UNKNOWN))
    }
}
