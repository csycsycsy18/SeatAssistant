# 开发进度

更新时间：2026-12-21。当前分支 `main`；P0/A/B/C/D/E/F 均已验收并打标签。Batch G 零点自动预约后天座位开始实现。

| 阶段 | 状态 | 验收 |
|---|---|---|
| P0 | 已验收（`p0-approved`） | 工程基线、文档与本地构建；用户已确认完成 |
| A | 已验收（`batch-a-approved`） | 用户真机确认当前界面满意、各项功能正常；CAS 回跳、座位图、整页 80% 缩放、登录与正常操作均通过 |
| B | 已验收（`batch-b-approved`） | 用户确认通过；悬浮入口、原生配置、日期/时段校验、单任务启停/暂停/继续/删除、本地模拟与持久化通过 |
| C | 已验收（`batch-c-approved`） | 用户确认通过；真实目录与只读查询、严格解析、108 样本/时间边界/未知状态/异常响应测试、页面结果对照 |
| D | 已验收（`batch-d-approved`） | 前台服务/常驻通知/周期节拍/提醒/权限引导/停止/到期自动停止/可选1秒高频已由用户验收 |
| E | 已验收（`batch-e-approved`） | 仅通知/自动预约双模式、正常提交、服务器确认、失败安全暂停；两次成功预约均已在开始前取消，用户已验收 |
| F | 已验收（`batch-f-approved`） | 版本1.0.0、UI整理、51项单测、Lint、R8发布崩溃修复、正式签名包、使用/发布说明；用户已验收 |

## 验收记录
- 2026-12-17：用户确认 Batch A 当前界面满意、各项功能正常。验收依据包含校园网手动统一认证、座位视图显示与详情交互、浏览器式整页 80% 缩放及正常网页操作。
- Batch A 稳定版本已提交并创建 `batch-a-approved`；最终验收 APK 为 11,745,126 字节，SHA-256 `EAD2DF64A4E70B1725EC60F8179D1371F17E8D821125037AF908008926B6F855`。
- 下一批次 Batch B：原生监控配置、任务列表/控制与本地模拟数据，不接真实查询接口、不发系统通知、不提交预约。
- 2026-12-17：用户确认 Batch B 已验收。Batch B 稳定版本已提交并创建 `batch-b-approved`；验收 APK 为 11,866,586 字节，SHA-256 `13FC1301DD285912D8B49F06461A618343D356D23C6B8169C9DBE0F5D621084D`。
- Batch C 待实施：真实只读查询与准确性校验；按用户要求当前不进入开发。
- 2026-12-18：用户确认 Batch C 已验收并批准进入 Batch D。Batch C 稳定版本已提交并创建 `batch-c-approved`；验收 APK 为 12,006,050 字节，SHA-256 `851A75F4FC96E2E8623558910C7E0F69F9AB3D66E943DB885DA1DA9679AC7015`。
- 2026-12-18：Batch D 已实现并完成真机核心验证，待用户安装最终 APK 验收后提交并创建标签。
- 2026-12-18：用户确认 Batch D 已审查并批准进入 Batch E；Batch D 已提交并创建 `batch-d-approved`，验收 APK SHA-256 `5EED23CBD848AF49E8FCEE309CED9321BEEB85AC4CC9F769906AB6912EF3098E`。
- 2026-12-18：用户说明账号当前无有效预约，授权进入 Batch E 实际预约测试，并要求每次成功预约后须在预约开始前取消才可下一次测试。已完成两次成功自动预约并均在开始前取消，服务器核对活动预约数回到0。
- 2026-12-19：用户确认已验收 Batch E，并批准进行 Batch F。E 已提交并创建 `batch-e-approved`。
- 2026-12-19：Batch F 收尾完成，最终1.0.0签名发布包已安装真机并保留用户原任务；等待用户验收后提交并创建 `batch-f-approved`。
- 2026-12-21：用户确认验收 Batch F，并批准将零点自动预约后天座位作为 Batch G 实施。

## P0 基线（已验收）
- 工作区：`C:\Users\26979\Projects\SeatAssistant`；`main` 基线 `b67c950 chore: establish P0 project baseline`，含标签 `p0-approved`。Batch A 开始前工作树干净。
- 实际环境：Windows；`java` 为 Temurin OpenJDK 21.0.11；Android SDK `D:\Android\Sdk`；ADB 1.0.41（37.0.3）。`adb devices -l` 在 Batch A 验证时无已连接设备，因此未安装 APK，也未执行任何真机操作。
- P0 已有 Debug APK（构建时间 18:25）；Batch A 不修改 Gradle、Gradle wrapper、版本目录、minSdk/targetSdk/compileSdk 或依赖版本。

## Batch A 实施记录（待用户验收）

### 实际改动
- 修改 `app/src/main/java/dev/csyverse/seatassistant/MainActivity.kt`：移除模板 Greeting，接入原站网页界面；启用 Cookie 接受，并在 `onStop` flush WebView 会话。
- 新增 `app/src/main/java/dev/csyverse/seatassistant/ui/browser/SeatWebScreen.kt`：原站 WebView、加载进度、错误页与重试、返回键、生命周期、渲染进程退出重建。
- 新增 `app/src/main/java/dev/csyverse/seatassistant/browser/WebNavigationPolicy.kt`、`BrowserError.kt` 及对应单测。
- 修改 Manifest：新增 `INTERNET`，禁用明文流量，声明屏幕/键盘配置变化由 Activity 处理（保持旋转时 WebView 实例）。
- 修改字符串资源与两份备份/提取规则：新增错误/重试/HTTPS 提示；排除 `app_webview` 的云备份与设备迁移。
- 未改依赖、主题、版本号、包名、Gradle 配置；未实现监控任务、后台查询、通知或自动预约。

### 已执行验证
- 命令：`.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`，退出成功，`BUILD SUCCESSFUL in 57s`。
- 单元测试：3 个套件共 9 项，失败 0、错误 0、跳过 0。新增 8 项覆盖 HTTPS 导航策略与错误码分类，原模板 1 项仍通过；属于 JVM 本地测试，不是真机或真实网站测试。
- 初次构建 APK（已被下方修复包取代）：`C:\Users\26979\Projects\SeatAssistant\app\build\outputs\apk\debug\app-debug.apk`，12,190,978 字节，SHA-256 `06F490B4DE96264BCE67A803E841B8AD6C308DEB9B958A116425547851253F2D`。
- 命令：`.\gradlew.bat :app:lintDebug --console=plain`，退出成功，`BUILD SUCCESSFUL`；结果 0 errors、13 warnings，无新增代码告警。告警包括既有模板冗余 label/未使用资源、依赖有更新版本提示（按约束未升级），以及 Gradle 缓存中 lifecycle lint 自定义检查因 API 不兼容被跳过（`ObsoleteLintCustomCheck`）。
- APK 元数据核对：包名 `dev.csyverse.seatassistant`，versionCode 1 / versionName 1.0，compileSdk/targetSdk 37，仅申请 `INTERNET`（另有系统自动生成的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`），Launcher 为 `MainActivity`。
- `adb devices -l` 无设备，以下事项**未执行**：真机安装、校园网打开、手动统一身份认证、会话恢复、真实网络错误/证书错误触发、旋转与返回键验证。

### 待真机验收
1. 连接校园网，在 Android Studio 运行或安装上述 Debug APK；首次打开应显示原站首页/登录页。
2. 手动完成统一身份认证，确认首页与预约、签到、暂离、记录、收藏等正常网页流程可用；不提交测试预约。
3. 进入下级页面后按系统返回键应返回网页上一页；回到首页后再按应退出/进入系统返回行为。
4. 旋转屏幕或切到后台再回来，当前页面不应因 Activity 重建回到首页。
5. 关闭应用（从最近任务划掉）后重新打开，预期回到原站首页且仍处于已登录状态；实际是否恢复登录由网站 Cookie 决定，需真机确认。
6. 可在关闭网络后尝试打开/刷新页面，应显示网络错误与“重试”；恢复校园网后重试应恢复。HTTPS 拦截与证书错误由代码保证，不在真机上故意绕过证书校验。
7. 如实反馈设备型号、Android/WebView 版本、是否出现登录循环或页面异常。未知 SSO 若使用非 HTTPS、自定义 scheme 或依赖被禁用的第三方能力，可能需在验收后针对实际行为调整。

### 已知限制与回退
- 为兼容未确认的 SSO 域名，当前所有合法 HTTPS 顶层导航均保留在无 JS bridge 的 WebView 中；并非只白名单 `cqupt.edu.cn`。
- 进程被杀后从首页重新加载；仍依赖 WebView Cookie 持久化恢复会话。未做自动登录、Cookie 导出或后台常驻。
- Batch A 尚未提交。用户验收通过后才提交稳定版本并创建 `batch-a-approved`；如需回退，恢复 `p0-approved` 基线并移除 Batch A 新增源码/测试文件即可（尚未执行）。
- 工作区出现未暂存的 `.idea/vcs.xml`（IDE 自动生成的 Git 映射），不属于 Batch A 改动；已从暂存区移出，未删除该文件。

## Batch A 真机问题修复：CAS HTTP 回跳（2026-12-17，待复测）

### 原因与公开流程证据
- 用户真机手动登录后出现“为保障安全，仅允许打开 HTTPS 页面”，验收停在登录步骤。
- 检查公开登录入口 `https://zw.cqupt.edu.cn/api/auth/cas/login?client=mobile`：响应 `302` 到 `https://ids.cqupt.edu.cn/authserver/login?service=http%3A%2F%2Fzw.cqupt.edu.cn%2Fapi%2Fauth%2Fcas%2Fcallback%3Fclient%3Dmobile`，即 CAS 配置的 `service` 是明文 HTTP。
- 无票据探测：HTTP 回调返回 `301` 到同路径 HTTPS；HTTPS 回调返回 `302` 到 `http://zw.cqupt.edu.cn/#/auth/callback?cas_error=...`。公开前端 `CasCallback` 代码通过 `/#/auth/callback` 的 `code` 参数调用 `/auth/cas/exchange`。
- 初次实现的 `isAllowedInApp()` 只接受 HTTPS，因此 CAS 回跳在 `shouldOverrideUrlLoading` 被取消并弹提示；并非账号、票据或 TLS 校验失败。

### 修复实现
- `WebNavigationPolicy.kt` 改为 `Allow` / `RewriteToHttps` / `Block` 三种结果。
- 仅当 `scheme=http`、主机精确为 `zw.cqupt.edu.cn`（忽略大小写）、端口为默认或显式 80、无 userinfo，且路径为 `/api/auth/cas/callback` 或根路径下 fragment 路由为 `/auth/callback`（可带查询）时才重写。
- 重写使用 `URI.rawPath`、`rawQuery`、`rawFragment` 原样拼接为 `https://zw.cqupt.edu.cn...`，不重新编码一次性票据/授权码。
- `SeatWebScreen.shouldOverrideUrlLoading` 对主页面重写结果直接调用 `view.loadUrl(HTTPS 地址)` 并取消原 HTTP 导航；其他拦截行为不变。Manifest 仍 `usesCleartextTraffic=false`，未新增明文豁免、未改 SSL 校验、未增加依赖。
- 公开前端回调脚本只读取并确认了路由与字段，不采集登录凭证；工程未保存任何票据、Cookie 或原始 HAR。

### 已执行验证
- 命令：`.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`，成功，`BUILD SUCCESSFUL in 6s`。
- 单元测试：3 个套件共 13 项，失败 0、错误 0、跳过 0。导航策略测试增至 8 项，新增覆盖 CAS HTTP 回调重写、原始 `%2B/%2F/%3D` 查询编码保持、`#/auth/callback` fragment 保持、大写主机与默认端口、非认证路径/非默认端口/userinfo/其他主机仍拦截。
- 命令：`.\gradlew.bat :app:lintDebug --console=plain`，成功，`BUILD SUCCESSFUL in 33s`；仍为 0 errors、13 warnings，无新增代码告警。
- 修复包：`C:\Users\26979\Projects\SeatAssistant\app\build\outputs\apk\debug\app-debug.apk`，11,745,126 字节，构建时间 2026-12-17 18:59:22，SHA-256 `39874610425A306C4FA3D9C032A349C814D099798BE60EAFF0FB966A97C88C9A`。元数据核对仍为原包名、versionCode 1 / versionName 1.0、minSdk 26 / targetSdk 37 / compileSdk 37、Launcher `MainActivity`、仅显式申请 `INTERNET`。
- 设备已连接（`10AF732GYY0052K`），执行 `adb install -r app\build\outputs\apk\debug\app-debug.apk`，手机端返回 `Failure [INSTALL_FAILED_ABORTED: User rejected permissions]`，因此**新包尚未安装成功，未执行真机复测**。

### 复测步骤
1. 在手机上允许安装更新，或直接在 Android Studio 点 Run；保留现有应用数据即可，不需要先卸载。确认安装的是 18:59:22 生成的修复包。
2. 连接校园网，打开应用，手动完成统一身份认证。预期不再出现 HTTPS-only 提示，CAS 回调及前端 `/auth/callback` 在应用内转为 HTTPS 加载并进入原站。
3. 若仍停在登录或出现提示，请反馈看到的文字和所在步骤；如需继续定位，仅采集脱敏后的 scheme/host/path，不提供 ticket、code、Cookie 或密码。
4. 登录成功后继续原验收清单：预约/签到/暂离/记录/收藏页面正常，返回键、旋转/后台恢复、划掉重开后的会话恢复、断网错误与重试。

### 尚未验证的风险
- 真实 CAS 票据经 WebView 升级为 HTTPS 后能否一次完成交换尚未由真实登录验证；公开端点已证明 HTTPS 回调存在，但最终以用户真机复测为准。
- 若失败，备选方案才考虑仅对 `zw.cqupt.edu.cn` 认证路径做窄范围明文豁免；该方案需要用户决策，目前未实施。
- 修复后仍不包含自动登录、后台监控、真实查询、通知或自动预约；无新增依赖、版本或权限。

## Batch A 真机问题修复 2：座位视图空白与页面缩放（2026-12-17；缩放部分已被下一节取代）

> 说明：本节的双指缩放设置已被下一节“浏览器式整页缩放”取代；座位视图的 `100vh=0` 高度兼容修复继续保留。

### 用户反馈与真机定位
- 用户反馈：CAS 修复后登录及其他页面均正常，但“选择座位”界面不显示座位视图；同时希望页面可以缩小一些。
- 真机环境：vivo V2426A，Android 17 / SDK 37，WebView `158.0.8127.94`，物理屏 1260×2800、密度 560（CSS 视口约 360×800），已连接 ADB。仅通过调试端口读取应用自身 WebView 的 DOM/布局尺寸，未读取 Cookie、localStorage 值、账号或密码。
- 真机实测：`window.innerHeight=740`、`document.documentElement.clientHeight=740`，但插入测试元素得到 `height:100vh/dvh/svh/lvh` 和 `1vh` 均为 0px；`100vw=360px`，高度媒体查询 `(height:740px)` 为 false。这说明此 WebView 的 CSS 高度视口单位为 0，不是座位数据或背景图加载失败。
- 座位数据已取到：DOM 中 `.device-marker` 108 个，背景图 `complete=true`、`naturalWidth=1621`、`naturalHeight=3009`，无 Console/Page 错误；但 `.mobile-shell` 计算高度仅 235px、`.reserve-step-content` 171px，关键 `.map-container` 高度 0px。其父 `.seat-map` 60.9px 只容纳图例 53px，座位层虽存在且已加载，却被 `.map-container { overflow:hidden }` 裁掉，因此视觉上看不到座位。
- 额外核对：在隔离的无登录 Playwright Chromium 中以同视口、同 UA 模拟公开接口数据时，该页面 100vh 正常（地图容器约 565px），说明问题来自真机 WebView 的视口高度单位异常，不是原站数据缺失。

### 修复实现
- `SeatWebScreen.kt` 配置 WebView：`useWideViewPort=true`、`loadWithOverviewMode=true`、`supportZoom=true`、`builtInZoomControls=true`、`displayZoomControls=false`，首次 `loadUrl` 延迟到 WebView 附着且完成布局后。
- 仅对 `zw.cqupt.edu.cn` 的 `onPageFinished` 注入幂等兼容脚本（不注入 SSO 页面、不修改远程站点文件）：
  - 将目标页 viewport 改为 `width=device-width, initial-scale=1.0, minimum-scale=0.25, maximum-scale=5.0, user-scalable=yes`。
  - 把真实 `window.innerHeight` 写入 `--seat-assistant-vh`，注入样式仅覆盖 `body`、`.mobile-shell` 的最小高度和 `.reserve-seat-page .reserve-step-content` 的 `calc(var(--seat-assistant-vh) - 64px)`；监听 `resize` 与 `visibilitychange` 更新。
- `MainActivity` 仅对 debuggable 构建启用 WebView DevTools，release 不启用；增加 `isTargetSite()` 及对应单元断言。
- 未改远程站点、依赖、版本、权限、SSL/HTTPS/明文策略、备份规则；未新增自动登录或预约逻辑。

### 真机与本地验证
- 最终包 `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain` 成功（`BUILD SUCCESSFUL in 3s`）；3 个 JVM 套件 13 项仍全部通过，0 失败。
- 最终 `.\gradlew.bat :app:lintDebug --console=plain` 成功（32s），仍 0 errors、13 warnings（无新增代码告警）。
- 最终 APK 已通过 `adb install -r` 安装成功（保留应用数据），从设备回拉的已安装 base APK SHA-256 与本地构建一致。
- 应用进程重启后打开首页：标题“首页 - 图书馆座位预约”、存在站点会话标记（只检查布尔，不输出值）、兼容脚本已注入；`--seat-assistant-vh=740px`，目标页 viewport 已生效。
- 在真机 WebView 内只读进入 `#/reserve-seat?venue_id=1&region_id=23&date=2026-12-18&start_time=09:30&end_time=10:30` 后实测：`.mobile-shell` 高 740px；`.reserve-step-content` 高/最小高 676px；`.seat-map` 高 566px；`.seat-map-visualization` 高 558px；`.map-container` 高 505px（修复前 0px）；108 个座位标记存在且背景图已加载。多个座位标记处于地图可视范围内。
- 真机截屏的座位地图区域（物理像素约 1140×1750）含 25,740 种颜色，RGB 标准差约 47/43/56，非空白灰色背景；结合 DOM 尺寸与 108 个标记确认座位视图已实际绘制，不只是 DOM 存在。
- 只读交互验证：点击一个当前在可视区内的可预约座位标记，打开并关闭了座位详情弹窗（显示确认按钮）；全程未触发任何非 GET 的 `/api/` 请求，未提交、取消或修改任何预约。测试时选择的日期/区域仅用于读取；未改变真实预约状态。
- 缩放：真机读取到目标页 viewport 已改为 `minimum-scale=0.25, maximum-scale=5.0, user-scalable=yes`，WebSettings 配置已在最终包中；尝试用 CDP 合成捏合手势未在 WebView 生效/超时，因此双指实际缩小感受仍需用户手动验收，不能记作已由真机手势验证。

### 当时的验证包（已被下一节取代）
- 路径：`C:\Users\26979\Projects\SeatAssistant\app\build\outputs\apk\debug\app-debug.apk`
- 大小：11,773,444 字节；构建时间：2026-12-17 19:28:25
- SHA-256：`BFBFC3A80847ADBA82F143744B241D8266DCEB7583CA7816CAE67BD898609544`
- 已安装到 `10AF732GYY0052K`，设备端安装包哈希与本地一致。当前应用留在已打开的只读座位选择页，可直接查看。

### 请用户验收
1. 查看当前已打开的文峰图书馆 5FA 座位页：应看到楼层底图和座位图标、图例、缩放按钮；拖动和地图右侧的加减缩放应可操作，点击座位可打开详情，不点击“确认预约”。
2. 用双指在普通页面（如首页或座位列表外的区域）捏合缩小，确认可缩到比默认更小的范围；双指放大再恢复到正常大小。若座位图区设置了 `touch-action:none`，双指页面缩放应在非地图区域进行，单指/地图按钮用于地图自身缩放。
3. 旋转屏幕/切到后台回来，确认布局不塌陷、页面不丢；关闭应用重新打开，确认回到首页且会话保持已登录。
4. 继续此前未完成的返回键、断网错误与重试等 A 阶段验收；请反馈缩放是否达到预期及任何异常。若希望缩得更小，可再调整 `minimum-scale` 下限。

## Batch A 页面缩放方式修正：浏览器式整页缩放（2026-12-17）

### 需求澄清
- 用户明确：需要的不是双指放大/缩小，而是桌面浏览器 `Ctrl + 鼠标滚轮` 那样的整页缩放；原因是默认排版文字显得紧凑。原先的 WebView 双指缩放可以移除。
- 结论：上一节的 `user-scalable=yes`、`minimum-scale=0.25`、`maximum-scale=5.0` 和原生缩放开关全部撤销；“座位视图高度兼容”保留。

### 最终实现
- 新增 `browser/PageZoom.kt`：`DEFAULT_PAGE_ZOOM_PERCENT=80`，允许范围 50–150，提供归一化函数与 2 项单元测试。调整比例只需改这一常量后重新构建；若以后需要手机上随时可调，可再接原生加减控制。
- `SeatWebScreen` 关闭 `supportZoom`、`builtInZoomControls`，不再启用双指缩放。
- 目标站兼容脚本中的缩放逻辑改为“布局视口重排 + 整体缩放”：
  - `layoutWidth = round(physicalWidth / (percent / 100))`，`initial-scale=minimum-scale=maximum-scale=percent/100`，`user-scalable=no`。
  - 例如 360px 物理宽度、80%：布局宽度 450 CSS px，视觉缩放 0.8；站点 `.mobile-shell` 的 `max-width:430px` 因此取 430 CSS px（视觉约 344px），正文 16 CSS px 视觉约 12.8px，文字、间距、图片和换行一起重排。
  - 高度兼容变量 `--seat-assistant-vh` 改为使用缩放后的真实 `window.innerHeight`；默认 80% 时逻辑高度 925px，乘 0.8 正好对应 WebView 的实际 740px 高度，座位页弹性高度继续有效。
  - 保留运行时 JS 接口 `window.__seatAssistantSetPageZoom(percent)` / `window.__seatAssistantGetPageZoom()`；当前未添加悬浮按钮或设置页，默认每次加载应用 80%。

### 真机验证（V2426A / Android 17 / WebView 158）
- 最终包已通过 `adb install -r` 安装，设备回拉 APK 的 SHA-256 与本地一致；保留现有登录会话。
- 默认 80% 真机读数：
  - 首页：`outerWidth×outerHeight=360×740`，`innerWidth×innerHeight=450×925`，`visualViewport.scale=0.8`；目标 viewport 为 `width=450, initial-scale=0.8, minimum-scale=0.8, maximum-scale=0.8, user-scalable=no`；`.mobile-shell` 宽 430 CSS px（100% 时为 360px）；`--seat-assistant-vh=925px`。
  - 座位页：`.mobile-shell` 430×925，`.reserve-step-content` 430×861，`.seat-map` 410×751，`.map-container` 402×690.1，108 个座位标记；截图地图区域约 214 万物理像素含 28,805 种颜色、RGB 标准差约 53/52/63，确认整页缩放后座位视图仍正常绘制。
  - 80% 下点击一个可视的可预约座位，成功打开并关闭详情弹窗；全程无非 GET `/api/` 请求，未改变预约。
- 调整能力实测：在真机页面内调用 `window.__seatAssistantSetPageZoom(100)` 后，`innerWidth×innerHeight` 回到 360×740、`visualViewport.scale=1`、viewport `width=360/initial-scale=1`、`--seat-assistant-vh=740px`、`.map-container` 高 505.1px；再调用 `(80)` 恢复 450×925、scale 0.8、地图高 690.1px。证明原生层以后可直接调用接口实现按档缩放，不需要重载页面。
- 未进行真实双指手势回归；当前元数据与 WebSettings 均明确禁用缩放，旧的捏合放大/缩小功能已移除。
- 最终本地验证：`:app:testDebugUnitTest :app:assembleDebug` 成功；4 个 JVM 套件共 15 项全部通过（BrowserError 4、WebNavigationPolicy 8、PageZoom 2、模板 1），0 失败；Lint 成功，0 errors、13 warnings（无新增告警）。

### 最终 APK（页面缩放修正版）
- 路径：`C:\Users\26979\Projects\SeatAssistant\app\build\outputs\apk\debug\app-debug.apk`
- 大小：11,745,126 字节；构建时间：2026-12-17 19:38:47
- SHA-256：`EAD2DF64A4E70B1725EC60F8179D1371F17E8D821125037AF908008926B6F855`
- 已安装到真机并核对哈希一致；应用当前停在默认 80% 的只读座位选择页。

### 如何调整缩放与验收
1. 当前默认 80%。若要改为其他比例，只需调整 `app/src/main/java/dev/csyverse/seatassistant/browser/PageZoom.kt` 中的 `DEFAULT_PAGE_ZOOM_PERCENT`（建议 75–90，允许 50–150），然后重新构建；或直接告知目标百分比由主开发智能体修改。若希望手机上随时加减，可另行确认添加原生缩放按钮。
2. 真机查看首页、预约流程页面与座位选择页：文字、图片、间距是否按 80% 整体缩小并重新排版；如仍觉得过大/过小，反馈目标百分比（例如 75%、85%、90%）。
3. 确认双指不再改变页面大小，滚动、按钮点击、网页地图自身的单指拖动与右侧地图缩放按钮仍正常。
4. 继续旋转/后台恢复、关闭重开后的会话保持、返回键、断网错误重试等完整 Batch A 验收。

## Batch B 实施记录：原生监控界面、单任务控制与本地模拟（2026-12-17，已验收 `batch-b-approved`）

### 范围与用户确认
- 用户确认 Batch A 验收并标记 `batch-a-approved` 后，逐项确认：悬浮入口 A；单任务；最终可选“仅通知/自动预约”，先做仅通知；后台规则为切后台/锁屏继续、进程被回收/重启后暂停并手动继续；登录失效暂停并通知；接受通知权限与后台高耗电白名单引导；查询间隔 30/60/自定义，**自定义上限 600 秒**、下限建议 30 秒；日期/时段可选且今天仅未来时段；判断方式为原站同一份数据源而非模拟点击。
- Batch B 仅交付原生 UI、本地模拟数据、校验和单任务状态管理。真实查询/通知/后台前台服务/自动提交分别留到 C/D/E，B 不申请新权限。

### 实际新增/修改
- 修改 `MainActivity.kt`：入口改为 `SeatAssistantApp()`。
- 修改 `ui/browser/SeatWebScreen.kt`：增加 `backEnabled`、`webViewActive`，仅控制返回键与可见性；A 的 URL/缩放/座位兼容逻辑不变。
- 新增 `ui/SeatAssistantApp.kt`：WebView 保持存活，叠放小型“监控”悬浮按钮与全屏监控页；返回网页不丢页面。
- 新增 `monitor/MonitorModels.kt`、`MonitorRules.kt`、`MockMonitorData.kt`、`MonitorTaskStore.kt`、`MonitorController.kt`。
- 新增 `ui/monitor/MonitorScreen.kt`：完整原生配置与任务卡界面。
- 新增 `test/.../monitor/MonitorRulesTest.kt`：13 项日期、时段、间隔、自动调整与 Mock 匹配测试。
- 未改 Gradle、依赖、Manifest 权限、包名、版本号或备份规则；未接任何真实查询/POST、通知或后台服务。

### 已执行本地验证
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`：成功，最终 `BUILD SUCCESSFUL in 3s`。
- JVM 单测 5 个套件共 **28 项**全部通过：BrowserError 4、PageZoom 2、WebNavigationPolicy 8、模板 1、MonitorRules 13；0 失败/错误/跳过。
- `.\gradlew.bat :app:lintDebug --console=plain`：成功（约 35s），0 errors、13 warnings（无新增告警；修复了初版 2 条 SharedPreferences KTX 建议）。
- 最终 APK：`C:\Users\26979\Projects\SeatAssistant\app\build\outputs\apk\debug\app-debug.apk`，11,866,586 字节，构建时间 2026-12-17 20:13:28，SHA-256 `13FC1301DD285912D8B49F06461A618343D356D23C6B8169C9DBE0F5D621084D`。已 `adb install -r` 成功，设备回拉哈希与本地一致。

### 真机操作验证（V2426A / Android 17）
1. 安装后首页仍为已验收 WebView（页面回读 `#/`，450×925 布局/0.8 视觉缩放正常）；右下方出现小型“监控”悬浮按钮，位于站点底部导航上方。点击进入全屏“座位监控”；点“返回网页”后 WebView 标题/路由仍在、悬浮按钮重新出现。
2. 初始表单显示图书馆/区域可选、座位“请选择座位号”、日期默认明天、开始 09:00、结束 12:00、间隔默认 60 秒，未选座位时提示“请选择座位号。”且不能保存启动。
3. 打开座位号菜单显示本地模拟座位 W-Z5089/W-Z5090/W-Z5102/W-Z5103；选择 W-Z5090 后校验错误消失。
4. 当时手机约 20:10，点击“今天”后自动提示“部分时段已过期，已自动调整到 20:30–22:00”；点开开始时间菜单仅有 20:30、21:00、21:30，已过去时段未出现。
5. 选择“自定义”并输入 601 时显示“查询间隔必须是 30–600 秒之间的整数。”且保存按钮不可用；改为 600 后错误消失、可保存。
6. 点击“保存并启动”后任务卡显示“运行中（本地模拟）”“文峰图书馆 · 5F / 5FA · W-Z5090”“12月17日 20:30–22:00 · 每 600 秒”“模式：可用时通知（暂未接入通知）”“上次模拟查询 …：可预约（模拟）”；配置区被锁定。
7. 依次验证：暂停 → “已暂停”，配置解锁；继续 → “运行中”并刷新模拟时间/结果；停止 → “已停止”，出现“启动监控/删除任务”；删除 → 任务卡消失并显示“任务已删除…”。
8. 在任务 RUNNING 时 `adb shell am force-stop` 模拟进程被终止，再打开应用并进入监控页：原任务仍在，状态变为“已暂停（应用重新打开）”，配置、600 秒间隔及上次模拟结果保留，未自动继续。
9. 最后已删除测试任务并重装最终包，设备当前无残留 Task，应用回到 WebView 前台，便于用户从默认状态验收。

### 当前限制与待用户验收
- B 的“运行中”只是前台 UI 状态与一次确定性模拟查询，不会定时递归查询、不会在后台运行，也不会发系统通知；间隔仅保存供 D 使用。
- 本地模拟数据不是学校实时状态；真实只读查询在 C 接入。
- 真机已验证表单校验、自动时段调整、间隔错误提示、启动/暂停/继续/停止/删除、进程重启后暂停和 WebView 状态保持；Compose 在旋转/极小屏幕/大字体下的细节仍请用户真机确认。

### 真机验收步骤
1. 打开应用，确认已验收网页仍正常，右下方有小“监控”悬浮按钮。
2. 进入监控页，检查默认明天 09:00–12:00、60 秒、未选择座位；切换图书馆/区域，确认座位列表随之变化。
3. 尝试选择“今天”：若当前已较晚，应自动跳到下一个可用时段并显示提示；打开开始时间列表确认没有过去时段。若今天已无可选时段，应自动切到明天并提示。
4. 选择座位，试 30 秒/60 秒/自定义；输入 29、601 或空值应被拦截，输入 30–600 的整数应通过。
5. 保存并启动，核对任务摘要和可选座位的模拟结果；测试暂停、继续、重新模拟、停止、删除。Bookable/占用分别选 W-Z5090（可预约）和 W-Z5089（模拟占用）对照。
6. 运行中从最近任务/强行停止终止应用后重开，确认任务为“已暂停（应用重新打开）”并能手动继续；返回网页确认页面与登录保持。若出现界面裁切、按钮难点、文字不清晰或状态不符，请反馈截图/步骤（不要包含账号密码、Cookie 或 Token）。
7. 验收通过后再提交 Batch B 稳定版本并创建标签；当前改动未提交，回退点为 `batch-a-approved`。

## Batch C 实施记录：真实只读数据、严格解析与准确性核对（2026-12-18，已验收 `batch-c-approved`）

### 实际改动
- 新增 `monitor/SimpleJson.kt`、`RemoteSeatParser.kt`、`SeatDataRepository.kt`：纯 Kotlin JSON 解析与 HTTPS GET 只读数据源，不新增 Gradle/第三方依赖。
- 修改 `MonitorModels.kt`、`MonitorRules.kt`、`MonitorTaskStore.kt`、`MonitorController.kt`：真实目录模型、错误分类、`lastError`、`dataSource(LEGACY_MOCK/REAL)`、异步只读检查；保存/启动/继续/重查每次只发一次串行 GET。
- 修改 `MonitorScreen.kt`：真实场馆/区域/座位异步加载、失败重试、座位号搜索、查询中状态、真实结果/错误提示、旧版模拟任务不兼容提示与删除入口。
- 修改 `MockMonitorData.kt` 仅保留测试用途；真实 UI 不再用 Mock 冒充真实数据。新增 `MonitorRules.intervalsOverlap` 区间测试与 `RemoteSeatParserTest` 6 项。
- 最终 `git diff` 不包含 Gradle、依赖、Manifest 权限、版本号修改；未接通知/后台服务/POST。

### 本地验证
- 命令：`.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain --offline`，最终 `BUILD SUCCESSFUL in 2s`。
- 单元测试 6 个套件共 **35 项**全部通过，0 失败/错误/跳过：BrowserError 4、PageZoom 2、WebNavigationPolicy 8、模板 1、MonitorRules 14、RemoteSeatParser 6。
- 新增解析/规则测试包含：场馆与区域解析、API 401/403/429/500/非法 JSON/缺 data/seats 映射、仅保留白名单字段且忽略 current_user_id/current_reservation_id、`status1+available=true` 可预约、`available=false`/`status0`/`status2/3` 不可预约、缺字段/类型2/座位号变化/区域变化为 UNKNOWN、**108 座位历史统计分布**（13/7/66/22；79 true/29 false；可选中13）、`[start,end)` 重叠/边界相接规则、HTTP 状态映射。
- `.\gradlew.bat :app:lintDebug --console=plain --offline`：成功，0 errors、13 warnings，无新增代码告警。
- 最终 APK：`C:\Users\26979\Projects\SeatAssistant\app\build\outputs\apk\debug\app-debug.apk`，12,006,050 字节，2026-12-18 13:25:25，SHA-256 `851A75F4FC96E2E8623558910C7E0F69F9AB3D66E943DB885DA1DA9679AC7015`。真机 `adb install -r` 成功，设备回拉哈希与本地一致。

### 真机验证（V2426A / Android 17）
- 旧版本兼容：安装 C 后仍保留用户 Batch B 的模拟任务（文峰 5F/5FA W-Z5090，30 秒）。界面明确提示“这是 Batch B 的本地模拟任务，与 Batch C 真实数据不兼容。请删除旧任务后重新选择真实座位。”且仅提供“删除旧版模拟任务”，不会将其当真实任务运行。测试前已备份原 `seat_monitor_local.xml`，测试后按原字节大小恢复，最终设备保留用户原任务数据。
- 真实目录：删除旧任务后，监控页加载真实“文峰图书馆/老图书馆”，区域包含 2F/2FA…5F/5FA…6F/6FD 等；选 5FA 显示 **108 个真实座位**，选 2FA 显示 136 个；座位搜索框输入 `W-Z5090` 后下拉仅匹配该座位。加载过程及搜索均正常。
- 真实查询对照（目标：文峰 5F/5FA，2026-12-19 21:30–22:00）：
  - `W-Z5090`（接口 status=2、is_available=false）：软件显示“不可预约（已被占用或当前不可选）”；原站页面该座位 class=occupied，点击不可预约。
  - 改为 `W-Z5093`（接口 status=1、is_available=true、type=1）：软件显示“可预约（当前可选中）”；原站页面该座位 class=available，点击弹窗按钮“确认预约”可点。
  - 原站页面额外核对 `W-Z5106`（status=2、is_available=true）：页面 class=occupied，详情按钮“不可选择”且禁用；纯函数测试判定 UNAVAILABLE，未错误放宽为可预约。
  - `W-Z5103`（status=1、is_available=false）：页面 class=occupied；判定 UNAVAILABLE。
  - 以上页面核对仅通过 CDP 定位标记、点击查看弹窗并关闭，**从未点击确认预约，无 POST，无任何真实预约改动**。
- 断网错误与恢复：真机开启飞行模式后点击“重新查询一次”，4 秒内显示“上次查询 … 失败：网络连接失败，请检查校园网”；关闭飞行模式后再次重查恢复“可预约（当前可选中）”。飞行模式已恢复关闭。
- 最终安装包已恢复用户原任务数据并回到 WebView 首页前台；原始共享偏好文件未被覆盖为测试任务。用户进入监控时需先点“删除旧版模拟任务”，即可使用真实查询。

### 当前限制与待验收
- 公共只读 GET 不要求登录 Cookie/Token，因此本阶段无需读取 WebView 凭证；401/403 的 AUTH_REQUIRED 提示已实现与映射测试，但未在真实设备制造登录过期。真实自动提交所需的登录会话兼容性留到 E 验证。
- 类型2长期专属座位的个人资格未知，统一保守返回 UNKNOWN；普通 seats 的 `status` 2/3 即使 `isAvailable=true` 也不可选中，遵守原站页面实际行为。
- C 仍只在“保存并启动/继续监控/重新查询一次”时执行一次查询，不周期轮询、不发通知、不后台运行；D 再实现前台服务与间隔调度。
- 实时席位数据随时变化，验收时软件结果与该时刻原站页面核对即可；不同时间点结果不同属正常。

### 真机验收步骤
1. 打开应用并保持 WebView 正常；进入监控，确认旧版 Batch B 模拟任务被提示不兼容。点击“删除旧版模拟任务”。
2. 确认加载真实场馆、区域；切换到文峰图书馆 5F/5FA 应显示 108 个真实座位；可搜索座位号。
3. 选择明天/某有效完整时段和真实座位，点击“保存并启动”，确认显示真实查询结果（不再出现“模拟”字样）；同时打开原站同区域/日期/时段座位页对照目标座位是否可选，或使用另一个明显可预约/占用的座位对照。
4. 暂停/继续/重新查询/停止/删除，检查加载中与错误提示不误报；测试断网时“网络连接失败”及恢复后重查。
5. 如需保留真实任务，运行中强行停止再开，应转为“已暂停（应用重新打开）”；返回网页确认界面与会话仍正常。
6. 验收通过后再提交 Batch C 并创建标签；当前改动未提交，回退点 `batch-b-approved`。不要点击原站“确认预约”做测试，除非你本人真实需要预约。

## Batch D 实施记录：后台前台服务、周期查询与本地通知（2026-12-18，已验收 `batch-d-approved`）

### 实际改动
- 新增 `monitor/MonitorService.kt`、`MonitorNotifications.kt`、`MonitorPermissions.kt`、`res/drawable/ic_stat_monitor.xml`；Manifest 注册 `specialUse` 前台服务并添加通知/前台服务/WAKE_LOCK/电池白名单权限；无开机自启。
- 修改 `MonitorController.kt` 为进程单例（供 UI/Service 共用），加入可用性状态跃迁通知、失败保留上次结果、连续可预约不重复提醒、AUTH_REQUIRED 暂停并提醒、恢复保留上次结果；`MonitorRules.kt` 加入退避/通知跃迁纯规则与 `MonitorScheduleTest`；`SeatAssistantApp.kt` 用 SaveableStateHolder 保留关闭监控页后的表单草稿。
- 修改 `MonitorScreen.kt`：POST_NOTIFICATIONS 运行时申请、电池白名单对话框（去设置/取消/仍然启动）、后台服务启动/停止衔接、通知/省电提示、运行状态“运行中（后台服务）”、模式“已接入系统通知”。
- 未改 Gradle/依赖版本、包名或版本号；仍不提交预约、不自动登录、不导出 Cookie/Token。

### 本地验证
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain --offline`：成功，最终 `BUILD SUCCESSFUL in 3s`。
- 单元测试 7 个套件共 **38 项**全部通过：BrowserError 4、PageZoom 2、WebNavigationPolicy 8、模板 1、MonitorRules 14、RemoteSeatParser 6、MonitorSchedule 3；覆盖退避 30→60→120→240→480→600 上限、成功恢复、只通知 unavailable/unknown/null→available、连续 available 不重复。
- `.\gradlew.bat :app:lintDebug --console=plain --offline`：成功，0 errors、13 warnings（与之前一致，无 D 新增告警；电池白名单入口为显式用户操作并加局部说明）。
- 截至到期修复时的 APK（已被高频可选改造取代）：`C:\Users\26979\Projects\SeatAssistant\app\build\outputs\apk\debug\app-debug.apk`，12,228,232 字节，2026-12-18 14:22:35，SHA-256 `0C5DCA9F2F07535B850DF1270E3ED1C864823C3BD34E63AC9D10C14D3703E539`。
- 修复前 D 验证构建哈希为 `E844F03633D1997DB11EA15BF69F6F442F8256A39EA6759A6E51E76E244D7329`/`9B2E423703A498907B42E7CCB4FF783FB879781C0B7050026EFDD7CA8C149CF0`，均已被当前修复包取代。

### 真机验证（V2426A / Android 17，D 验证构建）
- 通知权限引导：初始 `POST_NOTIFICATIONS: granted=false`；点击保存并启动后系统打开通知设置页，手动允许“允许通知”后权限 granted。返回后再次启动，应用弹出“允许后台运行”说明对话框（去设置/取消/仍然启动）。
- 电池白名单：选择“去设置”后系统电池优化白名单包含 `user,dev.csyverse.seatassistant`；vivo 电池 > 后台耗电管理 中 SeatAssistant 选项为“允许后台耗电”。未允许时对话框明确说明仍可启动但锁屏可能被终止，未静默改设置。
- 启动真实监控：文峰图书馆 2F/2FA W-Z2062，12月19日 09:00–12:00，每60秒；首次真实查询“可预约”。`dumpsys activity services` 确认 `MonitorService` 存在、`isForeground=true foregroundId=2000 types=0x40000000`（specialUse）、`startRequested=true`、`stopIfKilled=true`、START_NOT_STICKY 行为。
- 通知：
  - 常驻通知 id=2000，渠道 `seat_monitor_service`，低优先级，标题“座位监控运行中”，显示目标、间隔、最近查询时间；展开后有“停止监控”按钮。
  - 可预约提醒 id=2001，渠道 `seat_monitor_alerts` HIGH，标题“发现可预约座位”，内容“文峰图书馆 · 2F / 2FA · W-Z2062 12月19日 09:00–12:00”。
  - 后续持续可预约的多轮查询仅更新常驻通知的查询时间，未重复生成新的可预约提醒记录。
- 后台/锁屏节律：
  - 屏幕开启、应用退到后台约68秒：常驻通知时间由 13:51:36 → 13:52:36（恰好约60秒一轮），服务保持前台。
  - 首次锁屏时系统冻结过应用（`isFrozen=true`、WakeLock DISABLED）；确认 vivo 后台耗电管理已选择“允许后台耗电”后重新启动任务复测：锁屏约70秒期间 `mWakefulness=Asleep`、PARTIAL_WAKE_LOCK `SeatAssistant:monitor` 保持有效、`isFrozen=false`，常驻通知查询时间由 13:58:20 → 13:59:21，服务保持前台。说明在系统白名单/允许后台耗电生效后本机锁屏可继续；未做数小时长拷机。
- 停止操作：展开常驻通知并点击“停止监控”后，`dumpsys activity services` 中 MonitorService 消失、常驻通知消失；读取应用持久化任务确认 `state=STOPPED`、`pauseReason=null`、`dataSource=REAL`、`lastResult=AVAILABLE`。停止有效。
- 测试后已 `am force-stop` 停止服务，并用测试前备份恢复用户原 `seat_monitor_local.xml`（773 字节，仍是 Batch B 模拟任务，进入监控会提示删除旧任务）。测试中授予的通知权限与系统电池白名单保留（用户已同意引导设置）。

### 待用户验收/补验项
- 修复后的最终 APK 已成功覆盖安装；当前设备测试任务已删除，应用留在 WebView 首页前台。
- 点击“发现可预约座位”通知返回应用、崩溃/强杀后重开显示暂停、设备重启后不自动运行、长时间锁屏（30分钟以上）+断网恢复/登录失效 UI 提示，仍需最终包真机确认。登录失效路径在公开只读接口上不会自然触发，已做纯逻辑/映射准备。
- vivo 若在更长锁屏后仍中断，请确认系统 设置 > 电池 > 后台耗电管理 中 SeatAssistant 为“允许后台耗电”，且未开启限制性的睡眠/省电模式；App 不绕过系统限制。
- 本轮验证均为真实只读 GET，未点击任何预约确认；无自动提交（E）。

### 真机验收步骤（安装最终 APK 后）
1. 解锁手机，安装最终 APK（覆盖安装，保留数据）。打开应用，进入“监控”；如仍有旧版模拟任务，点击“删除旧版模拟任务”。
2. 选择真实场馆/区域/座位与有效日期时段；查询间隔现可设1/5/10/30/60或自定义1–600秒（默认仍60）。首次启动确认通知权限引导（本机已授予）及电池省电说明；如系统曾关闭权限请按引导开启。
3. 选择一个当前真实可预约座位，点击“保存并启动”：应出现常驻“座位监控运行中”通知及“发现可预约座位”提醒（只读，不要点原站确认预约做测试）。
4. 返回桌面或锁屏，等待至少1–2个间隔（30秒建议等70秒，60秒等130秒）；重新查看通知栏/解锁，常驻通知的最近查询时间应推进；持续可预约期间提醒不重复。
5. 展开常驻通知点击“停止监控”，确认通知消失且再等待不再更新；重开任务卡应为“已停止”。测试暂停/继续、删除同样停止服务。
6. 运行中从系统设置强行停止应用再打开，任务应为“已暂停（应用重新打开）”，不自动启动服务；重启手机后再打开同样需手动继续。
7. 如某次锁屏后时间不更新，记录等待时长并检查 vivo“后台耗电管理”是否仍为允许后台耗电；反馈实际问题。
8. 验收通过后再提交 Batch D 并创建标签；当前改动未提交，回退点 `batch-c-approved`。

### 目标时段到期自动停止修复（2026-12-18，已真机验证）
- 用户指出：12:00 创建 14:00–22:00 任务，到 14:00 仍不可预约时应自动停止并通知，而非继续旧时段或顺延。核查确认原 D 循环只检查 RUNNING，没有接上此前确认的到期停止规则；随后修复。
- 修改：`MonitorModels` 增加 `MonitorStopReason.TARGET_STARTED_OR_EXPIRED` 与 `MonitorTask.stopReason`；`MonitorTaskStore` 向前兼容读写；`MonitorRules` 增加本地时间到期判断与目标开始 epoch；`MonitorService` 将每次等待截断到目标开始时刻（即便间隔更长也会准时醒来到期）；`MonitorController.expireIfTargetStarted()` 在循环/查询前、网络返回后检查，到期置 STOPPED、清 pauseReason、写 stopReason，不再发起新请求、不发可预约提醒，保留最后查询结果/错误；`MonitorNotifications` 新增 ID 2003 高优先级通知，标题“目标时段已开始/已过期，请重新配置”；`MonitorScreen` 停止状态显示“已停止（目标时段已开始或过期）”。
- 单测新增 2 项（总计 **40 项**）：目标开始前1秒未到期、恰在开始时刻与之后到期、更早日期未到期/次日到期；上海时区与UTC的目标开始 epoch 换算。全部40项通过；Lint 0 errors、13 warnings；最终 APK 已安装且哈希与本地一致（见上）。
- 真机端到端验证：14:25:33 创建今日真实任务 `W-Z2060`，目标时段 **14:30–17:30**，每60秒；首次 14:25:33 查询为“不可预约”。之后每60秒查询，最后一次为 **14:29:34**。到达14:30后：
  - MonitorService 已消失（无前台服务）；
  - 常驻通知 id=2000 已消失；
  - 通知栏出现 id=2003，标题“目标时段已开始/已过期，请重新配置”，内容包含“文峰图书馆 · 2F / 2FA · W-Z2060 12月18日 14:30–17:30”；
  - 持久化任务 `state=STOPPED`、`stopReason=TARGET_STARTED_OR_EXPIRED`、`lastResult=UNAVAILABLE`、`lastError=null`、`lastChecked=14:29:34`；14:30后无任何新查询；
  - 打开任务卡显示“已停止（目标时段已开始或过期）”“上次查询 14:29:34：不可预约…”“启动监控/删除任务”，不会自动顺延。
- 测试任务已通过界面删除，应用回到前台 WebView；未改变真实预约。

### 可选高频查询改造：1 秒下限（2026-12-18，已真机压力验证）
- 用户批准“可选高频、不改变默认值”的方案：默认仍60秒；预设扩展为1/5/10/30/60秒，自定义范围1–600秒；低于5秒弹窗警告并持续提示；仍串行不并发；失败/限流退避；通知更新节流；短时锁屏压力测试。
- 代码修改：
  - `MonitorRules.MIN_INTERVAL_SECONDS=1`，默认60不变；校验/提示文案改为1–600秒。
  - `MonitorScreen` 预设改为1/5/10/30/60秒+自定义；选择1秒或自定义输入1–4时弹出“高频查询警告”（取消 / 仍然使用 X 秒），确认后表单持续显示耗电、发热、流量、限流警告；自定义范围校验1–600。
  - `MonitorSchedule.RATE_LIMIT_PAUSE_THRESHOLD=5`、`shouldPauseForRateLimit`；`MonitorService` 连续5次 RATE_LIMITED 暂停任务、停止前台服务并提醒；其余失败仍从设定间隔起翻倍退避，最高600秒；1秒起退避序列2/4/8/16/32…512/600。
  - `MonitorNotifications.RATE_LIMIT_NOTIFICATION_ID=2004`，提示“座位监控已暂停：请求过于频繁”；`MonitorPauseReason.RATE_LIMITED`，任务卡显示“已暂停（请求过于频繁）”，需手动继续。
  - `MonitorService.updateOngoing()` 增加约5秒最短刷新间隔（首次/启动强制刷新）；可预约提醒仍由Controller状态跃迁即时发送，不受常驻通知节流影响。
  - 403仍按AUTH_REQUIRED立即暂停；到期停止规则保留，等待仍截断到目标开始时刻。
- 本地验证：
  - `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain --offline`：成功，BUILD SUCCESSFUL。
  - 单元测试7套件共 **42项**全部通过：MonitorRulesTest 16（含1秒有效/0秒无效、到期边界）、MonitorScheduleTest 5（新增1秒退避至600、连续5次限流暂停阈值）、RemoteSeatParserTest 6、其余浏览器/模板21项；0失败/错误/跳过。
  - Lint：0 errors、13 warnings，无新增告警。
  - 最终 APK：`C:\Users\26979\Projects\SeatAssistant\app\build\outputs\apk\debug\app-debug.apk`，12,228,232 字节，2026-12-18 17:01:39，SHA-256 `5EED23CBD848AF49E8FCEE309CED9321BEEB85AC4CC9F769906AB6912EF3098E`；已覆盖安装真机，回拉哈希一致。
- 真机 UI 验证：滚到查询间隔可见 1/5/10/30/60 秒预设；点击“1 秒”弹出“高频查询警告”，正文说明耗电、发热、流量、学校频率限制并建议短时使用；点“仍然使用 1 秒”后表单持续显示警告；未确认前不会把1秒设为当前间隔。默认仍60秒。
- 真机 1 秒压力测试（V2426A / Android 17）：
  - 目标：真实只读任务 `W-Z2062`，文峰2F/2FA，12月19日09:00–12:00，查询间隔1秒；17:07:01保存启动，首次查询17:07:05结果“可预约”，发出一次可预约提醒。
  - 17:07:26切到桌面并锁屏，开始约10分41秒后台压力测试；期间监听服务前台、唤醒锁与进程冻结状态。
  - 17:13:40中途检查：`mWakefulness=Asleep`、`SeatAssistant:monitor` WakeLock有效、进程`isFrozen=false`，常驻通知最新查询时间17:13:38。
  - 17:17:46结束检查（持续约10分41秒）：屏幕仍`Asleep`，前台服务仍`isForeground=true`，WakeLock持续有效、未冻结；常驻通知最近查询17:17:42“可预约”；持久化任务`state=RUNNING,lastError=null,lastResult=AVAILABLE`，无429/403/网络错误，无自动暂停或服务终止；电池温度约30.7°C。
  - 估算：按单次真实响应约40,247字节、单次请求约0.236秒、串行“完成后等1秒”约1.24秒一轮，637秒约执行510次左右，响应正文约20MB；这是基于实测单次数据的估算，不是逐请求计数。设备用USB充电且电量100%，无法据此评估长时间电池消耗；仅作短时高频验证。
  - 未自然触发429路径；限流暂停阈值/通知代码已实现并通过纯逻辑测试，实际服务器限流响应未发生。
  - 测试后已强制停止服务，并删除测试任务存储（shared_prefs恢复无任务）；权限与电池白名单保留，应用回到前台 WebView。
- 结论：1秒下限技术上可运行，短时锁屏实测通过；默认仍60秒，低频/高频为显式可选。长期全天1秒的耗电/流量和学校限流风险仍存在，建议仅临近目标时段短时使用。
- D仍待用户最终验收；当前改动未提交，回退点 `batch-c-approved`。

## Batch E 实施记录：显式自动提交真实预约与结果校验（2026-12-18，已验收 `batch-e-approved`）

### 范围与安全边界
- 用户确认账号已空闲、授权真实预约测试；每次成功预约必须在预约开始前取消，才进行下一次测试。所有测试预约时段均为未来时段（2026-12-19 12:00–22:00），并在成功后数秒至一分钟内取消。
- 仅实现“仅通知（默认）”与“自动提交预约（用户显式选择）”两种模式；自动提交复用当前手动登录会话调用原站正常 HTTPS 预约接口，不自动登录、不绕过验证码/资格、不并发、不自动取消已有预约。测试中的取消由本轮测试脚本调用原站正常取消接口完成，应用没有自动取消功能。
- 登录令牌只在进程内临时使用：目标站 WebView 页面加载/回前台后从已存在的 `localStorage.token` 解码到内存，不写偏好、任务 JSON、日志、通知或外部服务；API 返回认证失败时清除内存令牌。自动预约请求只发送四个业务字段，不记录请求头或响应正文。

### 实际改动
- 新增 `monitor/MonitorAuthSession.kt`、`monitor/ReservationBooking.kt`、测试 `ReservationBookingTest.kt`。
- `SeatWebScreen.kt` 在目标站页面完成、延迟1.5/5秒与回前台时刷新内存会话；不改变 WebView 存储隔离与备份排除。
- `SeatDataRepository.kt` 增加同源 `POST /api/reservations`：Bearer 令牌、JSON固定长度、TLS默认校验、不跟随重定向；响应解析严格区分确认成功、明确拒绝、认证/限流与不确定异常。
- `MonitorModels/TaskStore` 增加自动模式、预约失败/结果未知/预约成功状态与最近提交时间/文案；旧任务缺少新字段时兼容为默认值；模式持久化。
- `MonitorController` 在自动模式下仅对“新变为可预约”尝试一次提交：服务器确认成功→停止任务并通知“自动预约成功”；明确拒绝→暂停并通知服务器文案；认证失效/限流→对应暂停；超时/网络/TLS/5xx/格式异常→暂停并提示“自动预约结果未知，请核对记录”，不自动重试以免重复预约。仅通知模式路径不变。
- `MonitorNotifications` 新增成功/失败/结果未知三种高优先级本地通知；`MonitorScreen` 新增模式选择、说明与最近预约提交结果显示。
- 未新增依赖或 Android 权限，未改 Gradle/包名/版本号。

### 本地验证
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --console=plain --offline`：BUILD SUCCESSFUL。
- 单元测试7套件共 **50项**全部通过：原42项 + `ReservationBookingTest` 8项（请求体字段/格式、200确认与预约ID提取、201嵌套ID、业务拒绝保留文案、HTTP4xx明确失败、401/429/5xx分类、坏响应不误报成功、内存令牌解码/清空）。0失败/错误/跳过。
- Lint：0 errors、13 warnings，无 E 新增告警。
- 当前 E APK：`C:\Users\26979\Projects\SeatAssistant\app\build\outputs\apk\debug\app-debug.apk`，12,228,232 字节，2026-12-18 19:09:33，SHA-256 `DD413E925AE0B240CC23F439A933D8898C07A9C2D3AB3B3F9E3643C7D7215E90`。已安装真机，回拉哈希与构建一致。

### 真机真实预约测试
- 测试前只读核对：WebView 当前会话可用；官方预约历史接口返回活动预约数为0；目标 `W-Z5101`（id=4435，文峰图书馆5F/5FA）在2026-12-19 12:00–22:00公开查询为 `status=1,is_available=true,type=1`。
- 第1次：
  - 通过原生界面将真实任务设为 AUTO_BOOK，目标 W-Z5101，明天12:00–22:00，每1秒。
  - 19:13:14点击“应用修改并启动”；应用向官方正常接口提交并收到确认。持久化任务 `state=STOPPED, mode=AUTO_BOOK, stopReason=BOOKING_SUCCEEDED, lastResult=AVAILABLE, lastError=null, lastBookingMessage=预约成功, lastBookingAt=19:13:14`；前台服务退出；任务卡显示“已停止（自动预约成功）”“最近预约提交 19:13:14：预约成功”；系统通知标题“自动预约成功”。
  - 官方预约历史接口随即核对到1条活动记录（status=1，2026-12-19 12:00–22:00），确认服务器真实建单成功。
  - 19:14:05调用官方正常取消接口；返回HTTP200、业务码200、“预约已取消”；再次查询活动预约数为0，该记录状态变为4（已取消）。
- 第2次（在确认第1次已取消且目标重新可预约后进行）：
  - 19:14:50公开查询W-Z5101再次可预约；19:15:22再次启动同一自动任务；服务器确认成功，任务 `STOPPED/BOOKING_SUCCEEDED`，`lastBookingMessage=预约成功`，`lastBookingAt=19:15:22`。
  - 官方历史接口核对到新的1条活动记录（status=1，日期/时段一致）。19:15:42调用官方取消接口成功；再次查询活动预约数为0，该记录状态变为4。
- 两次测试均真实由 SeatAssistant 原生自动预约流程发起并确认成功，取消均在预约开始之前完成；每次下一次测试前活动预约数为0。当前服务器账号活动预约数为0。
- 测试前发现用户已有自己的任务（PAUSED/USER，仅通知，W-Z5089，明天12:00–22:00，每1秒）；测试前已完整备份，测试完成后已恢复并核对原状态/模式/座位/时间/间隔不变。恢复后应用回到前台 WebView，服务未运行。

### 尚待补验/说明
- 真实服务器明确拒绝、业务错误与网络超时导致“结果未知”的路径未用真实成功预约去故意制造（避免违反每次成功先取消的约束）；响应分类与状态机已通过单测和代码审查，实际两次成功及取消路径已端到端验证。
- 两次真实自动提交均由前台启动后的首轮查询触发；服务后台轮询调用同一 `MonitorController.refresh()` 自动预约分支。未单独等待自然“不可预约→可预约”状态变化在锁屏时触发真实建单。
- E 尚未提交或打标签，等待用户验收；回退点 `batch-d-approved`（提交 `6a9e2a7`）。

## Batch F 收尾记录：版本1.0.0、发布构建修复与最终交付（2026-12-19，已验收 `batch-f-approved`）

### 完成内容
- 版本升级为 `versionCode=2`、`versionName="1.0.0"`；未新增或升级 Gradle 依赖。
- UI 面向用户整理：监控页横幅由“Batch E：…”改为“使用说明：…”；旧模拟任务提示去掉 Batch B/C 批次号，改为“旧版本地模拟任务…”。
- 预约错误文案明确化：`HTTP_ERROR` 显示“预约接口返回非预期 HTTP 状态（如重定向），结果未知”；新增 302/304 分类单测，共 **51项**全部通过。
- 新增用户文档 `docs/USER_GUIDE.md`：登录、权限、两种模式、1秒风险、自动预约结果处理、`HTTP_ERROR` 含义、隐私、常见问题与构建命令。
- 新增 `docs/RELEASE_VERIFICATION.md`：最终版本、构建/签名命令、产物哈希、真机验证、发布构建问题根因与修复、验收建议。
- `.gitignore` 增加 `/.idea/vcs.xml`，自动生成的 IDE 文件不再出现在工作区状态；未纳入提交。

### 发布构建问题与修复
- 使用工程原有实验性 `buildTypes.release.optimization { enable=true; packageScope=... }` 构建并签名后，真机安装成功但启动立即崩溃：
  `RuntimeException: Unable to get provider androidx.startup.InitializationProvider` → `IllegalAccessError: Class kotlin.collections.d extended by class ri is inaccessible`。
- 立即重新覆盖安装调试包恢复真机可用；随后在 `app/build.gradle.kts` 关闭该优化（`isMinifyEnabled=false`、`isShrinkResources=false`，保留正式 release 的非 debuggable 属性），重新构建并签名。
- 修复后的最终签名发布包已在 V2426A / Android 17 覆盖安装成功：`versionCode=2, versionName=1.0.0`，flags 无 DEBUGGABLE；启动 Status ok、进程保持、logcat 无 FATAL；WebView 加载原站首页并保留原手动登录；点击“监控”正常打开，显示“使用说明”新文案，原用户任务（PAUSED/AUTO_BOOK/W-Z5089/12月19日12:00–22:00/每1秒）完整保留，MonitorService 未运行。未启动监控、未新建或取消任何真实预约。

### 最终验证与产物
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:assembleRelease --console=plain --offline`：BUILD SUCCESSFUL。
- 单测7套件共 **51项**全部通过（新增 `unexpectedRedirectOrNonStandardStatusIsUnknownHttpError`），0失败/错误/跳过；Lint **0 errors、13 warnings**。
- 调试验证包 `app/build/outputs/apk/debug/app-debug.apk`：11,926,404字节，2026-12-19 13:25:38，SHA-256 `808092D90531E2F518DB6713DC4B3B5A5F8A14D29D0272D0C76095474444654E`。
- 未签名发布包 `app/build/outputs/apk/release/app-release-unsigned.apk`：7,981,504字节，13:25:43，SHA-256 `650D97EBC6FB5DB89D5A9310E06D8152DE0594592989AD1FB29E0C157C82603B`。
- **最终签名发布包** `app/build/outputs/apk/release/app-release-signed.apk`：7,998,679字节，13:25:46，SHA-256 `3A393569F396408801C574197CA813E2FA044EF072BF829E24D8BB5FF83CF0F0`。使用本机 `.android/debug.keystore`（CN=Android Debug）v2/v3签名，仅适合个人侧载；后续公开发布应换仓库外专用密钥。设备回拉已安装APK哈希与本地签名包一致。
- 源码/文档敏感模式扫描57个文件，无真实 JWT/Bearer令牌残留；无密码、Cookie、HAR、签名密钥入库。

### 状态
- Batch F 改动尚未提交，等待用户验收后提交并创建 `batch-f-approved`；回退点 `batch-e-approved`（提交 `76ab871`）。
- 真机当前安装最终签名发布包1.0.0，停留在监控页；原用户任务完整保留且暂停，监控服务未运行，服务器未产生新的测试预约。

## 后续记录规范
每批记录变更、实际测试证据、待办和验收。单主工作树；有 Git 则先检查状态，验收后可由用户选择打 tag。未经同意不提交、不重置、不覆盖未提交工作。
