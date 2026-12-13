package app.campus.lifehub.model

import kotlinx.serialization.Serializable

@Serializable
enum class ServiceCategory(val label: String) {
  SHOWER("洗浴 · 热水"),
  DRINK("直饮 · 开水"),
  LAUNDRY("洗衣 · 烘干"),
  CAMPUS("校园综合"),
  TOOL("快捷扫码")
}

@Serializable
enum class LaunchMode(val label: String, val summary: String) {
  AUTO_SMART("智能直达", "优先打开已安装应用，未安装时自动切换支付宝轻量入口"),
  ALIPAY_MINI_APP("轻量直达", "优先通过支付宝小程序或快捷搜索直达，减少应用切换"),
  NATIVE_APP("应用直达", "优先启动本机已安装的对应客户端"),
  WEBVIEW("浏览器打开", "交由手机默认浏览器打开该网页链接"),
  ALIPAY_SCAN("支付宝扫码", "直接拉起支付宝扫一扫"),
  WECHAT_SCAN("微信扫码", "直接拉起微信扫一扫")
}

@Serializable
enum class DeviceOpenChannel(val label: String, val summary: String) {
  ALIPAY_QR("支付宝直达设备", "免重复扫码，直接将设备二维码交由支付宝解析进入小程序"),
  NATIVE_APP("打开所属应用", "优先交由已安装的官方客户端处理，并复制设备码备用"),
  WEBVIEW("系统浏览器打开", "交由手机默认浏览器打开该网页链接"),
  WECHAT_COPY_SCAN("复制并开微信扫码", "复制设备内容后自动拉起微信扫一扫"),
  SYSTEM_BROWSER("系统默认打开", "交由手机默认浏览器或系统应用解析")
}

@Serializable
enum class AppThemeMode(val label: String) {
  SYSTEM("跟随系统"),
  LIGHT("浅色"),
  DARK("深色")
}

@Serializable
enum class GlassThemePalette(
  val label: String,
  val subtitle: String,
  val primaryHex: Long,
  val secondaryHex: Long,
  val tertiaryHex: Long
) {
  GLACIER("晴空冰川", "冷澈透蓝", 0xFF0284C7, 0xFF4F46E5, 0xFF0D9488),
  CELADON("晨雾青瓷", "温润碧青", 0xFF0D9488, 0xFF0284C7, 0xFF10B981),
  SUNSET("落日橘光", "暖阳珊瑚", 0xFFEA580C, 0xFFE11D48, 0xFFD97706),
  TWILIGHT("暮色紫罗", "静谧幽紫", 0xFF7C3AED, 0xFF4F46E5, 0xFFDB2777),
  GRAPHITE("霜灰曜石", "极简中性", 0xFF475569, 0xFF334155, 0xFF64748B)
}

@Serializable
data class LifeServiceItem(
  val id: String,
  val name: String,
  val subtitle: String,
  val category: ServiceCategory,
  val accentHex: Long,
  val packageNames: List<String> = emptyList(),
  val alipayAppId: String = "",
  val alipaySearchKeyword: String = "",
  val customScheme: String = "",
  val webUrl: String = "",
  val qrKeywords: List<String> = emptyList(),
  val preferredMode: LaunchMode = LaunchMode.AUTO_SMART,
  val boundDeviceId: String? = null,
  val pinned: Boolean = true,
  val useCount: Int = 0
)

@Serializable
data class SavedDevice(
  val id: String,
  val name: String,
  val serviceId: String? = null,
  val serviceLabel: String = "校园设备",
  val category: ServiceCategory = ServiceCategory.SHOWER,
  val rawQrContent: String,
  val deviceHint: String = "",
  val openVia: DeviceOpenChannel = DeviceOpenChannel.ALIPAY_QR,
  val useCount: Int = 0,
  val lastUsedAt: Long = 0L
)

@Serializable
data class TileBindings(
  val showerTargetServiceId: String = "pangguai",
  val showerTargetDeviceId: String? = null,
  val drinkTargetServiceId: String = "life798",
  val drinkTargetDeviceId: String? = null,
  val laundryTargetServiceId: String = "haier",
  val laundryTargetDeviceId: String? = null
)

@Serializable
data class LifeHubState(
  val schemaVersion: Int = 4,
  val onboardingCompleted: Boolean = false,
  // 免责声明勾选状态：首次打开强制阅读，勾选"我已阅读"后持久化为 true 不再弹出。
  // 旧存档反序列化时缺省为 false（会重新弹一次声明），无需迁移逻辑。
  val disclaimerAccepted: Boolean = false,
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val themePalette: GlassThemePalette = GlassThemePalette.GLACIER,
  val useDynamicColor: Boolean = false,
  val preferNoAppMode: Boolean = false,
  val services: List<LifeServiceItem> = emptyList(),
  val devices: List<SavedDevice> = emptyList(),
  val tileBindings: TileBindings = TileBindings()
)

data class InstalledAppInfo(
  val packageName: String,
  val label: String
)
