# Keep kotlinx.serialization models and enums
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
  *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
  kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.campus.lifehub.model.**$$serializer { *; }
-keepclassmembers class app.campus.lifehub.model.** {
  *** Companion;
}
-keepclasseswithmembers class app.campus.lifehub.model.** {
  kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum app.campus.lifehub.model.** {
  public static **[] values();
  public static ** valueOf(java.lang.String);
}

# Keep QuickSettings TileServices referenced from AndroidManifest.xml
-keep class app.campus.lifehub.tile.** extends android.service.quicksettings.TileService { *; }

# ViewModel 由 ViewModelProvider 反射实例化，构造器一旦被 R8 裁掉，
# release 包冷启动会直接抛 "Cannot create an instance of class LifeHubViewModel"。
# debug 包永远复现不了，只有装机才能发现。
-keep class app.campus.lifehub.ui.LifeHubViewModel {
  <init>(android.app.Application);
}

# 磁贴 / 桌面快捷方式通过 ComponentName 与字符串 action 唤起，不能被改名或裁掉
-keepnames class app.campus.lifehub.MainActivity
-keepclassmembers class app.campus.lifehub.MainActivity {
  public static final java.lang.String ACTION_*;
  public static final java.lang.String EXTRA_*;
}

# Release 包移除调试/信息级日志，防止潜在敏感内容落入系统 logcat
-assumenosideeffects class android.util.Log {
  public static int v(...);
  public static int d(...);
  public static int i(...);
}
