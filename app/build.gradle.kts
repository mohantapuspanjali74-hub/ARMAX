plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.promyth74.armax"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.promyth74.armax"
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-foundation"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    androidResources {
        noCompress += "task"
    }
}

dependencies {
    implementation(project(":core-common"))
    implementation(project(":core-theme"))
    implementation(project(":core-game"))
    implementation(project(":core-data"))
    implementation(project(":core-camera"))
    implementation(project(":core-vision"))
    implementation(project(":core-tracking"))
    implementation(project(":core-render"))
    implementation(project(":core-audio"))
    implementation(project(":core-network"))
    implementation(project(":feature-lobby"))
    implementation(project(":feature-blaster"))
    implementation(project(":feature-hud"))
    implementation(project(":feature-settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
