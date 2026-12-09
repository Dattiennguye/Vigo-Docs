plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.vigo.docs"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.vigo.docs"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0-p0"
    }

    signingConfigs {
        // Keystore debug cố định trong repo, để các bản build CI cài đè lên nhau được.
        // KHÔNG dùng cho bản phát hành Google Play.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            // Bản thử nghiệm tối ưu (R8): ký bằng keystore debug của repo để cài đè được.
            // Trước khi lên Google Play phải thay bằng keystore phát hành riêng (GitHub Secrets).
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // Tách APK theo kiến trúc chip để giảm dung lượng (mô hình OCR có thư viện native).
    // arm64-v8a: hầu hết điện thoại từ 2017 trở lại đây. armeabi-v7a: máy 32-bit cũ.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES")
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":data"))
    implementation(project(":services:pdf"))
    implementation(project(":feature:home"))
    implementation(project(":feature:files"))
    implementation(project(":feature:viewer"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:ocr"))
    implementation(project(":feature:pdf"))
    implementation(project(":feature:convert"))
    implementation(project(":feature:office"))
    implementation(project(":feature:translate"))
    implementation(project(":services:translate"))
    implementation(project(":services:ocr"))
    implementation(project(":services:conversion"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.splashscreen)
    // Cài sẵn baseline profile của Compose khi cài APK → mở app và cuộn mượt hơn ngay lần đầu
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.compose.ui.tooling)
}
