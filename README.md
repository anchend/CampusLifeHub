<div align="center">

<img src="docs/screenshots/app_icon.png" width="104" height="104" alt="一码校园应用图标" />

<h1>一码校园 · CampusLifeHub</h1>

<p><strong>把宿舍楼里零散的校园设备二维码，收进一个离线液态玻璃收藏盒。</strong></p>

<p>
  <a href="https://github.com/anchend/CampusLifeHub/releases/latest"><img src="https://img.shields.io/badge/Download-APK%20v1.1.0-0D9488?style=flat-square&logo=android&logoColor=white" alt="下载最新版 APK" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Network-Zero%20Permission-0284C7?style=flat-square" alt="零网络权限" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-475569?style=flat-square" alt="MIT License" /></a>
</p>

<p>
  <a href="https://github.com/anchend/CampusLifeHub/releases/latest"><b>下载安装</b></a> ·
  <a href="#使用流程">使用流程</a> ·
  <a href="#界面预览">界面预览</a> ·
  <a href="#隐私与边界">隐私与边界</a> ·
  <a href="#本地构建">本地构建</a> ·
  <a href="#支持与开源">支持与开源</a>
</p>

<br />

<img src="docs/screenshots/banner.png" width="100%" alt="一码校园横幅预览" />

</div>

<br />

> 独立开源的个人 Android 工具，与任何校园服务平台及学校均无隶属、授权或合作关系。首次打开需阅读并勾选应用内《免责声明与使用须知》。

宿舍里洗澡用胖乖生活，打水开慧生活798，洗衣是 U净或海尔，吹风机又藏在另一个小程序里。每次站在设备前，都得先翻半天找对应的 App，再对着起雾或反光的小屏幕反复扫码。

**一码校园**做的事情很克制：把这些设备二维码统一离线收进本地。扫一次就能认出平台和设备，之后点一下卡片、悬浮栏或系统下拉磁贴，经你确认后交由系统标准接口打开——**不申请网络权限、不建账号、没有广告**。

---

## 使用流程

| 01 · 统一识码 | 02 · 本地收藏 | 03 · 确认直达 |
| :--- | :--- | :--- |
| 原生 Camera2 实时扫描 + 相册两档离线解码，内置低通去网点与自适应二值化，兼容反光或点阵 LCD 屏旧码；自动识别 **15+ 高校主流平台**。 | 把常用淋浴、饮水机、洗衣机存成本地卡片；随时离线重新生成清晰放大的二维码方便核对或分享给室友，长按可改名、换通道、固定到桌面。 | 按通道选择官方客户端（优先匹配系统公开 App Link，否则拉起客户端并自动复制设备码）、支付宝、微信或系统浏览器；**每次出站均先弹窗确认**。 |

---

## 细节体验

- **物理零联网**：`AndroidManifest.xml` 不声明 `INTERNET` 权限，从 Android 系统层面杜绝联网可能；打开网页或查看本仓库时，经二次确认后交由系统默认浏览器完成。
- **液态玻璃视觉体系**：零第三方 UI 库纯 Compose 手绘，内置 **5 套精选玻璃色板**（晴空冰川、晨雾青瓷、落日橘光、暮色紫罗、霜灰曜石）× 浅色 / 深色 / 跟随系统，Android 12+ 支持 Material You 壁纸动态取色与硬件 `RenderEffect` 折射模糊。
- **顺手的系统入口**：首页三场景胶囊、底部悬浮玻璃栏、4 枚下拉控制中心快捷磁贴、桌面固定快捷方式，绑定目标随时可换。
- **轻量聚合与一键备份**：开启轻量聚合模式可优先走支付宝小程序/搜索以减少装包；全部收藏与偏好支持一键复制/粘贴 JSON 迁移。

---

## 界面预览

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/home.png" alt="浅色首页 · 晨雾青瓷" /><br />
      <sub><b>首页 · 晨雾青瓷</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/home_dark.jpg" alt="深色首页 · 落日橘光" /><br />
      <sub><b>深色首页 · 落日橘光</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/theme_sunset.jpg" alt="液态玻璃主题面板" /><br />
      <sub><b>液态玻璃主题面板</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/services.jpg" alt="高校主流服务库" /><br />
      <sub><b>15+ 高校主流服务库</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/theme_glacier.jpg" alt="玻璃色板 · 晴空冰川" /><br />
      <sub><b>玻璃色板 · 晴空冰川</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/settings.png" alt="偏好与快捷入口设置" /><br />
      <sub><b>偏好与快捷磁贴设置</b></sub>
    </td>
  </tr>
</table>

> <sub>以上均为 v1.1.0 真机实拍（使用示例收藏数据，不含个人设备信息）。</sub>

---

## 隐私与边界

1. **零网络权限，数据只留在本机**：仅声明 1 项可选权限 `CAMERA`（相册选图走系统 `PickVisualMedia`，无需存储权限）；数据以本地 JSON 存于应用私有目录，并通过 `allowBackup="false"` 与 `data_extraction_rules.xml` 排除云备份与设备迁移。
2. **只走系统标准公开接口**：不破解、不绕过、不干扰任何第三方平台的登录与支付流程，仅调用系统标准 Intent 与目标客户端对外导出的入口；所有外部跳转均由用户点击二次确认后触发。
3. **商标权归属**：提及的校园平台名称仅在指示跳转目标的必要范围内使用，商标及相关权利归各自权利人所有；如认为引用不妥请提 [Issue](https://github.com/anchend/CampusLifeHub/issues)，核实后及时更正或移除。
4. 完整条款见应用内《免责声明与使用须知》及 [PRIVACY.md](PRIVACY.md)。

---

## 本地构建

**技术栈**：Kotlin `2.3.20` · Jetpack Compose + Material 3 · 原生 Camera2 + ZXing `3.5.3` · `kotlinx.serialization` · JUnit 4（JDK 17/21，`compileSdk 37` / `minSdk 26`）

```bash
git clone https://github.com/anchend/CampusLifeHub.git
cd CampusLifeHub
./gradlew testDebugUnitTest   # 单元测试（34 条路由与安全边界用例）
./gradlew lintDebug           # Android Lint 静态检查
./gradlew assembleDebug       # Debug APK（Windows 使用 .\gradlew.bat）
```

> Release 签名读取仓库根目录的 `keystore.properties`（与 `.jks` 均在 `.gitignore` 中、不入库）；字段定义见 `app/build.gradle.kts`，缺失时 Release 构建会直接提示。

<details>
<summary><b>展开查看项目目录结构与后续计划</b></summary>

```text
app/src/
├── main/kotlin/app/campus/lifehub/
│   ├── MainActivity.kt            # 入口、边到边适配与快捷指令分发
│   ├── model/LifeHubModels.kt     # 领域模型与状态定义
│   ├── data/
│   │   ├── LifeHubStore.kt        # 私有目录原子读写与 schema 迁移
│   │   └── ServicePresets.kt      # 15+ 校园服务平台预设
│   ├── routing/
│   │   ├── QrRouter.kt            # 二维码解析、host 优先匹配与协议构造
│   │   └── ServiceLauncher.kt     # 系统标准公开 Intent 多通道启动
│   ├── scanner/                   # Camera2 实时扫描与相册两档离线解码
│   ├── tile/QuickTiles.kt         # 下拉控制中心磁贴
│   └── ui/
│       ├── LifeHubHomeScreen.kt   # 首页、场景入口与出站确认卡
│       ├── DisclaimerScreen.kt    # 免责声明全文与项目支持（微信/支付宝赞赏码）
│       ├── SheetsAndDialogs.kt    # 结果页、设置与配置弹窗
│       ├── glass/                 # 自研 Liquid Glass、弹簧动效与分级触感
│       └── theme/                 # 5 套玻璃色板与 Material You 动态取色
└── test/kotlin/app/campus/lifehub/
    ├── QrRouterTest.kt
    └── QrRouterEdgeCasesTest.kt
```

- **v1.1.0**（2026-12-13）：首个开源版本。统一离线扫一扫、本地收藏与高清重生成、标准公开 Intent 确认直达、零网络权限、5 套液态玻璃主题、下拉磁贴、配置备份与新版液态青瓷图标。
- 后续迭代方向见 [ROADMAP.md](ROADMAP.md)。

</details>

---

## 支持与开源

如果这个小工具刚好帮你在宿舍少切了几个 App，欢迎点一颗 **Star**，也欢迎提 [Issue](https://github.com/anchend/CampusLifeHub/issues) 或 PR 补充你所在高校的平台预设。

本项目完全免费、开源、无广告。如果你愿意自愿请作者喝杯咖啡：

<div align="center">
<table>
  <tr>
    <td align="center">
      <img src="docs/sponsor/wechat.png" width="180" alt="微信赞赏" /><br />
      <sub><b>微信赞赏</b></sub>
    </td>
    <td align="center">
      <img src="docs/sponsor/alipay.png" width="180" alt="支付宝赞赏" /><br />
      <sub><b>支付宝赞赏</b></sub>
    </td>
  </tr>
</table>
</div>

基于 [MIT License](LICENSE) 开源。
