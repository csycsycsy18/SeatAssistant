package dev.csyverse.seatassistant.monitor

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import java.time.LocalDateTime
import java.util.UUID

/**
 * Batch C controller: one persisted task whose start/resume/refresh actions perform one real,
 * read-only availability query. Periodic background polling remains Batch D's responsibility.
 */
internal class MonitorController(
    context: Context,
    internal val repository: SeatDataRepository = HttpSeatRepository(),
    private val clock: () -> LocalDateTime = { LocalDateTime.now() },
    private val timestamp: () -> Long = { System.currentTimeMillis() },
) {
    private val appContext = context.applicationContext
    private val store = MonitorTaskStore(context)
    private val storedTask = store.load()

    var task by mutableStateOf(storedTask?.let(::normalizeAfterLaunch))
        private set

    var isChecking by mutableStateOf(false)
        private set

    init {
        MonitorNotifications.ensureChannels(appContext)
        val normalized = task
        if (normalized != null && normalized != storedTask) {
            store.save(normalized)
        }
    }

    private fun normalizeAfterLaunch(task: MonitorTask): MonitorTask {
        return if (task.state == MonitorTaskState.RUNNING) {
            task.copy(
                state = MonitorTaskState.PAUSED,
                pauseReason = MonitorPauseReason.APP_RESTARTED,
            )
        } else {
            task
        }
    }

    private fun updateTask(next: MonitorTask) {
        task = next
        store.save(next)
    }

    private fun expireTask(expectedTaskId: String? = null): Boolean {
        val current = task ?: return false
        if (current.state != MonitorTaskState.RUNNING) return false
        if (expectedTaskId != null && current.id != expectedTaskId) return false
        if (!MonitorRules.isTargetStartReached(current.config, clock())) return false
        updateTask(
            current.copy(
                state = MonitorTaskState.STOPPED,
                pauseReason = null,
                stopReason = MonitorStopReason.TARGET_STARTED_OR_EXPIRED,
            ),
        )
        MonitorNotifications.notifyTargetExpired(appContext, current.config)
        return true
    }

    fun expireIfTargetStarted(): Boolean = expireTask()

    private suspend fun runCheck(expectedTaskId: String) {
        if (isChecking) return
        val snapshot = task?.takeIf { it.id == expectedTaskId } ?: return
        if (MonitorRules.isTargetStartReached(snapshot.config, clock())) {
            expireTask(expectedTaskId)
            return
        }
        isChecking = true
        val attemptAt = timestamp()
        try {
            val result = try {
                repository.checkSeat(snapshot.config)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ProviderResult.Failure(MonitorError.UNKNOWN)
            }
            val latest = task
            if (latest != null && latest.id == expectedTaskId) {
                if (
                    latest.state == MonitorTaskState.RUNNING &&
                    MonitorRules.isTargetStartReached(latest.config, clock())
                ) {
                    expireTask(expectedTaskId)
                    return
                }
                val wasRunning = latest.state == MonitorTaskState.RUNNING
                when (result) {
                    is ProviderResult.Success -> {
                        val previous = latest.lastResult
                        updateTask(
                            latest.copy(
                                lastCheckedAtEpochMs = attemptAt,
                                lastResult = result.value,
                                lastError = null,
                            ),
                        )
                        if (
                            wasRunning &&
                            MonitorSchedule.shouldNotifyAvailability(previous, result.value)
                        ) {
                            MonitorNotifications.notifyAvailability(appContext, latest.config)
                        }
                    }

                    is ProviderResult.Failure -> {
                        if (result.error == MonitorError.AUTH_REQUIRED && wasRunning) {
                            updateTask(
                                latest.copy(
                                    state = MonitorTaskState.PAUSED,
                                    pauseReason = MonitorPauseReason.AUTH_EXPIRED,
                                    lastCheckedAtEpochMs = attemptAt,
                                    lastError = MonitorError.AUTH_REQUIRED,
                                ),
                            )
                            MonitorNotifications.notifyAuthExpired(appContext)
                        } else {
                            updateTask(
                                latest.copy(
                                    lastCheckedAtEpochMs = attemptAt,
                                    lastError = result.error,
                                ),
                            )
                        }
                    }
                }
            }
        } finally {
            isChecking = false
        }
    }

    suspend fun saveAndStart(config: MonitorConfig): MonitorValidationError? {
        if (isChecking) return null
        val error = MonitorRules.validateConfig(config, clock())
        if (error != null) return error

        val next = MonitorTask(
            id = task?.id ?: UUID.randomUUID().toString(),
            config = config,
            mode = MonitorMode.NOTIFY_ONLY,
            dataSource = MonitorDataSource.REAL,
            state = MonitorTaskState.RUNNING,
            pauseReason = null,
            stopReason = null,
            lastCheckedAtEpochMs = null,
            lastResult = null,
            lastError = null,
        )
        updateTask(next)
        runCheck(next.id)
        return null
    }

    fun pause() {
        if (isChecking) return
        val current = task ?: return
        if (current.state == MonitorTaskState.RUNNING) {
            updateTask(
                current.copy(
                    state = MonitorTaskState.PAUSED,
                    pauseReason = MonitorPauseReason.USER,
                ),
            )
        }
    }

    fun pauseForRateLimit() {
        val current = task ?: return
        if (current.state == MonitorTaskState.RUNNING) {
            updateTask(
                current.copy(
                    state = MonitorTaskState.PAUSED,
                    pauseReason = MonitorPauseReason.RATE_LIMITED,
                    stopReason = null,
                ),
            )
            MonitorNotifications.notifyRateLimited(appContext)
        }
    }

    suspend fun resume(): MonitorValidationError? {
        if (isChecking) return null
        val current = task ?: return null
        if (current.state == MonitorTaskState.RUNNING) return null
        if (current.dataSource != MonitorDataSource.REAL) {
            return MonitorValidationError.LEGACY_MOCK_TASK
        }

        val error = MonitorRules.validateConfig(current.config, clock())
        if (error != null) return error

        updateTask(
            current.copy(
                state = MonitorTaskState.RUNNING,
                pauseReason = null,
                stopReason = null,
                lastCheckedAtEpochMs = null,
                lastError = null,
            ),
        )
        runCheck(current.id)
        return null
    }

    fun stop() {
        val current = task ?: return
        if (current.state != MonitorTaskState.STOPPED) {
            updateTask(
                current.copy(
                    state = MonitorTaskState.STOPPED,
                    pauseReason = null,
                    stopReason = null,
                ),
            )
        }
    }

    suspend fun refresh() {
        val current = task ?: return
        if (current.state != MonitorTaskState.RUNNING || isChecking) return
        runCheck(current.id)
    }

    fun delete() {
        task = null
        store.clear()
    }

    companion object {
        @Volatile
        private var instance: MonitorController? = null

        fun getInstance(context: Context): MonitorController {
            return instance ?: synchronized(this) {
                instance ?: MonitorController(context.applicationContext).also { instance = it }
            }
        }
    }
}
