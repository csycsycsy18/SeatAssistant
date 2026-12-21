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
                        val updated = latest.copy(
                            lastCheckedAtEpochMs = attemptAt,
                            lastResult = result.value,
                            lastError = null,
                        )
                        updateTask(updated)
                        if (
                            wasRunning &&
                            MonitorSchedule.shouldNotifyAvailability(previous, result.value)
                        ) {
                            when (updated.mode) {
                                MonitorMode.NOTIFY_ONLY ->
                                    MonitorNotifications.notifyAvailability(appContext, updated.config)

                                MonitorMode.AUTO_BOOK -> attemptAutoBooking(updated.id)
                            }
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

    private suspend fun attemptAutoBooking(expectedTaskId: String) {
        val current = task?.takeIf { it.id == expectedTaskId && it.state == MonitorTaskState.RUNNING }
            ?: return
        val token = MonitorAuthSession.currentToken()
        if (token.isNullOrBlank()) {
            val latest = task?.takeIf { it.id == expectedTaskId && it.state == MonitorTaskState.RUNNING }
                ?: return
            updateTask(
                latest.copy(
                    state = MonitorTaskState.PAUSED,
                    pauseReason = MonitorPauseReason.AUTH_EXPIRED,
                    lastBookingAtEpochMs = timestamp(),
                    lastBookingMessage = "未获取到登录会话，请先在原站手动登录",
                ),
            )
            MonitorNotifications.notifyAuthExpired(appContext)
            return
        }

        val outcome = try {
            repository.submitReservation(current.config, token)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            BookingOutcome.Failed(MonitorError.UNKNOWN)
        }
        val bookingAt = timestamp()
        val latest = task?.takeIf { it.id == expectedTaskId } ?: return
        when (outcome) {
            is BookingOutcome.Confirmed -> {
                val message = outcome.message?.takeIf { it.isNotBlank() } ?: "预约成功"
                updateTask(
                    latest.copy(
                        state = MonitorTaskState.STOPPED,
                        pauseReason = null,
                        stopReason = MonitorStopReason.BOOKING_SUCCEEDED,
                        lastResult = MonitorResult.AVAILABLE,
                        lastError = null,
                        lastBookingAtEpochMs = bookingAt,
                        lastBookingMessage = message,
                    ),
                )
                MonitorNotifications.notifyBookingSucceeded(appContext, latest.config, message)
            }

            is BookingOutcome.Rejected -> {
                val message = outcome.message?.takeIf { it.isNotBlank() } ?: "服务器未接受本次预约"
                if (latest.state == MonitorTaskState.RUNNING) {
                    updateTask(
                        latest.copy(
                            state = MonitorTaskState.PAUSED,
                            pauseReason = MonitorPauseReason.BOOKING_FAILED,
                            stopReason = null,
                            lastResult = null,
                            lastError = null,
                            lastBookingAtEpochMs = bookingAt,
                            lastBookingMessage = message,
                        ),
                    )
                } else {
                    updateTask(
                        latest.copy(
                            lastBookingAtEpochMs = bookingAt,
                            lastBookingMessage = message,
                        ),
                    )
                }
                MonitorNotifications.notifyBookingFailed(appContext, latest.config, message)
            }

            is BookingOutcome.Failed -> when (outcome.error) {
                MonitorError.AUTH_REQUIRED -> {
                    val message = outcome.message?.takeIf { it.isNotBlank() } ?: "登录已失效，请重新登录"
                    MonitorAuthSession.clear()
                    if (latest.state == MonitorTaskState.RUNNING) {
                        updateTask(
                            latest.copy(
                                state = MonitorTaskState.PAUSED,
                                pauseReason = MonitorPauseReason.AUTH_EXPIRED,
                                stopReason = null,
                                lastError = MonitorError.AUTH_REQUIRED,
                                lastBookingAtEpochMs = bookingAt,
                                lastBookingMessage = message,
                            ),
                        )
                    }
                    MonitorNotifications.notifyAuthExpired(appContext)
                }

                MonitorError.RATE_LIMITED -> {
                    val message = outcome.message?.takeIf { it.isNotBlank() } ?: "请求过于频繁"
                    if (latest.state == MonitorTaskState.RUNNING) {
                        updateTask(
                            latest.copy(
                                state = MonitorTaskState.PAUSED,
                                pauseReason = MonitorPauseReason.RATE_LIMITED,
                                stopReason = null,
                                lastError = MonitorError.RATE_LIMITED,
                                lastBookingAtEpochMs = bookingAt,
                                lastBookingMessage = message,
                            ),
                        )
                    }
                    MonitorNotifications.notifyRateLimited(appContext)
                }

                else -> {
                    val message = outcome.message?.takeIf { it.isNotBlank() }
                        ?: bookingFailureReason(outcome.error)
                    if (latest.state == MonitorTaskState.RUNNING) {
                        updateTask(
                            latest.copy(
                                state = MonitorTaskState.PAUSED,
                                pauseReason = MonitorPauseReason.BOOKING_RESULT_UNKNOWN,
                                stopReason = null,
                                lastResult = null,
                                lastError = outcome.error,
                                lastBookingAtEpochMs = bookingAt,
                                lastBookingMessage = message,
                            ),
                        )
                    }
                    MonitorNotifications.notifyBookingResultUnknown(appContext, latest.config, message)
                }
            }
        }
    }

    private fun bookingFailureReason(error: MonitorError): String = when (error) {
        MonitorError.TIMEOUT -> "提交预约超时，服务器是否已处理未知"
        MonitorError.NETWORK -> "提交预约时网络连接中断，服务器是否已处理未知"
        MonitorError.TLS_ERROR -> "提交预约时安全连接失败"
        MonitorError.SERVER_ERROR -> "预约服务器返回错误，结果未知"
        MonitorError.INVALID_RESPONSE -> "预约响应格式异常，结果未知"
        MonitorError.HTTP_ERROR -> "预约接口返回非预期 HTTP 状态（如重定向），结果未知"
        else -> "提交预约过程中发生异常，结果未知"
    }

    suspend fun saveAndStart(
        config: MonitorConfig,
        mode: MonitorMode = MonitorMode.NOTIFY_ONLY,
    ): MonitorValidationError? {
        if (isChecking) return null
        val error = MonitorRules.validateConfig(config, clock())
        if (error != null) return error

        val next = MonitorTask(
            id = task?.id ?: UUID.randomUUID().toString(),
            config = config,
            mode = mode,
            dataSource = MonitorDataSource.REAL,
            state = MonitorTaskState.RUNNING,
            pauseReason = null,
            stopReason = null,
            lastCheckedAtEpochMs = null,
            lastResult = null,
            lastError = null,
            lastBookingAtEpochMs = null,
            lastBookingMessage = null,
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
