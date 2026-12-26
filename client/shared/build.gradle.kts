import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
}

kotlin {
    jvmToolchain(17)
    android {
        namespace = "ru.otklik.client.shared"
        compileSdk { version = release(37) { minorApiLevel = 1 } }
        minSdk = 26
        androidResources.enable = true
        withHostTest {}
        compilerOptions { jvmTarget = JvmTarget.JVM_17 }
    }
    jvm("desktop")

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.ui)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.icons)
            implementation(libs.compose.resources)
            implementation(libs.coroutines.core)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.serialization.json)
        }
        getByName("desktopMain") {
            dependencies {
                implementation(libs.coroutines.swing)
            }
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

compose.desktop {
    application { mainClass = "ru.otklik.client.MainKt" }
}

compose.resources {
    packageOfResClass = "ru.otklik.client.resources"
}
