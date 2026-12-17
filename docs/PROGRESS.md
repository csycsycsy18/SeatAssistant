# 开发进度

更新时间：2026-12-17。当前分支 `main`；P0 基线 `b67c950` / `p0-approved`；Batch A 已获用户验收并标记 `batch-a-approved`。下一阶段 Batch B 待实施。

| 阶段 | 状态 | 验收 |
|---|---|---|
| P0 | 已验收（`p0-approved`） | 工程基线、文档与本地构建；用户已确认完成 |
| A | 已验收（`batch-a-approved`） | 用户真机确认当前界面满意、各项功能正常；CAS 回跳、座位图、整页 80% 缩放、登录与正常操作均通过 |
| B | 待实施 | 模拟数据下合法任务及日期/时段校验、任务停止 |
| C | 待实施 | 108 座位统计规律、时间边界、未知状态、异常响应测试；许可约束 |
| D | 待实施 | 前后台/锁屏、通知、断网、失效、停止，遵守平台限制 |
| E | 暂缓 | 学校许可及真实正常提交机制均确认 |
| F | 待实施 | 真机验收、可复现构建、源码/APK/说明 |

## 验收记录
- 2026-12-17：用户确认 Batch A 当前界面满意、各项功能正常。验收依据包含校园网手动统一认证、座位视图显示与详情交互、浏览器式整页 80% 缩放及正常网页操作。
- Batch A 稳定版本已提交并创建 `batch-a-approved`；最终验收 APK 为 11,745,126 字节，SHA-256 `EAD2DF64A4E70B1725EC60F8179D1371F17E8D821125037AF908008926B6F855`。
- 下一批次 Batch B：原生监控配置、任务列表/控制与本地模拟数据，不接真实查询接口、不发系统通知、不提交预约。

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

## 后续记录规范
每批记录变更、实际测试证据、待办和验收。单主工作树；有 Git 则先检查状态，验收后可由用户选择打 tag。未经同意不提交、不重置、不覆盖未提交工作。
