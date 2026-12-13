package app.campus.lifehub.routing

import app.campus.lifehub.data.ServicePresets
import app.campus.lifehub.model.DeviceOpenChannel
import app.campus.lifehub.model.LifeServiceItem
import app.campus.lifehub.model.ServiceCategory
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class QrParseResult(
  val rawContent: String,
  val matchedService: LifeServiceItem?,
  val platformLabel: String,
  val category: ServiceCategory,
  val host: String,
  val deviceHint: String,
  val isWebUrl: Boolean,
  val isAlipayQr: Boolean,
  val isWechatQr: Boolean,
  val suggestedChannel: DeviceOpenChannel,
  val detectedAlipayAppId: String? = null
)

object QrRouter {

  private val deviceParamKeys = listOf(
    "deviceid", "device_id", "devid", "dev_id", "devno", "dev_no",
    "machineid", "machine_id", "machineno", "sn", "mac", "code",
    "qrcode", "ep", "no", "id", "nid", "did"
  )

  /**
   * 按 id 合并用户服务与全国目录：
   * - 同 id 时保留用户的所有个性化配置（名称、小程序 AppID、打开方式、自定义链接等），
   *   同时把目录新增的 qrKeywords 与 packageNames 并入，确保升级目录关键词立即生效；
   * - 目录中不存在的用户自定义服务原样保留在后面。
   */
  private fun mergePoolById(services: List<LifeServiceItem>): List<LifeServiceItem> {
    val catalog = ServicePresets.allCampusCatalog()
    val catalogIds = catalog.mapTo(mutableSetOf()) { it.id }
    val userById = services.associateBy { it.id }
    val merged = catalog.map { preset ->
      val user = userById[preset.id] ?: return@map preset
      user.copy(
        qrKeywords = (preset.qrKeywords + user.qrKeywords).filter { it.isNotBlank() }.distinct(),
        packageNames = (user.packageNames + preset.packageNames).filter { it.isNotBlank() }.distinct()
      )
    }
    return merged + services.filterNot { it.id in catalogIds }
  }

  private fun matchService(
    host: String,
    lowerRaw: String,
    pool: List<LifeServiceItem>
  ): LifeServiceItem? {
    // 优先匹配域名 host：避免某个平台的设备编号/路径里偶然包含另一平台的短关键词而发生跨平台误判。
    if (host.isNotBlank()) {
      pool.firstOrNull { service ->
        service.qrKeywords.any { kw ->
          kw.isNotBlank() && host.contains(kw.lowercase())
        }
      }?.let { return it }
    }
    return pool.firstOrNull { service ->
      service.qrKeywords.any { kw ->
        kw.isNotBlank() && lowerRaw.contains(kw.lowercase())
      }
    }
  }

  fun parse(rawInput: String, services: List<LifeServiceItem>): QrParseResult {
    val raw = rawInput.trim()
    val lower = raw.lowercase()

    val isHttp = lower.startsWith("http://") || lower.startsWith("https://")
    val uri = runCatching { URI(raw) }.getOrNull()
    val host = uri?.host.orEmpty().lowercase()

    val isAlipayQr = lower.startsWith("alipays://") ||
      lower.startsWith("alipayqr://") ||
      host.contains("alipay.com") ||
      host.contains("alipay.cn")

    val isWechatQr = lower.startsWith("weixin://") ||
      host.contains("weixin.qq.com") ||
      host.contains("wx.qq.com")

    val searchPool = mergePoolById(services)
    val matched = matchService(host = host, lowerRaw = lower, pool = searchPool)

    val platformLabel = when {
      matched != null -> matched.name
      isAlipayQr -> "支付宝二维码"
      isWechatQr -> "微信二维码"
      isHttp && host.isNotBlank() -> host
      else -> "校园设备码"
    }

    val category = matched?.category ?: when {
      lower.contains("wash") || lower.contains("laundry") || lower.contains("dry") -> ServiceCategory.LAUNDRY
      lower.contains("shower") || lower.contains("bath") -> ServiceCategory.SHOWER
      lower.contains("drink") || lower.contains("water") || lower.contains("kettle") -> ServiceCategory.DRINK
      isHttp -> ServiceCategory.CAMPUS
      else -> ServiceCategory.TOOL
    }

    val deviceHint = extractDeviceHint(raw, uri)
    val detectedAlipayAppId = if (isAlipayQr) extractAlipayAppId(uri) else null

    val suggestedChannel = when {
      isWechatQr -> DeviceOpenChannel.WECHAT_COPY_SCAN
      isAlipayQr -> DeviceOpenChannel.ALIPAY_QR
      matched != null && matched.id == "life798" && isHttp -> DeviceOpenChannel.NATIVE_APP
      matched != null -> DeviceOpenChannel.ALIPAY_QR
      isHttp -> DeviceOpenChannel.SYSTEM_BROWSER
      else -> DeviceOpenChannel.ALIPAY_QR
    }

    return QrParseResult(
      rawContent = raw,
      matchedService = matched,
      platformLabel = platformLabel,
      category = category,
      host = host,
      deviceHint = deviceHint,
      isWebUrl = isHttp,
      isAlipayQr = isAlipayQr,
      isWechatQr = isWechatQr,
      suggestedChannel = suggestedChannel,
      detectedAlipayAppId = detectedAlipayAppId
    )
  }

  fun extractAlipayAppId(parsedUri: URI?): String? {
    val query = parsedUri?.rawQuery.orEmpty()
    if (query.isBlank()) return null
    val appId = query.split("&")
      .mapNotNull { part ->
        val idx = part.indexOf('=')
        if (idx <= 0) null
        else part.substring(0, idx).lowercase() to part.substring(idx + 1)
      }
      .firstOrNull { it.first == "appid" && it.second.isNotBlank() }
      ?.second
      ?.trim()
      ?: return null
    // 排除支付宝系统内置扫码/搜索等通用容器 appId
    if (appId in setOf("10000007", "20001003", "20000067")) return null
    return appId.takeIf { it.length in 8..32 && it.all { ch -> ch.isLetterOrDigit() } }
  }

  fun extractDeviceHint(raw: String, parsedUri: URI? = runCatching { URI(raw) }.getOrNull()): String {
    val query = parsedUri?.rawQuery.orEmpty()
    if (query.isNotBlank()) {
      val pairs = query.split("&").mapNotNull { part ->
        val idx = part.indexOf('=')
        if (idx <= 0) null
        else part.substring(0, idx).lowercase() to part.substring(idx + 1)
      }
      for (key in deviceParamKeys) {
        val hit = pairs.firstOrNull { it.first == key && it.second.isNotBlank() }
        if (hit != null) {
          return hit.second.take(28)
        }
      }
    }

    val pathSegments = parsedUri?.path.orEmpty()
      .split("/")
      .filter { it.isNotBlank() }
    val numericOrCodeSegment = pathSegments.lastOrNull { seg ->
      seg.length in 4..28 && seg.any(Char::isDigit)
    }
    if (numericOrCodeSegment != null) {
      return numericOrCodeSegment
    }

    if (parsedUri?.host?.isNotBlank() == true) {
      return parsedUri.host
    }
    return raw.take(28)
  }

  fun buildAlipayQrUri(rawQr: String): String {
    val trimmed = rawQr.trim()
    if (trimmed.startsWith("alipays://", ignoreCase = true) ||
      trimmed.startsWith("alipayqr://", ignoreCase = true)
    ) {
      return trimmed
    }
    val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
    return "alipays://platformapi/startapp?saId=10000007&qrcode=$encoded"
  }

  fun buildAlipayMiniAppUri(appId: String, page: String = ""): String {
    val cleanId = appId.trim()
    val base = "alipays://platformapi/startapp?appId=$cleanId"
    val cleanPage = page.trim()
    return if (cleanPage.isBlank()) {
      base
    } else {
      val encodedPage = URLEncoder.encode(cleanPage, StandardCharsets.UTF_8.name())
      "$base&page=$encodedPage"
    }
  }

  fun buildAlipaySearchUri(keyword: String): String {
    val clean = keyword.trim()
    if (clean.isBlank()) return "alipays://platformapi/startapp?appId=20001003"
    val encodedQuery = URLEncoder.encode("keyword=$clean", StandardCharsets.UTF_8.name())
    return "alipays://platformapi/startapp?appId=20001003&query=$encodedQuery"
  }

  fun buildAlipayScanUri(): String = "alipayqr://platformapi/startapp?saId=10000007"

  /**
   * 不使用未公开的微信私有 scheme，拉起微信后由用户自行点击右上角「+」→「扫一扫」。
   */
  fun buildWechatScanUri(): String? = null
}
