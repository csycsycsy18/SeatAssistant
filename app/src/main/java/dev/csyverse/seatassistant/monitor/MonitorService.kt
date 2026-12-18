package dev.csyverse.seatassistant.monitor

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * User-started foreground service for one real read-only monitoring task.
 * It runs only while the persisted task is RUNNING; foreground-stop action pauses it explicitly.
 */
internal class MonitorService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pollJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastOngoingUpdateElapsedMs = 0L

    override fun onCreate() {
        super.onCreate()
        MonitorNotifications.ensureChannels(this)
        val powerManager = getSystemService(PowerManager::class.java)
        wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "SeatAssistant:monitor",
        )?.apply { setReferenceCounted(false) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            pollJob?.cancel()
            MonitorController.getInstance(applicationContext).stop()
            stopMonitoringForeground()
            stopSelf()
            return START_NOT_STICKY
        }

        val controller = MonitorController.getInstance(applicationContext)
        val task = controller.task
        if (task == null || task.state != MonitorTaskState.RUNNING || task.dataSource != MonitorDataSource.REAL) {
            // A service launched via startForegroundService must still enter foreground before stopping.
            startForegroundCompat(MonitorNotifications.buildStoppedNotification(this))
            stopMonitoringForeground()
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundCompat(MonitorNotifications.buildOngoingNotification(this, task))
        updateOngoing(task, force = true)
        if (pollJob?.isActive != true) {
            pollJob = serviceScope.launch { pollLoop(controller) }
        }
        return START_NOT_STICKY
    }

    private suspend fun pollLoop(controller: MonitorController) {
        try {
            var failures = if (controller.task?.lastError != null) 1 else 0
            var consecutiveRateLimits =
                if (controller.task?.lastError == MonitorError.RATE_LIMITED) 1 else 0
            var nextDelay = MonitorSchedule.delaySeconds(
                controller.task?.config?.intervalSeconds ?: MonitorRules.DEFAULT_INTERVAL_SECONDS,
                failures,
            )
            while (serviceScope.isActive) {
                val before = controller.task ?: break
                if (before.state != MonitorTaskState.RUNNING) break
                if (controller.expireIfTargetStarted()) break
                val untilStartMillis = (
                    MonitorRules.targetStartEpochMillis(before.config) - System.currentTimeMillis()
                    ).coerceAtLeast(0L)
                val waitMillis = minOf(nextDelay * 1000L, untilStartMillis)
                if (waitMillis > 0L) {
                    wakeLock?.acquire(waitMillis + WAKE_LOCK_MARGIN_MS)
                    delay(waitMillis)
                }
                val current = controller.task ?: break
                if (current.state != MonitorTaskState.RUNNING) break
                controller.refresh()
                val after = controller.task ?: break
                if (after.state != MonitorTaskState.RUNNING) break
                if (after.lastError == MonitorError.RATE_LIMITED) {
                    consecutiveRateLimits += 1
                    if (MonitorSchedule.shouldPauseForRateLimit(consecutiveRateLimits)) {
                        controller.pauseForRateLimit()
                        break
                    }
                } else {
                    consecutiveRateLimits = 0
                }
                updateOngoing(after)
                failures = if (after.lastError != null) failures + 1 else 0
                nextDelay = MonitorSchedule.delaySeconds(after.config.intervalSeconds, failures)
            }
        } finally {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        val finalTask = controller.task
        if (finalTask == null || finalTask.state != MonitorTaskState.RUNNING) {
            stopMonitoringForeground()
            stopSelf()
        }
    }

    private fun startForegroundCompat(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                MonitorNotifications.SERVICE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(MonitorNotifications.SERVICE_NOTIFICATION_ID, notification)
        }
    }

    private fun updateOngoing(task: MonitorTask, force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (
            !force &&
            lastOngoingUpdateElapsedMs != 0L &&
            now - lastOngoingUpdateElapsedMs < ONGOING_UPDATE_MIN_INTERVAL_MS
        ) {
            return
        }
        lastOngoingUpdateElapsedMs = now
        try {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            manager.notify(
                MonitorNotifications.SERVICE_NOTIFICATION_ID,
                MonitorNotifications.buildOngoingNotification(this, task),
            )
        } catch (_: SecurityException) {
            // Notification permission changes are handled by the UI; never crash the service here.
        }
    }

    private fun stopMonitoringForeground() {
        if (wakeLock?.isHeld == true) wakeLock?.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        val manager = getSystemService(NotificationManager::class.java)
        manager?.cancel(MonitorNotifications.SERVICE_NOTIFICATION_ID)
    }

    override fun onDestroy() {
        pollJob?.cancel()
        serviceScope.cancel()
        if (wakeLock?.isHeld == true) wakeLock?.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "dev.csyverse.seatassistant.monitor.action.START"
        const val ACTION_STOP = "dev.csyverse.seatassistant.monitor.action.STOP"
        private const val WAKE_LOCK_MARGIN_MS = 60_000L
        private const val ONGOING_UPDATE_MIN_INTERVAL_MS = 5_000L

        fun start(context: Context): Boolean = runCatching {
            ContextCompat.startForegroundService(
                context.applicationContext,
                Intent(context.applicationContext, MonitorService::class.java).setAction(ACTION_START),
            )
        }.isSuccess

        fun stop(context: Context) {
            context.applicationContext.stopService(
                Intent(context.applicationContext, MonitorService::class.java),
            )
        }
    }
}
