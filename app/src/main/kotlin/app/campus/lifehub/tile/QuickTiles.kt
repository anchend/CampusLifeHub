package app.campus.lifehub.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.campus.lifehub.MainActivity
import app.campus.lifehub.data.LifeHubStore
import app.campus.lifehub.model.LifeHubState

abstract class BaseQuickLaunchTileService : TileService() {

  abstract val launchAction: String
  abstract val defaultSubtitle: String

  /**
   * 磁贴第一次渲染时先写默认副标题，真正的绑定名到后台读完再补。
   *
   * 之前是在 onStartListening() 里同步调用 resolveSubtitle()，而它内部会
   * 读文件 + JSON 反序列化整份状态。onStartListening 跑在主线程，
   * 下拉状态栏时正好是系统最敏感的时候——数据一多就是一次下拉掉帧甚至 ANR。
   * 副标题只是装饰，不值得占主线程。
   */
  override fun onStartListening() {
    super.onStartListening()
    val tile = qsTile ?: return
    tile.state = Tile.STATE_ACTIVE
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      tile.subtitle = defaultSubtitle
    }
    tile.updateTile()

    val token = (System.nanoTime() xor hashCode().toLong())
    lastStartToken = token
    ioExecutor.execute {
      val subtitle = runCatching { resolveSubtitle() }.getOrNull() ?: defaultSubtitle
      mainHandler.post {
        // 期间可能又触发了一次 onStartListening，旧任务直接丢弃，
        // 否则会出现"后发先至"，副标题回退成上一次绑定的设备。
        if (lastStartToken != token) return@post
        val current = qsTile ?: return@post
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          current.subtitle = subtitle
        }
        current.updateTile()
      }
    }
  }

  @Volatile
  private var lastStartToken: Long = 0L

  protected open fun resolveSubtitle(): String = defaultSubtitle

  protected fun resolveBoundSubtitle(
    pickDeviceId: (LifeHubState) -> String?,
    pickServiceId: (LifeHubState) -> String
  ): String {
    val state = runCatching { LifeHubStore(applicationContext).load() }.getOrNull() ?: return defaultSubtitle
    val dev = pickDeviceId(state)?.let { id -> state.devices.firstOrNull { it.id == id } }
    if (dev != null) return dev.name.take(8)
    val svc = state.services.firstOrNull { it.id == pickServiceId(state) }
    return svc?.name?.take(8) ?: defaultSubtitle
  }

  override fun onClick() {
    super.onClick()
    val launchBlock = Runnable { launchMainActivity() }
    if (isLocked) {
      unlockAndRun(launchBlock)
    } else {
      launchBlock.run()
    }
  }

  @SuppressLint("StartActivityAndCollapseDeprecated")
  private fun launchMainActivity() {
    val intent = Intent(this, MainActivity::class.java).apply {
      action = launchAction
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      val pi = PendingIntent.getActivity(
        this,
        launchAction.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      startActivityAndCollapse(pi)
    } else {
      @Suppress("DEPRECATION")
      startActivityAndCollapse(intent)
    }
  }

  companion object {
    private val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
      Thread(r, "tile-state-reader").apply { isDaemon = true }
    }
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    fun requestRefreshAll(context: Context) {
      val appCtx = context.applicationContext
      listOf(
        ScanTileService::class.java,
        WaterTileService::class.java,
        DrinkTileService::class.java,
        LaundryTileService::class.java
      ).forEach { cls ->
        runCatching {
          requestListeningState(appCtx, ComponentName(appCtx, cls))
        }
      }
    }
  }
}

class ScanTileService : BaseQuickLaunchTileService() {
  override val launchAction: String = MainActivity.ACTION_SCAN
  override val defaultSubtitle: String = "统一识别"
}

/** 下拉状态栏磁贴：洗浴 · 热水 */
class WaterTileService : BaseQuickLaunchTileService() {
  override val launchAction: String = MainActivity.ACTION_SHOWER
  override val defaultSubtitle: String = "胖乖生活"

  override fun resolveSubtitle(): String = resolveBoundSubtitle(
    pickDeviceId = { it.tileBindings.showerTargetDeviceId },
    pickServiceId = { it.tileBindings.showerTargetServiceId }
  )
}

/** 下拉状态栏磁贴：直饮 · 打水 */
class DrinkTileService : BaseQuickLaunchTileService() {
  override val launchAction: String = MainActivity.ACTION_DRINK
  override val defaultSubtitle: String = "慧生活798"

  override fun resolveSubtitle(): String = resolveBoundSubtitle(
    pickDeviceId = { it.tileBindings.drinkTargetDeviceId },
    pickServiceId = { it.tileBindings.drinkTargetServiceId }
  )
}

/** 下拉状态栏磁贴：校园洗衣 */
class LaundryTileService : BaseQuickLaunchTileService() {
  override val launchAction: String = MainActivity.ACTION_LAUNDRY
  override val defaultSubtitle: String = "海尔洗衣"

  override fun resolveSubtitle(): String = resolveBoundSubtitle(
    pickDeviceId = { it.tileBindings.laundryTargetDeviceId },
    pickServiceId = { it.tileBindings.laundryTargetServiceId }
  )
}
