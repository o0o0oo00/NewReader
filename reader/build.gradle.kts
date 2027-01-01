import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// 本模块的依赖版本独立于宿主版本目录声明，便于将 reader/ 目录直接作为源码模块引入。
// 升级时请与仓库根目录 gradle/libs.versions.toml 保持一致。
val composeVersion = "1.11.1"
val composeMaterial3Version = "1.11.0-alpha07"
val composeMaterialIconsVersion = "1.7.3"
val coroutinesVersion = "1.11.0"
val serializationVersion = "1.10.0"

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    android {
        namespace = "com.zcy.reader"
        compileSdk = 36
        minSdk = 29

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
    }

    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.runtime:runtime:$composeVersion")
            implementation("org.jetbrains.compose.foundation:foundation:$composeVersion")
            implementation("org.jetbrains.compose.ui:ui:$composeVersion")
            implementation("org.jetbrains.compose.ui:ui-backhandler:$composeVersion")
            implementation("org.jetbrains.compose.material3:material3:$composeMaterial3Version")
            implementation("org.jetbrains.compose.material:material-icons-core:$composeMaterialIconsVersion")
            implementation("org.jetbrains.compose.material:material-icons-extended:$composeMaterialIconsVersion")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutinesVersion")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$serializationVersion")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
