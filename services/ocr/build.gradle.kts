plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android { namespace = "com.vigo.docs.services.ocr" }

dependencies {
    implementation(project(":domain"))
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    // Chữ Latin (tiếng Việt, Anh…): mô hình đóng gói sẵn trong app → chạy offline ngay
    implementation(libs.mlkit.text.latin)
    // Trung / Nhật / Hàn: mô hình tải qua Google Play services khi dùng lần đầu (không làm nặng APK)
    implementation(libs.mlkit.text.chinese)
    implementation(libs.mlkit.text.japanese)
    implementation(libs.mlkit.text.korean)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
