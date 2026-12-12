plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.qqpustota.morphaudio"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.qqpustota.morphaudio"
        minSdk = 24
        targetSdk = 35
        versionCode = 5
        versionName = "1.0.4"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("dev.ffmpegkit-maintained:ffmpeg-kit-full-gpl:6.0.3")
    // FFmpegKit 6.0.3 does not declare this dependency transitively.
    implementation("com.arthenica:smart-exception-java:0.2.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
