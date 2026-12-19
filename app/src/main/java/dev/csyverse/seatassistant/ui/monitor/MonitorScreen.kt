package dev.csyverse.seatassistant.ui.monitor

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.csyverse.seatassistant.monitor.MonitorConfig
import dev.csyverse.seatassistant.monitor.MonitorController
import dev.csyverse.seatassistant.monitor.MonitorDataSource
import dev.csyverse.seatassistant.monitor.MonitorError
import dev.csyverse.seatassistant.monitor.MonitorMode
import dev.csyverse.seatassistant.monitor.MonitorPauseReason
import dev.csyverse.seatassistant.monitor.MonitorPermissions
import dev.csyverse.seatassistant.monitor.MonitorResult
import dev.csyverse.seatassistant.monitor.MonitorRules
import dev.csyverse.seatassistant.monitor.MonitorService
import dev.csyverse.seatassistant.monitor.MonitorStopReason
import dev.csyverse.seatassistant.monitor.MonitorTask
import dev.csyverse.seatassistant.monitor.MonitorTaskState
import dev.csyverse.seatassistant.monitor.MonitorValidationError
import dev.csyverse.seatassistant.monitor.ProviderResult
import dev.csyverse.seatassistant.monitor.RegionOption
import dev.csyverse.seatassistant.monitor.SeatOption
import dev.csyverse.seatassistant.monitor.VenueOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val INTERVAL_PRESETS = listOf(1, 5, 10, 30, 60)

private data class HighFrequencyPrompt(
    val seconds: Int,
    val custom: Boolean,
)

@Composable
internal fun MonitorScreen(
    controller: MonitorController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    val task = controller.task
    val checking = controller.isChecking
    val initialConfig = remember { controller.task?.config }
    val initialMode = remember { controller.task?.mode ?: MonitorMode.NOTIFY_ONLY }
    val scope = rememberCoroutineScope()

    val nowState = remember { mutableStateOf(LocalDateTime.now()) }
    val now = nowState.value
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            nowState.value = LocalDateTime.now()
        }
    }

    val today = now.toLocalDate()
    var venueId by rememberSaveable { mutableIntStateOf(initialConfig?.venueId ?: 0) }
    var regionId by rememberSaveable { mutableIntStateOf(initialConfig?.regionId ?: 0) }
    var seatId by rememberSaveable { mutableIntStateOf(initialConfig?.seatId ?: -1) }
    var seatQuery by rememberSaveable { mutableStateOf("") }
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
        mutableStateOf(initialConfig?.intervalSeconds?.let { it !in INTERVAL_PRESETS } ?: false)
    }
    var customIntervalText by rememberSaveable {
        mutableStateOf(
            initialConfig?.intervalSeconds
                ?.takeIf { it !in INTERVAL_PRESETS }
                ?.toString()
                .orEmpty(),
        )
    }
    var notice by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var highFrequencyPrompt by remember { mutableStateOf<HighFrequencyPrompt?>(null) }
    var monitorMode by rememberSaveable { mutableStateOf(initialMode) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationsAllowed by remember {
        mutableStateOf(MonitorPermissions.hasNotificationPermission(context))
    }
    var batteryExempt by remember {
        mutableStateOf(MonitorPermissions.isIgnoringBatteryOptimizations(context))
    }
    var showBatteryDialog by remember { mutableStateOf(false) }
    var pendingStart by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun refreshPermissionStates() {
        notificationsAllowed = MonitorPermissions.hasNotificationPermission(context)
        batteryExempt = MonitorPermissions.isIgnoringBatteryOptimizations(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshPermissionStates()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        refreshPermissionStates()
        if (granted && MonitorPermissions.hasNotificationPermission(context)) {
            notificationsAllowed = true
            if (MonitorPermissions.isIgnoringBatteryOptimizations(context)) {
                val action = pendingStart
                pendingStart = null
                action?.invoke()
            } else {
                showBatteryDialog = true
            }
        } else {
            pendingStart = null
            notice = "未授予通知权限，无法启动后台监控。"
        }
    }

    fun startWithPermissions(action: () -> Unit) {
        refreshPermissionStates()
        pendingStart = action
        when {
            !MonitorPermissions.hasNotificationPermission(context) -> {
                if (Build.VERSION.SDK_INT >= 33) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    pendingStart = null
                    notice = "系统通知已关闭，请在系统设置中允许通知后重试。"
                }
            }

            !MonitorPermissions.isIgnoringBatteryOptimizations(context) -> {
                showBatteryDialog = true
            }

            else -> {
                pendingStart = null
                action()
            }
        }
    }

    fun launchMonitoring(
        prefix: String,
        action: suspend () -> MonitorValidationError?,
    ) {
        startWithPermissions {
            scope.launch {
                saving = true
                try {
                    val error = action()
                    if (error != null) {
                        notice = validationMessage(error)
                        return@launch
                    }
                    val running = controller.task?.state == MonitorTaskState.RUNNING
                    val serviceStarted = running && MonitorService.start(context)
                    if (running && !serviceStarted) {
                        controller.pause()
                        notice = "无法启动后台监控服务，请检查系统通知/后台权限后重试。"
                    } else {
                        val base = outcomeNotice(prefix, controller.task)
                        notice = if (!MonitorPermissions.isIgnoringBatteryOptimizations(context)) {
                            "$base；未允许后台高耗电，锁屏后可能被延迟或终止"
                        } else {
                            base
                        }
                    }
                } finally {
                    saving = false
                }
            }
        }
    }

    // Real, read-only catalog loading. No mock data is shown as if it were real.
    var venues by remember { mutableStateOf<List<VenueOption>>(emptyList()) }
    var venuesLoading by remember { mutableStateOf(true) }
    var venuesError by remember { mutableStateOf<MonitorError?>(null) }
    var venuesReloadKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(venuesReloadKey) {
        venuesLoading = true
        venuesError = null
        when (val result = controller.repository.loadVenues()) {
            is ProviderResult.Success -> {
                venues = result.value
                if (venues.isEmpty()) venuesError = MonitorError.INVALID_RESPONSE
                venuesLoading = false
            }

            is ProviderResult.Failure -> {
                venues = emptyList()
                venuesError = result.error
                venuesLoading = false
            }
        }
    }
    LaunchedEffect(venues) {
        if (venues.isNotEmpty() && venues.none { it.id == venueId }) {
            venueId = venues.first().id
            regionId = 0
            seatId = -1
            seatQuery = ""
        }
    }

    var regions by remember { mutableStateOf<List<RegionOption>>(emptyList()) }
    var regionsLoading by remember { mutableStateOf(false) }
    var regionsError by remember { mutableStateOf<MonitorError?>(null) }
    var regionsReloadKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(venueId, venues, regionsReloadKey) {
        if (venueId <= 0 || venues.none { it.id == venueId }) {
            regions = emptyList()
            regionsLoading = false
            regionsError = null
            return@LaunchedEffect
        }
        regionsLoading = true
        regionsError = null
        regions = emptyList()
        when (val result = controller.repository.loadRegions(venueId)) {
            is ProviderResult.Success -> {
                regions = result.value
                if (regions.isEmpty()) regionsError = MonitorError.INVALID_RESPONSE
                regionsLoading = false
            }

            is ProviderResult.Failure -> {
                regionsError = result.error
                regionsLoading = false
            }
        }
    }
    LaunchedEffect(regions, venueId) {
        if (regions.isNotEmpty() && regions.none { it.id == regionId }) {
            regionId = regions.first().id
            seatId = -1
            seatQuery = ""
        }
    }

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

    val locked = task?.state == MonitorTaskState.RUNNING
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

    var seats by remember { mutableStateOf<List<SeatOption>>(emptyList()) }
    var seatsLoading by remember { mutableStateOf(false) }
    var seatsError by remember { mutableStateOf<MonitorError?>(null) }
    var seatsReloadKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(regionId, dateEpochDay, startMinutes, endMinutes, seatsReloadKey) {
        if (
            regionId <= 0 ||
            !isDateTimeFetchable(selectedDate, startMinutes, endMinutes, LocalDateTime.now())
        ) {
            seats = emptyList()
            seatsLoading = false
            seatsError = null
            return@LaunchedEffect
        }
        seatsLoading = true
        seatsError = null
        seats = emptyList()
        when (
            val result = controller.repository.loadSeats(
                regionId = regionId,
                date = selectedDate,
                startMinutes = startMinutes,
                endMinutes = endMinutes,
            )
        ) {
            is ProviderResult.Success -> {
                seats = result.value
                if (seats.isEmpty()) seatsError = MonitorError.INVALID_RESPONSE
                seatsLoading = false
            }

            is ProviderResult.Failure -> {
                seatsError = result.error
                seatsLoading = false
            }
        }
    }

    val selectedVenue = venues.firstOrNull { it.id == venueId }
    val selectedRegion = regions.firstOrNull { it.id == regionId && it.venueId == venueId }
    val selectedSeat = seats.firstOrNull { it.id == seatId }
    val filteredSeats = if (seatQuery.isBlank()) {
        seats
    } else {
        val query = seatQuery.trim()
        seats.filter { it.seatNumber.contains(query, ignoreCase = true) }
    }

    val startOptions = MonitorRules.availableStartMinutes(selectedDate, now)
    val endOptions = MonitorRules.availableEndMinutes(startMinutes)
    val customInterval = customIntervalText.toIntOrNull()
    val intervalValid = if (customMode) {
        customInterval != null && customInterval in MonitorRules.MIN_INTERVAL_SECONDS..MonitorRules.MAX_INTERVAL_SECONDS
    } else {
        intervalSeconds in MonitorRules.MIN_INTERVAL_SECONDS..MonitorRules.MAX_INTERVAL_SECONDS
    }
    val effectiveInterval = if (customMode) (customInterval ?: 0) else intervalSeconds
    val catalogLoading = venuesLoading || regionsLoading || seatsLoading
    val catalogError = venuesError ?: regionsError ?: seatsError
    val candidateConfig = if (selectedVenue != null && selectedRegion != null && selectedSeat != null) {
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
        catalogLoading || catalogError != null -> null
        selectedVenue == null || selectedRegion == null -> MonitorValidationError.INVALID_TARGET
        selectedSeat == null -> MonitorValidationError.SEAT_REQUIRED
        !intervalValid -> MonitorValidationError.INTERVAL_OUT_OF_RANGE
        candidateConfig != null -> MonitorRules.validateConfig(candidateConfig, now)
        else -> MonitorValidationError.INVALID_TARGET
    }
    val validationMessage = validationMessage(validationError)
    val busy = checking || saving
    val legacyMockTask = task?.dataSource == MonitorDataSource.LEGACY_MOCK
    val canSubmit = !locked && !busy && !catalogLoading && catalogError == null &&
        !legacyMockTask && validationError == null && candidateConfig != null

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
                    text = "Batch E：仅通知模式只读查询；自动提交预约模式在发现可预约时通过当前已登录会话提交一次正常预约，结果以服务器确认为准。未授权通知或未加入电池白名单时后台运行可能受限。",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }

            if (!notificationsAllowed) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "通知权限未开启：无法启动后台监控和可预约提醒。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (task?.state == MonitorTaskState.RUNNING && !batteryExempt) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "未允许后台高耗电：锁屏后查询可能被系统延迟或终止。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (task?.state == MonitorTaskState.RUNNING) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "提示：若锁屏后查询中断，请在系统电池设置中允许 SeatAssistant 后台高耗电；vivo 等机型如开启睡眠模式，请同时将本应用加入允许列表。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (task != null) {
                Spacer(modifier = Modifier.height(12.dp))
                TaskCard(
                    task = task,
                    busy = busy,
                    legacyMock = legacyMockTask,
                    onPause = {
                        controller.pause()
                        MonitorService.stop(context)
                        notice = "任务已暂停，后台监控已停止"
                    },
                    onResume = {
                        launchMonitoring("任务已启动或继续") { controller.resume() }
                    },
                    onStop = {
                        controller.stop()
                        MonitorService.stop(context)
                        notice = "任务已停止，后台监控已停止"
                    },
                    onDelete = {
                        controller.delete()
                        MonitorService.stop(context)
                        notice = "任务已删除，可修改配置后重新保存"
                    },
                    onRefresh = {
                        scope.launch {
                            controller.refresh()
                            notice = outcomeNotice("已重新查询", controller.task)
                        }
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
                    text = "任务状态为运行中；后台前台服务正在按设定间隔查询。暂停或停止后可修改配置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (catalogLoading) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "正在加载真实场馆、区域和座位数据…",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (catalogError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                CatalogErrorCard(
                    error = catalogError,
                    onRetry = {
                        when {
                            venuesError != null -> venuesReloadKey += 1
                            regionsError != null -> regionsReloadKey += 1
                            else -> seatsReloadKey += 1
                        }
                    },
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            ChipRow(
                label = "图书馆（真实数据）",
                items = venues,
                selected = selectedVenue,
                enabled = !locked && !catalogLoading,
                itemLabel = { it.name },
                onSelected = { venue ->
                    if (venue.id != venueId) {
                        venueId = venue.id
                        regionId = 0
                        seatId = -1
                        seatQuery = ""
                        notice = null
                    }
                },
            )

            Spacer(modifier = Modifier.height(8.dp))
            ChipRow(
                label = "区域",
                items = regions,
                selected = selectedRegion,
                enabled = !locked && !regionsLoading,
                itemLabel = { it.name },
                onSelected = { region ->
                    if (region.id != regionId) {
                        regionId = region.id
                        seatId = -1
                        seatQuery = ""
                        notice = null
                    }
                },
            )

            Spacer(modifier = Modifier.height(10.dp))
            SeatDropdown(
                seats = filteredSeats,
                totalSeats = seats.size,
                selectedSeat = selectedSeat,
                query = seatQuery,
                onQueryChange = { value ->
                    seatQuery = value
                    notice = null
                },
                enabled = !locked && !seatsLoading,
                onSelected = { seat ->
                    seatId = seat.id
                    notice = null
                },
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
                INTERVAL_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = !customMode && intervalSeconds == preset,
                        onClick = {
                            if (preset < 5) {
                                highFrequencyPrompt = HighFrequencyPrompt(preset, custom = false)
                            } else {
                                customMode = false
                                intervalSeconds = preset
                                notice = null
                            }
                        },
                        enabled = !locked,
                        label = { Text("$preset 秒") },
                    )
                }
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
                        val filtered = value.filter(Char::isDigit).take(4)
                        customIntervalText = filtered
                        val parsed = filtered.toIntOrNull()
                        intervalSeconds = parsed ?: 0
                        if (parsed != null && parsed in 1..4) {
                            highFrequencyPrompt = HighFrequencyPrompt(parsed, custom = true)
                        }
                        notice = null
                    },
                    enabled = !locked,
                    singleLine = true,
                    label = { Text("自定义秒数") },
                    suffix = { Text("秒") },
                    isError = !intervalValid,
                    supportingText = {
                        Text("请输入 1–600 的整数秒（最长 10 分钟）")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (intervalValid && effectiveInterval in 1..4) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "高频查询警告：每 $effectiveInterval 秒查询一次会明显增加耗电、发热和流量，并可能触发学校限流。建议仅在目标时段临近时短时使用。",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "监控模式",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = monitorMode == MonitorMode.NOTIFY_ONLY,
                    onClick = {
                        monitorMode = MonitorMode.NOTIFY_ONLY
                        notice = null
                    },
                    enabled = !locked,
                    label = { Text("仅通知") },
                )
                FilterChip(
                    selected = monitorMode == MonitorMode.AUTO_BOOK,
                    onClick = {
                        monitorMode = MonitorMode.AUTO_BOOK
                        notice = null
                    },
                    enabled = !locked,
                    label = { Text("自动提交预约") },
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (monitorMode == MonitorMode.AUTO_BOOK) {
                    "发现可预约时通过当前已登录会话自动提交一次正常预约，结果以服务器确认为准；成功后停止任务，失败或结果未知会暂停并提醒，需人工核对。"
                } else {
                    "只在目标可预约时发送本地通知，不提交预约。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (validationMessage != null && !locked && !catalogLoading && catalogError == null) {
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
                    launchMonitoring("任务已保存并启动") {
                        controller.saveAndStart(config, monitorMode)
                    }
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = when {
                        busy -> if (monitorMode == MonitorMode.AUTO_BOOK) {
                            "正在查询或提交自动预约…"
                        } else {
                            "正在查询真实座位状态…"
                        }
                        locked -> "监控运行中"
                        task == null -> "保存并启动"
                        else -> "应用修改并启动"
                    },
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    val pendingHighFrequency = highFrequencyPrompt
    if (pendingHighFrequency != null) {
        AlertDialog(
            onDismissRequest = {
                if (pendingHighFrequency.custom) {
                    customMode = false
                    intervalSeconds = MonitorRules.DEFAULT_INTERVAL_SECONDS
                    customIntervalText = ""
                }
                highFrequencyPrompt = null
            },
            title = { Text("高频查询警告") },
            text = {
                Text(
                    "每 ${pendingHighFrequency.seconds} 秒查询一次会明显增加手机耗电、发热和网络流量，并可能触发学校服务器的频率限制。\n\n建议仅在目标时段临近时短时间使用。是否仍使用该间隔？",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!pendingHighFrequency.custom) {
                            customMode = false
                            intervalSeconds = pendingHighFrequency.seconds
                        }
                        notice = null
                        highFrequencyPrompt = null
                    },
                ) {
                    Text("仍然使用 ${pendingHighFrequency.seconds} 秒")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (pendingHighFrequency.custom) {
                            customMode = false
                            intervalSeconds = MonitorRules.DEFAULT_INTERVAL_SECONDS
                            customIntervalText = ""
                        }
                        highFrequencyPrompt = null
                    },
                ) {
                    Text("取消")
                }
            },
        )
    }

    if (showBatteryDialog) {
        AlertDialog(
            onDismissRequest = {
                showBatteryDialog = false
                pendingStart = null
            },
            title = { Text("允许后台运行") },
            text = {
                Text(
                    "为了保证锁屏后仍能按间隔查询，请在系统设置中允许 SeatAssistant 后台高耗电/不受电池优化限制。\n\nvivo 等机型请同时在“设置 > 电池 > 后台耗电管理（后台高耗电）”中允许本应用；如开启了睡眠模式，请将 SeatAssistant 加入允许列表。\n\n如果暂时不允许，也可以仍然启动，但系统可能在锁屏后延迟或停止查询。",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBatteryDialog = false
                        pendingStart = null
                        notice = "请在系统设置中允许后台高耗电，返回后再次点击启动。"
                        MonitorPermissions.openBatteryOptimizationSettings(context)
                    },
                ) {
                    Text("去设置")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showBatteryDialog = false
                            pendingStart = null
                        },
                    ) {
                        Text("取消")
                    }
                    TextButton(
                        onClick = {
                            showBatteryDialog = false
                            val action = pendingStart
                            pendingStart = null
                            notice = "已选择继续启动；未允许后台高耗电时，锁屏后可能被系统延迟或终止。"
                            action?.invoke()
                        },
                    ) {
                        Text("仍然启动")
                    }
                }
            },
        )
    }
}

@Composable
private fun TaskCard(
    task: MonitorTask,
    busy: Boolean,
    legacyMock: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onDelete: () -> Unit,
    onRefresh: () -> Unit,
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
            if (legacyMock) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "这是 Batch B 的本地模拟任务，与 Batch C 真实数据不兼容。请删除旧任务后重新选择真实座位。",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (busy) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (task.mode == MonitorMode.AUTO_BOOK) {
                            "正在查询或提交自动预约…"
                        } else {
                            "正在查询真实座位状态…"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else if (task.lastCheckedAtEpochMs != null && task.lastError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "上次查询 ${clockText(task.lastCheckedAtEpochMs)} 失败：${monitorErrorText(task.lastError)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (task.lastCheckedAtEpochMs != null && task.lastResult != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "上次查询 ${clockText(task.lastCheckedAtEpochMs)}：${resultText(task.lastResult)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when (task.lastResult) {
                        MonitorResult.AVAILABLE -> Color(0xFF1B7F3A)
                        MonitorResult.UNAVAILABLE -> MaterialTheme.colorScheme.error
                        MonitorResult.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (task.lastBookingAtEpochMs != null && !task.lastBookingMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "最近预约提交 ${clockText(task.lastBookingAtEpochMs)}：${task.lastBookingMessage}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        task.stopReason == MonitorStopReason.BOOKING_SUCCEEDED -> Color(0xFF1B7F3A)
                        task.pauseReason == MonitorPauseReason.BOOKING_FAILED ||
                            task.pauseReason == MonitorPauseReason.BOOKING_RESULT_UNKNOWN ->
                            MaterialTheme.colorScheme.error

                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (legacyMock) {
                OutlinedButton(
                    onClick = onDelete,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("删除旧版模拟任务")
                }
            } else Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (task.state) {
                    MonitorTaskState.RUNNING -> {
                        Button(onClick = onPause, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text("暂停")
                        }
                        OutlinedButton(onClick = onStop, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text("停止任务")
                        }
                    }

                    MonitorTaskState.PAUSED -> {
                        Button(onClick = onResume, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text("继续监控")
                        }
                        OutlinedButton(onClick = onStop, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text("停止任务")
                        }
                    }

                    MonitorTaskState.STOPPED -> {
                        Button(onClick = onResume, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text("启动监控")
                        }
                        OutlinedButton(onClick = onDelete, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Text("删除任务")
                        }
                    }
                }
            }
            if (!legacyMock && task.state == MonitorTaskState.RUNNING) {
                TextButton(
                    onClick = onRefresh,
                    enabled = !busy,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("重新查询一次")
                }
            }
        }
    }
}

@Composable
private fun CatalogErrorCard(
    error: MonitorError,
    onRetry: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "真实数据加载失败：${monitorErrorText(error)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(onClick = onRetry) {
                Text("重试")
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
    seats: List<SeatOption>,
    totalSeats: Int,
    selectedSeat: SeatOption?,
    query: String,
    onQueryChange: (String) -> Unit,
    enabled: Boolean,
    onSelected: (SeatOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "座位号",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            enabled = enabled,
            singleLine = true,
            label = { Text("搜索座位号（可留空）") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled && seats.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = selectedSeat?.seatNumber
                        ?: when {
                            totalSeats == 0 -> "暂无可选座位"
                            query.isNotBlank() -> "请选择座位号（匹配 ${seats.size} / 共 $totalSeats 个）"
                            else -> "请选择座位号（共 $totalSeats 个）"
                        },
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start,
                )
                Text("▼")
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                if (seats.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("没有匹配的座位号") },
                        onClick = { expanded = false },
                        enabled = false,
                    )
                } else {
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

private fun isDateTimeFetchable(
    date: LocalDate,
    startMinutes: Int,
    endMinutes: Int,
    now: LocalDateTime,
): Boolean {
    val today = now.toLocalDate()
    if (date.isBefore(today) || date.isAfter(today.plusDays(2))) return false
    if (
        startMinutes < MonitorRules.OPENING_MINUTES ||
        endMinutes > MonitorRules.CLOSING_MINUTES ||
        startMinutes % MonitorRules.SLOT_STEP_MINUTES != 0 ||
        endMinutes % MonitorRules.SLOT_STEP_MINUTES != 0 ||
        endMinutes <= startMinutes
    ) {
        return false
    }
    if (date == today && startMinutes * 60 <= now.toLocalTime().toSecondOfDay()) return false
    return true
}

private fun shortDate(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

private fun timeRangeText(startMinutes: Int, endMinutes: Int): String =
    "${MonitorRules.formatMinutes(startMinutes)}–${MonitorRules.formatMinutes(endMinutes)}"

private fun clockText(epochMillis: Long): String =
    DateTimeFormatter.ofPattern("HH:mm:ss", Locale.CHINA)
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

private fun taskStatusText(task: MonitorTask): String = when (task.state) {
    MonitorTaskState.RUNNING -> "运行中（后台服务）"
    MonitorTaskState.PAUSED -> when (task.pauseReason) {
        MonitorPauseReason.APP_RESTARTED -> "已暂停（应用重新打开）"
        MonitorPauseReason.AUTH_EXPIRED -> "已暂停（登录失效）"
        MonitorPauseReason.RATE_LIMITED -> "已暂停（请求过于频繁）"
        MonitorPauseReason.BOOKING_FAILED -> "已暂停（自动预约失败）"
        MonitorPauseReason.BOOKING_RESULT_UNKNOWN -> "已暂停（预约结果未知）"
        else -> "已暂停"
    }

    MonitorTaskState.STOPPED -> when (task.stopReason) {
        MonitorStopReason.TARGET_STARTED_OR_EXPIRED -> "已停止（目标时段已开始或过期）"
        MonitorStopReason.BOOKING_SUCCEEDED -> "已停止（自动预约成功）"
        else -> "已停止"
    }
}

private fun modeText(mode: MonitorMode): String = when (mode) {
    MonitorMode.NOTIFY_ONLY -> "可用时通知（已接入系统通知）"
    MonitorMode.AUTO_BOOK -> "自动提交预约（成功后停止）"
}

private fun resultText(result: MonitorResult): String = when (result) {
    MonitorResult.AVAILABLE -> "可预约（当前可选中）"
    MonitorResult.UNAVAILABLE -> "不可预约（已被占用或当前不可选）"
    MonitorResult.UNKNOWN -> "状态未知（需人工确认）"
}

private fun monitorErrorText(error: MonitorError): String = when (error) {
    MonitorError.NETWORK -> "网络连接失败，请检查校园网"
    MonitorError.TIMEOUT -> "查询超时"
    MonitorError.TLS_ERROR -> "安全连接失败（证书校验未通过）"
    MonitorError.AUTH_REQUIRED -> "登录已失效，请手动重新登录后继续"
    MonitorError.RATE_LIMITED -> "请求过于频繁，请稍后重试"
    MonitorError.SERVER_ERROR -> "服务器返回错误"
    MonitorError.HTTP_ERROR -> "接口返回异常状态"
    MonitorError.INVALID_RESPONSE -> "响应数据格式异常，结果未知"
    MonitorError.SEAT_NOT_FOUND -> "目标座位不存在或座位号已变化"
    MonitorError.UNKNOWN -> "查询失败，请稍后重试"
}

private fun outcomeNotice(prefix: String, task: MonitorTask?): String = when {
    task?.lastError != null -> "$prefix；查询失败：${monitorErrorText(task.lastError)}"
    task?.lastResult != null -> "$prefix；查询结果：${resultText(task.lastResult)}"
    else -> prefix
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
    MonitorValidationError.INTERVAL_OUT_OF_RANGE -> "查询间隔必须是 1–600 秒之间的整数。"
    MonitorValidationError.LEGACY_MOCK_TASK -> "这是 Batch B 的本地模拟任务，请删除后使用真实数据重新创建。"
}
