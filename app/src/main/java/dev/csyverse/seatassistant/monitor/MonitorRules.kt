package dev.csyverse.seatassistant.monitor

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

internal enum class MonitorValidationError {
    INVALID_TARGET,
    SEAT_REQUIRED,
    DATE_OUT_OF_RANGE,
    OUTSIDE_OPENING_HOURS,
    NOT_ALIGNED,
    END_NOT_AFTER_START,
    START_IN_PAST,
    INTERVAL_OUT_OF_RANGE,
    LEGACY_MOCK_TASK,
}

internal data class TimeAdjustment(
    val startMinutes: Int,
    val endMinutes: Int,
    val wasAdjusted: Boolean,
)

internal object MonitorRules {
    const val OPENING_MINUTES = 8 * 60
    const val CLOSING_MINUTES = 22 * 60
    const val SLOT_STEP_MINUTES = 30
    const val DEFAULT_START_MINUTES = 9 * 60
    const val DEFAULT_END_MINUTES = 12 * 60
    const val MIN_INTERVAL_SECONDS = 1
    const val MAX_INTERVAL_SECONDS = 600
    const val DEFAULT_INTERVAL_SECONDS = 60

    val START_SLOTS: List<Int> =
        (OPENING_MINUTES until CLOSING_MINUTES step SLOT_STEP_MINUTES).toList()
    val END_SLOTS: List<Int> =
        (OPENING_MINUTES + SLOT_STEP_MINUTES..CLOSING_MINUTES step SLOT_STEP_MINUTES).toList()

    private fun secondOfDay(now: LocalDateTime): Int = now.toLocalTime().toSecondOfDay()

    fun earliestStartForToday(now: LocalDateTime): Int? =
        availableStartMinutes(now.toLocalDate(), now).firstOrNull()

    fun availableStartMinutes(date: LocalDate, now: LocalDateTime): List<Int> {
        val today = now.toLocalDate()
        return when (date) {
            today -> {
                val nowSecond = secondOfDay(now)
                START_SLOTS.filter { slot -> slot * 60 > nowSecond }
            }

            today.plusDays(1), today.plusDays(2) -> START_SLOTS
            else -> emptyList()
        }
    }

    fun availableEndMinutes(startMinutes: Int): List<Int> =
        END_SLOTS.filter { it > startMinutes }

    fun validateConfig(config: MonitorConfig, now: LocalDateTime): MonitorValidationError? {
        if (config.venueId <= 0 || config.regionId <= 0) {
            return MonitorValidationError.INVALID_TARGET
        }
        if (config.seatId <= 0) {
            return MonitorValidationError.SEAT_REQUIRED
        }

        val today = now.toLocalDate()
        if (config.date.isBefore(today) || config.date.isAfter(today.plusDays(2))) {
            return MonitorValidationError.DATE_OUT_OF_RANGE
        }

        if (
            config.startMinutes < OPENING_MINUTES ||
            config.endMinutes > CLOSING_MINUTES ||
            config.startMinutes >= CLOSING_MINUTES ||
            config.endMinutes <= OPENING_MINUTES
        ) {
            return MonitorValidationError.OUTSIDE_OPENING_HOURS
        }
        if (
            config.startMinutes % SLOT_STEP_MINUTES != 0 ||
            config.endMinutes % SLOT_STEP_MINUTES != 0
        ) {
            return MonitorValidationError.NOT_ALIGNED
        }
        if (config.endMinutes <= config.startMinutes) {
            return MonitorValidationError.END_NOT_AFTER_START
        }
        if (config.date == today && config.startMinutes * 60 <= secondOfDay(now)) {
            return MonitorValidationError.START_IN_PAST
        }
        if (config.intervalSeconds !in MIN_INTERVAL_SECONDS..MAX_INTERVAL_SECONDS) {
            return MonitorValidationError.INTERVAL_OUT_OF_RANGE
        }
        return null
    }

    /**
     * Revalidates a newly selected date. When switching to today, an expired start shifts to the
     * earliest still-available slot while preserving the previous duration where possible.
     */
    fun adjustTimeForDate(
        date: LocalDate,
        preferredStart: Int,
        preferredEnd: Int,
        now: LocalDateTime,
    ): TimeAdjustment? {
        val today = now.toLocalDate()
        if (date.isBefore(today) || date.isAfter(today.plusDays(2))) return null
        val starts = availableStartMinutes(date, now)
        if (starts.isEmpty()) return null

        var start = preferredStart
        var end = preferredEnd
        var adjusted = false
        if (start !in starts) {
            val duration = (preferredEnd - preferredStart).coerceAtLeast(SLOT_STEP_MINUTES)
            start = starts.first()
            end = (start + duration).coerceAtMost(CLOSING_MINUTES)
            adjusted = true
        }
        if (end !in END_SLOTS || end <= start) {
            end = (start + SLOT_STEP_MINUTES).coerceAtMost(CLOSING_MINUTES)
            adjusted = true
        }
        if (start !in starts || end !in END_SLOTS || end <= start) return null
        return TimeAdjustment(start, end, adjusted)
    }

    fun formatMinutes(minutes: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)

    /** Left-closed/right-open overlap model for R01–R03; boundary-touching ranges do not overlap. */
    fun intervalsOverlap(
        firstStart: Int,
        firstEnd: Int,
        secondStart: Int,
        secondEnd: Int,
    ): Boolean = firstStart < secondEnd && secondStart < firstEnd

    fun isTargetStartReached(config: MonitorConfig, now: LocalDateTime): Boolean {
        val targetStart = config.date.atTime(config.startMinutes / 60, config.startMinutes % 60)
        return !now.isBefore(targetStart)
    }

    fun targetStartEpochMillis(
        config: MonitorConfig,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long = config.date
        .atTime(config.startMinutes / 60, config.startMinutes % 60)
        .atZone(zoneId)
        .toInstant()
        .toEpochMilli()
}

internal object MonitorSchedule {
    const val MAX_BACKOFF_SECONDS = 600
    const val RATE_LIMIT_PAUSE_THRESHOLD = 5

    fun delaySeconds(configuredIntervalSeconds: Int, consecutiveFailures: Int): Int {
        var delay = configuredIntervalSeconds.coerceIn(
            MonitorRules.MIN_INTERVAL_SECONDS,
            MonitorRules.MAX_INTERVAL_SECONDS,
        )
        repeat(consecutiveFailures.coerceAtLeast(0)) {
            delay = (delay * 2).coerceAtMost(MAX_BACKOFF_SECONDS)
        }
        return delay
    }

    fun shouldNotifyAvailability(previous: MonitorResult?, next: MonitorResult): Boolean =
        next == MonitorResult.AVAILABLE && previous != MonitorResult.AVAILABLE

    fun shouldPauseForRateLimit(consecutiveRateLimits: Int): Boolean =
        consecutiveRateLimits >= RATE_LIMIT_PAUSE_THRESHOLD
}
