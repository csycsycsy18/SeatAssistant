# SeatAssistant

重庆邮电大学图书馆座位预约助手（Android，个人使用）。原网站：https://zw.cqupt.edu.cn/ 。

当前阶段：P0 源码静态检查完成，等待本地基线构建与用户验收；尚无网页或监控功能。

## 本地构建（Windows）
在包含 `gradlew.bat` 的现有工程根目录执行：

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Debug APK 预期路径：`app/build/outputs/apk/debug/app-debug.apk`。使用 Android Studio Run 或本地 ADB 安装。保留现有 SDK、JDK、依赖和 `local.properties`，不要因 P0 主动升级。

## 文档
- [需求与边界](docs/REQUIREMENTS.md)
- [架构与基线](docs/ARCHITECTURE.md)
- [开发进度与验收](docs/PROGRESS.md)

ChatGPT 普通聊天负责代码与交付；用户负责应用变更、Windows 构建、手动登录及真机验收。不使用 Codex。每批验收后再进入下一批。禁止将密码、Cookie、Token、原始 HAR 或签名文件纳入交付和版本库。
