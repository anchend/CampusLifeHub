package app.campus.lifehub

import app.campus.lifehub.data.ServicePresets
import app.campus.lifehub.model.DeviceOpenChannel
import app.campus.lifehub.model.LaunchMode
import app.campus.lifehub.model.LifeServiceItem
import app.campus.lifehub.model.ServiceCategory
import app.campus.lifehub.routing.QrRouter
import app.campus.lifehub.routing.ServiceLauncher
import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * QrRouter 与 ServiceLauncher 纯逻辑的边界及回归用例。
 */
class QrRouterEdgeCasesTest {

  private val services = ServicePresets.defaultServices()

  // ---------- extractAlipayAppId ----------

  @Test
  fun alipaySystemAppIdsAreRejected() {
    for (id in listOf("10000007", "20001003", "20000067")) {
      val uri = URI("https://qr.alipay.com/x?appId=$id")
      assertNull("应排除系统容器 appId=$id", QrRouter.extractAlipayAppId(uri))
    }
  }

  @Test
  fun alipayAppIdLengthBoundaries() {
    assertEquals(null, QrRouter.extractAlipayAppId(URI("https://qr.alipay.com/x?appId=1234567")))
    assertEquals("12345678", QrRouter.extractAlipayAppId(URI("https://qr.alipay.com/x?appId=12345678")))
    val max = "a".repeat(32)
    assertEquals(max, QrRouter.extractAlipayAppId(URI("https://qr.alipay.com/x?appId=$max")))
    assertNull(QrRouter.extractAlipayAppId(URI("https://qr.alipay.com/x?appId=${"a".repeat(33)}")))
  }

  @Test
  fun alipayAppIdRejectsNonAlphanumericAndBlank() {
    assertNull(QrRouter.extractAlipayAppId(URI("https://qr.alipay.com/x?appId=2021_0007")))
    assertNull(QrRouter.extractAlipayAppId(URI("https://qr.alipay.com/x?appId=%20%20")))
    assertNull(QrRouter.extractAlipayAppId(URI("https://qr.alipay.com/x")))
    assertNull(QrRouter.extractAlipayAppId(null))
  }

  @Test
  fun alipayAppIdKeyIsCaseInsensitiveAndTrims() {
    assertEquals("202100000001", QrRouter.extractAlipayAppId(URI("https://qr.alipay.com/x?AppId=202100000001")))
    assertEquals("202100000001", QrRouter.extractAlipayAppId(URI("https://qr.alipay.com/x?APPID=202100000001")))
  }

  @Test
  fun alipayAppIdPicksFirstMatchingPair() {
    val uri = URI("https://qr.alipay.com/x?a=1&appId=202100000009&appId=999999999")
    assertEquals("202100000009", QrRouter.extractAlipayAppId(uri))
  }

  // ---------- extractDeviceHint 优先级 ----------

  @Test
  fun deviceHintPrefersEarlierKeyInPriorityList() {
    val hint = QrRouter.extractDeviceHint("https://x.com/p?sn=SN111&deviceId=DEV222")
    assertEquals("DEV222", hint)
  }

  @Test
  fun deviceHintFallsBackToPathThenHost() {
    assertEquals("A1024", QrRouter.extractDeviceHint("https://x.com/device/A1024"))
    assertEquals("x.com", QrRouter.extractDeviceHint("https://x.com/"))
    assertEquals("不是链接的一段话", QrRouter.extractDeviceHint("不是链接的一段话"))
  }

  @Test
  fun deviceHintTruncatesTo28Chars() {
    val long = "D".repeat(64)
    assertEquals(28, QrRouter.extractDeviceHint("https://x.com/p?deviceId=$long").length)
  }

  // ---------- parse 的分支 ----------

  @Test
  fun wechatQrNeverSuggestsPrivateScheme() {
    val result = QrRouter.parse("weixin://dl/scan?code=ABC", services)
    assertTrue(result.isWechatQr)
    assertEquals(DeviceOpenChannel.WECHAT_COPY_SCAN, result.suggestedChannel)
    assertNull(QrRouter.buildWechatScanUri())
  }

  @Test
  fun unknownBareTextFallsBackWithoutCrashing() {
    val result = QrRouter.parse("随便一段不是二维码的文字", services)
    assertEquals("校园设备码", result.platformLabel)
    assertEquals(DeviceOpenChannel.ALIPAY_QR, result.suggestedChannel)
    assertNull(result.detectedAlipayAppId)
  }

  @Test
  fun keywordMatchBeatsGenericHttpBranch() {
    val result = QrRouter.parse("https://unknown-host.example/laundry?sn=W1", services)
    assertEquals(ServiceCategory.LAUNDRY, result.category)
    assertEquals(DeviceOpenChannel.SYSTEM_BROWSER, result.suggestedChannel)
  }

  @Test
  fun parseTrimsSurroundingWhitespace() {
    val result = QrRouter.parse("  https://qr.qiekj.com/bath/device?devNo=PG1  ", services)
    assertEquals("pangguai", result.matchedService?.id)
  }

  // ---------- 常见平台域名与防跨平台误匹配回归 ----------

  @Test
  fun hnkzyHostMapsToLife798() {
    val result = QrRouter.parse("https://i.hnkzy.com/q/1/860000000000001", services)
    assertEquals("life798", result.matchedService?.id)
    assertEquals("慧生活798", result.platformLabel)
    assertEquals(DeviceOpenChannel.NATIVE_APP, result.suggestedChannel)
  }

  @Test
  fun qiekjHostMapsToPangguai() {
    val result = QrRouter.parse("https://h5.qiekj.com/skip?SN=860000000000002", services)
    assertEquals("pangguai", result.matchedService?.id)
    assertEquals("胖乖生活", result.platformLabel)
  }

  @Test
  fun weilaikjHostMapsToWeilaiCampus() {
    val result = QrRouter.parse("https://m.weilaikj.com/device?sn=WL001", services)
    assertEquals("weilai", result.matchedService?.id)
    assertEquals("蔚来校园", result.platformLabel)
  }

  @Test
  fun numeric798InOtherPlatformSnDoesNotHijackToLife798() {
    // 其他平台的设备编号里碰巧出现 "798" 时，不得被误判为慧生活798
    val ujing = QrRouter.parse("https://m.ujing.app/start?sn=8679801234", services)
    assertEquals("ujing", ujing.matchedService?.id)
    assertEquals("U净洗衣", ujing.platformLabel)

    val unknown = QrRouter.parse("https://dorm.example.edu.cn/device?sn=107982", services)
    assertNull(unknown.matchedService)
    assertEquals("dorm.example.edu.cn", unknown.platformLabel)
  }

  // ---------- 目录数据自身的约束 ----------

  @Test
  fun campusCatalogHasNoDuplicateIdsOrBlankKeywords() {
    val catalog = ServicePresets.allCampusCatalog()
    val ids = catalog.map { it.id }
    assertEquals("预设 id 不能重复：$ids", ids.size, ids.toSet().size)

    catalog.forEach { item ->
      assertTrue("${item.id} 的名称不能为空", item.name.isNotBlank())
      val isLauncherTool = item.category == ServiceCategory.TOOL
      if (isLauncherTool) {
        assertTrue(
          "${item.id} 不是设备类服务，不该配二维码关键词",
          item.qrKeywords.none { it.isNotBlank() }
        )
      } else {
        assertTrue("${item.id} 至少要有一个二维码关键词", item.qrKeywords.any { it.isNotBlank() })
        assertTrue(
          "${item.id} 不应包含纯短数字关键词，避免误匹配其他平台设备编号",
          item.qrKeywords.none { kw -> kw.length <= 3 && kw.all(Char::isDigit) }
        )
      }
    }
  }

  @Test
  fun defaultServicesHaveDistinctIds() {
    val ids = ServicePresets.defaultServices().map { it.id }
    assertEquals(ids.size, ids.toSet().size)
  }

  @Test
  fun presetWebUrlsAreAllHttpsOrBlank() {
    ServicePresets.allCampusCatalog().forEach { item ->
      val url = item.webUrl
      assertTrue(
        "${item.id} 的 webUrl 必须是 https 或空，实际是：$url",
        url.isBlank() || url.startsWith("https://", ignoreCase = true)
      )
    }
  }

  // ---------- URI 构造 ----------

  @Test
  fun buildAlipayQrUriKeepsExistingSchemeUntouched() {
    val raw = "alipays://platformapi/startapp?appId=2021"
    assertEquals(raw, QrRouter.buildAlipayQrUri(raw))
  }

  @Test
  fun buildAlipayQrUriEncodesHttpPayload() {
    val uri = QrRouter.buildAlipayQrUri("https://x.com/a?b=1&c=2")
    assertTrue(uri.startsWith("alipays://platformapi/startapp?saId=10000007&qrcode="))
    assertTrue(!uri.substringAfter("qrcode=").contains("&"))
  }

  @Test
  fun buildAlipayMiniAppAndSearchUris() {
    assertEquals(
      "alipays://platformapi/startapp?appId=202100000001",
      QrRouter.buildAlipayMiniAppUri("202100000001")
    )
    assertTrue(
      QrRouter.buildAlipayMiniAppUri("202100000001", "pages/a?x=1")
        .startsWith("alipays://platformapi/startapp?appId=202100000001&page=")
    )
    assertEquals("alipays://platformapi/startapp?appId=20001003", QrRouter.buildAlipaySearchUri("  "))
  }

  // ---------- 匹配池合并 ----------

  @Test
  fun savedStaleCopyDoesNotShadowCatalogKeywordsAndPreservesUserConfig() {
    val staleLife798 = LifeServiceItem(
      id = "life798",
      name = "宿舍饮水机",
      subtitle = "自定义",
      category = ServiceCategory.DRINK,
      accentHex = 0xFF0D9488,
      alipayAppId = "2021009999999999",
      preferredMode = LaunchMode.NATIVE_APP,
      qrKeywords = listOf("custom-dorm-water")
    )
    val result = QrRouter.parse(
      "https://i.hnkzy.com/q/1/860000000000001",
      listOf(staleLife798)
    )
    assertEquals("life798", result.matchedService?.id)
    assertEquals("宿舍饮水机", result.platformLabel)
    assertEquals("2021009999999999", result.matchedService?.alipayAppId)
    assertEquals(LaunchMode.NATIVE_APP, result.matchedService?.preferredMode)
  }

  @Test
  fun userKeywordsAreMergedNotDiscarded() {
    val custom = LifeServiceItem(
      id = "pangguai",
      name = "胖乖生活",
      subtitle = "",
      category = ServiceCategory.SHOWER,
      accentHex = 0xFF0284C7,
      qrKeywords = listOf("my-dorm-code")
    )
    val result = QrRouter.parse("https://example.com/scan?c=my-dorm-code", listOf(custom))
    assertEquals("pangguai", result.matchedService?.id)
  }

  // ---------- ServiceLauncher 纯逻辑安全与协议拼接 ----------

  @Test
  fun scannedContentSchemeWhitelistBlocksDangerousSchemes() {
    assertTrue(ServiceLauncher.isScannedContentSchemeAllowed("https://example.com/a"))
    assertTrue(ServiceLauncher.isScannedContentSchemeAllowed("  HTTPS://example.com/a  "))
    assertTrue(ServiceLauncher.isScannedContentSchemeAllowed("alipays://platformapi/startapp"))
    assertFalse(ServiceLauncher.isScannedContentSchemeAllowed("intent://scan/#Intent;end"))
    assertFalse(ServiceLauncher.isScannedContentSchemeAllowed("file:///etc/passwd"))
    assertFalse(ServiceLauncher.isScannedContentSchemeAllowed("javascript:alert(1)"))
    assertFalse(ServiceLauncher.isScannedContentSchemeAllowed("content://media/external"))
    assertFalse(ServiceLauncher.isScannedContentSchemeAllowed("plain-text-no-scheme"))
  }

  @Test
  fun buildNativeDeepLinkAvoidsTripleSlashAndSupportsFullUri() {
    val bareSchemeService = LifeServiceItem(
      id = "demo",
      name = "示例",
      subtitle = "",
      category = ServiceCategory.DRINK,
      accentHex = 0xFF0D9488,
      customScheme = "demoapp"
    )
    assertEquals(
      "demoapp://q/1/12345?from=qr",
      ServiceLauncher.buildNativeDeepLink(bareSchemeService, "https://example.com/q/1/12345?from=qr")
    )

    val fullUriService = bareSchemeService.copy(customScheme = "demoapp://home")
    assertEquals(
      "demoapp://home",
      ServiceLauncher.buildNativeDeepLink(fullUriService, "https://example.com/q/1/12345")
    )
  }

  @Test
  fun extractLife798SnHandlesAllSupportedFormsAndRejectsForeignHosts() {
    assertEquals("860000000000001", ServiceLauncher.extractLife798Sn("860000000000001"))
    assertEquals(
      "860000000000001",
      ServiceLauncher.extractLife798Sn("https://i.hnkzy.com/nfc.html?q=860000000000001")
    )
    assertEquals(
      "860000000000002",
      ServiceLauncher.extractLife798Sn("https://i.hnkzy.com/nfc.html?id=860000000000002")
    )
    assertEquals(
      "860000000000003",
      ServiceLauncher.extractLife798Sn("https://i.hnkzy.com/q/1/860000000000003")
    )
    assertEquals(
      "860000000000004",
      ServiceLauncher.extractLife798Sn("HTTPS://I.HNKZY.COM/nfc.html?q=860000000000004")
    )
    assertNull(ServiceLauncher.extractLife798Sn("42"))
    assertNull(ServiceLauncher.extractLife798Sn("https://example.com/nfc.html?q=860000000000005"))
    assertNull(ServiceLauncher.extractLife798Sn("https://i.hnkzy.com/q/1/not-a-number"))
    assertNull(ServiceLauncher.extractLife798Sn("   "))
  }
}
