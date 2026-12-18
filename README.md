# SeatAssistant

重庆邮电大学图书馆座位预约助手（Android，个人使用）。原网站：https://zw.cqupt.edu.cn/ 。

当前阶段：P0（`p0-approved`）、Batch A 原站 WebView（`batch-a-approved`）、Batch B 原生监控界面/本地模拟（`batch-b-approved`）与 Batch C 真实只读查询（`batch-c-approved`）均已验收。用户已批准进入 Batch D 后台运行与通知。

## 当前能力（Batch A）
- 默认首页直接加载原网站，保留预约、签到、暂离、记录、收藏等网页原有流程。
- 仅以 HTTPS 加载页面：`zw.cqupt.edu.cn` 的 CAS 回调与前端认证回调若为 HTTP，会在加载前重写为同路径、同查询参数/片段的 HTTPS 地址；其他 HTTP 与所有非网页 scheme 仍被拦截，平台明文流量保持关闭，混合内容禁止加载，证书错误一律取消。
- 已移除 WebView 双指放大缩小。目标站采用浏览器式整页缩放：默认 80%，等效于把布局视口由 360 拓宽到 450 CSS px 后整体缩放 0.8，文字、图片、间距和换行共同重排；不修改远程站点文件。比例集中在 `PageZoom.kt` 的 `DEFAULT_PAGE_ZOOM_PERCENT`，可调范围 50–150%。
- 提供加载进度、网络/超时/HTTP/TLS/渲染异常提示与“重试”，支持网页历史返回。
- 仅使用 WebView 自身存储保存手动登录后的会话，不读取或导出 Cookie，不保存学号密码，不自动登录；WebView 数据不参与云备份和设备迁移。

真实只读查询将在 Batch C 接入，系统通知与后台运行在 Batch D，自动提交预约在 Batch E；当前均未启用。

## Batch B 已验收范围（`batch-b-approved`）
- 保留已认可的 WebView 原界面，在其上增加小型“监控”悬浮按钮，打开全屏原生监控页；返回时 WebView 页面与会话保持。
- 单任务配置：本地模拟图书馆/区域/座位号、今天/明天/后天、08:00–22:00 每 30 分钟时段、查询间隔 30 秒/60 秒/自定义 30–600 秒。
- 默认：明天、09:00–12:00、60 秒，座位首次必须明确选择。选择“今天”时只允许未来时段，过期时段自动调整并提示。
- 支持保存并启动、暂停、继续、停止、删除、重新模拟查询；显示状态、条件摘要、上次模拟查询时间与结果。
- 单任务配置和状态保存在本地；应用被终止或重新打开后，原运行任务转为“已暂停（应用重新打开）”，需手动继续。
- **当前仅为本地模拟**：不访问学校查询接口、不发送系统通知、不运行前台服务或后台定时轮询；查询间隔只保存，供后续后台批次使用。

## Batch C 已验收范围（`batch-c-approved`）
- 监控配置页的图书馆、区域、座位号改为真实只读数据：场馆与区域来自学校公开查询接口，座位列表按所选区域、日期、完整起止时间读取；保留 Mock 数据仅用于单元测试。
- 每次启动、继续或手动重查对目标区域执行一次串行 GET；按座位唯一 ID + 区域 + 座位号定位目标，不模拟点击、不导出 Cookie/Token、不发 POST、不提交预约。
- 判定与已核对的页面可选条件一致：`status=1` 且 `is_available=true`、类型为普通座位才报“可预约”；`is_available=false`、`status=0` 或其他非 1 状态报“不可预约”；缺字段、目标变化、长期专属座位资格未验证等报“状态未知”。
- 解析器只读取白名单字段，忽略响应中其他用户标识、预约标识等无关信息。
- 界面提供真实数据加载状态、失败重试、座位号搜索；断网/超时/TLS/限流/服务端/格式异常均有明确提示，登录失效预留 `AUTH_REQUIRED` 处理。
- Batch B 保存的旧版本地模拟任务会被识别并提示“不兼容”，需手动删除后才能用真实数据重新创建；不会当作真实任务继续运行。
- 当前仍不发送系统通知、不进行后台周期轮询、不自动提交预约；间隔值仍只保存供 Batch D 使用。

## 本地构建（Windows）
在包含 `gradlew.bat` 的现有工程根目录执行：

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Debug APK 预期路径：`app/build/outputs/apk/debug/app-debug.apk`。使用 Android Studio Run 或本地 ADB 安装。保留现有 SDK、JDK、依赖和 `local.properties`，不要因 P0 主动升级。

本地检查：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
.\gradlew.bat :app:lintDebug --console=plain
```

## 文档
- [需求与边界](docs/REQUIREMENTS.md)
- [架构与基线](docs/ARCHITECTURE.md)
- [开发进度与验收](docs/PROGRESS.md)

DeepSeek Harness 主开发智能体负责工程实现、构建、测试与版本管理；用户负责必要决策、手动统一身份认证及真机验收。不在真机上自动登录、提交或取消真实预约。每批经用户验收后才提交稳定版本并打标签。禁止将密码、Cookie、Token、原始 HAR 或签名文件纳入交付和版本库。
