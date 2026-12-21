# 架构与工程基线

## 实际源码配置
工作区 `C:\Users\26979\Projects\SeatAssistant`，P0 基线提交 `b67c950`，标签 `p0-approved`。Gradle 9.6.0（wrapper 配置含 SHA-256）、AGP 9.5.3、Kotlin Compose 插件 2.2.10、Compose BOM 2026.02.01、Daemon toolchain 25、Java 源码/目标 11。Core KTX 1.10.1、Activity Compose 1.8.0、Lifecycle Runtime KTX 2.6.1、JUnit 4.13.2。

单模块 `:app`；namespace/applicationId `dev.csyverse.seatassistant`；compileSdk 37、targetSdk 37、minSdk 26；versionName 1.0、versionCode 1。保持原构建配置和依赖。模板测试仅有加法断言和包名断言。

入口 `MainActivity.kt`：ComponentActivity + enableEdgeToEdge + Compose。主题文件在 `ui/theme`。Manifest 有导出的 Launcher Activity，无后台服务或自定义 receiver；allowBackup=true，WebView 数据已从备份/迁移中排除。Batch A 未修改 Gradle、依赖、版本号或主题。

## Batch A 实际结构
- `MainActivity.kt`：启用 WebView Cookie 接受；离开前台进入 `onStop` 时调用 `CookieManager.flush()`，将网站自身下发的会话 Cookie 写入应用私有存储。仅当应用可调试时启用 `WebView.setWebContentsDebuggingEnabled(true)`，供真机诊断；release 不暴露调试端口。
- `ui/browser/SeatWebScreen.kt`：Compose `AndroidView` 承载 WebView；处理加载状态、错误覆盖层、重试、WebView 生命周期与返回键；配置启用 JavaScript/DOM Storage，关闭文件/内容访问、自动弹窗与多窗口，禁止混合内容，启用 Safe Browsing；不注册 JavaScript bridge。首次加载等待 WebView 附着并完成布局后发起。保留 `useWideViewPort`、`loadWithOverviewMode` 以接受受控 viewport；关闭 `supportZoom` 与 `builtInZoomControls`，不再允许双指缩放。
- `browser/PageZoom.kt`：整页缩放默认值 `DEFAULT_PAGE_ZOOM_PERCENT=80`、允许范围 50–150 及归一化函数。
- `browser/WebNavigationPolicy.kt`：首页常量与 URL 判定，返回允许、重写到 HTTPS、拦截三种决策。无 userinfo 的 `https://` URL 允许留在 WebView，以兼容统一身份认证跳转域名。真机发现学校 CAS 的 `service` 参数是 `http://zw.cqupt.edu.cn/api/auth/cas/callback?client=mobile`，验证后又重定向到 `http://zw.cqupt.edu.cn/#/auth/callback?...`；因此仅对精确主机 `zw.cqupt.edu.cn`、默认端口 80、无 userinfo、路径为 `/api/auth/cas/callback` 或根路径的 `#/auth/callback` 前端路由的 HTTP URL，保留原始 raw path/query/fragment 并重写为同地址 `https://` 后加载。原 HTTP 导航被取消，Manifest 的 `usesCleartextTraffic=false` 与混合内容限制不变；其他 HTTP、非默认端口、userinfo 与自定义 scheme 仍拦截。
- `browser/BrowserError.kt`：将 WebView 错误码归类为网络、超时、TLS、未知等状态。
- Manifest：仅新增 `INTERNET` 权限；`usesCleartextTraffic=false`；声明常见屏幕/键盘配置变化由 Activity 自行处理，避免旋转时销毁 WebView 丢失页面状态。
- 备份规则：`fullBackupContent` 与 Android 12+ 的 `cloud-backup`、`device-transfer` 均排除 `root/app_webview`，避免 Cookie、Local Storage 等会话数据进入云备份或换机迁移。

错误处理边界：主文档加载网络错误、HTTP >= 400、任何 TLS 证书错误和渲染进程退出均显示原生错误页；TLS 错误调用 `handler.cancel()`，不提供继续访问。渲染进程退出后的“重试”会重建 WebView 并重新加载最后一个允许的 HTTPS 地址。

### 目标站 WebView 兼容注入
- 仅对 `zw.cqupt.edu.cn` 页面在 `onPageFinished` 注入幂等兼容脚本，不触及 SSO 域名，不修改远程站点文件。兼容脚本本身不读取令牌；Batch E 仅在目标站页面读取 WebView 已持久化的 `localStorage.token` 到进程内存供正常预约请求使用，不落盘、不记日志、不导出。
- 缩放：用户需要的是浏览器 Ctrl+滚轮式整页缩放，而非双指放大镜。脚本根据物理 WebView 宽度和当前百分比计算 `layoutWidth = round(physicalWidth * 100 / percent)`、`scale = percent / 100`，将目标页 viewport 设为 `width=layoutWidth, initial-scale=scale, minimum-scale=scale, maximum-scale=scale, user-scalable=no`。页面会按更宽/更窄的布局重新排版，再整体缩放；图片、间距、文字一起变化，不保留双指缩放。默认 80% 时，360px 物理宽度对应 450px 布局宽度与 0.8 视觉比例。脚本同时保留运行时接口 `window.__seatAssistantSetPageZoom(percent)` / `window.__seatAssistantGetPageZoom()`，供后续原生设置入口调用。
- 高度兼容：真机 WebView 158 报告 `window.innerHeight=740`、`visualViewport.height=740`，但 CSS `100vh/dvh/svh/lvh` 与高度媒体查询均按 0 计算。原站 `.mobile-shell { min-height:100vh }` 与 `.reserve-seat-page .reserve-step-content { min-height:calc(100vh - 64px) }` 因而为 0，导致 `.seat-map` 内 `.map-container` 高度为 0、座位层被 `overflow:hidden` 裁掉。兼容脚本把真实 `window.innerHeight` 写入 `--seat-assistant-vh`，仅覆盖 `body`、`.mobile-shell` 及座位页内容区的最小高度，并在 `resize`/`visibilitychange` 更新。

## 规划
- A（已验收，标签 `batch-a-approved`）：见上。用户真机确认界面与各项功能正常。
- B（已验收，标签 `batch-b-approved`）：见下。
- C（已验收，标签 `batch-c-approved`）：真实只读数据源、严格解析、准确性对照；见文末。
- D（已验收，标签 `batch-d-approved`）：真实前台服务、周期查询、退避、本地通知、权限/电池引导、可选1秒高频；见文末。
- E（已验收，标签 `batch-e-approved`）：仅通知/自动预约双模式、真实正常提交、结果确认与安全暂停；见文末。
- F（已验收，标签 `batch-f-approved`）：版本1.0.0、UI文案整理、发布构建R8问题修复与签名交付、51项测试、使用说明与发布验证记录。
- G（进行中）：独立零点计划，与普通监控并存；仅固定单座位/固定完整时段，零点直接提交并在未开放时约100ms重试，占用或成功即停；精确闹钟、重启后仅重设等待计划。

Coroutines/Flow、DataStore 为后续优先方案，按阶段引入；Room 仅在实际需要时评估。不引入远端服务或独立认证。WorkManager 不是实时轮询方案，具体后台技术待 D 评估。

## Batch B 实际结构
- `ui/SeatAssistantApp.kt`：根界面保留 `SeatWebScreen` 存活，同时在其上叠放小型“监控”悬浮入口和全屏 `MonitorScreen`；进入监控时 WebView 仅隐藏不销毁，返回后页面状态保留。
- `ui/browser/SeatWebScreen.kt`：新增 `backEnabled`、`webViewActive` 参数；监控页打开时 WebView 不可见且不抢返回键。A 阶段网址、缩放、座位视图逻辑未变。
- `monitor/MonitorModels.kt`：`MonitorConfig`、单任务 `MonitorTask`、模式（当前仅 `NOTIFY_ONLY`）、状态（RUNNING/PAUSED/STOPPED）、暂停原因（USER/APP_RESTARTED）、模拟结果（AVAILABLE/UNAVAILABLE/UNKNOWN）。
- `monitor/MonitorRules.kt`：纯 Kotlin 校验：08:00–22:00、30 分钟粒度、开始早于结束、日期限今天至后天；今天开始时间必须严格晚于当前时刻；间隔 1–600 秒；日期切换时过期时段自动调整并尽量保持时长；Mock 查询目标匹配。
- `monitor/MockMonitorData.kt`：本地场馆/区域/座位样例，标记部分座位模拟可用/占用；不联网、不读取真实座位接口。
- `monitor/MonitorTaskStore.kt`：SharedPreferences + JSON 保存单任务配置、状态、暂停原因、上次查询时间与模拟结果；不保存 Cookie、Token 或账号信息。
- `monitor/MonitorController.kt`：单任务状态控制。启动/继续时执行一次确定性模拟查询；暂停、停止、删除与手动重新模拟；类加载时将遗留 RUNNING 归一为 PAUSED(APP_RESTARTED)。
- `ui/monitor/MonitorScreen.kt`：Compose 配置与任务卡 UI；日期/时段可选值随当前时间更新；运行中锁定配置；间隔预设 1/5/10/30/60 秒、自定义 1–600 秒；低于 5 秒时弹窗确认并持续显示风险提示。

### Batch B 已确认产品规则
- 入口采用悬浮按钮，不改动已验收 WebView 默认界面。
- 单任务；最终支持“仅通知/自动预约”两种模式，B 只实现仅通知模式的配置与模拟展示，系统通知在 D、自动提交在 E。
- 切后台/锁屏继续运行属于 D 的目标；进程被系统回收或设备重启后不自动运行，重新打开显示暂停，由用户手动继续；登录失效暂停并通知，重新登录后手动继续。
- 首次启动后台监控再申请通知权限并引导电池白名单（D 实现）；B 不申请任何新权限。
- 查询间隔预设 1/5/10/30/60 秒，自定义 1–600 秒，默认仍为 60 秒；每次串行查询完成后等待间隔。低于 5 秒须用户明确确认，定位为短时加速选项。
- 通知只在“不可预约 → 可预约”状态变化时发出一次，持续可预约不重复通知（D 实现）。

## Batch C 实际结构
- `monitor/SimpleJson.kt`：无第三方依赖的严格 JSON 解析器，供只读 API 响应解析与 JVM 单测使用，避免为解析引入新依赖。
- `monitor/RemoteSeatParser.kt`：解析场馆、区域、座位列表；仅保留 `id/seat_number/type/status/is_available/device_type` 等必要字段，显式忽略 `current_user_id/current_reservation_id` 等用户/预约信息。`evaluateSeat()` 为纯函数，校验目标 ID、区域、座位号，按页面可选规则返回 AVAILABLE/UNAVAILABLE/UNKNOWN。
- `monitor/SeatDataRepository.kt`：`SeatDataRepository` 接口与 `HttpSeatRepository`。仅 HTTPS GET `/api/venues`、`/api/venues/{id}/regions`、`/api/seats/region/{id}?date=&start_time=&end_time=`；不发送 Cookie/Authorization，不跟随重定向，不关闭证书校验，连接/读取超时 10s/15s；HTTP/网络/TLS/API code 映射为 `MonitorError`。不记录响应体或 URL 查询日志。
- `monitor/MonitorModels.kt`：新增 `MonitorError`、`ProviderResult`、真实目录模型 `VenueOption/RegionOption/SeatOption`、`MonitorDataSource(LEGACY_MOCK/REAL)` 与任务 `lastError`。
- `monitor/MonitorController.kt`：`saveAndStart/resume/refresh` 改为协程异步执行一次真实只读检查；`isChecking` 暴露给 UI 禁用重复操作；失败保留错误，成功覆盖结果。后台定时循环不在 C。
- `monitor/MonitorTaskStore.kt`：JSON 增加 `dataSource` 与 `lastError`；Batch B 旧记录缺少 `dataSource` 时按 `LEGACY_MOCK` 读取，不提升为真实任务。
- `ui/monitor/MonitorScreen.kt`：真实场馆/区域/座位异步加载与重试；座位号搜索；结果与错误中文提示；旧版模拟任务单独警告并只允许删除。

### Batch C 准确性规则（真机与原站页面核对）
- `status=1 && is_available=true && type!=2 && device_type=seat` → 可预约；原站对应座位显示 available，详情按钮“确认预约”可点。
- `is_available=false` → 不可预约；原站该座位显示 occupied。
- `status=2/3`（即使 `is_available=true`）→ 不可预约；原站显示 occupied，详情按钮“不可选择”且禁用，不因 `is_available` 单独放宽。
- `status=0` → 不可预约（禁用）。
- `type=2` 长期专属座位：公开只读查询无法确认本人资格，仅在已明确不可选时返回不可预约，否则返回未知，不猜可预约。
- 缺字段/非布尔或非数字状态/目标座位号变化/目标缺失 → 未知或 `SEAT_NOT_FOUND`，绝不误报可预约。
- `MonitorRules.intervalsOverlap` 补充 `[start,end)` 区间模型测试：部分重叠/包含为 true，边界相接与不相交为 false。

## Batch D 实际结构
- `monitor/MonitorService.kt`：用户启动的前台服务（`foregroundServiceType=specialUse`，`START_NOT_STICKY`）。仅当持久化任务为 RUNNING 且 `dataSource=REAL` 时运行；协程循环按查询完成后的间隔等待，并把等待上限截断到目标开始时刻；调用 `MonitorController.refresh()` 串行只读查询并更新常驻通知（最短约5秒刷新一次）；失败按1/5/10/30/60或自定义基础间隔翻倍退避至600秒，连续5次 RATE_LIMITED 自动暂停并提醒；任务暂停/停止/登录失效/到期后退出。通知“停止监控”动作调用 controller.stop() 并移除前台通知。服务持有带超时的 PARTIAL_WAKE_LOCK（等待间隔+60s，续期/停止释放）。
- `monitor/MonitorNotifications.kt`：两个渠道：`seat_monitor_service`（LOW，常驻状态）、`seat_monitor_alerts`（HIGH，可预约/登录失效/时段到期）。可预约提醒 ID 2001、失效提醒 2002、到期停止提醒 2003、前台服务 ID 2000；PendingIntent 点击返回 MainActivity；常驻通知带停止动作。通知正文只含目标、时间、间隔与最近结果/错误，不含凭证。
- `monitor/MonitorPermissions.kt`：通知开关检查、电池优化白名单检查及系统对话框入口（仅用户点击后打开，不静默修改）。
- `monitor/MonitorController.kt`：进程内单例 `getInstance()` 供 UI 与 Service 共享；结果由非 AVAILABLE 变为 AVAILABLE 时发提醒；查询失败保留上次成功结果仅写 lastError，连续 AVAILABLE 不重复通知；AUTH_REQUIRED 时暂停为 AUTH_EXPIRED 并提醒；恢复时保留上次结果用于过渡判断。`expireIfTargetStarted()` 与 `runCheck` 前后均检查 `now >= 目标日期+开始时间`；到期立即置 STOPPED、stopReason=TARGET_STARTED_OR_EXPIRED、保留最后查询结果/错误、发到期通知，且不再发起网络请求或可预约提醒。
- `monitor/MonitorRules.kt`：新增 `MonitorSchedule.delaySeconds`（配置间隔 1–600，连续失败每次翻倍、上限 600）、`shouldNotifyAvailability`、`shouldPauseForRateLimit`（连续 5 次限流）；`MIN_INTERVAL_SECONDS=1`、`DEFAULT_INTERVAL_SECONDS=60`。
- `ui/monitor/MonitorScreen.kt`：运行时通知权限申请、电池白名单说明对话框（可去设置/取消/仍然启动）、启动前权限门控、暂停/停止/删除同时停止服务、后台运行警告、系统通知文字；草稿表单通过根部 SaveableStateHolder 在关闭监控页后保留。
- `AndroidManifest.xml`：D 新增 POST_NOTIFICATIONS、FOREGROUND_SERVICE、FOREGROUND_SERVICE_SPECIAL_USE、WAKE_LOCK、REQUEST_IGNORE_BATTERY_OPTIMIZATIONS；注册非导出 MonitorService，specialUse property。无 RECEIVE_BOOT_COMPLETED、无新依赖。E 复用现有网络权限，通过 HTTPS 正常接口提交，不新增 Android 权限。
- 到期规则：`MonitorRules.isTargetStartReached`（到达或超过本地目标开始时间即为 true）与 `targetStartEpochMillis`（按设备本地时区计算等待上限）；不会自动改变日期或开始/结束时间。

## Batch E 实际结构
- `monitor/MonitorAuthSession.kt`：进程内易失令牌缓存；从 WebView `evaluateJavascript` 读取的 JSON 字符串中解码，只保存在 `@Volatile` 内存字段，清空/进程结束即失效；`SeatWebScreen` 在目标站页面完成、延迟1.5/5秒及回到前台时刷新。令牌不进入 `MonitorTaskStore`、偏好、日志、通知或外部请求。
- `monitor/ReservationBooking.kt`：正常预约请求体构造与响应分类纯逻辑。请求体使用 `seat_id/reserve_date/start_time/end_time`（`HH:mm:ss`）；`Confirmed` 仅对应 HTTP2xx+业务码200/201；`Rejected` 对应明确的4xx/业务拒绝；`Failed` 区分认证、限流、超时、网络、TLS、服务端、格式异常。
- `monitor/SeatDataRepository.kt`：新增同源 HTTPS `POST /api/reservations`，使用 Bearer 会话头、JSON、固定长度、TLS校验、不跟随重定向、超时与错误分类；不记录请求头或响应正文。
- `monitor/MonitorModels.kt` / `MonitorTaskStore.kt`：`MonitorMode.AUTO_BOOK`；暂停原因 `BOOKING_FAILED`、`BOOKING_RESULT_UNKNOWN`；停止原因 `BOOKING_SUCCEEDED`；持久化最近提交时间与服务器/错误文案，不持久化令牌。
- `monitor/MonitorController.kt`：仅通知模式保持原行为；自动模式在新进入 AVAILABLE 时调用一次 `attemptAutoBooking`。确认成功→STOPPED/BOOKING_SUCCEEDED并通知；明确拒绝→PAUSED/BOOKING_FAILED并通知；认证/限流→对应暂停；不确定→PAUSED/BOOKING_RESULT_UNKNOWN并通知核对记录。任何失败均不让服务继续自动重试；用户核对后手动继续/重新启动才会再次进入尝试流程。
- `monitor/MonitorNotifications.kt`：新增通知 ID 2005自动预约成功、2006自动预约失败、2007预约结果未知；高优先级、仅本地展示目标/时段/服务器文案。
- `ui/monitor/MonitorScreen.kt`：新增“监控模式”选择（仅通知/自动提交预约）及说明；默认仅通知；任务卡显示自动预约结果与最近提交时间。
