package dev.csyverse.seatassistant.monitor

import java.time.LocalDate

internal enum class MonitorMode {
    NOTIFY_ONLY,
}

internal enum class MonitorTaskState {
    RUNNING,
    PAUSED,
    STOPPED,
}

internal enum class MonitorPauseReason {
    USER,
    APP_RESTARTED,
}

internal enum class MonitorResult {
    AVAILABLE,
    UNAVAILABLE,
    UNKNOWN,
}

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
    val state: MonitorTaskState,
    val pauseReason: MonitorPauseReason? = null,
    val lastCheckedAtEpochMs: Long? = null,
    val lastResult: MonitorResult? = null,
)
