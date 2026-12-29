plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.promyth74.armax.feature.hud"
    compileSdk = 35
    defaultConfig { minSdk = 30 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    kotlinOptions { jvmTarget = "21" }
}

dependencies {
    api(project(":core-common"))
    api(project(":core-game"))
    api(project(":core-theme"))
    api(project(":core-camera"))
    api(project(":core-vision"))
    api(project(":core-tracking"))
    api(project(":core-render"))
    api(project(":core-audio"))
    api(project(":core-network"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
