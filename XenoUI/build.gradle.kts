import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/**
 * XenoUI —— Xeno-Launcher 的 Compose Multiplatform 共享 UI 模块（1.0.4 迁入）。
 *
 * 结构约定：
 * - commonMain 只放平台无关的 Compose UI 与纯 Kotlin 逻辑（禁止 android.* / java.* 引用，
 *   禁止引用主模块 :ZalithLauncher 的类），保证同一份代码可编译到 Android 与桌面 JVM；
 * - androidMain / desktopMain 只放各平台的 actual 与入口适配；
 * - 将来新增 Windows desktop 应用模块时，直接依赖本模块即可复用 commonMain 的 UI。
 *
 * 版本选择：Compose Multiplatform 1.13.0（2026-12-01 稳定版，Kotlin 基线 2.4.20，
 * 与本工程 Kotlin 2.4.21 同线；要求 compileSdk 37.1+、minSdk 24+，本工程为 37.2 / 26，满足）。
 */
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    android {
        namespace = "com.movtery.xenoui"
        compileSdk {
            version = release(37) {
                minorApiLevel = 2
            }
        }
        minSdk = 26
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    // 桌面 JVM 目标：本期只要求 commonMain 能为桌面编译通过，
    // 为将来 Windows desktop 应用模块留好位置；桌面入口不在本模块内。
    jvm("desktop")

    jvmToolchain(17)

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.ui)
            implementation(compose.material3)
        }
    }
}
