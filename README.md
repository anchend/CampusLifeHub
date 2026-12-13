# 一码校园（CampusLifeHub）

![一码校园横幅](docs/screenshots/banner.png)

![v1.1.0](https://img.shields.io/badge/Version-v1.1.0-0F6B75?style=flat) ![Android 8.0+](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white) [![MIT License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

> 学生个人开发的开源 Android 应用，与任何校园服务平台及学校均无隶属、授权或合作关系；首次打开需阅读并勾选《免责声明与使用须知》。

洗浴要开胖乖生活，饮水要开慧生活798，洗衣是 U净，吹风机又挂在另一个小程序里——宿舍楼里的设备二维码背后，是五六个互不相通的入口：扫完码先猜该开哪个 App，进了 App 再点几层才找到那台设备。

一码校园把这些校园设备二维码收进一个本地收藏盒：**扫一次，认出平台和设备，然后按你选的通道交由系统标准接口打开**——链接顺手存进本地收藏，下次不用再满宿舍找二维码。**零网络权限**、纯离线、零账号、无广告。

## 它怎么用

**① 扫** —— 统一扫一扫：Camera2 实时识码 + 相册两档离线解码，自动认出 15+ 高校主流平台（洗浴、饮水、洗衣、吹风、校园综合…）和设备标识；磨花反光或 LCD 点阵屏上的旧码会自动降噪重试。

**② 收** —— 把设备链接存成本地收藏卡：随时离线重新生成清晰放大的二维码方便核对或分享给室友，长按卡片可改名、换通道、固定到桌面或删除。

**③ 直达** —— 按设备通道选择最合适的公开入口：官方客户端（优先匹配系统公开 App Link，否则打开客户端并自动复制设备码）、支付宝、微信或系统浏览器。所有出站跳转先弹确认卡，**你点第二次才真正离开本应用**。

## 还有一些

- **零网络权限**：`AndroidManifest.xml` 不声明 `INTERNET` 权限，应用从系统层面物理断网；网页与 GitHub 链接一律经确认后交由系统默认浏览器打开。
- **轻量聚合模式**：不想为每台设备装一个 App？服务可改走支付宝小程序 / 快捷搜索打开。
- **快捷入口**：首页场景胶囊、底部悬浮栏、下拉控制中心磁贴、桌面快捷方式，绑定随你改。
- **液态玻璃主题**：5 套玻璃色板 × 浅色 / 深色 / 跟随系统，Android 12+ 支持 Material You 壁纸取色。
- **配置备份**：一键复制 / 粘贴配置 JSON，换机不丢收藏。

## 界面预览

|     |     |     |
| :---: | :---: | :---: |
| ![浅色首页](docs/screenshots/home.png)  <br>**首页 · 晨雾青瓷** | ![深色首页](docs/screenshots/home_dark.jpg)  <br>**首页 · 落日橘光（深色）** | ![主题面板](docs/screenshots/theme_sunset.jpg)  <br>**液态玻璃主题面板** |
| ![服务库](docs/screenshots/services.jpg)  <br>**高校主流服务库** | ![玻璃色板](docs/screenshots/theme_glacier.jpg)  <br>**玻璃色板 · 晴空冰川** | ![设置](docs/screenshots/settings.png)  <br>**偏好与快捷入口设置** |

> 截图均为实机拍摄并做脱敏处理（收藏设备名称与位置已打码），界面数据为示例收藏。

## 隐私与边界

1. **物理断网，数据只在你手机里**：不申请 `INTERNET` 权限，无任何后端、无统计 SDK、无广告；收藏与偏好存于应用私有目录的本地 JSON，并排除系统云备份与换机迁移。
2. **不碰第三方账号**：不破解、不绕过、不干扰任何平台的登录与支付；外部跳转仅通过 Android 系统标准公开 Intent 唤起你已安装的官方客户端或系统浏览器，不硬编码第三方未公开组件。
3. **商标归属**：提及的平台名称与商标归各自权利人所有，仅在指示跳转目标的必要范围内使用；如认为引用不妥请提 Issue，核实后更正或移除。
4. 完整条款见应用内《免责声明与使用须知》与 [PRIVACY.md](PRIVACY.md)。

## 技术栈与构建

- Kotlin `2.3.20` · Jetpack Compose + Material 3 · 自研 Liquid Glass 视觉组件（`ui/glass/`），零第三方 UI 依赖
- 识码：原生 Camera2 + ZXing core `3.5.3`（相机实时帧 + 相册两档离线解码）
- 架构：ViewModel + StateFlow + `kotlinx.serialization` 本地 JSON（含 schema 迁移）；测试：JUnit 4 + `kotlinx-coroutines-test`
- 环境：JDK 17/21，`compileSdk 37` / `minSdk 26`

```bash
git clone https://github.com/anchend/CampusLifeHub.git
cd CampusLifeHub
./gradlew testDebugUnitTest   # 单元测试
./gradlew assembleDebug       # Debug APK（Windows 用 .\gradlew.bat）
```

Release 签名读取仓库根目录的 `keystore.properties`（该文件与 `.jks` 均在 `.gitignore` 中、不入库）；按 `app/build.gradle.kts` 里的字段自建即可，缺失时 release 构建会直接报错提醒。

## 项目结构

```text
app/src/
├── main/kotlin/app/campus/lifehub/
│   ├── MainActivity.kt            # 入口与快捷指令分发
│   ├── model/LifeHubModels.kt     # 数据模型与状态
│   ├── data/
│   │   ├── LifeHubStore.kt        # 本地 JSON 读写与 schema 迁移
│   │   └── ServicePresets.kt      # 15+ 校园服务平台预设
│   ├── routing/
│   │   ├── QrRouter.kt            # 二维码解析与平台匹配
│   │   └── ServiceLauncher.kt     # 标准公开 Intent 多通道启动逻辑
│   ├── scanner/                   # Camera2 实时扫码与相册离线识码
│   ├── tile/QuickTiles.kt         # 下拉磁贴
│   └── ui/
│       ├── LifeHubHomeScreen.kt   # 首页与出站确认卡
│       ├── DisclaimerScreen.kt    # 免责声明全文与项目支持（含微信/支付宝赞赏码）
│       ├── SheetsAndDialogs.kt    # 设置/结果/弹窗
│       ├── glass/                 # 液态玻璃、动效与触感组件
│       └── theme/                 # 主题与 5 套色板
└── test/kotlin/app/campus/lifehub/
    ├── QrRouterTest.kt
    └── QrRouterEdgeCasesTest.kt
```

## 更新日志

- **v1.1.0**（2026-12-13）：首个开源版本。统一扫一扫（相机 + 相册离线解码）、本地收藏与高清重生成、标准公开 Intent 快捷跳转、零网络权限、5 套液态玻璃主题、快捷入口、配置备份与项目支持。

后续版本更新将记录于此；往后想做什么在 [ROADMAP.md](ROADMAP.md)。

## 反馈与支持

- 好用就点一颗 **Star ⭐**；Bug、平台适配与功能建议请提 [Issue](https://github.com/anchend/CampusLifeHub/issues)；欢迎 PR 补充校园平台预设或匹配规则。
- 本项目免费开源无广告。如果它帮你省下了在五六个 App 之间反复横跳的时间：

|     |     |
| :---: | :---: |
| ![微信赞赏](docs/sponsor/wechat.png)  <br>**微信支付** | ![支付宝赞赏](docs/sponsor/alipay.png)  <br>**支付宝** |

## 开源协议

[MIT License](LICENSE)。
