# 路线图

v1.1.0 是首个开源版本。下面是已经排上日程的方向，欢迎在 [Issue](https://github.com/anchend/CampusLifeHub/issues) 里补充或认领。

## 近期（体验优化）

- **Android 8–11 启动画面兼容**：Android 12+ 已通过 `values-v31/themes.xml` 启用原生 Splash 与深色底色，后续按需接入 AndroidX `core-splashscreen` 兼容低版本系统。
- **完整英文界面**：已补充应用名称、磁贴与快捷方式 `values-en/strings.xml`，后续将 Compose 内置文案逐步抽离到字符串资源。
- **相机分析帧分辨率自适应**：在支持高分辨率 YUV 输出的机型上动态选取更优尺寸，进一步提升低对比度屏幕码识别率。

## 长期（结构重构）

- **拆分超大 UI 文件**：拆分 `SheetsAndDialogs.kt`、`LifeHubHomeScreen.kt`、`QrScannerScreen.kt`（Camera2 预览 / 扫描框 / 底部操作栏）。
- **冷启动异步加载与增量持久化**：避免首帧主线程同步读盘，并以防抖批量写或本地数据库替代全量 JSON 覆写。
- **移除 `suppressUnsupportedCompileSdk`**：等 AGP 正式支持 `compileSdk 37` 后删除。
- **简化 `settings.gradle.kts`**：视依赖演进精简仓库过滤配置。

## 已知问题

| 优先级 | 问题 | 说明 |
| :--- | :--- | :--- |
| P1 | 中文路径下本地 `gradlew testDebugUnitTest` 可能失败 | Gradle argfile 编码问题；CI 不受影响，本地可使用英文路径或直接跑 JUnitCore |
| P2 | 收藏为全量 JSON 覆写 | 见长期项 |
