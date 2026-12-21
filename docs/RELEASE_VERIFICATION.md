# SeatAssistant 1.0.0 最终构建与验证记录

日期：2026-12-19（Asia/Shanghai）

## 版本

- `applicationId = dev.csyverse.seatassistant`
- `versionCode = 2`
- `versionName = "1.0.0"`
- `compileSdk = 37`、`targetSdk = 37`、`minSdk = 26`
- 未新增或升级 Gradle 依赖。

## 构建命令

在项目根目录使用仓库自带 Gradle Wrapper，离线环境可加 `--offline`：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --console=plain --offline
.\gradlew.bat :app:assembleRelease --console=plain --offline
```

Release 默认输出未签名 APK：

```text
app/build/outputs/apk/release/app-release-unsigned.apk
```

本地签名示例（密钥库必须在仓库外，不能提交）：

```powershell
$apksigner = "D:\Android\Sdk\build-tools\36.0.0\apksigner.bat"
& $apksigner sign --ks "$env:USERPROFILE\.android\debug.keystore" `
  --ks-key-alias androiddebugkey `
  --in app/build/outputs/apk/release/app-release-unsigned.apk `
  --out app/build/outputs/apk/release/app-release-signed.apk
& $apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release-signed.apk
```

## 最终产物

| 产物 | 大小（字节） | 构建时间 | SHA-256 |
|---|---:|---|---|
| 调试验证包 `app/build/outputs/apk/debug/app-debug.apk` | 11,926,404 | 2026-12-19 13:25:38 | `808092D90531E2F518DB6713DC4B3B5A5F8A14D29D0272D0C76095474444654E` |
| 未签名发布包 `app/build/outputs/apk/release/app-release-unsigned.apk` | 7,981,504 | 2026-12-19 13:25:43 | `650D97EBC6FB5DB89D5A9310E06D8152DE0594592989AD1FB29E0C157C82603B` |
| 最终签名发布包 `app/build/outputs/apk/release/app-release-signed.apk` | 7,998,679 | 2026-12-19 13:25:46 | `3A393569F396408801C574197CA813E2FA044EF072BF829E24D8BB5FF83CF0F0` |

最终签名包已安装到真机；从设备回拉已安装 APK 计算的 SHA-256 为：

```text
3A393569F396408801C574197CA813E2FA044EF072BF829E24D8BB5FF83CF0F0
```

与本地签名产物一致。系统包信息确认 `versionCode=2`、`versionName=1.0.0`，包 flags 不含 `DEBUGGABLE`。

## 签名说明

- 最终签名发布包使用本机开发环境已有的 Android Debug 证书签名，`apksigner verify` 通过 APK Signature Scheme v2/v3；证书主题为 `C=US, O=Android, CN=Android Debug`。
- 该证书与之前真机验收的调试包同签名，因此 `adb install -r` 可从调试验收包直接升级到正式包并保留任务、WebView 登录状态与权限。
- 此本地开发证书仅适用于个人侧载。若将来公开发布或长期分发，应在仓库外生成并妥善备份专用 release 密钥，再重新签名；不要将密钥库、密码或签名文件提交到 Git。
- R8/资源压缩的初始实验配置已关闭，原因见下。关闭后发布包仍为非 debuggable 的正式构建，只是保留未混淆字节码，文件体积约 8 MB。

## 发布构建问题与修复

- 首次启用工程原有的实验性 `optimization { packageScope = ... }` 配置构建发布包后，包可安装但启动立即崩溃：
  ```text
  FATAL EXCEPTION: main
  java.lang.RuntimeException: Unable to get provider androidx.startup.InitializationProvider
  Caused by: java.lang.IllegalAccessError:
  Class kotlin.collections.d extended by class ri is inaccessible
  ```
- 该问题是 R8 优化/包范围重写与 Kotlin/AndroidX 启动组件的运行时兼容问题，不是业务代码或签名问题。
- 修复：在 `app/build.gradle.kts` 的 release 构建类型关闭优化（`isMinifyEnabled = false`、`isShrinkResources = false`），保留无混淆正式构建。
- 重建并重新签名后，在 V2426A / Android 17 真机覆盖安装成功：
  - 启动无 FATAL，进程保持运行，`versionName=1.0.0`；
  - WebView 正常加载原站首页，原有手动登录会话仍在；
  - 原生“监控”悬浮按钮可打开监控页，原用户任务（PAUSED、自动提交预约模式、W-Z5089、12月19日12:00–22:00、每1秒）完整保留；
  - 监控服务未被测试启动；未进行会新增真实预约的测试；
  - 界面开发阶段标语已替换为面向用户的“使用说明”，旧模拟任务提示也去除批次号。

## 自动化验证

- 单元测试：7 个套件 **51 项全部通过**，0 failures / 0 errors / 0 skipped。
  - BrowserError 4、PageZoom 2、WebNavigationPolicy 8、模板 1；
  - MonitorRules 16、MonitorSchedule 5、RemoteSeatParser 6、ReservationBooking 9。
- 新增 `HTTP_ERROR` 分类测试：HTTP 302/304 归为 `Failed(HTTP_ERROR)`，不会误报预约成功；对应界面文案更新为“预约接口返回非预期 HTTP 状态（如重定向），结果未知”。
- Lint：**0 errors、13 warnings**，与已验收 D/E 基线相同，无新增告警。
- 代码/文档中无真实密码、Cookie、Token、HAR 或签名密钥；`.idea/vcs.xml` 已加入 `.gitignore`，不纳入提交。

## 真机最终状态

- 安装包：最终签名发布包 `1.0.0 (2)`。
- 当前设备上的应用停留在原生监控页，原用户任务完整保留且处于暂停状态；`MonitorService` 未运行。
- 测试期间未创建新的服务器预约；E 阶段两次真实测试预约均已在开始前取消，服务器活动预约数为 0（E 验收记录）。
- 发布构建验证只执行启动、页面加载、会话与本地任务保留检查，未修改用户预约数据。

## 用户验收建议

1. 打开应用确认“我的/应用信息”版本显示 1.0.0，原站 WebView 与登录仍正常。
2. 点击“监控”，确认原任务保留；如需要可手动继续使用。
3. 检查最终包能启动、切后台、收到通知；自动预约模式逻辑与 E 相同，但如进行真实测试必须遵守每次成功预约在开始前取消的规则。
4. 如无问题，验收 Batch F；随后我提交收尾改动并创建 `batch-f-approved`。
