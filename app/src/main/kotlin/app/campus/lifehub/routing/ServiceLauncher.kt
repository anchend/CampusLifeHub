package app.campus.lifehub.routing

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.campus.lifehub.MainActivity
import app.campus.lifehub.R
import app.campus.lifehub.model.DeviceOpenChannel
import app.campus.lifehub.model.InstalledAppInfo
import app.campus.lifehub.model.LaunchMode
import app.campus.lifehub.model.LifeServiceItem
import app.campus.lifehub.model.SavedDevice
import app.campus.lifehub.model.ServiceCategory
import java.net.URI

data class LaunchOutcome(
  val success: Boolean,
  val message: String
)

object ServiceLauncher {

  const val ALIPAY_PACKAGE = "com.eg.android.AlipayGphone"
  const val WECHAT_PACKAGE = "com.tencent.mm"

  /** 慧生活798 原生客户端包名及其对外导出的 NFC 落地页入口。 */
  private const val LIFE798_PACKAGE = "com.cloudora.android"
  private const val LIFE798_NFC_ACTIVITY = "com.ilife.module.device.view.activity.NfcActivity"
  private const val LIFE798_NFC_URL_PREFIX = "https://i.hnkzy.com/nfc.html?q="
  private const val LIFE798_SERVICE_ID = "life798"
  private val LIFE798_ALLOWED_HOSTS = listOf("hnkzy", "cloudora")

  fun isHttpUrl(raw: String): Boolean {
    val trimmed = raw.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
      trimmed.startsWith("https://", ignoreCase = true)
  }

  fun isCleartextHttpUrl(raw: String): Boolean =
    raw.trim().startsWith("http://", ignoreCase = true)

  fun isPackageInstalled(context: Context, packageName: String): Boolean {
    if (packageName.isBlank()) return false
    return runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
          packageName,
          PackageManager.PackageInfoFlags.of(0)
        )
      } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(packageName, 0)
      }
      true
    }.getOrDefault(false)
  }

  fun findInstalledPackage(context: Context, candidates: List<String>): String? =
    candidates.firstOrNull { isPackageInstalled(context, it) }

  fun listLaunchableApps(context: Context): List<InstalledAppInfo> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val pm = context.packageManager
    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    } else {
      @Suppress("DEPRECATION")
      pm.queryIntentActivities(intent, 0)
    }
    return resolved
      .mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == context.packageName) return@mapNotNull null
        val label = info.loadLabel(pm).toString().trim()
        if (label.isBlank()) null else InstalledAppInfo(pkg, label)
      }
      .distinctBy { it.packageName }
      .sortedBy { it.label.lowercase() }
  }

  fun launchService(
    context: Context,
    service: LifeServiceItem,
    boundDevice: SavedDevice?,
    preferNoAppMode: Boolean
  ): LaunchOutcome {
    // 若服务已绑定常用设备，直接跳转该设备入口
    if (boundDevice != null) {
      return launchDevice(context, boundDevice, service)
    }

    val effectiveMode = if (preferNoAppMode && service.preferredMode == LaunchMode.AUTO_SMART) {
      LaunchMode.ALIPAY_MINI_APP
    } else {
      service.preferredMode
    }

    return when (effectiveMode) {
      LaunchMode.ALIPAY_SCAN -> launchAlipayScan(context)
      LaunchMode.WECHAT_SCAN -> launchWechatScan(context)
      LaunchMode.WEBVIEW -> openServiceWebUrl(context, service)
      LaunchMode.NATIVE_APP -> {
        tryOpenNativeOrScheme(context, service)
          ?: tryOpenAlipayMiniOrSearch(context, service)
          ?: LaunchOutcome(false, "未检测到 ${service.name}，且无法唤起支付宝兜底")
      }
      LaunchMode.ALIPAY_MINI_APP -> {
        tryOpenAlipayMiniOrSearch(context, service)
          ?: tryOpenNativeOrScheme(context, service)
          ?: LaunchOutcome(false, "未检测到支付宝或 ${service.name}，请先安装支付宝或原应用")
      }
      LaunchMode.AUTO_SMART -> {
        tryOpenNativeOrScheme(context, service)
          ?: tryOpenAlipayMiniOrSearch(context, service)
          ?: if (isHttpUrl(service.webUrl)) {
            openServiceWebUrl(context, service)
          } else {
            LaunchOutcome(false, "未安装 ${service.name}，也未检测到支付宝")
          }
      }
    }
  }

  private fun openServiceWebUrl(context: Context, service: LifeServiceItem): LaunchOutcome {
    val cleanUrl = service.webUrl.trim()
    if (!isHttpUrl(cleanUrl)) {
      return LaunchOutcome(false, "${service.name} 尚未配置有效网页链接，请在卡片设置中填写")
    }
    return if (openUri(context, cleanUrl)) {
      LaunchOutcome(true, "已交由系统浏览器打开 ${service.name}")
    } else {
      copyToClipboard(context, service.name, cleanUrl)
      LaunchOutcome(false, "未找到可用的系统浏览器，链接已复制到剪贴板")
    }
  }

  fun launchDevice(
    context: Context,
    device: SavedDevice,
    linkedService: LifeServiceItem?
  ): LaunchOutcome {
    return when (device.openVia) {
      DeviceOpenChannel.ALIPAY_QR -> {
        val directLaunch = if (linkedService?.id == LIFE798_SERVICE_ID) {
          launchLife798DeviceDetail(context, device.name, device.rawQrContent)
        } else {
          null
        }
        directLaunch ?: run {
          val uri = QrRouter.buildAlipayQrUri(device.rawQrContent)
          if (openUri(context, uri)) {
            LaunchOutcome(true, "已通过支付宝打开「${device.name}」")
          } else if (isHttpUrl(device.rawQrContent) && openUri(context, device.rawQrContent.trim())) {
            LaunchOutcome(true, "未检测到支付宝，已交由系统浏览器打开")
          } else {
            copyToClipboard(context, device.name, device.rawQrContent)
            LaunchOutcome(false, "未检测到支付宝，已复制设备码到剪贴板")
          }
        }
      }
      DeviceOpenChannel.NATIVE_APP -> {
        val directLaunch = if (linkedService?.id == LIFE798_SERVICE_ID) {
          launchLife798DeviceDetail(context, device.name, device.rawQrContent)
        } else {
          null
        }
        directLaunch ?: run {
          copyToClipboard(context, device.name, device.rawQrContent)
          if (linkedService != null) {
            // 1) 优先尝试标准公开 App Link / Deep Link：若官方客户端公开声明了该 URL 的 Intent 过滤器，直接交由其处理
            tryOpenUrlInInstalledApp(context, device.name, device.rawQrContent, linkedService)
              // 2) 若用户显式配置了自定义协议，尝试按自定义协议唤起
              ?: buildNativeDeepLink(linkedService, device.rawQrContent)
                ?.takeIf { openUri(context, it) }
                ?.let { LaunchOutcome(true, "已复制设备码并打开「${linkedService.name}」") }
              // 3) 回退到通过系统标准 Launcher Intent 打开官方客户端首页
              ?: tryOpenNativeOrScheme(context, linkedService)
                ?.let { LaunchOutcome(true, "已复制设备码并打开「${linkedService.name}」") }
              ?: LaunchOutcome(false, "未安装 ${linkedService.name}，设备内容已复制")
          } else {
            LaunchOutcome(false, "该设备未关联原 App，已复制设备内容")
          }
        }
      }
      DeviceOpenChannel.WEBVIEW, DeviceOpenChannel.SYSTEM_BROWSER -> {
        val cleanContent = device.rawQrContent.trim()
        if (!isScannedContentSchemeAllowed(cleanContent)) {
          copyToClipboard(context, device.name, device.rawQrContent)
          val scheme = cleanContent.substringBefore(':', missingDelimiterValue = "(无协议)")
          LaunchOutcome(
            false,
            "该二维码使用了不受支持的协议「${scheme.take(24)}」，出于安全考虑未打开，内容已复制"
          )
        } else if (openUri(context, cleanContent)) {
          LaunchOutcome(true, "已交由系统打开「${device.name}」")
        } else {
          copyToClipboard(context, device.name, device.rawQrContent)
          LaunchOutcome(false, "系统无法直接解析该链接，已复制到剪贴板")
        }
      }
      DeviceOpenChannel.WECHAT_COPY_SCAN -> {
        copyToClipboard(context, device.name, device.rawQrContent)
        if (launchPackage(context, WECHAT_PACKAGE)) {
          LaunchOutcome(true, "已复制设备码并打开微信，请点右上角「+」→「扫一扫」")
        } else {
          LaunchOutcome(false, "未检测到微信，已复制设备码到剪贴板")
        }
      }
    }
  }

  fun launchAlipayScan(context: Context): LaunchOutcome {
    return if (openUri(context, QrRouter.buildAlipayScanUri()) ||
      openUri(context, "alipays://platformapi/startapp?appId=10000007")
    ) {
      LaunchOutcome(true, "已拉起支付宝扫一扫")
    } else {
      LaunchOutcome(false, "未检测到支付宝")
    }
  }

  fun launchWechatScan(context: Context): LaunchOutcome {
    return if (launchPackage(context, WECHAT_PACKAGE)) {
      LaunchOutcome(true, "已打开微信，请点右上角「+」→「扫一扫」")
    } else {
      LaunchOutcome(false, "未检测到微信")
    }
  }

  fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
  }

  fun pinServiceToHomeScreen(context: Context, service: LifeServiceItem): LaunchOutcome {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
      return LaunchOutcome(false, "当前桌面暂不支持固定快捷方式")
    }
    val intent = Intent(context, MainActivity::class.java).apply {
      action = MainActivity.ACTION_LAUNCH_SERVICE
      putExtra(MainActivity.EXTRA_SERVICE_ID, service.id)
    }
    val iconRes = when (service.category) {
      ServiceCategory.SHOWER -> R.drawable.ic_shortcut_shower
      ServiceCategory.DRINK -> R.drawable.ic_shortcut_drink
      ServiceCategory.LAUNDRY -> R.drawable.ic_shortcut_laundry
      else -> R.drawable.ic_shortcut_scan
    }
    val shortcut = ShortcutInfoCompat.Builder(context, "svc_${service.id}")
      .setShortLabel(shortcutLabel(service.name))
      .setLongLabel("一码校园 · 直达 ${service.name}")
      .setIcon(IconCompat.createWithResource(context, iconRes))
      .setIntent(intent)
      .build()
    val ok = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    return if (ok) LaunchOutcome(true, "已请求将「一码校园·${service.name}」固定到桌面")
    else LaunchOutcome(false, "未能创建桌面快捷方式，请检查桌面权限")
  }

  fun pinDeviceToHomeScreen(context: Context, device: SavedDevice): LaunchOutcome {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
      return LaunchOutcome(false, "当前桌面暂不支持固定快捷方式")
    }
    val intent = Intent(context, MainActivity::class.java).apply {
      action = MainActivity.ACTION_LAUNCH_DEVICE
      putExtra(MainActivity.EXTRA_DEVICE_ID, device.id)
    }
    val iconRes = when (device.category) {
      ServiceCategory.SHOWER -> R.drawable.ic_shortcut_shower
      ServiceCategory.DRINK -> R.drawable.ic_shortcut_drink
      ServiceCategory.LAUNDRY -> R.drawable.ic_shortcut_laundry
      else -> R.drawable.ic_shortcut_scan
    }
    val shortcut = ShortcutInfoCompat.Builder(context, "dev_${device.id}")
      .setShortLabel(shortcutLabel(device.name))
      .setLongLabel("一码校园 · 一键直达 ${device.name}")
      .setIcon(IconCompat.createWithResource(context, iconRes))
      .setIntent(intent)
      .build()
    val ok = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    return if (ok) LaunchOutcome(true, "已请求将「一码校园·${device.name}」固定到桌面")
    else LaunchOutcome(false, "未能创建桌面快捷方式，请检查桌面权限")
  }

  private fun shortcutLabel(name: String): String {
    val full = "一码校园·$name"
    return if (full.codePointCount(0, full.length) <= SHORTCUT_LABEL_MAX) {
      full
    } else {
      name.takeCodePoints(SHORTCUT_LABEL_MAX)
    }
  }

  private fun String.takeCodePoints(max: Int): String {
    if (codePointCount(0, length) <= max) return this
    return substring(0, offsetByCodePoints(0, max)) + "…"
  }

  /**
   * 调用慧生活798 对外导出的 NFC 落地页入口，以等价于轻触设备标签的方式打开对应设备详情页。
   * 未安装客户端、解析不出有效设备编号或外部入口不可用时返回 null，由调用方安全回退。
   */
  private fun launchLife798DeviceDetail(
    context: Context,
    deviceName: String,
    rawContent: String
  ): LaunchOutcome? {
    if (!isPackageInstalled(context, LIFE798_PACKAGE)) return null
    val sn = extractLife798Sn(rawContent) ?: return null
    val intent = Intent(
      Intent.ACTION_VIEW,
      Uri.parse(LIFE798_NFC_URL_PREFIX + Uri.encode(sn))
    ).apply {
      setClassName(LIFE798_PACKAGE, LIFE798_NFC_ACTIVITY)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
      context.startActivity(intent)
      LaunchOutcome(true, "已直达「$deviceName」的设备页")
    }.getOrNull()
  }

  /**
   * 从设备码提取慧生活798 的纯数字设备编号（支持纯数字裸码、`?q=`/`?id=` query 参数及 `/q/1/<SN>` 末段路径）。
   * URL 形态会校验域名归属，避免无关链接误匹配。
   */
  internal fun extractLife798Sn(rawContent: String): String? {
    val trimmed = rawContent.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.length >= 6 && trimmed.all(Char::isDigit)) return trimmed
    if (!isHttpUrl(trimmed)) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val host = uri.host.orEmpty().lowercase()
    if (LIFE798_ALLOWED_HOSTS.none { host.contains(it) }) return null

    val query = uri.rawQuery.orEmpty()
    if (query.isNotBlank()) {
      val pairs = query.split("&").mapNotNull { part ->
        val idx = part.indexOf('=')
        if (idx <= 0) null
        else part.substring(0, idx).lowercase() to part.substring(idx + 1).trim()
      }
      for (key in listOf("q", "id")) {
        val hit = pairs.firstOrNull { it.first == key }?.second
        if (!hit.isNullOrEmpty() && hit.all(Char::isDigit)) {
          return hit
        }
      }
    }

    val lastSegment = uri.rawPath.orEmpty()
      .split("/")
      .lastOrNull { it.isNotBlank() }
      ?.trim()
      ?: return null
    return lastSegment.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
  }

  /**
   * 通过 Android 标准隐式 Intent + setPackage 探测目标官方客户端是否公开声明了对该 URL 的 App Link / Deep Link 支持。
   * 不硬编码任何第三方内部组件名，仅走系统公开 Intent 分发；未声明公开过滤器时返回 null 由调用方回退。
   */
  private fun tryOpenUrlInInstalledApp(
    context: Context,
    deviceName: String,
    rawContent: String,
    service: LifeServiceItem
  ): LaunchOutcome? {
    val cleanUrl = rawContent.trim()
    if (!isHttpUrl(cleanUrl)) return null
    val installedPkg = findInstalledPackage(context, service.packageNames) ?: return null
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
      setPackage(installedPkg)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val pm = context.packageManager
    val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
    } else {
      @Suppress("DEPRECATION")
      pm.resolveActivity(intent, 0)
    }
    if (resolved == null) return null
    return runCatching {
      context.startActivity(intent)
      LaunchOutcome(true, "已通过「${service.name}」打开「$deviceName」")
    }.getOrNull()
  }

  /**
   * 当用户为服务显式配置了 customScheme 且设备码为 HTTP(S) URL 时生成深链：
   * - 若 customScheme 已包含 "://"（完整 URI，如 "app://open"），直接返回该 URI；
   * - 若仅为裸 scheme 名称（如 "myapp"），提取 URL 的 path/query/fragment 并去掉前导 "/" 拼接，避免出现三斜杠。
   */
  internal fun buildNativeDeepLink(service: LifeServiceItem, rawContent: String): String? {
    val scheme = service.customScheme.trim()
    if (scheme.isBlank()) return null
    if (scheme.contains("://")) return scheme
    val trimmed = rawContent.trim()
    if (!isHttpUrl(trimmed)) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val cleanPath = uri.rawPath.orEmpty().trimStart('/')
    val pathAndQuery = buildString {
      if (cleanPath.isNotEmpty()) append(cleanPath)
      val q = uri.rawQuery
      if (!q.isNullOrEmpty()) {
        append('?')
        append(q)
      }
      val f = uri.rawFragment
      if (!f.isNullOrEmpty()) {
        append('#')
        append(f)
      }
    }
    if (pathAndQuery.isEmpty()) return null
    return "$scheme://$pathAndQuery"
  }

  private fun tryOpenNativeOrScheme(context: Context, service: LifeServiceItem): LaunchOutcome? {
    val scheme = service.customScheme.trim()
    if (scheme.contains("://") && openUri(context, scheme)) {
      return LaunchOutcome(true, "已通过自定义协议打开 ${service.name}")
    }
    val installedPkg = findInstalledPackage(context, service.packageNames)
    if (installedPkg != null && launchPackage(context, installedPkg)) {
      return LaunchOutcome(true, "已打开 ${service.name}")
    }
    return null
  }

  private fun tryOpenAlipayMiniOrSearch(context: Context, service: LifeServiceItem): LaunchOutcome? {
    if (!isPackageInstalled(context, ALIPAY_PACKAGE)) return null
    if (service.alipayAppId.isNotBlank()) {
      val uri = QrRouter.buildAlipayMiniAppUri(service.alipayAppId)
      if (openUri(context, uri)) {
        return LaunchOutcome(true, "已通过支付宝直达「${service.name}」小程序")
      }
    }
    if (service.alipaySearchKeyword.isNotBlank()) {
      copyToClipboard(context, service.name, service.alipaySearchKeyword)
      val searchUri = QrRouter.buildAlipaySearchUri(service.alipaySearchKeyword)
      if (openUri(context, searchUri)) {
        return LaunchOutcome(true, "已跳支付宝搜索「${service.alipaySearchKeyword}」（已复制关键词）")
      }
    }
    return null
  }

  private fun launchPackage(context: Context, packageName: String): Boolean {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  /**
   * 扫码内容允许交由系统打开的协议白名单：防止恶意贴纸通过 intent://、file://、market:// 等协议唤起任意组件。
   */
  private val SCANNED_CONTENT_SCHEMES = setOf(
    "http", "https", "alipays", "alipayqr", "weixin"
  )

  fun isScannedContentSchemeAllowed(rawUri: String): Boolean {
    val trimmed = rawUri.trim()
    val scheme = trimmed.substringBefore(':', missingDelimiterValue = "").lowercase()
    if (scheme.isEmpty()) return false
    return scheme in SCANNED_CONTENT_SCHEMES
  }

  fun openUri(context: Context, rawUri: String?): Boolean {
    val clean = rawUri?.trim()
    if (clean.isNullOrBlank()) return false
    return runCatching {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  private const val SHORTCUT_LABEL_MAX = 8
}
