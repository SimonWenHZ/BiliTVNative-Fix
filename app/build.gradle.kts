plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
}

// 固定 release 签名：从仓库根目录 keystore.properties 读取（不入版本库）。
// 该文件缺失时回落到 debug 签名，便于他人 clone 后直接构建。
// 注：此脚本内 `java` 已被 Gradle 的 java 扩展占用，故不用 java.util.Properties。
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = mutableMapOf<String, String>().apply {
  if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.readLines()
      .map { it.trim() }
      .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('=') }
      .forEach { line ->
        val separator = line.indexOf('=')
        put(line.substring(0, separator).trim(), line.substring(separator + 1).trim())
      }
  }
}
val releaseStoreFilePath = keystoreProperties["storeFile"]?.takeIf { it.isNotEmpty() }

val releaseAbis = setOf("armeabi-v7a", "arm64-v8a")
val emulatorValidationAbis = setOf("x86", "x86_64")
val targetAbi = providers.gradleProperty("targetAbi").orNull?.trim()?.takeIf { it.isNotEmpty() }
// x86/x86_64 is opt-in for emulator validation only; default app builds stay on release ARM ABIs.
val emulatorValidationAbi = providers.gradleProperty("emulatorValidationAbi").orNull.toBoolean()
val supportedAbis = releaseAbis + if (emulatorValidationAbi) emulatorValidationAbis else emptySet()

require(targetAbi == null || targetAbi in supportedAbis) {
  "Unsupported targetAbi=$targetAbi. Supported values: ${supportedAbis.joinToString()}"
}
require(!emulatorValidationAbi || targetAbi in emulatorValidationAbis) {
  "emulatorValidationAbi=true must be paired with targetAbi=${emulatorValidationAbis.joinToString("/")}."
}

android {
  namespace = "com.kirin.bilitv"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.kirin.bilitv"
    minSdk = 23
    targetSdk = 36
    versionCode = 108
    versionName = "1.0.6-beta3"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    ndk {
      abiFilters.clear()
      abiFilters += targetAbi?.let(::listOf) ?: releaseAbis.toList()
    }

  }

  signingConfigs {
    if (releaseStoreFilePath != null) {
      create("release") {
        storeFile = rootProject.file(releaseStoreFilePath)
        storePassword = keystoreProperties["storePassword"]
        keyAlias = keystoreProperties["keyAlias"]
        keyPassword = keystoreProperties["keyPassword"]
      }
    }
  }

  buildTypes {
    debug {
      isMinifyEnabled = false
      isShrinkResources = false
    }
    release {
      signingConfig = if (releaseStoreFilePath != null) {
        signingConfigs.getByName("release")
      } else {
        signingConfigs.getByName("debug")
      }
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro",
      )
    }
  }

  buildFeatures {
    compose = true
  }

  androidResources {
    localeFilters += listOf("zh", "zh-rHK", "zh-rTW", "en", "ja", "es", "ko")
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  packaging {
    resources {
      excludes += setOf(
        "/META-INF/{AL2.0,LGPL2.1}",
        "/META-INF/**/LICENSE.txt",
      )
    }
  }
}

kotlin {
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
  }
}

dependencies {
  implementation(platform(libs.compose.bom))

  implementation(libs.activity.compose)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.viewmodel.ktx)
  implementation(libs.backdrop)
  implementation(libs.compose.foundation)
  implementation(libs.compose.material3)
  implementation(libs.compose.ui)
  implementation(libs.compose.ui.graphics)
  implementation(libs.compose.ui.tooling.preview)
  implementation(libs.coil.compose)
  implementation(libs.coroutines.android)
  implementation(libs.danmaku.render.engine)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.media3.datasource.okhttp)
  implementation(libs.media3.exoplayer)
  implementation(libs.media3.exoplayer.dash)
  implementation(libs.media3.ui)
  implementation(libs.okhttp)
  implementation(libs.okhttp.brotli)
  implementation(libs.opencc4j)
  implementation(libs.tv.material)
  implementation(libs.zxing.core)

  testImplementation(libs.junit4)

  androidTestImplementation(platform(libs.compose.bom))
  androidTestImplementation(libs.compose.ui.test.junit4)

  debugImplementation(libs.compose.ui.test.manifest)
  debugImplementation(libs.compose.ui.tooling)
}
