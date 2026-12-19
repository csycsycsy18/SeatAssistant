package dev.csyverse.seatassistant.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.csyverse.seatassistant.MainActivity
import dev.csyverse.seatassistant.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal object MonitorNotifications {
    const val SERVICE_CHANNEL_ID = "seat_monitor_service"
    const val ALERT_CHANNEL_ID = "seat_monitor_alerts"
    const val SERVICE_NOTIFICATION_ID = 2000
    const val AVAILABILITY_NOTIFICATION_ID = 2001
    const val AUTH_NOTIFICATION_ID = 2002
    const val TARGET_EXPIRED_NOTIFICATION_ID = 2003
    const val RATE_LIMIT_NOTIFICATION_ID = 2004
    const val BOOKING_SUCCESS_NOTIFICATION_ID = 2005
    const val BOOKING_FAILED_NOTIFICATION_ID = 2006
    const val BOOKING_UNKNOWN_NOTIFICATION_ID = 2007

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val serviceChannel = NotificationChannel(
            SERVICE_CHANNEL_ID,
            "后台监控状态",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "显示正在进行的座位监控和停止操作"
            setShowBadge(false)
        }
        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "可预约提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "目标座位从不可预约变为可预约，或登录状态失效时提醒"
            enableVibration(true)
        }
        manager.createNotificationChannel(serviceChannel)
        manager.createNotificationChannel(alertChannel)
    }

    fun notifyAvailability(context: Context, config: MonitorConfig) {
        if (!MonitorPermissions.hasNotificationPermission(context)) return
        ensureChannels(context)
        val target = "${config.venueName} · ${config.regionName} · ${config.seatNumber}"
        val timing = "${shortDate(config.date)} ${timeRange(config.startMinutes, config.endMinutes)}"
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("发现可预约座位")
            .setContentText("$target $timing")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "$target\n目标时段：$timing\n当前可预约，请尽快打开应用核对并手动预约。",
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent(context))
            .build()
        notifySafely(context, AVAILABILITY_NOTIFICATION_ID, notification)
    }

    fun notifyAuthExpired(context: Context) {
        if (!MonitorPermissions.hasNotificationPermission(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("座位监控已暂停：登录失效")
            .setContentText("请打开应用，手动完成统一身份认证后点击“继续监控”。")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent(context))
            .build()
        notifySafely(context, AUTH_NOTIFICATION_ID, notification)
    }

    fun notifyTargetExpired(context: Context, config: MonitorConfig) {
        if (!MonitorPermissions.hasNotificationPermission(context)) return
        ensureChannels(context)
        val target = "${config.venueName} · ${config.regionName} · ${config.seatNumber}"
        val timing = "${shortDate(config.date)} ${timeRange(config.startMinutes, config.endMinutes)}"
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("目标时段已开始/已过期，请重新配置")
            .setContentText("$target $timing")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "目标时段已开始/已过期，请重新配置。\n$target\n目标时段：$timing\n监控任务已自动停止。",
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent(context))
            .build()
        notifySafely(context, TARGET_EXPIRED_NOTIFICATION_ID, notification)
    }

    fun notifyRateLimited(context: Context) {
        if (!MonitorPermissions.hasNotificationPermission(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("座位监控已暂停：请求过于频繁")
            .setContentText("服务器返回限流，已暂停自动查询；请稍后手动继续或增大查询间隔。")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "服务器连续返回限流，已暂停自动查询以避免继续冲击服务。请稍后手动继续监控，或增大查询间隔。",
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent(context))
            .build()
        notifySafely(context, RATE_LIMIT_NOTIFICATION_ID, notification)
    }

    fun notifyBookingSucceeded(context: Context, config: MonitorConfig, message: String?) {
        if (!MonitorPermissions.hasNotificationPermission(context)) return
        ensureChannels(context)
        val target = "${config.venueName} · ${config.regionName} · ${config.seatNumber}"
        val timing = "${shortDate(config.date)} ${timeRange(config.startMinutes, config.endMinutes)}"
        val detail = message?.takeIf { it.isNotBlank() } ?: "预约成功"
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("自动预约成功")
            .setContentText("$target $timing")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "服务器已确认预约成功：$detail\n$target\n目标时段：$timing\n请按时到馆签到。",
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent(context))
            .build()
        notifySafely(context, BOOKING_SUCCESS_NOTIFICATION_ID, notification)
    }

    fun notifyBookingFailed(context: Context, config: MonitorConfig, message: String?) {
        if (!MonitorPermissions.hasNotificationPermission(context)) return
        ensureChannels(context)
        val target = "${config.venueName} · ${config.regionName} · ${config.seatNumber}"
        val timing = "${shortDate(config.date)} ${timeRange(config.startMinutes, config.endMinutes)}"
        val detail = message?.takeIf { it.isNotBlank() } ?: "服务器未接受本次预约"
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("自动预约未成功，监控已暂停")
            .setContentText(detail)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "自动预约失败：$detail\n$target\n目标时段：$timing\n任务已暂停，请核对原因后手动继续。",
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent(context))
            .build()
        notifySafely(context, BOOKING_FAILED_NOTIFICATION_ID, notification)
    }

    fun notifyBookingResultUnknown(context: Context, config: MonitorConfig, reason: String?) {
        if (!MonitorPermissions.hasNotificationPermission(context)) return
        ensureChannels(context)
        val target = "${config.venueName} · ${config.regionName} · ${config.seatNumber}"
        val timing = "${shortDate(config.date)} ${timeRange(config.startMinutes, config.endMinutes)}"
        val detail = reason?.takeIf { it.isNotBlank() } ?: "提交过程中发生网络或服务器异常"
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("自动预约结果未知，请核对记录")
            .setContentText(detail)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "提交过程中出现异常：$detail\n$target\n目标时段：$timing\n请打开原站“记录”确认是否预约成功；为避免重复预约，任务已暂停，请勿直接反复重试。",
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent(context))
            .build()
        notifySafely(context, BOOKING_UNKNOWN_NOTIFICATION_ID, notification)
    }

    fun buildOngoingNotification(context: Context, task: MonitorTask): Notification {
        ensureChannels(context)
        val target = "${task.config.venueName} · ${task.config.regionName} · ${task.config.seatNumber}"
        val timing = "${shortDate(task.config.date)} ${timeRange(task.config.startMinutes, task.config.endMinutes)}"
        val latest = when {
            task.lastError != null && task.lastCheckedAtEpochMs != null ->
                "${clock(task.lastCheckedAtEpochMs)} 查询失败：${shortError(task.lastError)}"

            task.lastResult != null && task.lastCheckedAtEpochMs != null ->
                "${clock(task.lastCheckedAtEpochMs)} 查询：${shortResult(task.lastResult)}"

            else -> "即将开始后台查询"
        }
        val text = "$target · $timing · 每 ${task.config.intervalSeconds} 秒\n$latest"
        val stopIntent = Intent(context, MonitorService::class.java).setAction(MonitorService.ACTION_STOP)
        val stopPendingIntent = PendingIntent.getService(
            context,
            2101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("座位监控运行中")
            .setContentText(latest)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent(context))
            .addAction(R.drawable.ic_stat_monitor, "停止监控", stopPendingIntent)
            .build()
    }

    fun buildStoppedNotification(context: Context): Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("座位监控未运行")
            .setContentText("没有可运行的真实监控任务")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun notifySafely(context: Context, id: Int, notification: Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission can be revoked between the check and notify().
        }
    }

    private fun contentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            2100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun shortDate(date: java.time.LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

    private fun timeRange(start: Int, end: Int): String =
        "${MonitorRules.formatMinutes(start)}–${MonitorRules.formatMinutes(end)}"

    private fun clock(epochMillis: Long): String =
        DateTimeFormatter.ofPattern("HH:mm:ss", Locale.CHINA)
            .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

    private fun shortResult(result: MonitorResult): String = when (result) {
        MonitorResult.AVAILABLE -> "可预约"
        MonitorResult.UNAVAILABLE -> "不可预约"
        MonitorResult.UNKNOWN -> "状态未知"
    }

    private fun shortError(error: MonitorError): String = when (error) {
        MonitorError.NETWORK -> "网络不可用"
        MonitorError.TIMEOUT -> "超时"
        MonitorError.TLS_ERROR -> "安全连接失败"
        MonitorError.AUTH_REQUIRED -> "登录失效"
        MonitorError.RATE_LIMITED -> "请求过于频繁"
        MonitorError.SERVER_ERROR -> "服务器错误"
        MonitorError.HTTP_ERROR -> "接口异常"
        MonitorError.INVALID_RESPONSE -> "响应异常"
        MonitorError.SEAT_NOT_FOUND -> "目标座位不存在"
        MonitorError.UNKNOWN -> "未知错误"
    }
}
