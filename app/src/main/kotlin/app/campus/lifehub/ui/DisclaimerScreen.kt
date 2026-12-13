package app.campus.lifehub.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.campus.lifehub.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 项目对外链接与元信息。
 */
object AppMeta {
  const val GITHUB_URL = "https://github.com/anchend/CampusLifeHub"
}

private enum class SponsorChannel(
  val label: String,
  @param:DrawableRes val drawableRes: Int,
  val fileName: String
) {
  WECHAT("微信赞赏", R.drawable.sponsor_wechat, "CampusLifeHub_WeChat_Sponsor.png"),
  ALIPAY("支付宝赞赏", R.drawable.sponsor_alipay, "CampusLifeHub_Alipay_Sponsor.png")
}

/** 免责声明正文：(章节标题, 段落列表)。文案改动请同步 PRIVACY.md 的免责声明一节。 */
private val disclaimerSections: List<Pair<String, List<String>>> = listOf(
  "一、软件定位与使用范围" to listOf(
    "1. 本软件是供用户本人整理其合法获取的校园设备二维码 / 链接的个人管理工具，提供本地收藏、清晰二维码重新生成与快捷跳转功能。",
    "2. 本软件仅供用户个人、非商业的日常使用；不得将本软件用于商业运营、有偿代操作、转售或任何违反法律法规的用途。"
  ),
  "二、与第三方平台的关系" to listOf(
    "1. 本软件为独立个人作品，与任何校园服务平台（包括但不限于慧生活798、胖乖生活、U净洗衣、海尔洗衣等，以下称“第三方平台”）不存在关联、授权、委托或背书关系。",
    "2. 本软件中出现的第三方平台名称与商标归其权利人所有，仅用于帮助用户识别服务归属，不构成任何商业合作或推荐暗示。如权利人认为相关引用不妥，可通过 GitHub 仓库提交 Issue，作者将及时处理。"
  ),
  "三、技术行为边界" to listOf(
    "1. 本软件不破解、不绕过、不干扰第三方平台的登录验证、支付流程、数据接口或技术保护措施，不收集、不上传任何第三方平台的账号凭证。",
    "2. 快捷跳转仅通过 Android 系统标准 Intent 及客户端对外导出的入口唤起用户设备上已安装的官方客户端或系统浏览器，等同于用户自行点击其图标或轻触设备标签；后续登录、充值、支付等操作均由用户在官方应用内自行完成，本软件不代用户操作，也无法代用户操作。",
    "3. 一切出站跳转（打开第三方应用、小程序或系统浏览器）均须经用户显式确认后才会执行，本软件不会自动跳转。"
  ),
  "四、数据与隐私" to listOf(
    "1. 本软件不申请网络权限，纯离线本地运行，不上传、不追踪；收藏、偏好等全部数据仅存储在用户设备应用私有目录的本地 JSON 文件中。详见开源仓库中的 PRIVACY.md。"
  ),
  "五、用户义务与责任划分" to listOf(
    "1. 用户应确保所收藏的设备二维码 / 链接来源合法，并遵守第三方平台的服务协议及所在学校的相关管理规定。",
    "2. 因用户违反上述义务或不当使用引发的纠纷或损失，由用户自行承担。"
  ),
  "六、免责声明" to listOf(
    "1. 本软件按“现状”提供，作者不保证软件无错误、不中断，亦不保证第三方平台服务的持续性、准确性或可用性。",
    "2. 在法律允许的范围内，作者不对因使用或无法使用本软件而产生的任何间接、附带或衍生损失（包括但不限于设备故障、平台规则变更、学校管理调整）承担责任。",
    "3. 本声明任何条款如与法律强制性规定冲突而被认定无效，不影响其余条款的效力。"
  ),
  "七、开源与联系" to listOf(
    "1. 本软件在 GitHub 开源，欢迎通过仓库 Issue 反馈问题与建议。"
  ),
  "八、关于赞助" to listOf(
    "1. 本软件免费、无广告。若它帮到了你，可以自愿请作者喝杯咖啡；赞助纯属自愿感谢，不构成任何付费义务或服务承诺。"
  )
)

private const val DISCLAIMER_PREAMBLE =
  "一码校园（以下简称“本软件”）是个人开发者制作的免费开源个人工具。" +
    "使用前请仔细阅读下列条款：勾选“我已阅读”并进入应用，即视为你已理解并接受本声明全部内容。"

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DisclaimerScreen(
  firstRun: Boolean,
  onAccept: () -> Unit,
  onDecline: () -> Unit,
  onClose: () -> Unit,
  onOpenGithub: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var agreed by remember { mutableStateOf(false) }
  var showSponsorDialog by remember { mutableStateOf(false) }
  var selectedSponsor by remember { mutableStateOf(SponsorChannel.WECHAT) }
  var saveFeedback by remember { mutableStateOf<String?>(null) }
  var confirmOpenGithub by remember { mutableStateOf(false) }

  BackHandler(enabled = !firstRun) { onClose() }

  Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(
            text = if (firstRun) "免责声明与使用须知" else "免责声明与项目支持",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = if (firstRun) "首次打开请完整阅读 · 约 1 分钟" else "可随时在此复查使用条款、开源仓库与支持方式",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        if (!firstRun) {
          IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = "关闭")
          }
        }
      }
      Spacer(Modifier.height(14.dp))

      Column(
        modifier = Modifier
          .weight(1f)
          .verticalScroll(rememberScrollState())
          .clip(RoundedCornerShape(20.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Text(DISCLAIMER_PREAMBLE, style = MaterialTheme.typography.bodyMedium)
        disclaimerSections.forEach { (title, paragraphs) ->
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
          )
          paragraphs.forEach { p ->
            Text(p, style = MaterialTheme.typography.bodyMedium)
          }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { confirmOpenGithub = true }
            .padding(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary
          )
          Spacer(Modifier.width(10.dp))
          Column(Modifier.weight(1f)) {
            Text(
              text = "GitHub 开源仓库（系统浏览器打开）",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium
            )
            Text(
              text = AppMeta.GITHUB_URL,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable {
              saveFeedback = null
              showSponsorDialog = true
            }
            .padding(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            Icons.Rounded.Coffee,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary
          )
          Spacer(Modifier.width(10.dp))
          Column(Modifier.weight(1f)) {
            Text(
              text = "请作者喝杯咖啡",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium
            )
            Text(
              text = "自愿赞助 · 支持微信与支付宝收款码",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      Spacer(Modifier.height(12.dp))
      if (firstRun) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { agreed = !agreed },
          verticalAlignment = Alignment.CenterVertically
        ) {
          Checkbox(checked = agreed, onCheckedChange = { agreed = it })
          Text(
            text = "我已阅读并理解上述声明，知悉本软件仅供个人使用",
            style = MaterialTheme.typography.bodyMedium
          )
        }
        Button(
          onClick = onAccept,
          enabled = agreed,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("同意并进入")
        }
        TextButton(
          onClick = onDecline,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("不同意并退出")
        }
      } else {
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
          Text("关闭")
        }
      }
    }
  }

  if (confirmOpenGithub) {
    AlertDialog(
      onDismissRequest = { confirmOpenGithub = false },
      title = { Text("前往系统浏览器") },
      text = {
        Text("本应用不申请网络权限，将交由手机默认浏览器访问开源仓库：\n${AppMeta.GITHUB_URL}")
      },
      confirmButton = {
        TextButton(onClick = {
          confirmOpenGithub = false
          onOpenGithub()
        }) { Text("前往打开") }
      },
      dismissButton = {
        TextButton(onClick = { confirmOpenGithub = false }) { Text("取消") }
      }
    )
  }

  if (showSponsorDialog) {
    fun triggerSave(channel: SponsorChannel) {
      scope.launch {
        val result = withContext(Dispatchers.IO) {
          saveSponsorDrawableToGallery(context, channel.drawableRes, channel.fileName)
        }
        saveFeedback = result
      }
    }

    Dialog(
      onDismissRequest = { showSponsorDialog = false },
      properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.86f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
          ) { showSponsorDialog = false }
          .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null
            ) {},
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth(0.86f)) {
            SponsorChannel.entries.forEachIndexed { idx, channel ->
              SegmentedButton(
                selected = selectedSponsor == channel,
                onClick = {
                  selectedSponsor = channel
                  saveFeedback = null
                },
                shape = SegmentedButtonDefaults.itemShape(idx, SponsorChannel.entries.size)
              ) {
                Text(channel.label)
              }
            }
          }

          Image(
            painter = painterResource(id = selectedSponsor.drawableRes),
            contentDescription = "${selectedSponsor.label}收款码",
            modifier = Modifier
              .fillMaxWidth(0.82f)
              .clip(RoundedCornerShape(20.dp))
              .combinedClickable(
                onClick = {},
                onLongClick = { triggerSave(selectedSponsor) }
              ),
            contentScale = ContentScale.Fit
          )

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            FilledTonalButton(onClick = { triggerSave(selectedSponsor) }) {
              Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("保存到相册")
            }
            TextButton(onClick = { showSponsorDialog = false }) {
              Text("关闭", color = Color.White)
            }
          }

          Text(
            text = saveFeedback ?: "长按图片或点击上方按钮保存到相册，亦可用另一台设备扫码",
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
          )
          Text(
            text = "点击空白处关闭",
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodySmall
          )
        }
      }
    }
  }
}

private fun saveSponsorDrawableToGallery(
  context: Context,
  @DrawableRes drawableRes: Int,
  fileName: String
): String {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
    return "当前系统版本请直接截屏保存收款码"
  }
  val bitmap = BitmapFactory.decodeResource(context.resources, drawableRes)
    ?: return "读取收款码图片失败"
  return try {
    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
      put(MediaStore.Images.Media.MIME_TYPE, "image/png")
      put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CampusLifeHub")
      put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
      ?: return "未能写入系统相册，请直接截屏保存"
    val ok = runCatching {
      resolver.openOutputStream(uri)?.use { out ->
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
          error("Bitmap compress failed")
        }
      } ?: error("OutputStream unavailable")
      values.clear()
      values.put(MediaStore.Images.Media.IS_PENDING, 0)
      resolver.update(uri, values, null, null)
      true
    }.getOrElse {
      runCatching { resolver.delete(uri, null, null) }
      false
    }
    if (ok) "已保存到系统相册（Pictures/CampusLifeHub）" else "保存失败，请直接截屏保存"
  } finally {
    bitmap.recycle()
  }
}
