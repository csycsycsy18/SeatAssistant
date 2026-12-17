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
- 仅对 `zw.cqupt.edu.cn` 页面在 `onPageFinished` 注入幂等兼容脚本，不触及 SSO 域名，不修改远程站点文件，也不读取/导出站点令牌。
- 缩放：用户需要的是浏览器 Ctrl+滚轮式整页缩放，而非双指放大镜。脚本根据物理 WebView 宽度和当前百分比计算 `layoutWidth = round(physicalWidth * 100 / percent)`、`scale = percent / 100`，将目标页 viewport 设为 `width=layoutWidth, initial-scale=scale, minimum-scale=scale, maximum-scale=scale, user-scalable=no`。页面会按更宽/更窄的布局重新排版，再整体缩放；图片、间距、文字一起变化，不保留双指缩放。默认 80% 时，360px 物理宽度对应 450px 布局宽度与 0.8 视觉比例。脚本同时保留运行时接口 `window.__seatAssistantSetPageZoom(percent)` / `window.__seatAssistantGetPageZoom()`，供后续原生设置入口调用。
- 高度兼容：真机 WebView 158 报告 `window.innerHeight=740`、`visualViewport.height=740`，但 CSS `100vh/dvh/svh/lvh` 与高度媒体查询均按 0 计算。原站 `.mobile-shell { min-height:100vh }` 与 `.reserve-seat-page .reserve-step-content { min-height:calc(100vh - 64px) }` 因而为 0，导致 `.seat-map` 内 `.map-container` 高度为 0、座位层被 `overflow:hidden` 裁掉。兼容脚本把真实 `window.innerHeight` 写入 `--seat-assistant-vh`，仅覆盖 `body`、`.mobile-shell` 及座位页内容区的最小高度，并在 `resize`/`visibilitychange` 更新。

## 规划
- A（已验收，标签 `batch-a-approved`）：见上。用户真机确认界面与各项功能正常。
- B（已验收，标签 `batch-b-approved`）：见下。
- C：座位模型与 provider/repository，解析及业务测试，获许可后才接真实数据。
- D：合规后台执行与通知，处理断网、登录失效、超时、失败及显式停止。遵守 Android 系统限制；不保证无限锁屏保活。
- E：暂缓自动预约；学校许可与正常提交机制确认前不实现。
- F：UI、稳定性、可复现构建与交付。

Coroutines/Flow、DataStore 为后续优先方案，按阶段引入；Room 仅在实际需要时评估。不引入远端服务或独立认证。WorkManager 不是实时轮询方案，具体后台技术待 D 评估。

## Batch B 实际结构
- `ui/SeatAssistantApp.kt`：根界面保留 `SeatWebScreen` 存活，同时在其上叠放小型“监控”悬浮入口和全屏 `MonitorScreen`；进入监控时 WebView 仅隐藏不销毁，返回后页面状态保留。
- `ui/browser/SeatWebScreen.kt`：新增 `backEnabled`、`webViewActive` 参数；监控页打开时 WebView 不可见且不抢返回键。A 阶段网址、缩放、座位视图逻辑未变。
- `monitor/MonitorModels.kt`：`MonitorConfig`、单任务 `MonitorTask`、模式（当前仅 `NOTIFY_ONLY`）、状态（RUNNING/PAUSED/STOPPED）、暂停原因（USER/APP_RESTARTED）、模拟结果（AVAILABLE/UNAVAILABLE/UNKNOWN）。
- `monitor/MonitorRules.kt`：纯 Kotlin 校验：08:00–22:00、30 分钟粒度、开始早于结束、日期限今天至后天；今天开始时间必须严格晚于当前时刻；间隔 30–600 秒；日期切换时过期时段自动调整并尽量保持时长；Mock 查询目标匹配。
- `monitor/MockMonitorData.kt`：本地场馆/区域/座位样例，标记部分座位模拟可用/占用；不联网、不读取真实座位接口。
- `monitor/MonitorTaskStore.kt`：SharedPreferences + JSON 保存单任务配置、状态、暂停原因、上次查询时间与模拟结果；不保存 Cookie、Token 或账号信息。
- `monitor/MonitorController.kt`：单任务状态控制。启动/继续时执行一次确定性模拟查询；暂停、停止、删除与手动重新模拟；类加载时将遗留 RUNNING 归一为 PAUSED(APP_RESTARTED)。
- `ui/monitor/MonitorScreen.kt`：Compose 配置与任务卡 UI；日期/时段可选值随当前时间更新；运行中锁定配置；间隔 30 秒、60 秒、自定义 30–600 秒；显示 Batch B 本地模拟提示。

### Batch B 已确认产品规则
- 入口采用悬浮按钮，不改动已验收 WebView 默认界面。
- 单任务；最终支持“仅通知/自动预约”两种模式，B 只实现仅通知模式的配置与模拟展示，系统通知在 D、自动提交在 E。
- 切后台/锁屏继续运行属于 D 的目标；进程被系统回收或设备重启后不自动运行，重新打开显示暂停，由用户手动继续；登录失效暂停并通知，重新登录后手动继续。
- 首次启动后台监控再申请通知权限并引导电池白名单（D 实现）；B 不申请任何新权限。
- 查询间隔预设 30 秒、60 秒，自定义 30–600 秒，默认 60 秒；每次串行查询完成后等待间隔。真实查询接入前仍按学校允许范围执行。
- 通知只在“不可预约 → 可预约”状态变化时发出一次，持续可预约不重复通知（D 实现）。
