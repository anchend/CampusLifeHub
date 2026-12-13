package app.campus.lifehub.data

import app.campus.lifehub.model.AppThemeMode
import app.campus.lifehub.model.GlassThemePalette
import app.campus.lifehub.model.LaunchMode
import app.campus.lifehub.model.LifeHubState
import app.campus.lifehub.model.LifeServiceItem
import app.campus.lifehub.model.ServiceCategory
import app.campus.lifehub.model.TileBindings

object ServicePresets {

  /**
   * 首页默认精选高频服务：清晰区分「洗浴」「饮水」「洗衣」与扫码入口。
   */
  fun defaultServices(): List<LifeServiceItem> = listOf(
    pangguai(),
    life798(),
    quzhiCampus(),
    xiaolian(),
    haierWash(),
    ujingWash(),
    alipayScan(),
    wechatScan()
  )

  /**
   * 全国高校主流洗浴、饮水、洗衣与综合校园服务目录（15+ 平台，支持扫码识别与一键添加）。
   */
  fun allCampusCatalog(): List<LifeServiceItem> = listOf(
    // 洗浴 · 热水
    pangguai(),
    quzhiCampus(),
    xiaolian(),
    campusHotWater(),
    // 直饮 · 开水
    life798(),
    zhuliLife(),
    // 洗衣 · 烘干
    haierWash(),
    ujingWash(),
    youxiWash(),
    xiaoyiWash(),
    weilaiCampus(),
    // 校园综合
    wanmeiCampus(),
    yixiaoyuan(),
    cpdaily(),
    // 快捷扫码
    alipayScan(),
    wechatScan()
  )

  fun defaultState(): LifeHubState = LifeHubState(
    schemaVersion = 4,
    onboardingCompleted = false,
    themeMode = AppThemeMode.SYSTEM,
    themePalette = GlassThemePalette.GLACIER,
    useDynamicColor = false,
    preferNoAppMode = false,
    services = defaultServices(),
    devices = emptyList(),
    tileBindings = TileBindings(
      showerTargetServiceId = "pangguai",
      drinkTargetServiceId = "life798",
      laundryTargetServiceId = "haier"
    )
  )

  private fun pangguai() = LifeServiceItem(
    id = "pangguai",
    name = "胖乖生活",
    subtitle = "宿舍洗浴 · 热水 · 吹风 · 洗衣",
    category = ServiceCategory.SHOWER,
    accentHex = 0xFF0284C7,
    packageNames = listOf("com.qiekj.user"),
    alipaySearchKeyword = "胖乖生活",
    qrKeywords = listOf("qiekj", "pangguai", "qie.cn", "penguin", "pgsh"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun life798() = LifeServiceItem(
    id = "life798",
    name = "慧生活798",
    subtitle = "直饮开水 · 洗浴 · 洗衣",
    category = ServiceCategory.DRINK,
    accentHex = 0xFF0D9488,
    packageNames = listOf("com.cloudora.android"),
    alipaySearchKeyword = "慧生活798",
    qrKeywords = listOf(
      "cloudora", "yunduola", "life798", "ilife798", "huish", "yunzhishui",
      "hnkzy", "hnkzykj", "kangzhiyuan"
    ),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun quzhiCampus() = LifeServiceItem(
    id = "quzhi",
    name = "趣智校园",
    subtitle = "热水淋浴 · 饮水 · 空调",
    category = ServiceCategory.SHOWER,
    accentHex = 0xFF0891B2,
    packageNames = listOf("com.klcxkj.zqxy", "com.klcxkj.rs"),
    alipaySearchKeyword = "趣智校园",
    qrKeywords = listOf("klcxkj", "quzhi", "zqxy", "qzxy"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun xiaolian() = LifeServiceItem(
    id = "xiaolian",
    name = "智慧笑联",
    subtitle = "洗浴热水 · 饮水 · 洗衣",
    category = ServiceCategory.SHOWER,
    accentHex = 0xFF2563EB,
    packageNames = listOf("com.xiaolian.prometheus"),
    alipaySearchKeyword = "智慧笑联",
    qrKeywords = listOf("xiaolian", "xllife", "prometheus"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun campusHotWater() = LifeServiceItem(
    id = "campus_water",
    name = "校园热水",
    subtitle = "宿舍蓝牙水控 · 热水淋浴",
    category = ServiceCategory.SHOWER,
    accentHex = 0xFF0EA5E9,
    packageNames = listOf("com.klcxkj.rs"),
    alipaySearchKeyword = "校园热水",
    qrKeywords = listOf("xyrs", "watercontrol"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun zhuliLife() = LifeServiceItem(
    id = "zhuli_water",
    name = "住理生活 / 慧易联",
    subtitle = "直饮水机 · 宿舍热水",
    category = ServiceCategory.DRINK,
    accentHex = 0xFF0F766E,
    packageNames = listOf("com.whxinna.userplatform", "com.school.water"),
    alipaySearchKeyword = "住理生活",
    qrKeywords = listOf("whxinna", "zhuli", "huiyilian"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun haierWash() = LifeServiceItem(
    id = "haier",
    name = "海尔洗衣",
    subtitle = "海狸洗衣 · 烘干 · 洗鞋",
    category = ServiceCategory.LAUNDRY,
    accentHex = 0xFF4F46E5,
    packageNames = listOf("com.haier.uhome.washer", "com.haier.wash"),
    alipaySearchKeyword = "海尔洗衣",
    qrKeywords = listOf("haier", "haili", "haily", "uhome", "haierwash"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun ujingWash() = LifeServiceItem(
    id = "ujing",
    name = "U净洗衣",
    subtitle = "美的共享洗衣 · 烘干",
    category = ServiceCategory.LAUNDRY,
    accentHex = 0xFF6366F1,
    packageNames = listOf("com.midea.vm.washer", "com.ujing.app"),
    alipaySearchKeyword = "U净",
    qrKeywords = listOf("ujing", "midea", "xiaojing"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun youxiWash() = LifeServiceItem(
    id = "youxi",
    name = "悠洗",
    subtitle = "校园自助洗衣 · 在线预约",
    category = ServiceCategory.LAUNDRY,
    accentHex = 0xFF7C3AED,
    packageNames = listOf("com.zhishan.washer"),
    alipaySearchKeyword = "悠洗",
    qrKeywords = listOf("youxi", "zhishan", "uxwash"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun xiaoyiWash() = LifeServiceItem(
    id = "xiaoyi",
    name = "小依洗衣",
    subtitle = "宿舍共享洗衣 · 烘干",
    category = ServiceCategory.LAUNDRY,
    accentHex = 0xFF8B5CF6,
    packageNames = listOf("com.sys.washmashine"),
    alipaySearchKeyword = "小依",
    qrKeywords = listOf("xiaoyi", "washmashine", "xywash"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun weilaiCampus() = LifeServiceItem(
    id = "weilai",
    name = "蔚来校园",
    subtitle = "共享洗衣 · 吹风 · 洗鞋",
    category = ServiceCategory.LAUNDRY,
    accentHex = 0xFF3B82F6,
    packageNames = listOf("com.a9second.weilaixi.wlx"),
    alipaySearchKeyword = "蔚来校园",
    qrKeywords = listOf("weilaixi", "weilaicampus", "weilaikj", "a9second"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun wanmeiCampus() = LifeServiceItem(
    id = "wanmei",
    name = "完美校园",
    subtitle = "校园卡 · 水电缴费 · 服务",
    category = ServiceCategory.CAMPUS,
    accentHex = 0xFFD97706,
    packageNames = listOf("com.newcapec.mobile.ncp"),
    alipaySearchKeyword = "完美校园",
    qrKeywords = listOf("newcapec", "17wanxiao", "wanxiao"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun yixiaoyuan() = LifeServiceItem(
    id = "yixiaoyuan",
    name = "易校园",
    subtitle = "校园一卡通 · 缴费 · 生活",
    category = ServiceCategory.CAMPUS,
    accentHex = 0xFFEA580C,
    packageNames = listOf("cn.com.yunma.school.app"),
    alipaySearchKeyword = "易校园",
    qrKeywords = listOf("yunma", "yixiaoyuan", "xiaofubao"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun cpdaily() = LifeServiceItem(
    id = "cpdaily",
    name = "今日校园",
    subtitle = "校园资讯 · 日常校务",
    category = ServiceCategory.CAMPUS,
    accentHex = 0xFF059669,
    packageNames = listOf("com.wisedu.cpdaily"),
    alipaySearchKeyword = "今日校园",
    qrKeywords = listOf("cpdaily", "wisedu"),
    preferredMode = LaunchMode.AUTO_SMART
  )

  private fun alipayScan() = LifeServiceItem(
    id = "alipay_scan",
    name = "支付宝扫一扫",
    subtitle = "通用设备扫码直达",
    category = ServiceCategory.TOOL,
    accentHex = 0xFF1677FF,
    packageNames = listOf("com.eg.android.AlipayGphone"),
    preferredMode = LaunchMode.ALIPAY_SCAN
  )

  private fun wechatScan() = LifeServiceItem(
    id = "wechat_scan",
    name = "微信扫一扫",
    subtitle = "微信小程序扫码入口",
    category = ServiceCategory.TOOL,
    accentHex = 0xFF07C160,
    packageNames = listOf("com.tencent.mm"),
    preferredMode = LaunchMode.WECHAT_SCAN
  )
}
