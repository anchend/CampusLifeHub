package app.campus.lifehub

import app.campus.lifehub.data.LifeHubStore
import app.campus.lifehub.data.ServicePresets
import app.campus.lifehub.model.DeviceOpenChannel
import app.campus.lifehub.model.GlassThemePalette
import app.campus.lifehub.model.LifeHubState
import app.campus.lifehub.model.ServiceCategory
import app.campus.lifehub.routing.QrRouter
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrRouterTest {

  private val services = ServicePresets.defaultServices()

  @Test
  fun parsePangguaiQrMatchesShowerCategory() {
    val result = QrRouter.parse("https://qr.qiekj.com/bath/device?devNo=PG99201", services)
    assertEquals("pangguai", result.matchedService?.id)
    assertEquals("胖乖生活", result.platformLabel)
    assertEquals(ServiceCategory.SHOWER, result.category)
    assertEquals("PG99201", result.deviceHint)
    assertEquals(DeviceOpenChannel.ALIPAY_QR, result.suggestedChannel)
  }

  @Test
  fun parseLife798MatchesDrinkAndQukzhiXiaolianMatchShower() {
    val life798 = QrRouter.parse("https://h5.cloudora.cn/life798/scan?deviceId=79804218", services)
    assertEquals("life798", life798.matchedService?.id)
    assertEquals(ServiceCategory.DRINK, life798.category)
    assertEquals("79804218", life798.deviceHint)

    val quzhi = QrRouter.parse("https://m.klcxkj.com/zqxy?devId=QZ3012", services)
    assertEquals("quzhi", quzhi.matchedService?.id)
    assertEquals(ServiceCategory.SHOWER, quzhi.category)

    val xiaolian = QrRouter.parse("https://app.xiaolian.cn/device/XL8801", services)
    assertEquals("xiaolian", xiaolian.matchedService?.id)
    assertEquals(ServiceCategory.SHOWER, xiaolian.category)
  }

  @Test
  fun parseMainstreamLaundryCatalogEvenWhenNotOnHome() {
    val haier = QrRouter.parse("https://wash.haier.net/scan/HR102488", services)
    assertEquals("haier", haier.matchedService?.id)
    assertEquals("HR102488", haier.deviceHint)

    val ujing = QrRouter.parse("https://m.ujing.midea.com/start?sn=UJ5566", services)
    assertEquals("ujing", ujing.matchedService?.id)
    assertEquals("UJ5566", ujing.deviceHint)

    val youxi = QrRouter.parse("https://h5.zhishan.cn/youxi?machineId=YX204", services)
    assertEquals("youxi", youxi.matchedService?.id)
    assertEquals("悠洗", youxi.platformLabel)

    val xiaoyi = QrRouter.parse("https://api.xiaoyi.com/wash?code=XY908", services)
    assertEquals("xiaoyi", xiaoyi.matchedService?.id)
    assertEquals("小依洗衣", xiaoyi.platformLabel)

    val weilai = QrRouter.parse("https://m.weilaixi.com/start?id=WL778", services)
    assertEquals("weilai", weilai.matchedService?.id)
    assertEquals("蔚来校园", weilai.platformLabel)
  }

  @Test
  fun parseCampusComprehensiveServicesFromCatalog() {
    val wanmei = QrRouter.parse("https://h5.17wanxiao.com/pay?id=WM100", services)
    assertEquals("wanmei", wanmei.matchedService?.id)
    assertEquals(ServiceCategory.CAMPUS, wanmei.category)

    val yixiaoyuan = QrRouter.parse("https://m.yunma.com/yixiaoyuan?no=YX88", services)
    assertEquals("yixiaoyuan", yixiaoyuan.matchedService?.id)
    assertEquals("易校园", yixiaoyuan.platformLabel)
  }

  @Test
  fun parseGenericHttpUrlSuggestsSystemBrowser() {
    val result = QrRouter.parse("https://electric.campus.edu.cn/pay/room?id=B403", services)
    assertTrue(result.isWebUrl)
    assertFalse(result.isAlipayQr)
    assertFalse(result.isWechatQr)
    assertEquals(DeviceOpenChannel.SYSTEM_BROWSER, result.suggestedChannel)
    assertEquals("B403", result.deviceHint)
  }

  @Test
  fun buildAlipaySchemesEncodeCorrectly() {
    val qrUri = QrRouter.buildAlipayQrUri("https://qr.qiekj.com/a?id=123")
    assertTrue(qrUri.startsWith("alipays://platformapi/startapp?saId=10000007&qrcode="))
    assertTrue(qrUri.contains("https%3A%2F%2Fqr.qiekj.com"))

    val miniUri = QrRouter.buildAlipayMiniAppUri("2021001234567890")
    assertEquals("alipays://platformapi/startapp?appId=2021001234567890", miniUri)

    val searchUri = QrRouter.buildAlipaySearchUri("胖乖生活")
    assertTrue(searchUri.startsWith("alipays://platformapi/startapp?appId=20001003&query="))

    val parsedMini = QrRouter.parse("alipays://platformapi/startapp?appId=2021001234567890&page=pages%2Findex", services)
    assertEquals("2021001234567890", parsedMini.detectedAlipayAppId)

    val parsedScanContainer = QrRouter.parse("alipays://platformapi/startapp?appId=10000007", services)
    assertEquals(null, parsedScanContainer.detectedAlipayAppId)
  }

  @Test
  fun legacyV1JsonMigratesSafelyWithoutDataLoss() {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val legacyJson = """
      {
        "schemaVersion": 1,
        "themeMode": "DARK",
        "services": [],
        "devices": [
          {
            "id": "dev_1",
            "name": "3层淋浴",
            "category": "WATER",
            "rawQrContent": "https://qr.qiekj.com/bath/1"
          }
        ],
        "tileBindings": {
          "waterTargetServiceId": "pangguai",
          "waterTargetDeviceId": "dev_1",
          "laundryTargetServiceId": "haier"
        }
      }
    """.trimIndent()
    val migratedText = LifeHubStore.migrateLegacyJsonText(legacyJson)
    val parsed = json.decodeFromString(LifeHubState.serializer(), migratedText)
    assertEquals(1, parsed.devices.size)
    assertEquals(ServiceCategory.SHOWER, parsed.devices.first().category)
    assertEquals("pangguai", parsed.tileBindings.showerTargetServiceId)
    assertEquals("dev_1", parsed.tileBindings.showerTargetDeviceId)
  }

  @Test
  fun defaultStateHasSplitBindingsAndFivePalettes() {
    val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    val state = ServicePresets.defaultState()
    val encoded = json.encodeToString(LifeHubState.serializer(), state)
    val decoded = json.decodeFromString(LifeHubState.serializer(), encoded)
    assertEquals("pangguai", decoded.tileBindings.showerTargetServiceId)
    assertEquals("life798", decoded.tileBindings.drinkTargetServiceId)
    assertEquals("haier", decoded.tileBindings.laundryTargetServiceId)
    assertEquals(5, GlassThemePalette.entries.size)
    assertNotNull(decoded.services.firstOrNull { it.id == "pangguai" })
    assertNotNull(decoded.services.firstOrNull { it.id == "life798" })
    assertTrue(ServicePresets.allCampusCatalog().size >= 15)
  }
}
