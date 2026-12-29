plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.promyth74.armax.feature.lobby"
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
    api(project(":core-data"))
    api(project(":core-game"))
    api(project(":core-theme"))
    api(project(":core-network"))
    api(project(":core-camera"))
    implementation(libs.androidx.lifecycle.runtime.compose)
}
