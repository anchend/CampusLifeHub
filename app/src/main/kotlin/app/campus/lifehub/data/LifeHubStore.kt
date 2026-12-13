package app.campus.lifehub.data

import android.content.Context
import android.util.Log
import app.campus.lifehub.model.LifeHubState
import app.campus.lifehub.model.ServiceCategory
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class LifeHubStore(context: Context) {

  private val currentFile = File(context.filesDir, "campus_life_hub_v2.json")
  private val legacyFile = File(context.filesDir, "campus_life_hub_v1.json")

  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  init {
    restrictToOwner()
  }

  /**
   * 把数据文件锁成"只有本应用能读写"。
   *
   * 默认情况下应用私有目录本已受沙箱保护，但在多用户、adb 备份、
   * 以及各种"文件管理类"应用越权读取的场景下，放宽一层就多一分暴露面。
   * 这里不做加密——加密的密钥同样要存在本机，收益有限；
   * 只做权限收紧，让明文文件不被顺手拷走。
   */
  private fun restrictToOwner() {
    runCatching {
      // 不要在这里 createNewFile()。
      // 以前会顺手占位一个空文件，于是首次启动时 load() 看到"文件存在、内容为空"，
      // 按解码失败处理，把它改名成 .corrupt-<时间戳>，再返回默认值——
      // 用户每次全新安装都会凭空多一个损坏备份文件，看起来像"数据曾经坏过"。
      if (!currentFile.exists()) return@runCatching
      currentFile.setReadable(false, false)
      currentFile.setWritable(false, false)
      currentFile.setReadable(true, true)
      currentFile.setWritable(true, true)
    }
  }


  fun load(): LifeHubState = synchronized(fileLock) {
    if (currentFile.exists() && currentFile.length() > 0L) {
      return@synchronized decodeWithMigration(currentFile.readText()).getOrElse {
        quarantineCorruptFile()
        ServicePresets.defaultState()
      }
    }
    if (legacyFile.exists()) {
      val migrated = decodeWithMigration(legacyFile.readText()).getOrElse {
        ServicePresets.defaultState()
      }
      save(migrated)
      return@synchronized migrated
    }
    ServicePresets.defaultState()
  }

  /**
   * 主文件解析失败时，把它改名留存而不是放任下一次 save 覆盖掉。
   *
   * 没有这一步的话，一次 JSON 损坏（写了一半、手工改坏、磁盘错误）会让用户
   * 所有收藏设备静默消失，而且原始文件在几毫秒后被下一次 ATOMIC_MOVE 永久替换，
   * 连事后抢救的机会都没有。改名保留可以让人工或后续版本把数据捞回来。
   */
  private fun quarantineCorruptFile() {
    runCatching {
      val stamp = System.currentTimeMillis()
      currentFile.renameTo(File(currentFile.parentFile, "${currentFile.name}.corrupt-$stamp"))
    }
  }

  fun save(state: LifeHubState) = synchronized(fileLock) {
    val failure = runCatching {
      val parent = currentFile.parentFile ?: return@runCatching
      if (!parent.exists()) parent.mkdirs()
      val tmp = File(parent, "${currentFile.name}.tmp")
      tmp.writeText(json.encodeToString(LifeHubState.serializer(), state))
      runCatching {
        Files.move(
          tmp.toPath(),
          currentFile.toPath(),
          StandardCopyOption.REPLACE_EXISTING,
          StandardCopyOption.ATOMIC_MOVE
        )
      }.recoverCatching {
        Files.move(
          tmp.toPath(),
          currentFile.toPath(),
          StandardCopyOption.REPLACE_EXISTING
        )
      }.getOrThrow()
      // 每次落盘后重新收紧权限，避免 ATOMIC_MOVE 生成的新 inode 丢失属主限制
    }.exceptionOrNull()
    if (failure != null) {
      // 磁盘满、只读挂载、SELinux 拒写都会走到这里。
      // 以前异常被外层的 runCatching 吞掉，用户改完设置看着像成功了，
      // 下次冷启动却回到旧数据——现在至少能在 logcat 里留下确定的原因。
      Log.e(TAG, "保存状态失败：${failure.javaClass.simpleName}: ${failure.message}", failure)
    }
    restrictToOwner()
  }

  fun exportJson(state: LifeHubState): String =
    json.encodeToString(LifeHubState.serializer(), state)

  fun importJson(raw: String): Result<LifeHubState> = decodeWithMigration(raw)

  internal fun decodeWithMigration(raw: String): Result<LifeHubState> = runCatching {
    val normalized = migrateLegacyJsonText(raw.trim())
    val parsed = json.decodeFromString<LifeHubState>(normalized)
    val drinkIds = setOf("life798", "zhuli_water")
    val repairedServices = (if (parsed.services.isEmpty()) ServicePresets.defaultServices() else parsed.services)
      .map { svc ->
        if (parsed.schemaVersion < 3 && svc.id in drinkIds && svc.category == ServiceCategory.SHOWER) {
          svc.copy(category = ServiceCategory.DRINK)
        } else {
          svc
        }
      }
    // 老版本升级或导入已有备份时，默认视为已完成首次引导
    val completedOnboarding = if (parsed.schemaVersion < 4) true else parsed.onboardingCompleted
    parsed.copy(
      schemaVersion = 4,
      onboardingCompleted = completedOnboarding,
      services = repairedServices
    )
  }

  companion object {
    private const val TAG = "LifeHubStore"
    private val fileLock = Any()

    /**
     * 将旧版 v1/v2 的 "WATER" 枚举及 "waterTarget*" 字段平滑迁移到拆分后的 SHOWER / DRINK 模型，
     * 确保覆盖安装或导入旧备份时零崩溃、零丢失收藏设备。
     */
    fun migrateLegacyJsonText(raw: String): String {
      return raw
        .replace("\"WATER\"", "\"SHOWER\"")
        .replace("\"waterTargetServiceId\"", "\"showerTargetServiceId\"")
        .replace("\"waterTargetDeviceId\"", "\"showerTargetDeviceId\"")
    }
  }
}
