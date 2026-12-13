import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
  if (keystorePropsFile.exists()) {
    keystorePropsFile.inputStream().use { load(it) }
  }
}

// 签名配置真的可用，才认为是"能打发布包"。
// 之前只要 keystore.properties 存在就挂 signingConfig，但里面 storeFile 写错/文件被移走时，
// 依然会产出一个不带签名的 release APK——安装时只报一句模糊的解析错误，排查成本很高。
val releaseStoreFile = keystoreProps.getProperty("storeFile").orEmpty()
val hasReleaseKeystore = keystorePropsFile.exists() &&
  releaseStoreFile.isNotBlank() &&
  rootProject.file(releaseStoreFile).exists()

// 版本号单一来源：gradle.properties 里改一处，APK 和 About 页同步。
val appVersionCode = providers.gradleProperty("lifehub.versionCode").getOrElse("3").toInt()
val appVersionName = providers.gradleProperty("lifehub.versionName").getOrElse("1.0.2")

android {
  namespace = "app.campus.lifehub"
  compileSdk = 37

  defaultConfig {
    applicationId = "app.campus.lifehub"
    minSdk = 26
    targetSdk = 37
    versionCode = appVersionCode
    versionName = appVersionName
  }

  signingConfigs {
    if (hasReleaseKeystore) {
      create("release") {
        storeFile = rootProject.file(releaseStoreFile)
        storePassword = keystoreProps.getProperty("storePassword", "")
        keyAlias = keystoreProps.getProperty("keyAlias", "")
        keyPassword = keystoreProps.getProperty("keyPassword", "")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (hasReleaseKeystore) {
        signingConfig = signingConfigs.getByName("release")
      }
    }

    // 故意做一个"走完整 R8、但用 debug 证书签名"的变体。
    // 这次查出来的 ViewModel 反射崩溃，debug 包永远复现不了、release 包一旦装上就必现，
    // 中间没有任何台阶。有了这个变体，改完 R8 规则先装它跑一遍，成本只是一次安装。
    //
    // 注意必须从 release 派生、并且 isDebuggable = false：
    // debuggable 为 true 时 AGP 会直接关掉全部优化和混淆（Gradle 会打 WARNING），
    // 那样这个变体就完全测不出 R8 裁剪导致的问题，等于白建。
    // 不能挂调试器，但这类崩溃在 logcat 里就够定位了。
    create("minifiedDebug") {
      initWith(getByName("release"))
      signingConfig = signingConfigs.getByName("debug")
      isDebuggable = false
      applicationIdSuffix = ".minified"
      versionNameSuffix = "-minified"
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
  }
}

// 没有可用 keystore 时让发布构建直接失败。
// 之前的行为是"照常打包、只是不签名"，产物名字看不出区别，
// 上传到商店/发给同学时才在安装环节炸掉，而且错误信息完全指不到原因。
//
// 注意这里的写法是为 configuration cache 服务的：
// 把脚本里的属性先求值成普通 Boolean（releaseSigningReady），
// 再在 configureEach 里复制到一个局部 val，doFirst 只捕获那个 Boolean。
// 如果 doFirst 里直接引用脚本属性，Gradle 会报
// "cannot serialize Gradle script object references" 并让整个构建失败。
val releaseSigningReady: Boolean = hasReleaseKeystore
tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
  val signingReady = releaseSigningReady
  doFirst {
    if (!signingReady) {
      throw GradleException(
        "未找到可用的发布签名。请确认 keystore.properties 存在，" +
          "且其中的 storeFile 指向真实存在的 .jks 文件。"
      )
    }
  }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.zxing.core)

  debugImplementation(libs.androidx.compose.ui.tooling)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}
