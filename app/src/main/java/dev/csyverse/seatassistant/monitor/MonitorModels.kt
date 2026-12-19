package dev.csyverse.seatassistant.monitor

import java.time.LocalDate

internal enum class MonitorMode {
    NOTIFY_ONLY,
    AUTO_BOOK,
}

internal enum class MonitorDataSource {
    LEGACY_MOCK,
    REAL,
}

internal enum class MonitorTaskState {
    RUNNING,
    PAUSED,
    STOPPED,
}

internal enum class MonitorPauseReason {
    USER,
    APP_RESTARTED,
    AUTH_EXPIRED,
    RATE_LIMITED,
    BOOKING_FAILED,
    BOOKING_RESULT_UNKNOWN,
}

internal enum class MonitorStopReason {
    TARGET_STARTED_OR_EXPIRED,
    BOOKING_SUCCEEDED,
}

internal enum class MonitorResult {
    AVAILABLE,
    UNAVAILABLE,
    UNKNOWN,
}

internal enum class MonitorError {
    NETWORK,
    TIMEOUT,
    TLS_ERROR,
    AUTH_REQUIRED,
    RATE_LIMITED,
    SERVER_ERROR,
    HTTP_ERROR,
    INVALID_RESPONSE,
    SEAT_NOT_FOUND,
    UNKNOWN,
}

internal sealed interface ProviderResult<out T> {
    data class Success<T>(val value: T) : ProviderResult<T>
    data class Failure(val error: MonitorError) : ProviderResult<Nothing>
}

internal data class VenueOption(
    val id: Int,
    val name: String,
)

internal data class RegionOption(
    val id: Int,
    val venueId: Int,
    val name: String,
)

internal data class SeatOption(
    val id: Int,
    val regionId: Int,
    val seatNumber: String,
    val type: Int = 1,
)

internal data class MonitorConfig(
    val venueId: Int,
    val venueName: String,
    val regionId: Int,
    val regionName: String,
    val seatId: Int,
    val seatNumber: String,
    val date: LocalDate,
    val startMinutes: Int,
    val endMinutes: Int,
    val intervalSeconds: Int,
)

internal data class MonitorTask(
    val id: String,
    val config: MonitorConfig,
    val mode: MonitorMode = MonitorMode.NOTIFY_ONLY,
    val dataSource: MonitorDataSource = MonitorDataSource.REAL,
    val state: MonitorTaskState,
    val pauseReason: MonitorPauseReason? = null,
    val stopReason: MonitorStopReason? = null,
    val lastCheckedAtEpochMs: Long? = null,
    val lastResult: MonitorResult? = null,
    val lastError: MonitorError? = null,
    val lastBookingAtEpochMs: Long? = null,
    val lastBookingMessage: String? = null,
)
