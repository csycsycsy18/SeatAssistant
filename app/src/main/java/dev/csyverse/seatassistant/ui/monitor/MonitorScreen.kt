package dev.csyverse.seatassistant.ui.monitor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.csyverse.seatassistant.monitor.MockMonitorData
import dev.csyverse.seatassistant.monitor.MonitorConfig
import dev.csyverse.seatassistant.monitor.MonitorController
import dev.csyverse.seatassistant.monitor.MonitorMode
import dev.csyverse.seatassistant.monitor.MonitorPauseReason
import dev.csyverse.seatassistant.monitor.MonitorResult
import dev.csyverse.seatassistant.monitor.MonitorRules
import dev.csyverse.seatassistant.monitor.MonitorTask
import dev.csyverse.seatassistant.monitor.MonitorTaskState
import dev.csyverse.seatassistant.monitor.MonitorValidationError
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun MonitorScreen(
    controller: MonitorController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    val task = controller.task
    val initialConfig = remember { controller.task?.config }

    val nowState = remember { mutableStateOf(LocalDateTime.now()) }
    val now = nowState.value
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            nowState.value = LocalDateTime.now()
        }
    }

    val today = now.toLocalDate()
    var venueId by rememberSaveable {
        mutableIntStateOf(initialConfig?.venueId ?: MockMonitorData.venues.first().id)
    }
    var regionId by rememberSaveable {
        mutableIntStateOf(
            initialConfig?.regionId
                ?: MockMonitorData.regionsForVenue(
                    initialConfig?.venueId ?: MockMonitorData.venues.first().id,
                ).first().id,
        )
    }
    var seatId by rememberSaveable { mutableIntStateOf(initialConfig?.seatId ?: -1) }
    var dateEpochDay by rememberSaveable {
        mutableLongStateOf(
            (initialConfig?.date ?: today.plusDays(1)).toEpochDay(),
        )
    }
    var startMinutes by rememberSaveable {
        mutableIntStateOf(initialConfig?.startMinutes ?: MonitorRules.DEFAULT_START_MINUTES)
    }
    var endMinutes by rememberSaveable {
        mutableIntStateOf(initialConfig?.endMinutes ?: MonitorRules.DEFAULT_END_MINUTES)
    }
    var intervalSeconds by rememberSaveable {
        mutableIntStateOf(initialConfig?.intervalSeconds ?: MonitorRules.DEFAULT_INTERVAL_SECONDS)
    }
    var customMode by rememberSaveable {
        mutableStateOf(initialConfig?.intervalSeconds?.let { it != 30 && it != 60 } ?: false)
    }
    var customIntervalText by rememberSaveable {
        mutableStateOf(
            initialConfig?.intervalSeconds
                ?.takeIf { it != 30 && it != 60 }
                ?.toString()
                .orEmpty(),
        )
    }
    var notice by remember { mutableStateOf<String?>(null) }

    val locked = task?.state == MonitorTaskState.RUNNING
    val selectedDate = LocalDate.ofEpochDay(dateEpochDay)

    fun selectDate(target: LocalDate) {
        val freshNow = LocalDateTime.now()
        nowState.value = freshNow
        val freshToday = freshNow.toLocalDate()
        if (target.isBefore(freshToday) || target.isAfter(freshToday.plusDays(2))) return

        var actualTarget = target
        var message: String? = null
        if (actualTarget == freshToday && MonitorRules.earliestStartForToday(freshNow) == null) {
            actualTarget = freshToday.plusDays(1)
            message = "今天已无可选时段，已自动切换到明天"
        }
        val adjusted = MonitorRules.adjustTimeForDate(
            actualTarget,
            startMinutes,
            endMinutes,
            freshNow,
        ) ?: return
        dateEpochDay = actualTarget.toEpochDay()
        startMinutes = adjusted.startMinutes
        endMinutes = adjusted.endMinutes
        notice = message ?: if (adjusted.wasAdjusted) {
            "部分时段已过期，已自动调整到 ${timeRangeText(adjusted.startMinutes, adjusted.endMinutes)}"
        } else {
            null
        }
    }

    LaunchedEffect(now, locked) {
        if (locked) return@LaunchedEffect
        var target = selectedDate
        var message: String? = null
        if (target.isBefore(today) || target.isAfter(today.plusDays(2))) {
            target = today.plusDays(1)
            message = "日期已变化，已自动切换到明天"
        }
        if (target == today && MonitorRules.earliestStartForToday(now) == null) {
            target = today.plusDays(1)
            message = "今天已无可选时段，已自动切换到明天"
        }
        val adjusted = MonitorRules.adjustTimeForDate(target, startMinutes, endMinutes, now) ?: return@LaunchedEffect
        if (target.toEpochDay() != dateEpochDay || adjusted.wasAdjusted) {
            dateEpochDay = target.toEpochDay()
            startMinutes = adjusted.startMinutes
            endMinutes = adjusted.endMinutes
            notice = message ?: if (adjusted.wasAdjusted) {
                "部分时段已过期，已自动调整到 ${timeRangeText(adjusted.startMinutes, adjusted.endMinutes)}"
            } else {
                notice
            }
        }
    }

    val venueOptions = MockMonitorData.venues
    val selectedVenue = MockMonitorData.venue(venueId) ?: venueOptions.first()
    val regionOptions = MockMonitorData.regionsForVenue(selectedVenue.id)
    val selectedRegion = MockMonitorData.region(regionId)
        ?.takeIf { it.venueId == selectedVenue.id }
        ?: regionOptions.first()
    val seatOptions = MockMonitorData.seatsForRegion(selectedRegion.id)
    val selectedSeat = seatOptions.firstOrNull { it.id == seatId }

    val startOptions = MonitorRules.availableStartMinutes(selectedDate, now)
    val endOptions = MonitorRules.availableEndMinutes(startMinutes)
    val customInterval = customIntervalText.toIntOrNull()
    val intervalValid = if (customMode) {
        customInterval != null && customInterval in MonitorRules.MIN_INTERVAL_SECONDS..MonitorRules.MAX_INTERVAL_SECONDS
    } else {
        intervalSeconds in MonitorRules.MIN_INTERVAL_SECONDS..MonitorRules.MAX_INTERVAL_SECONDS
    }
    val effectiveInterval = if (customMode) (customInterval ?: 0) else intervalSeconds
    val candidateConfig = if (selectedSeat != null) {
        MonitorConfig(
            venueId = selectedVenue.id,
            venueName = selectedVenue.name,
            regionId = selectedRegion.id,
            regionName = selectedRegion.name,
            seatId = selectedSeat.id,
            seatNumber = selectedSeat.seatNumber,
            date = selectedDate,
            startMinutes = startMinutes,
            endMinutes = endMinutes,
            intervalSeconds = effectiveInterval,
        )
    } else {
        null
    }
    val validationError = when {
        selectedSeat == null -> MonitorValidationError.SEAT_REQUIRED
        !intervalValid -> MonitorValidationError.INTERVAL_OUT_OF_RANGE
        candidateConfig != null -> MonitorRules.validateConfig(candidateConfig, now)
        else -> MonitorValidationError.INVALID_TARGET
    }
    val validationMessage = validationMessage(validationError)

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "座位监控",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose) {
                    Text("返回网页")
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "当前为 Batch B 本地模拟：不请求学校接口、不发送系统通知、不运行后台服务。查询间隔会保存，供后续后台批次使用。",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }

            if (task != null) {
                Spacer(modifier = Modifier.height(12.dp))
                TaskCard(
                    task = task,
                    onPause = {
                        controller.pause()
                        notice = "任务已暂停"
                    },
                    onResume = {
                        val error = controller.resume()
                        notice = error?.let(::validationMessage) ?: "任务已启动或继续（本地模拟）"
                    },
                    onStop = {
                        controller.stop()
                        notice = "任务已停止"
                    },
                    onDelete = {
                        controller.delete()
                        notice = "任务已删除，可修改配置后重新保存"
                    },
                    onRefreshMock = {
                        controller.refreshMock()
                        notice = "已完成一次本地模拟查询"
                    },
                )
            }

            if (notice != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = notice.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (task == null) "新建监控任务" else "监控配置",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (locked) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "任务运行中；暂停或停止后可修改配置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            ChipRow(
                label = "图书馆",
                items = venueOptions,
                selected = selectedVenue,
                enabled = !locked,
                itemLabel = { it.name },
                onSelected = { venue ->
                    venueId = venue.id
                    regionId = MockMonitorData.regionsForVenue(venue.id).first().id
                    seatId = -1
                },
            )

            Spacer(modifier = Modifier.height(8.dp))
            ChipRow(
                label = "区域（本地模拟）",
                items = regionOptions,
                selected = selectedRegion,
                enabled = !locked,
                itemLabel = { it.name },
                onSelected = { region ->
                    regionId = region.id
                    seatId = -1
                },
            )

            Spacer(modifier = Modifier.height(10.dp))
            SeatDropdown(
                seats = seatOptions,
                selectedSeat = selectedSeat,
                enabled = !locked,
                onSelected = { seat -> seatId = seat.id },
            )

            Spacer(modifier = Modifier.height(12.dp))
            val dateOptions = listOf(
                today to "今天",
                today.plusDays(1) to "明天",
                today.plusDays(2) to "后天",
            )
            ChipRow(
                label = "日期",
                items = dateOptions,
                selected = dateOptions.firstOrNull { it.first == selectedDate },
                enabled = !locked,
                itemLabel = { (date, prefix) -> "$prefix ${shortDate(date)}" },
                onSelected = { (date, _) -> selectDate(date) },
            )

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "目标时间段（08:00–22:00，每 30 分钟一档）",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                TimeDropdown(
                    label = "开始时间",
                    selectedMinutes = startMinutes,
                    options = startOptions,
                    enabled = !locked,
                    modifier = Modifier.weight(1f),
                    onSelected = { newStart ->
                        startMinutes = newStart
                        if (endMinutes <= newStart) {
                            endMinutes = (newStart + MonitorRules.SLOT_STEP_MINUTES)
                                .coerceAtMost(MonitorRules.CLOSING_MINUTES)
                        }
                        notice = null
                    },
                )
                Spacer(modifier = Modifier.width(10.dp))
                TimeDropdown(
                    label = "结束时间",
                    selectedMinutes = endMinutes,
                    options = endOptions,
                    enabled = !locked,
                    modifier = Modifier.weight(1f),
                    onSelected = { newEnd ->
                        endMinutes = newEnd
                        notice = null
                    },
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "查询间隔",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !customMode && intervalSeconds == 30,
                    onClick = {
                        customMode = false
                        intervalSeconds = 30
                        notice = null
                    },
                    enabled = !locked,
                    label = { Text("30 秒") },
                )
                FilterChip(
                    selected = !customMode && intervalSeconds == 60,
                    onClick = {
                        customMode = false
                        intervalSeconds = 60
                        notice = null
                    },
                    enabled = !locked,
                    label = { Text("60 秒") },
                )
                FilterChip(
                    selected = customMode,
                    onClick = {
                        customMode = true
                        notice = null
                    },
                    enabled = !locked,
                    label = { Text("自定义") },
                )
            }
            if (customMode) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = customIntervalText,
                    onValueChange = { value ->
                        customIntervalText = value.filter(Char::isDigit).take(4)
                        intervalSeconds = customIntervalText.toIntOrNull() ?: 0
                        notice = null
                    },
                    enabled = !locked,
                    singleLine = true,
                    label = { Text("自定义秒数") },
                    suffix = { Text("秒") },
                    isError = !intervalValid,
                    supportingText = {
                        Text("请输入 30–600 的整数秒（最长 10 分钟）")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (validationMessage != null && !locked) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = validationMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    val config = candidateConfig ?: return@Button
                    val freshNow = LocalDateTime.now()
                    nowState.value = freshNow
                    val error = controller.saveAndStart(config)
                    notice = error?.let(::validationMessage) ?: "任务已保存并启动（本地模拟）"
                },
                enabled = !locked && validationError == null && candidateConfig != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = when {
                        locked -> "监控运行中"
                        task == null -> "保存并启动"
                        else -> "应用修改并启动"
                    },
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TaskCard(
    task: MonitorTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onDelete: () -> Unit,
    onRefreshMock: () -> Unit,
) {
    val statusColors = when (task.state) {
        MonitorTaskState.RUNNING -> MaterialTheme.colorScheme.primaryContainer to
            MaterialTheme.colorScheme.onPrimaryContainer

        MonitorTaskState.PAUSED -> MaterialTheme.colorScheme.secondaryContainer to
            MaterialTheme.colorScheme.onSecondaryContainer

        MonitorTaskState.STOPPED -> MaterialTheme.colorScheme.surfaceVariant to
            MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "当前任务（单任务）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = statusColors.first,
                    contentColor = statusColors.second,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = taskStatusText(task),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${task.config.venueName} · ${task.config.regionName} · ${task.config.seatNumber}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${shortDate(task.config.date)} ${timeRangeText(task.config.startMinutes, task.config.endMinutes)} · 每 ${task.config.intervalSeconds} 秒",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "模式：${modeText(task.mode)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (task.lastCheckedAtEpochMs != null && task.lastResult != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "上次模拟查询 ${clockText(task.lastCheckedAtEpochMs)}：${resultText(task.lastResult)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when (task.lastResult) {
                        MonitorResult.AVAILABLE -> Color(0xFF1B7F3A)
                        MonitorResult.UNAVAILABLE -> MaterialTheme.colorScheme.error
                        MonitorResult.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (task.state) {
                    MonitorTaskState.RUNNING -> {
                        Button(onClick = onPause, modifier = Modifier.weight(1f)) {
                            Text("暂停")
                        }
                        OutlinedButton(onClick = onStop, modifier = Modifier.weight(1f)) {
                            Text("停止任务")
                        }
                    }

                    MonitorTaskState.PAUSED -> {
                        Button(onClick = onResume, modifier = Modifier.weight(1f)) {
                            Text("继续监控")
                        }
                        OutlinedButton(onClick = onStop, modifier = Modifier.weight(1f)) {
                            Text("停止任务")
                        }
                    }

                    MonitorTaskState.STOPPED -> {
                        Button(onClick = onResume, modifier = Modifier.weight(1f)) {
                            Text("启动监控")
                        }
                        OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                            Text("删除任务")
                        }
                    }
                }
            }
            if (task.state == MonitorTaskState.RUNNING) {
                TextButton(
                    onClick = onRefreshMock,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("重新模拟一次查询")
                }
            }
        }
    }
}

@Composable
private fun <T> ChipRow(
    label: String,
    items: List<T>,
    selected: T?,
    enabled: Boolean,
    itemLabel: (T) -> String,
    onSelected: (T) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { item ->
                FilterChip(
                    selected = item == selected,
                    onClick = { onSelected(item) },
                    enabled = enabled,
                    label = { Text(itemLabel(item)) },
                )
            }
        }
    }
}

@Composable
private fun SeatDropdown(
    seats: List<dev.csyverse.seatassistant.monitor.SeatOption>,
    selectedSeat: dev.csyverse.seatassistant.monitor.SeatOption?,
    enabled: Boolean,
    onSelected: (dev.csyverse.seatassistant.monitor.SeatOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "座位号（本地模拟）",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled && seats.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = selectedSeat?.seatNumber ?: "请选择座位号",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start,
                )
                Text("▼")
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                seats.forEach { seat ->
                    DropdownMenuItem(
                        text = { Text(seat.seatNumber) },
                        onClick = {
                            expanded = false
                            onSelected(seat)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeDropdown(
    label: String,
    selectedMinutes: Int,
    options: List<Int>,
    enabled: Boolean,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled && options.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    text = MonitorRules.formatMinutes(selectedMinutes),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start,
                )
                Text("▼")
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                options.forEach { minutes ->
                    DropdownMenuItem(
                        text = { Text(MonitorRules.formatMinutes(minutes)) },
                        onClick = {
                            expanded = false
                            onSelected(minutes)
                        },
                    )
                }
            }
        }
    }
}

private fun shortDate(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

private fun timeRangeText(startMinutes: Int, endMinutes: Int): String =
    "${MonitorRules.formatMinutes(startMinutes)}–${MonitorRules.formatMinutes(endMinutes)}"

private fun clockText(epochMillis: Long): String =
    DateTimeFormatter.ofPattern("HH:mm:ss", Locale.CHINA)
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

private fun taskStatusText(task: MonitorTask): String = when (task.state) {
    MonitorTaskState.RUNNING -> "运行中（本地模拟）"
    MonitorTaskState.PAUSED -> when (task.pauseReason) {
        MonitorPauseReason.APP_RESTARTED -> "已暂停（应用重新打开）"
        else -> "已暂停"
    }

    MonitorTaskState.STOPPED -> "已停止"
}

private fun modeText(mode: MonitorMode): String = when (mode) {
    MonitorMode.NOTIFY_ONLY -> "可用时通知（暂未接入通知）"
}

private fun resultText(result: MonitorResult): String = when (result) {
    MonitorResult.AVAILABLE -> "可预约（模拟）"
    MonitorResult.UNAVAILABLE -> "不可预约（模拟：已被占用）"
    MonitorResult.UNKNOWN -> "状态未知（模拟）"
}

private fun validationMessage(error: MonitorValidationError?): String? = when (error) {
    null -> null
    MonitorValidationError.INVALID_TARGET -> "请选择有效的图书馆和区域。"
    MonitorValidationError.SEAT_REQUIRED -> "请选择座位号。"
    MonitorValidationError.DATE_OUT_OF_RANGE -> "日期只能选择今天、明天或后天。"
    MonitorValidationError.OUTSIDE_OPENING_HOURS -> "时间段必须在 08:00–22:00 内。"
    MonitorValidationError.NOT_ALIGNED -> "时间必须按 30 分钟粒度选择。"
    MonitorValidationError.END_NOT_AFTER_START -> "结束时间必须晚于开始时间。"
    MonitorValidationError.START_IN_PAST -> "该时间段的开始时间已经过去，请选择更晚的时段。"
    MonitorValidationError.INTERVAL_OUT_OF_RANGE -> "查询间隔必须是 30–600 秒之间的整数。"
}
