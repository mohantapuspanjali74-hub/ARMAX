plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":core-common"))
    api(project(":core-game"))
    api(libs.zxing.core)
    testImplementation(libs.junit)
}
