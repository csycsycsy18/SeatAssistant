# 架构与 P0 工程基线

## 实际源码配置
依据 `SeatAssistant.zip` 静态检查：Gradle 9.6.0（wrapper 配置含 SHA-256）、AGP 9.5.3、Kotlin Compose 插件 2.2.10、Compose BOM 2026.02.01、Daemon toolchain 25、Java 源码/目标 11。Core KTX 1.10.1、Activity Compose 1.8.0、Lifecycle Runtime KTX 2.6.1、JUnit 4.13.2。

单模块 `:app`；namespace/applicationId `dev.csyverse.seatassistant`；compileSdk 37、targetSdk 37、minSdk 26；versionName 1.0、versionCode 1。保持原构建配置和依赖。模板测试仅有加法断言和包名断言。

入口 `MainActivity.kt`：ComponentActivity + enableEdgeToEdge + Compose Scaffold + Greeting。主题文件在 `ui/theme`。Manifest 有导出的 Launcher Activity，无显式权限、后台服务或自定义 receiver；allowBackup=true，备份规则为模板。P0 不修改这些文件。

## 规划
- A：Compose + AndroidView/WebView；原站默认首页，手动登录、正常导航、返回、加载与异常。仅加入所需 INTERNET 权限；设计 HTTPS 导航边界，未知 SSO 跳转在真机核实，禁止忽略 SSL 错误。启用站点所需 JS/DOM storage，避免 JS bridge、文件访问和高风险权限；会话保存在 WebView 自身存储，不导出 Cookie，排除敏感会话备份/设备迁移。原生监控功能不在 A 实现。
- B：原生配置与任务控制，使用本地模拟数据，校验目标日期和完整时段。
- C：座位模型与 provider/repository，解析及业务测试，获许可后才接真实数据。
- D：合规后台执行与通知，处理断网、登录失效、超时、失败及显式停止。遵守 Android 系统限制；不保证无限锁屏保活。
- E：暂缓自动预约；学校许可与正常提交机制确认前不实现。
- F：UI、稳定性、可复现构建与交付。

Coroutines/Flow、DataStore 为后续优先方案，按阶段引入；Room 仅在实际需要时评估。不引入远端服务或独立认证。WorkManager 不是实时轮询方案，具体后台技术待 D 评估。
