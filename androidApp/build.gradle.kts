import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("androidx.baselineprofile")
}

// 本地签名配置（keystore.properties 不入库，首次构建前用 keytool 生成 jks）
val keystoreProperties = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.rzh.valo"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "com.rzh.valo"
        minSdk = 31
        targetSdk = 36
        versionCode = 15
        // CI 发版时由 tag 覆盖（-PvaloVersionName=x.y.z），本地构建保持默认
        versionName = findProperty("valoVersionName")?.toString() ?: "1.0.14"
    }

    signingConfigs {
        if (keystoreProperties.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // 与 release 区分包名，允许两版共存（签名各用各的：debug key / 本地 jks）
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystoreProperties.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    androidResources {
        // 图标全部走 ValoSymbolResolver 自带矢量；AAR 的 .sfc 符号分片打包时忽略（约 71MB）
        ignoreAssetsPattern = "*.sfc"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":shared"))
    baselineProfile(project(":baselineprofile"))

    // 随 APK 分发的 baseline profile 在 API 26-29 上需要 profileinstaller 落盘
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.13.0")

    // 桌面小组件（Android 专属）：Glance + WorkManager，配色与 shared 主题一致
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.glance:glance-appwidget:1.2.0")
    implementation("androidx.work:work-runtime-ktx:2.10.2")
    implementation("io.coil-kt.coil3:coil:3.2.0")
}
