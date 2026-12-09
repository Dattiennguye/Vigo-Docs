plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android { namespace = "com.vigo.docs.services.translate" }

dependencies {
    implementation(project(":domain"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    // Dịch trên thiết bị: gói ngôn ngữ (~30 MB) tải về khi cần, sau đó dùng offline
    implementation(libs.mlkit.translate)
    // Nhận diện ngôn ngữ: mô hình nhỏ đóng gói sẵn
    implementation(libs.mlkit.language.id)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
