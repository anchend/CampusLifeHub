package app.campus.lifehub

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory
import app.campus.lifehub.ui.LifeHubHomeScreen
import app.campus.lifehub.ui.LifeHubViewModel
import app.campus.lifehub.ui.theme.LifeHubTheme
import app.campus.lifehub.ui.theme.resolveDarkTheme

sealed interface PendingShortcutAction {
  data object OpenScanner : PendingShortcutAction
  data object TriggerShower : PendingShortcutAction
  data object TriggerDrink : PendingShortcutAction
  data object TriggerLaundry : PendingShortcutAction
  data class LaunchService(val serviceId: String) : PendingShortcutAction
  data class LaunchDevice(val deviceId: String) : PendingShortcutAction
}

class MainActivity : ComponentActivity() {

  // 显式指定 AndroidViewModelFactory，而不是依赖 `by viewModels()` 的默认反射路径。
  // 默认路径要靠 ViewModelProvider 找到 `(Application)` 构造签名，R8 一旦把它裁掉，
  // release 冷启动就会崩在 "Cannot create an instance of class"。
  // 这里显式给出工厂，反射依赖消失，proguard-rules.pro 里那条 keep 规则作为第二道保险。
  private val viewModel: LifeHubViewModel by viewModels {
    AndroidViewModelFactory.getInstance(application)
  }
  private val pendingAction = mutableStateOf<PendingShortcutAction?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    consumeIntent(intent)

    setContent {
      val state by viewModel.state.collectAsState()
      val isDark = resolveDarkTheme(state.themeMode)

      // 手动切换浅色/深色主题时同步更新系统状态栏与导航栏图标明暗
      LaunchedEffect(isDark) {
        val barStyle = if (isDark) {
          SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
          SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
      }

      LifeHubTheme(
        themeMode = state.themeMode,
        palette = state.themePalette,
        useDynamicColor = state.useDynamicColor
      ) {
        LifeHubHomeScreen(
          viewModel = viewModel,
          pendingAction = pendingAction.value,
          onPendingActionConsumed = { pendingAction.value = null }
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeIntent(intent)
  }

  override fun onResume() {
    super.onResume()
    viewModel.refreshInstallationStatus()
  }

  private fun consumeIntent(intent: Intent?) {
    val action = intent?.action ?: return
    val next = when (action) {
      ACTION_SCAN -> PendingShortcutAction.OpenScanner
      ACTION_SHOWER, ACTION_WATER -> PendingShortcutAction.TriggerShower
      ACTION_DRINK -> PendingShortcutAction.TriggerDrink
      ACTION_LAUNDRY -> PendingShortcutAction.TriggerLaundry
      ACTION_LAUNCH_SERVICE -> intent.getStringExtra(EXTRA_SERVICE_ID)
        ?.takeIf { it.isNotBlank() }
        ?.let { PendingShortcutAction.LaunchService(it) }
      ACTION_LAUNCH_DEVICE -> intent.getStringExtra(EXTRA_DEVICE_ID)
        ?.takeIf { it.isNotBlank() }
        ?.let { PendingShortcutAction.LaunchDevice(it) }
      else -> null
    }
    // 关键：消费完就把 action 清掉。
    // 否则转屏/切深浅色导致 Activity 重建时，onCreate 会拿到**同一个还带着 action 的 intent**
    // 再跑一遍 consumeIntent，磁贴动作被重放——用户会看到确认卡弹两次，
    // 更糟的是 singleTop 下点完磁贴 A 再点 B，重建后只剩 B。
    intent.action = null
    intent.removeExtra(EXTRA_SERVICE_ID)
    intent.removeExtra(EXTRA_DEVICE_ID)
    setIntent(intent)
    if (next != null) pendingAction.value = next
  }

  companion object {
    const val ACTION_SCAN = "app.campus.lifehub.ACTION_SCAN"
    const val ACTION_SHOWER = "app.campus.lifehub.ACTION_SHOWER"
    const val ACTION_DRINK = "app.campus.lifehub.ACTION_DRINK"
    const val ACTION_WATER = "app.campus.lifehub.ACTION_WATER"
    const val ACTION_LAUNDRY = "app.campus.lifehub.ACTION_LAUNDRY"
    const val ACTION_LAUNCH_SERVICE = "app.campus.lifehub.ACTION_LAUNCH_SERVICE"
    const val ACTION_LAUNCH_DEVICE = "app.campus.lifehub.ACTION_LAUNCH_DEVICE"
    const val EXTRA_SERVICE_ID = "service_id"
    const val EXTRA_DEVICE_ID = "device_id"
  }
}
