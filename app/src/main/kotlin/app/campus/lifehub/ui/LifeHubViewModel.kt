package app.campus.lifehub.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.campus.lifehub.data.LifeHubStore
import app.campus.lifehub.data.ServicePresets
import app.campus.lifehub.model.AppThemeMode
import app.campus.lifehub.model.DeviceOpenChannel
import app.campus.lifehub.model.GlassThemePalette
import app.campus.lifehub.model.InstalledAppInfo
import app.campus.lifehub.model.LaunchMode
import app.campus.lifehub.model.LifeHubState
import app.campus.lifehub.model.LifeServiceItem
import app.campus.lifehub.model.SavedDevice
import app.campus.lifehub.model.ServiceCategory
import app.campus.lifehub.model.TileBindings
import app.campus.lifehub.routing.LaunchOutcome
import app.campus.lifehub.routing.QrParseResult
import app.campus.lifehub.routing.QrRouter
import app.campus.lifehub.routing.ServiceLauncher
import app.campus.lifehub.tile.BaseQuickLaunchTileService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class LifeHubViewModel(application: Application) : AndroidViewModel(application) {

  private val store = LifeHubStore(application)

  private val _state = MutableStateFlow(store.load())
  val state: StateFlow<LifeHubState> = _state.asStateFlow()

  private val _installedPackages = MutableStateFlow<Map<String, String?>>(emptyMap())
  val installedPackages: StateFlow<Map<String, String?>> = _installedPackages.asStateFlow()

  private val _catalogInstalledIds = MutableStateFlow<Set<String>>(emptySet())
  val catalogInstalledIds: StateFlow<Set<String>> = _catalogInstalledIds.asStateFlow()

  private val _alipayInstalled = MutableStateFlow(false)
  val alipayInstalled: StateFlow<Boolean> = _alipayInstalled.asStateFlow()

  private val _wechatInstalled = MutableStateFlow(false)
  val wechatInstalled: StateFlow<Boolean> = _wechatInstalled.asStateFlow()

  private val _allInstalledApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
  val allInstalledApps: StateFlow<List<InstalledAppInfo>> = _allInstalledApps.asStateFlow()

  /**
   * 串行落盘队列。
   *
   * 旧实现是每次 updateState 都 `viewModelScope.launch(Dispatchers.IO) { mutex.withLock { save() } }`。
   * Mutex 只保证互斥、不保证顺序：Dispatchers.IO 是一个多线程池，UI 线程按 A→B→C 发出三次写入，
   * B 可能比 A 先抢到锁，实际落盘顺序变成 B→C→A，最后写入的是**旧快照 A**，
   * 用户刚做的 C 就被静默回滚了——连点两次主题色、快速删两个设备都能触发。
   *
   * 改成 Channel + 单个消费者协程：入队顺序即落盘顺序，天然 FIFO。
   * CONFLATED 保证队列里最多只有一个待写快照，连点十次只写最后一次，也不会积压。
   */
  private val persistQueue = Channel<LifeHubState>(Channel.CONFLATED)

  init {
    refreshInstallationStatus(force = true)
    viewModelScope.launch(Dispatchers.IO) {
      for (snapshot in persistQueue) {
        runCatching { store.save(snapshot) }
      }
    }
  }

  /**
   * 探测本机已安装的校园服务应用。
   *
   * MainActivity.onResume 每次回前台都会调用本方法。包名探测属于"个人信息处理活动"，
   * 高频重复枚举应用列表容易被判定为《App 违法违规收集使用个人信息行为认定方法》
   * 第四条第 4 项"收集频度超出实际需要"，因此在 30 秒内直接复用上一次结果；
   * 服务增删等需要立即刷新的场景走 refreshInstallationStatus(force = true)。
   */
  private var lastInstallScanAt = 0L

  fun refreshInstallationStatus(force: Boolean = false) {
    val ctx = getApplication<Application>()
    val now = SystemClock.elapsedRealtime()
    if (!force && lastInstallScanAt != 0L && now - lastInstallScanAt < INSTALL_SCAN_MIN_INTERVAL_MS) {
      return
    }
    lastInstallScanAt = now
    val currentServices = _state.value.services
    viewModelScope.launch(Dispatchers.IO) {
      val map = currentServices.associate { svc ->
        svc.id to ServiceLauncher.findInstalledPackage(ctx, svc.packageNames)
      }
      _installedPackages.value = map
      _catalogInstalledIds.value = ServicePresets.allCampusCatalog()
        .filter { ServiceLauncher.findInstalledPackage(ctx, it.packageNames) != null }
        .map { it.id }
        .toSet()
      _alipayInstalled.value = ServiceLauncher.isPackageInstalled(ctx, ServiceLauncher.ALIPAY_PACKAGE)
      _wechatInstalled.value = ServiceLauncher.isPackageInstalled(ctx, ServiceLauncher.WECHAT_PACKAGE)
    }
  }

  fun loadInstalledAppsList(force: Boolean = false) {
    if (!force && _allInstalledApps.value.isNotEmpty()) return
    val ctx = getApplication<Application>()
    viewModelScope.launch(Dispatchers.IO) {
      _allInstalledApps.value = ServiceLauncher.listLaunchableApps(ctx)
    }
  }

  private fun persistAsync(snapshot: LifeHubState) {
    persistQueue.trySend(snapshot)
  }

  private fun updateState(
    refreshPackages: Boolean = false,
    refreshTiles: Boolean = false,
    transform: (LifeHubState) -> LifeHubState
  ) {
    var updatedSnapshot: LifeHubState? = null
    _state.update { current ->
      transform(current).also { updatedSnapshot = it }
    }
    updatedSnapshot?.let(::persistAsync)
    if (refreshPackages) {
      // 服务列表本身变了（增删/改包名），必须立刻重测，跳过 30 秒节流
      refreshInstallationStatus(force = true)
    }
    if (refreshTiles) {
      BaseQuickLaunchTileService.requestRefreshAll(getApplication())
    }
  }

  fun setThemeMode(mode: AppThemeMode) {
    updateState { it.copy(themeMode = mode) }
  }

  fun setThemePalette(palette: GlassThemePalette) {
    updateState { it.copy(themePalette = palette, useDynamicColor = false) }
  }

  fun setUseDynamicColor(enabled: Boolean) {
    updateState { it.copy(useDynamicColor = enabled) }
  }

  fun setPreferNoAppMode(enabled: Boolean) {
    updateState { it.copy(preferNoAppMode = enabled) }
  }

  fun updateTileBindings(bindings: TileBindings) {
    updateState(refreshTiles = true) { it.copy(tileBindings = bindings) }
  }

  fun completeOnboarding(selectedIds: Set<String>) {
    val catalog = ServicePresets.allCampusCatalog()
    val picked = catalog.filter { it.id in selectedIds }
    val scanTools = catalog.filter { it.id == "alipay_scan" || it.id == "wechat_scan" }
    val finalServices = (picked + scanTools).distinctBy { it.id }
      .ifEmpty { ServicePresets.defaultServices() }

    val showerTarget = finalServices.firstOrNull { it.category == ServiceCategory.SHOWER }?.id
      ?: _state.value.tileBindings.showerTargetServiceId
    val drinkTarget = finalServices.firstOrNull { it.category == ServiceCategory.DRINK }?.id
      ?: _state.value.tileBindings.drinkTargetServiceId
    val laundryTarget = finalServices.firstOrNull { it.category == ServiceCategory.LAUNDRY }?.id
      ?: _state.value.tileBindings.laundryTargetServiceId

    updateState(refreshPackages = true, refreshTiles = true) { st ->
      st.copy(
        onboardingCompleted = true,
        services = finalServices,
        tileBindings = st.tileBindings.copy(
          showerTargetServiceId = showerTarget,
          showerTargetDeviceId = null,
          drinkTargetServiceId = drinkTarget,
          drinkTargetDeviceId = null,
          laundryTargetServiceId = laundryTarget,
          laundryTargetDeviceId = null
        )
      )
    }
  }

  fun skipOnboarding() {
    updateState { it.copy(onboardingCompleted = true) }
  }

  /** 用户勾选"我已阅读"后调用；updateState 会自动持久化，之后不再弹声明。 */
  fun acceptDisclaimer() {
    updateState { it.copy(disclaimerAccepted = true) }
  }

  fun bindAlipayAppIdToService(serviceId: String, appId: String): Boolean {
    val cleanId = appId.trim()
    if (cleanId.isBlank()) return false
    var matched = false
    updateState { st ->
      st.copy(
        services = st.services.map { svc ->
          if (svc.id == serviceId) {
            matched = true
            svc.copy(alipayAppId = cleanId)
          } else {
            svc
          }
        }
      )
    }
    return matched
  }

  fun parseQr(raw: String): QrParseResult = QrRouter.parse(raw, _state.value.services)

  fun launchService(service: LifeServiceItem): LaunchOutcome {
    val ctx = getApplication<Application>()
    val boundDevice = service.boundDeviceId?.let { id ->
      _state.value.devices.firstOrNull { it.id == id }
    }
    val outcome = ServiceLauncher.launchService(
      context = ctx,
      service = service,
      boundDevice = boundDevice,
      preferNoAppMode = _state.value.preferNoAppMode
    )
    if (outcome.success) {
      updateState { st ->
        st.copy(
          services = st.services.map {
            if (it.id == service.id) it.copy(useCount = it.useCount + 1) else it
          }
        )
      }
    }
    return outcome
  }

  fun launchServiceById(serviceId: String): LaunchOutcome {
    val svc = _state.value.services.firstOrNull { it.id == serviceId }
      ?: return LaunchOutcome(false, "未找到对应的服务卡片")
    return launchService(svc)
  }

  fun launchDevice(device: SavedDevice): LaunchOutcome {
    val ctx = getApplication<Application>()
    val linked = device.serviceId?.let { sid ->
      _state.value.services.firstOrNull { it.id == sid }
    }
    val outcome = ServiceLauncher.launchDevice(ctx, device, linked)
    if (outcome.success) {
      val now = System.currentTimeMillis()
      updateState { st ->
        st.copy(
          devices = st.devices.map {
            if (it.id == device.id) it.copy(useCount = it.useCount + 1, lastUsedAt = now) else it
          }
        )
      }
    }
    return outcome
  }

  fun launchDeviceById(deviceId: String): LaunchOutcome {
    val dev = _state.value.devices.firstOrNull { it.id == deviceId }
      ?: return LaunchOutcome(false, "未找到该收藏设备")
    return launchDevice(dev)
  }

  fun launchShowerShortcut(): LaunchOutcome {
    val binding = _state.value.tileBindings
    binding.showerTargetDeviceId?.let { devId ->
      val dev = _state.value.devices.firstOrNull { it.id == devId }
      if (dev != null) return launchDevice(dev)
    }
    val svc = _state.value.services.firstOrNull { it.id == binding.showerTargetServiceId }
      ?: _state.value.services.firstOrNull { it.category == ServiceCategory.SHOWER }
      ?: return LaunchOutcome(false, "尚未配置洗浴热水服务")
    return launchService(svc)
  }

  fun launchDrinkShortcut(): LaunchOutcome {
    val binding = _state.value.tileBindings
    binding.drinkTargetDeviceId?.let { devId ->
      val dev = _state.value.devices.firstOrNull { it.id == devId }
      if (dev != null) return launchDevice(dev)
    }
    val svc = _state.value.services.firstOrNull { it.id == binding.drinkTargetServiceId }
      ?: _state.value.services.firstOrNull { it.category == ServiceCategory.DRINK }
      ?: return LaunchOutcome(false, "尚未配置直饮开水服务")
    return launchService(svc)
  }

  fun launchLaundryShortcut(): LaunchOutcome {
    val binding = _state.value.tileBindings
    binding.laundryTargetDeviceId?.let { devId ->
      val dev = _state.value.devices.firstOrNull { it.id == devId }
      if (dev != null) return launchDevice(dev)
    }
    val svc = _state.value.services.firstOrNull { it.id == binding.laundryTargetServiceId }
      ?: _state.value.services.firstOrNull { it.category == ServiceCategory.LAUNDRY }
      ?: return LaunchOutcome(false, "尚未配置洗衣服务")
    return launchService(svc)
  }

  fun saveDeviceFromQr(
    name: String,
    parseResult: QrParseResult,
    channel: DeviceOpenChannel
  ): SavedDevice {
    val device = SavedDevice(
      id = "dev_${UUID.randomUUID().toString().take(8)}",
      name = name.trim().ifBlank { "${parseResult.platformLabel}设备" },
      serviceId = parseResult.matchedService?.id,
      serviceLabel = parseResult.platformLabel,
      category = parseResult.category,
      rawQrContent = parseResult.rawContent,
      deviceHint = parseResult.deviceHint,
      openVia = channel,
      useCount = 0,
      lastUsedAt = System.currentTimeMillis()
    )
    updateState { st ->
      st.copy(devices = listOf(device) + st.devices)
    }
    return device
  }

  fun updateDevice(updated: SavedDevice) {
    updateState(refreshTiles = true) { st ->
      st.copy(devices = st.devices.map { if (it.id == updated.id) updated else it })
    }
  }

  fun deleteDevice(deviceId: String) {
    updateState(refreshTiles = true) { st ->
      st.copy(
        devices = st.devices.filterNot { it.id == deviceId },
        services = st.services.map {
          if (it.boundDeviceId == deviceId) it.copy(boundDeviceId = null) else it
        },
        tileBindings = st.tileBindings.copy(
          showerTargetDeviceId = if (st.tileBindings.showerTargetDeviceId == deviceId) null else st.tileBindings.showerTargetDeviceId,
          drinkTargetDeviceId = if (st.tileBindings.drinkTargetDeviceId == deviceId) null else st.tileBindings.drinkTargetDeviceId,
          laundryTargetDeviceId = if (st.tileBindings.laundryTargetDeviceId == deviceId) null else st.tileBindings.laundryTargetDeviceId
        )
      )
    }
  }

  fun updateService(updated: LifeServiceItem) {
    updateState(refreshPackages = true, refreshTiles = true) { st ->
      st.copy(services = st.services.map { if (it.id == updated.id) updated else it })
    }
  }

  fun addService(item: LifeServiceItem) {
    updateState(refreshPackages = true) { st ->
      val exists = st.services.any { it.id == item.id }
      val finalItem = if (exists) item.copy(id = "svc_${UUID.randomUUID().toString().take(8)}") else item
      st.copy(services = st.services + finalItem)
    }
  }

  fun addFromInstalledApp(app: InstalledAppInfo, category: ServiceCategory) {
    val accent = when (category) {
      ServiceCategory.SHOWER -> 0xFF0284C7
      ServiceCategory.DRINK -> 0xFF0D9488
      ServiceCategory.LAUNDRY -> 0xFF6366F1
      ServiceCategory.CAMPUS -> 0xFFD97706
      ServiceCategory.TOOL -> 0xFF0891B2
    }
    addService(
      LifeServiceItem(
        id = "app_${UUID.randomUUID().toString().take(8)}",
        name = app.label,
        subtitle = "本机已收编应用",
        category = category,
        accentHex = accent,
        packageNames = listOf(app.packageName),
        alipaySearchKeyword = app.label,
        preferredMode = LaunchMode.NATIVE_APP
      )
    )
  }

  fun deleteService(serviceId: String) {
    updateState(refreshPackages = true, refreshTiles = true) { st ->
      val remaining = st.services.filterNot { it.id == serviceId }
      val tb = st.tileBindings
      st.copy(
        services = remaining,
        tileBindings = tb.copy(
          showerTargetServiceId = if (tb.showerTargetServiceId == serviceId) {
            remaining.firstOrNull { it.category == ServiceCategory.SHOWER }?.id ?: ""
          } else tb.showerTargetServiceId,
          drinkTargetServiceId = if (tb.drinkTargetServiceId == serviceId) {
            remaining.firstOrNull { it.category == ServiceCategory.DRINK }?.id ?: ""
          } else tb.drinkTargetServiceId,
          laundryTargetServiceId = if (tb.laundryTargetServiceId == serviceId) {
            remaining.firstOrNull { it.category == ServiceCategory.LAUNDRY }?.id ?: ""
          } else tb.laundryTargetServiceId
        )
      )
    }
  }

  fun resetDefaultServices() {
    updateState(refreshPackages = true, refreshTiles = true) { st ->
      st.copy(services = ServicePresets.defaultServices())
    }
  }

  fun exportConfigJson(): String = store.exportJson(_state.value)

  fun importConfigJson(raw: String): Result<Unit> {
    return store.importJson(raw).map { imported ->
      // 保留当前已同意的免责声明状态，避免导入旧版备份后被踢回首启闸门
      val merged = imported.copy(
        disclaimerAccepted = _state.value.disclaimerAccepted || imported.disclaimerAccepted
      )
      _state.value = merged
      persistAsync(merged)
      refreshInstallationStatus(force = true)
      BaseQuickLaunchTileService.requestRefreshAll(getApplication())
    }
  }


  private companion object {
    /** 30 秒：把包名枚举压到'按需'水平，而不是每回前台扫一遍。 */
    const val INSTALL_SCAN_MIN_INTERVAL_MS = 30_000L
  }
}
