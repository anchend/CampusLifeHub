package app.campus.lifehub.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import app.campus.lifehub.routing.QrParseResult
import app.campus.lifehub.scanner.QrImageDecoder
import app.campus.lifehub.ui.glass.GlassHapticType
import app.campus.lifehub.ui.glass.bounceClick
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QrResultBottomSheet(
  result: QrParseResult,
  onOpenChannel: (DeviceOpenChannel) -> Unit,
  onSaveDevice: (name: String, channel: DeviceOpenChannel) -> Unit,
  onBindAlipayAppId: (serviceId: String, appId: String) -> Unit = { _, _ -> },
  onCopyRaw: () -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var deviceName by remember(result) {
    val suffix = result.deviceHint.takeIf { it.isNotBlank() && it != result.host }?.takeLast(6)
    mutableStateOf(
      if (suffix != null) "${result.platformLabel} · $suffix" else "${result.platformLabel}设备"
    )
  }
  var selectedChannel by remember(result) { mutableStateOf(result.suggestedChannel) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer
        ) {
          Icon(
            imageVector = Icons.Rounded.QrCode2,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(10.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "已识别：${result.platformLabel}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = if (result.deviceHint.isNotBlank()) "设备标识：${result.deviceHint}" else result.category.label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        TextButton(onClick = onCopyRaw) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("复制")
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = result.rawContent,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(12.dp)
        )
      }

      Text(
        text = "选择打开方式",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        val channels = buildList {
          add(DeviceOpenChannel.ALIPAY_QR)
          if (result.matchedService != null) add(DeviceOpenChannel.NATIVE_APP)
          add(DeviceOpenChannel.WECHAT_COPY_SCAN)
          if (result.isWebUrl) add(DeviceOpenChannel.SYSTEM_BROWSER)
        }
        channels.forEach { ch ->
          FilterChip(
            selected = selectedChannel == ch,
            onClick = { selectedChannel = ch },
            label = { Text(ch.label) },
            leadingIcon = if (selectedChannel == ch) {
              { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
            } else null
          )
        }
      }

      Button(
        onClick = { onOpenChannel(selectedChannel) },
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
        shape = RoundedCornerShape(16.dp)
      ) {
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text("立即打开（${selectedChannel.label}）")
      }

      val matchedSvc = result.matchedService
      val detectedAppId = result.detectedAlipayAppId
      if (matchedSvc != null && detectedAppId != null && matchedSvc.alipayAppId != detectedAppId) {
        OutlinedButton(
          onClick = { onBindAlipayAppId(matchedSvc.id, detectedAppId) },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp)
        ) {
          Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(6.dp))
          Text("记住「${matchedSvc.name}」小程序直达 ID（$detectedAppId）")
        }
      }

      HorizontalDivider()

      Text(
        text = "收藏为常用设备（日常点击一键直达）",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
      )

      OutlinedTextField(
        value = deviceName,
        onValueChange = { deviceName = it },
        label = { Text("自定义设备名称（如：宿舍淋浴 / 3层饮水机）") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )

      FilledTonalButton(
        onClick = { onSaveDevice(deviceName, selectedChannel) },
        modifier = Modifier
          .fillMaxWidth()
          .height(46.dp),
        shape = RoundedCornerShape(16.dp)
      ) {
        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text("收藏到首页常用设备")
      }

      Spacer(Modifier.height(8.dp))
    }
  }
}

@Composable
fun ManualQrDialog(
  onAnalyze: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var text by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(26.dp),
    title = { Text("粘贴二维码链接或内容") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "粘贴胖乖生活、慧生活798、趣智校园、海尔洗衣、U净或其他校园服务的二维码链接，自动识别并支持收藏快捷直达。",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          placeholder = { Text("https://...") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { if (text.isNotBlank()) onAnalyze(text.trim()) },
        enabled = text.isNotBlank()
      ) {
        Text("识别并跳转")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    }
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ServiceConfigSheet(
  service: LifeServiceItem,
  installedPkg: String?,
  devices: List<SavedDevice>,
  onSave: (LifeServiceItem) -> Unit,
  onPinToDesktop: () -> Unit,
  onDelete: () -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember(service) { mutableStateOf(service.name) }
  var subtitle by remember(service) { mutableStateOf(service.subtitle) }
  var category by remember(service) { mutableStateOf(service.category) }
  var preferredMode by remember(service) { mutableStateOf(service.preferredMode) }
  var boundDeviceId by remember(service) { mutableStateOf(service.boundDeviceId) }
  var alipayAppId by remember(service) { mutableStateOf(service.alipayAppId) }
  var alipayKeyword by remember(service) { mutableStateOf(service.alipaySearchKeyword) }
  var webUrl by remember(service) { mutableStateOf(service.webUrl) }
  var customScheme by remember(service) { mutableStateOf(service.customScheme) }
  var pkgText by remember(service) { mutableStateOf(service.packageNames.joinToString(", ")) }
  var showAdvanced by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "配置「${service.name}」",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = if (installedPkg != null) "本机已安装客户端：$installedPkg" else "本机未安装客户端（支持支付宝轻量直达）",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        TextButton(onClick = onPinToDesktop) {
          Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("放桌面")
        }
      }

      Text(
        text = "所属场景分组（可根据本校实际用途调整）",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        ServiceCategory.entries.forEach { cat ->
          FilterChip(
            selected = category == cat,
            onClick = { category = cat },
            label = { Text(cat.label) }
          )
        }
      }

      Text(
        text = "首选打开方式",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        LaunchMode.entries.forEach { mode ->
          FilterChip(
            selected = preferredMode == mode,
            onClick = { preferredMode = mode },
            label = { Text(mode.label) }
          )
        }
      }
      Text(
        text = preferredMode.summary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      if (devices.isNotEmpty()) {
        HorizontalDivider()
        Text(
          text = "绑定常用设备（点击卡片直接进入该设备）",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          FilterChip(
            selected = boundDeviceId == null,
            onClick = { boundDeviceId = null },
            label = { Text("不绑定") }
          )
          devices.forEach { dev ->
            FilterChip(
              selected = boundDeviceId == dev.id,
              onClick = { boundDeviceId = dev.id },
              label = { Text(dev.name) }
            )
          }
        }
      }

      HorizontalDivider()

      OutlinedTextField(
        value = alipayAppId,
        onValueChange = { alipayAppId = it },
        label = { Text("支付宝小程序 AppID（可选，16位数字）") },
        placeholder = { Text("填入后直接进入对应支付宝小程序首页") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )

      OutlinedTextField(
        value = webUrl,
        onValueChange = { webUrl = it },
        label = { Text("网页 H5 链接（选「浏览器打开」时使用）") },
        placeholder = { Text("https://...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )

      TextButton(onClick = { showAdvanced = !showAdvanced }) {
        Text(if (showAdvanced) "收起高级设置" else "展开名称、包名与自定义协议设置")
      }

      if (showAdvanced) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("卡片名称") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = subtitle,
          onValueChange = { subtitle = it },
          label = { Text("副标题") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = alipayKeyword,
          onValueChange = { alipayKeyword = it },
          label = { Text("支付宝兜底搜索词") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = pkgText,
          onValueChange = { pkgText = it },
          label = { Text("Android 包名（多个用逗号分隔）") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = customScheme,
          onValueChange = { customScheme = it },
          label = { Text("自定义 URL Scheme（可选）") },
          placeholder = { Text("例如 alipays://... 或 app://...") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onDelete,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
        ) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(4.dp))
          Text("移除")
        }

        Button(
          onClick = {
            val pkgs = pkgText.split(",", "，", " ")
              .map { it.trim() }
              .filter { it.isNotBlank() }
            onSave(
              service.copy(
                name = name.trim().ifBlank { service.name },
                subtitle = subtitle.trim(),
                category = category,
                preferredMode = preferredMode,
                boundDeviceId = boundDeviceId,
                alipayAppId = alipayAppId.trim(),
                alipaySearchKeyword = alipayKeyword.trim(),
                webUrl = webUrl.trim(),
                customScheme = customScheme.trim(),
                packageNames = pkgs
              )
            )
          },
          modifier = Modifier.weight(1f)
        ) {
          Text("保存配置")
        }
      }

      Spacer(Modifier.height(10.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeviceEditSheet(
  device: SavedDevice,
  onSave: (SavedDevice) -> Unit,
  onPinToDesktop: () -> Unit,
  onCopyQr: () -> Unit,
  onDelete: () -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember(device) { mutableStateOf(device.name) }
  var channel by remember(device) {
    mutableStateOf(
      if (device.openVia == DeviceOpenChannel.WEBVIEW) DeviceOpenChannel.SYSTEM_BROWSER else device.openVia
    )
  }
  var showQrDialog by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "管理常用设备",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
        Row {
          TextButton(onClick = { showQrDialog = true }) {
            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text("亮码")
          }
          TextButton(onClick = onCopyQr) { Text("复制码") }
          TextButton(onClick = onPinToDesktop) {
            Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text("放桌面")
          }
        }
      }

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("设备名称") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )

      Text(
        text = "打开通道",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        DeviceOpenChannel.entries
          .filterNot { it == DeviceOpenChannel.WEBVIEW }
          .forEach { ch ->
            FilterChip(
              selected = channel == ch,
              onClick = { channel = ch },
              label = { Text(ch.label) }
            )
          }
      }
      Text(
        text = channel.summary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onDelete,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
        ) {
          Text("删除")
        }
        Button(
          onClick = {
            onSave(device.copy(name = name.trim().ifBlank { device.name }, openVia = channel))
          },
          modifier = Modifier.weight(1f)
        ) {
          Text("保存")
        }
      }
      Spacer(Modifier.height(10.dp))
    }
  }

  if (showQrDialog) {
    val qrBitmap = remember(device.rawQrContent) {
      QrImageDecoder.encodeQrBitmap(device.rawQrContent, sizePx = 640)
    }
    AlertDialog(
      onDismissRequest = { showQrDialog = false },
      title = { Text("分享设备码 · ${device.name}") },
      text = {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          if (qrBitmap != null) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color.White,
              shadowElevation = 2.dp
            ) {
              Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "设备二维码",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .size(220.dp)
                  .padding(12.dp)
              )
            }
          } else {
            Text(
              text = "当前设备内容过长或无法生成二维码，可直接点“复制码”分享给室友。",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Text(
            text = "让室友打开一码校园「统一扫一扫」扫描此码，即可一键收藏同一台${device.category.label}设备。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { showQrDialog = false }) { Text("关闭") }
      },
      dismissButton = {
        TextButton(onClick = {
          onCopyQr()
          showQrDialog = false
        }) { Text("复制原码") }
      }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddServiceSheet(
  existingServiceIds: Set<String>,
  catalogInstalledIds: Set<String>,
  installedApps: List<InstalledAppInfo>,
  onRequestLoadApps: () -> Unit,
  onAddTemplate: (LifeServiceItem) -> Unit,
  onAddInstalledApp: (InstalledAppInfo, ServiceCategory) -> Unit,
  onAddCustom: (LifeServiceItem) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var tabIndex by remember { mutableIntStateOf(0) }
  var catalogFilter by remember { mutableStateOf<ServiceCategory?>(null) }
  var appQuery by remember { mutableStateOf("") }
  var appCategory by remember { mutableStateOf(ServiceCategory.CAMPUS) }

  var customName by remember { mutableStateOf("") }
  var customSubtitle by remember { mutableStateOf("自定义校园入口") }
  var customCategory by remember { mutableStateOf(ServiceCategory.CAMPUS) }
  var customWebUrl by remember { mutableStateOf("") }
  var customPkg by remember { mutableStateOf("") }
  var customAlipayId by remember { mutableStateOf("") }
  var customKeyword by remember { mutableStateOf("") }

  LaunchedEffect(tabIndex) {
    if (tabIndex == 1) onRequestLoadApps()
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        text = "高校主流校园服务库",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )

      val tabs = listOf("主流校园库", "本机应用", "自定义")
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        tabs.forEachIndexed { idx, label ->
          SegmentedButton(
            selected = tabIndex == idx,
            onClick = { tabIndex = idx },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size)
          ) {
            Text(label, maxLines = 1)
          }
        }
      }

      when (tabIndex) {
        0 -> {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            FilterChip(
              selected = catalogFilter == null,
              onClick = { catalogFilter = null },
              label = { Text("全部") }
            )
            ServiceCategory.entries.forEach { cat ->
              FilterChip(
                selected = catalogFilter == cat,
                onClick = { catalogFilter = if (catalogFilter == cat) null else cat },
                label = { Text(cat.label) }
              )
            }
          }

          val templates = remember(existingServiceIds, catalogInstalledIds, catalogFilter) {
            ServicePresets.allCampusCatalog()
              .filter { catalogFilter == null || it.category == catalogFilter }
              .sortedByDescending { it.id in catalogInstalledIds }
          }

          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(templates, key = { it.id }) { tpl ->
              val alreadyAdded = tpl.id in existingServiceIds
              val installedOnPhone = tpl.id in catalogInstalledIds
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      Text(tpl.name, fontWeight = FontWeight.SemiBold)
                      if (installedOnPhone) {
                        Surface(
                          shape = RoundedCornerShape(999.dp),
                          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                          Text(
                            text = "本机已装",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                          )
                        }
                      }
                    }
                    Text(
                      "${tpl.category.label} · ${tpl.subtitle}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  FilledTonalButton(
                    onClick = { onAddTemplate(tpl) },
                    enabled = !alreadyAdded
                  ) {
                    Text(if (alreadyAdded) "已添加" else "添加")
                  }
                }
              }
            }
          }
        }

        1 -> {
          OutlinedTextField(
            value = appQuery,
            onValueChange = { appQuery = it },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text("搜索手机里的校园或生活应用") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            ServiceCategory.entries.forEach { cat ->
              FilterChip(
                selected = appCategory == cat,
                onClick = { appCategory = cat },
                label = { Text("分组：${cat.label}") }
              )
            }
          }
          val filtered = remember(installedApps, appQuery) {
            val q = appQuery.trim().lowercase()
            if (q.isBlank()) installedApps
            else installedApps.filter {
              it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
          }
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (filtered.isEmpty()) {
              item {
                Text(
                  text = if (installedApps.isEmpty()) "正在读取本机应用列表…" else "没有找到匹配应用",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(12.dp)
                )
              }
            } else {
              items(filtered, key = { it.packageName }) { app ->
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAddInstalledApp(app, appCategory) }
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                      Text(app.label, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text(
                        app.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                    Icon(Icons.Rounded.Add, contentDescription = "添加")
                  }
                }
              }
            }
          }
        }

        else -> {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            OutlinedTextField(
              value = customName,
              onValueChange = { customName = it },
              label = { Text("服务名称 *") },
              placeholder = { Text("例如：宿舍电费 / 校内热水") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = customSubtitle,
              onValueChange = { customSubtitle = it },
              label = { Text("简短说明") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              ServiceCategory.entries.forEach { cat ->
                FilterChip(
                  selected = customCategory == cat,
                  onClick = { customCategory = cat },
                  label = { Text(cat.label) }
                )
              }
            }
            OutlinedTextField(
              value = customWebUrl,
              onValueChange = { customWebUrl = it },
              label = { Text("网页链接（交由系统浏览器打开）") },
              placeholder = { Text("https://...") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = customAlipayId,
              onValueChange = { customAlipayId = it },
              label = { Text("支付宝小程序 AppID（可选）") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = customKeyword,
              onValueChange = { customKeyword = it },
              label = { Text("支付宝快捷搜索词（可选）") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = customPkg,
              onValueChange = { customPkg = it },
              label = { Text("Android 包名（可选）") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            Button(
              onClick = {
                val hasWeb = customWebUrl.trim().startsWith("http")
                val mode = when {
                  hasWeb && customPkg.isBlank() && customAlipayId.isBlank() -> LaunchMode.WEBVIEW
                  customAlipayId.isNotBlank() && customPkg.isBlank() -> LaunchMode.ALIPAY_MINI_APP
                  else -> LaunchMode.AUTO_SMART
                }
                val accent = when (customCategory) {
                  ServiceCategory.SHOWER -> 0xFF0284C7
                  ServiceCategory.DRINK -> 0xFF0D9488
                  ServiceCategory.LAUNDRY -> 0xFF6366F1
                  ServiceCategory.CAMPUS -> 0xFFD97706
                  ServiceCategory.TOOL -> 0xFF0891B2
                }
                onAddCustom(
                  LifeServiceItem(
                    id = "custom_${UUID.randomUUID().toString().take(8)}",
                    name = customName.trim(),
                    subtitle = customSubtitle.trim(),
                    category = customCategory,
                    accentHex = accent,
                    packageNames = customPkg.split(",", "，").map { it.trim() }.filter { it.isNotBlank() },
                    alipayAppId = customAlipayId.trim(),
                    alipaySearchKeyword = customKeyword.trim().ifBlank { customName.trim() },
                    webUrl = customWebUrl.trim(),
                    preferredMode = mode
                  )
                )
              },
              enabled = customName.isNotBlank(),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text("添加到首页")
            }
          }
        }
      }
      Spacer(Modifier.height(8.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
  themeMode: AppThemeMode,
  selectedPalette: GlassThemePalette,
  useDynamicColor: Boolean,
  onSelectThemeMode: (AppThemeMode) -> Unit,
  onSelectPalette: (GlassThemePalette) -> Unit,
  onToggleDynamicColor: (Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "主题与液态玻璃配色",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "实时调节背景极光、主操作胶囊与玻璃高光色系",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      // 明暗模式
      Text("外观模式", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        AppThemeMode.entries.forEachIndexed { idx, mode ->
          SegmentedButton(
            selected = themeMode == mode,
            onClick = { onSelectThemeMode(mode) },
            shape = SegmentedButtonDefaults.itemShape(idx, AppThemeMode.entries.size)
          ) {
            Text(mode.label)
          }
        }
      }

      // 5 套液态玻璃精选色板
      Text("精选液态玻璃色板", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GlassThemePalette.entries.forEach { palette ->
          val active = !useDynamicColor && selectedPalette == palette
          val primaryColor = Color(palette.primaryHex)
          val secondaryColor = Color(palette.secondaryHex)
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (active) {
              primaryColor.copy(alpha = 0.14f)
            } else {
              MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
            },
            border = if (active) BorderStroke(1.5.dp, primaryColor) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
              .bounceClick(haptic = GlassHapticType.TICK) { onSelectPalette(palette) }
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(
                    Brush.linearGradient(colors = listOf(primaryColor, secondaryColor))
                  ),
                contentAlignment = Alignment.Center
              ) {
                if (active) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "已选",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                  )
                }
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = palette.label,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = palette.subtitle,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }

      // Android 12+ Material You 壁纸动态取色
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("壁纸动态取色（Material You）", fontWeight = FontWeight.SemiBold)
              Text(
                "自动提取系统桌面壁纸主色，融合到液态玻璃高光与极光背景。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = useDynamicColor,
              onCheckedChange = onToggleDynamicColor
            )
          }
        }
      }

      Spacer(Modifier.height(8.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
  state: LifeHubState,
  onOpenThemePicker: () -> Unit,
  onReopenOnboarding: () -> Unit,
  onShowDisclaimer: () -> Unit,
  onSetNoAppMode: (Boolean) -> Unit,
  onUpdateTileBindings: (TileBindings) -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: (String) -> Unit,
  onResetDefaults: () -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showImportBox by remember { mutableStateOf(false) }
  var importText by remember { mutableStateOf("") }
  var showAboutDialog by remember { mutableStateOf(false) }

  // 版本号从 APK 自己读，而不是在界面里写死。
  // 之前这里写死 "v1.0.0"，而 build.gradle.kts 里已经是 1.0.2，
  // 用户看到的版本和他实际装的包对不上，反馈 bug 时给出的版本号是错的。
  val localContext = LocalContext.current
  val appVersionName = remember(localContext) {
    runCatching {
      localContext.packageManager.getPackageInfo(localContext.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "未知" }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Text(
        text = "偏好与快捷入口设置",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
      )

      // 主题配色快捷入口
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onOpenThemePicker)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Palette,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("外观与液态玻璃主题", fontWeight = FontWeight.SemiBold)
            Text(
              text = "${state.themeMode.label} · ${if (state.useDynamicColor) "壁纸动态取色" else state.themePalette.label}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Text(
            text = "调节",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("轻量聚合模式", fontWeight = FontWeight.SemiBold)
            Text(
              "开启后，「智能直达」服务将优先通过支付宝小程序或快捷搜索打开，减少多应用切换与存储占用。",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Switch(
            checked = state.preferNoAppMode,
            onCheckedChange = onSetNoAppMode
          )
        }
      }

      Text(
        text = "快捷胶囊与下拉磁贴绑定",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
      )
      Text(
        text = "以下绑定同时作用于首页快捷卡片、底部悬浮栏与手机下拉控制中心磁贴。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      Text("「洗浴 · 热水」默认触发：", style = MaterialTheme.typography.labelMedium)
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        state.services.forEach { svc ->
          val selected = state.tileBindings.showerTargetDeviceId == null &&
            state.tileBindings.showerTargetServiceId == svc.id
          FilterChip(
            selected = selected,
            onClick = {
              onUpdateTileBindings(
                state.tileBindings.copy(showerTargetServiceId = svc.id, showerTargetDeviceId = null)
              )
            },
            label = { Text(svc.name) }
          )
        }
        state.devices.forEach { dev ->
          val selected = state.tileBindings.showerTargetDeviceId == dev.id
          FilterChip(
            selected = selected,
            onClick = {
              onUpdateTileBindings(state.tileBindings.copy(showerTargetDeviceId = dev.id))
            },
            label = { Text("设备 · ${dev.name}") }
          )
        }
      }

      Text("「直饮 · 开水」默认触发：", style = MaterialTheme.typography.labelMedium)
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        state.services.forEach { svc ->
          val selected = state.tileBindings.drinkTargetDeviceId == null &&
            state.tileBindings.drinkTargetServiceId == svc.id
          FilterChip(
            selected = selected,
            onClick = {
              onUpdateTileBindings(
                state.tileBindings.copy(drinkTargetServiceId = svc.id, drinkTargetDeviceId = null)
              )
            },
            label = { Text(svc.name) }
          )
        }
        state.devices.forEach { dev ->
          val selected = state.tileBindings.drinkTargetDeviceId == dev.id
          FilterChip(
            selected = selected,
            onClick = {
              onUpdateTileBindings(state.tileBindings.copy(drinkTargetDeviceId = dev.id))
            },
            label = { Text("设备 · ${dev.name}") }
          )
        }
      }

      Text("「校园洗衣」默认触发：", style = MaterialTheme.typography.labelMedium)
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        state.services.forEach { svc ->
          val selected = state.tileBindings.laundryTargetDeviceId == null &&
            state.tileBindings.laundryTargetServiceId == svc.id
          FilterChip(
            selected = selected,
            onClick = {
              onUpdateTileBindings(
                state.tileBindings.copy(laundryTargetServiceId = svc.id, laundryTargetDeviceId = null)
              )
            },
            label = { Text(svc.name) }
          )
        }
        state.devices.forEach { dev ->
          val selected = state.tileBindings.laundryTargetDeviceId == dev.id
          FilterChip(
            selected = selected,
            onClick = {
              onUpdateTileBindings(state.tileBindings.copy(laundryTargetDeviceId = dev.id))
            },
            label = { Text("设备 · ${dev.name}") }
          )
        }
      }

      HorizontalDivider()

      Text("配置备份与恢复", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        FilledTonalButton(
          onClick = onExportBackup,
          modifier = Modifier.weight(1f)
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("复制备份")
        }
        OutlinedButton(
          onClick = { showImportBox = !showImportBox },
          modifier = Modifier.weight(1f)
        ) {
          Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("粘贴恢复")
        }
      }

      if (showImportBox) {
        OutlinedTextField(
          value = importText,
          onValueChange = { importText = it },
          label = { Text("粘贴之前复制的配置 JSON") },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth()
        )
        Button(
          onClick = {
            if (importText.isNotBlank()) {
              onImportBackup(importText)
              showImportBox = false
              importText = ""
            }
          },
          enabled = importText.isNotBlank(),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("确认导入覆盖当前配置")
        }
      }

      TextButton(
        onClick = onReopenOnboarding
      ) {
        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(6.dp))
        Text("重新快速配置本校常用服务")
      }

      TextButton(
        onClick = onShowDisclaimer
      ) {
        Icon(Icons.Rounded.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(6.dp))
        Text("查看免责声明与项目支持")
      }

      TextButton(
        onClick = onResetDefaults,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
      ) {
        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(4.dp))
        Text("恢复默认服务列表（保留收藏设备）")
      }

      HorizontalDivider()

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
          .fillMaxWidth()
          .clickable { showAboutDialog = true }
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("关于一码校园 · 数据与合规声明", fontWeight = FontWeight.SemiBold)
            Text(
              text = "v$appVersionName · 纯本地运行 · 零账号收集 · MIT 开源",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Text(
            text = "查看",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
          )
        }
      }

      Spacer(Modifier.height(10.dp))
    }
  }

  if (showAboutDialog) {
    AlertDialog(
      onDismissRequest = { showAboutDialog = false },
      title = { Text("关于一码校园（CampusLifeHub）") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = "版本：v$appVersionName（MIT 开源协议）",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
          )
          Text(
            text = "1. 零网络权限与本地存储：本应用不申请网络权限，所有服务列表、收藏设备码与主题偏好仅存储在你的手机本地应用私有目录，无后端服务器、统计 SDK 或广告，不记录任何账号与密码。",
            style = MaterialTheme.typography.bodySmall
          )
          Text(
            text = "2. 相机与权限说明：相机权限仅用于离线实时识别二维码，绝不拍照留存或上传；已安装应用查询仅用于检测校园服务是否安装及支持自定义添加。",
            style = MaterialTheme.typography.bodySmall
          )
          Text(
            text = "3. 独立工具声明：一码校园是一款独立的校园设备扫码收藏工具，与内置目录中出现的任何平台、公司或学校均无隶属、代理、授权或合作关系，也不代表其立场。",
            style = MaterialTheme.typography.bodySmall
          )
          Text(
            text = "4. 商标声明：界面与目录中提及的产品名称、服务名称及标识，其商标权及相关权利均归各自权利人所有，一码校园仅在“指示跳转目标”的必要范围内使用，不构成任何权利主张、背书或侵害。",
            style = MaterialTheme.typography.bodySmall
          )
          Text(
            text = "5. 跳转与纠错：所有跳转均为用户主动点击确认后交由系统标准 Intent 与对方公开协议完成，一码校园不代理、不缓存、不改写对方数据。若你认为某项收录存在标识或信息错误，可通过开源仓库提交，我们会在核实后更正或移除。",
            style = MaterialTheme.typography.bodySmall
          )
          Text(
            text = "6. 完整声明：首次启动时展示的《免责声明与使用须知》为正式文本，涵盖使用范围、与第三方平台的关系、技术行为边界、责任划分与赞助说明；本弹窗为其摘要，可随时在 设置 → 查看免责声明与项目支持 重读全文。",
            style = MaterialTheme.typography.bodySmall
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showAboutDialog = false; onShowDisclaimer() }) { Text("查看完整声明") }
      },
      confirmButton = {
        TextButton(onClick = { showAboutDialog = false }) { Text("知道了") }
      }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingCampusSheet(
  catalogInstalledIds: Set<String>,
  onComplete: (Set<String>) -> Unit,
  onSkip: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val selectableCatalog = remember {
    ServicePresets.allCampusCatalog().filterNot {
      it.category == ServiceCategory.TOOL
    }
  }
  val groupedCatalog = remember(selectableCatalog) {
    listOf(
      ServiceCategory.SHOWER,
      ServiceCategory.DRINK,
      ServiceCategory.LAUNDRY,
      ServiceCategory.CAMPUS
    ).map { cat -> cat to selectableCatalog.filter { it.category == cat } }
      .filter { it.second.isNotEmpty() }
  }

  // 只在第一次进入时算一次初始勾选。
  // 之前的写法是 remember(catalogInstalledIds)，把已安装集合当成了 key：
  // 引导页打开的同时后台还在查包，结果一回来 key 变了，用户已经勾好的选项被整体重置。
  // 漏选的服务还有"添加校园服务"入口可以补，选中被清空则是纯粹的挫败感。
  var selectedIds by remember {
    val initial = catalogInstalledIds.filter { id -> selectableCatalog.any { it.id == id } }.toSet()
    mutableStateOf(if (initial.isNotEmpty()) initial else setOf("pangguai", "life798", "haier"))
  }

  ModalBottomSheet(
    onDismissRequest = onSkip,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "10 秒定制你的一码校园首页",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = if (catalogInstalledIds.isNotEmpty()) {
            "已自动检测到本机安装的校园服务并勾选，按你学校实际情况增删即可，同时会自动配好下拉磁贴。"
          } else {
            "勾选你学校日常用到的洗浴、饮水与洗衣服务，一码校园会为你精简首页卡片并自动绑定下拉磁贴。"
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      groupedCatalog.forEach { (cat, items) ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = cat.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items.forEach { svc ->
              val isSelected = svc.id in selectedIds
              val isInstalled = svc.id in catalogInstalledIds
              FilterChip(
                selected = isSelected,
                onClick = {
                  selectedIds = if (isSelected) selectedIds - svc.id else selectedIds + svc.id
                },
                label = {
                  Text(if (isInstalled) "${svc.name} · 已装" else svc.name)
                },
                leadingIcon = if (isSelected) {
                  { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null
              )
            }
          }
        }
      }

      Button(
        onClick = { onComplete(selectedIds) },
        enabled = selectedIds.isNotEmpty(),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
        shape = RoundedCornerShape(16.dp)
      ) {
        Text("生成我的一码校园首页（已选 ${selectedIds.size} 项）")
      }

      TextButton(
        onClick = onSkip,
        modifier = Modifier.fillMaxWidth()
      ) {
        Text("跳过，先使用默认精选配置")
      }

      Spacer(Modifier.height(6.dp))
    }
  }
}
