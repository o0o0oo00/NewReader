import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// 书源模块依赖独立声明（与 reader/ 一致，便于作为源码模块引入宿主工程）。
val ksoupVersion = "0.2.6"
val coroutinesVersion = "1.11.0"
val serializationVersion = "1.10.0"

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    android {
        namespace = "com.zcy.reader.source"
        compileSdk = 36
        minSdk = 29

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
    }

    jvm()

    sourceSets {
        val commonMain by getting
        val jvmCommonMain by creating { dependsOn(commonMain) }
        val androidMain by getting { dependsOn(jvmCommonMain) }
        val jvmMain by getting { dependsOn(jvmCommonMain) }

        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutinesVersion")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$serializationVersion")
            api("com.fleeksoft.ksoup:ksoup:$ksoupVersion")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
