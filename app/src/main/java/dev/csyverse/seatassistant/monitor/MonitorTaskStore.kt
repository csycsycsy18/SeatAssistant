package dev.csyverse.seatassistant.monitor

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.time.LocalDate

/** Persists the single local task. It never stores credentials, cookies, or request logs. */
internal class MonitorTaskStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): MonitorTask? = prefs.getString(KEY_TASK, null)?.let(::decode)

    fun save(task: MonitorTask) {
        prefs.edit { putString(KEY_TASK, encode(task)) }
    }

    fun clear() {
        prefs.edit { remove(KEY_TASK) }
    }

    private fun encode(task: MonitorTask): String = JSONObject().apply {
        put("version", 1)
        put("id", task.id)
        put("mode", task.mode.name)
        put("dataSource", task.dataSource.name)
        put("state", task.state.name)
        put("pauseReason", task.pauseReason?.name ?: JSONObject.NULL)
        put("stopReason", task.stopReason?.name ?: JSONObject.NULL)
        put("lastCheckedAtEpochMs", task.lastCheckedAtEpochMs ?: JSONObject.NULL)
        put("lastResult", task.lastResult?.name ?: JSONObject.NULL)
        put("lastError", task.lastError?.name ?: JSONObject.NULL)
        put("lastBookingAtEpochMs", task.lastBookingAtEpochMs ?: JSONObject.NULL)
        put("lastBookingMessage", task.lastBookingMessage ?: JSONObject.NULL)
        put("config", JSONObject().apply {
            put("venueId", task.config.venueId)
            put("venueName", task.config.venueName)
            put("regionId", task.config.regionId)
            put("regionName", task.config.regionName)
            put("seatId", task.config.seatId)
            put("seatNumber", task.config.seatNumber)
            put("date", task.config.date.toString())
            put("startMinutes", task.config.startMinutes)
            put("endMinutes", task.config.endMinutes)
            put("intervalSeconds", task.config.intervalSeconds)
        })
    }.toString()

    private fun decode(raw: String): MonitorTask? = runCatching {
        val root = JSONObject(raw)
        val configJson = root.getJSONObject("config")
        val config = MonitorConfig(
            venueId = configJson.getInt("venueId"),
            venueName = configJson.getString("venueName"),
            regionId = configJson.getInt("regionId"),
            regionName = configJson.getString("regionName"),
            seatId = configJson.getInt("seatId"),
            seatNumber = configJson.getString("seatNumber"),
            date = LocalDate.parse(configJson.getString("date")),
            startMinutes = configJson.getInt("startMinutes"),
            endMinutes = configJson.getInt("endMinutes"),
            intervalSeconds = configJson.getInt("intervalSeconds"),
        )
        MonitorTask(
            id = root.getString("id"),
            config = config,
            mode = MonitorMode.valueOf(root.getString("mode")),
            // Tasks written by Batch B have no dataSource and were local simulations.
            dataSource = if (root.has("dataSource")) {
                MonitorDataSource.valueOf(root.getString("dataSource"))
            } else {
                MonitorDataSource.LEGACY_MOCK
            },
            state = MonitorTaskState.valueOf(root.getString("state")),
            pauseReason = if (root.isNull("pauseReason")) {
                null
            } else {
                MonitorPauseReason.valueOf(root.getString("pauseReason"))
            },
            stopReason = if (!root.has("stopReason") || root.isNull("stopReason")) {
                null
            } else {
                MonitorStopReason.valueOf(root.getString("stopReason"))
            },
            lastCheckedAtEpochMs = if (root.isNull("lastCheckedAtEpochMs")) {
                null
            } else {
                root.getLong("lastCheckedAtEpochMs")
            },
            lastResult = if (root.isNull("lastResult")) {
                null
            } else {
                MonitorResult.valueOf(root.getString("lastResult"))
            },
            lastError = if (!root.has("lastError") || root.isNull("lastError")) {
                null
            } else {
                MonitorError.valueOf(root.getString("lastError"))
            },
            lastBookingAtEpochMs = if (!root.has("lastBookingAtEpochMs") || root.isNull("lastBookingAtEpochMs")) {
                null
            } else {
                root.getLong("lastBookingAtEpochMs")
            },
            lastBookingMessage = if (!root.has("lastBookingMessage") || root.isNull("lastBookingMessage")) {
                null
            } else {
                root.getString("lastBookingMessage")
            },
        )
    }.getOrNull()

    private companion object {
        const val PREFS_NAME = "seat_monitor_local"
        const val KEY_TASK = "single_task_json"
    }
}
