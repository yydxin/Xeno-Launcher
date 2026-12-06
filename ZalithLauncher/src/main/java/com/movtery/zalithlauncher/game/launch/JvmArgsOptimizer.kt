/*
 * XenoLauncher - unofficial community fork of ZalithLauncher2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.game.launch

import android.content.Context
import com.movtery.zalithlauncher.setting.enums.JvmGcProfile
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.device.Architecture
import com.movtery.zalithlauncher.utils.platform.bytesToMB
import com.movtery.zalithlauncher.utils.platform.getMaxMemoryForSettings
import com.movtery.zalithlauncher.utils.platform.getTotalMemory
import kotlin.math.min

private const val TAG = "JvmArgsOptimizer"

/**
 * 游戏 JVM 启动参数生成器（1.0.4 新增）。
 *
 * 背景：此前用户不手填 JVM 参数时，游戏只带 -Xms/-Xmx 启动，GC 完全走 JRE
 *  ergonomics 默认；性能预设写入的 Aikar flags 又是从桌面/服务端场景搬来的，
 * 含对 Android 反效果的参数。本类把参数生成收敛为「档位」：
 *
 * - 用户手填参数（版本级 > 全局）永远优先，本类只在两者皆空时被调用；
 * - G1 均衡档 = Aikar flags 的 Android 裁剪版：去掉 AlwaysPreTouch
 *   （移动端预触摸整堆会拖慢冷启动并抬高被 LMK 杀掉的概率）与
 *   PerfDisableSharedMem（桌面容器监控取向，Android 上无收益且影响诊断attach）；
 * - 分代 ZGC 仅 Java 21+：21–23 需要 -XX:+ZGenerational，24+ 该选项已被移除
 *   （分代成为默认模式），传了会让 JVM 直接拒绝启动，因此按版本分支拼装；
 * - 省内存档用 Serial GC，适合总内存 < 3GB 或分配堆 ≤ 1GB 的设备。
 *
 * 关于 CDS：内置 JRE（8/17/21/25）镜像经实测均未携带 classes.jsa 基础共享
 * 归档，且其二进制为 Android bionic 链接（解释器 /system/bin/linker64）；
 * 启动器又是进程内 JNI 拉起 JVM，AppCDS 归档与运行时构建/类路径强绑定，
 * 模组加载器每次都会改变类路径，归档会频繁失效。故 1.0.4 不启用 CDS，
 * 改以本档位参数 + -Xms=-Xmx 固定堆（Launcher 已有逻辑）做等效冷启动优化。
 */
object JvmArgsOptimizer {

    /** 解析 AUTO 档位在当前设备/运行时下的实际档位 */
    fun resolveProfile(
        profile: JvmGcProfile,
        javaVersion: Int,
        totalMemoryMb: Int,
        ramAllocationMb: Int
    ): JvmGcProfile {
        return when (profile) {
            JvmGcProfile.AUTO -> when {
                totalMemoryMb < 3072 || ramAllocationMb <= 1024 -> JvmGcProfile.LOW_MEMORY
                else -> JvmGcProfile.G1_BALANCED
            }
            JvmGcProfile.ZGC_GENERATIONAL ->
                if (javaVersion >= 21) JvmGcProfile.ZGC_GENERATIONAL else JvmGcProfile.G1_BALANCED
            else -> profile
        }
    }

    /**
     * 按档位生成 JVM 参数字符串（不含 -Xms/-Xmx，堆大小由 Launcher 统一注入）。
     */
    fun buildArgs(
        profile: JvmGcProfile,
        javaVersion: Int,
        totalMemoryMb: Int,
        ramAllocationMb: Int
    ): String {
        val resolved = resolveProfile(profile, javaVersion, totalMemoryMb, ramAllocationMb)
        if (resolved != profile) {
            Logger.info(TAG, "JVM GC profile $profile resolved to $resolved (java=$javaVersion, total=${totalMemoryMb}MB, heap=${ramAllocationMb}MB)")
        }
        return when (resolved) {
            JvmGcProfile.G1_BALANCED -> g1Args(ramAllocationMb)
            JvmGcProfile.ZGC_GENERATIONAL -> zgcArgs(javaVersion)
            JvmGcProfile.LOW_MEMORY -> LOW_MEMORY_ARGS
            JvmGcProfile.AUTO -> g1Args(ramAllocationMb) // resolveProfile 已处理，不会走到
        }
    }

    /** 供启动流程调用：读取设备总内存后生成参数 */
    fun buildArgsForLaunch(
        context: Context,
        profile: JvmGcProfile,
        javaVersion: Int,
        ramAllocationMb: Int
    ): String {
        val totalMb = runCatching { getTotalMemory(context).bytesToMB().toInt() }
            .getOrDefault(4096)
        return buildArgs(profile, javaVersion, totalMb, ramAllocationMb)
    }

    /**
     * G1 均衡档参数。
     * 堆 ≥ 4GB 时显式给 8M 区域大小；小堆交给 ergonomics，避免区域数过少。
     */
    fun g1Args(ramAllocationMb: Int): String {
        val regionSize = if (ramAllocationMb >= 4096) " -XX:G1HeapRegionSize=8M" else ""
        return "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 " +
            "-XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC " +
            "-XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40$regionSize " +
            "-XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 " +
            "-XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 " +
            "-XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 " +
            "-XX:+UseStringDeduplication -XX:MaxTenuringThreshold=1"
    }

    /** 分代 ZGC 参数：24+ 已移除 -XX:+ZGenerational（分代为唯一模式），不能传 */
    fun zgcArgs(javaVersion: Int): String {
        return if (javaVersion >= 24) {
            "-XX:+UseZGC -XX:+DisableExplicitGC -XX:+UnlockExperimentalVMOptions"
        } else {
            "-XX:+UseZGC -XX:+ZGenerational -XX:+DisableExplicitGC -XX:+UnlockExperimentalVMOptions"
        }
    }

    const val LOW_MEMORY_ARGS =
        "-XX:+UseSerialGC -XX:+DisableExplicitGC -XX:MaxMetaspaceSize=256m"

    /**
     * 按设备总内存动态推荐的默认最大内存（MB）。
     *
     * 替代旧的 Pojav 时期分档（6GB+ 设备一律 2048MB，对现代中高端机明显偏小）：
     * 大致按总内存的 35%~45% 给，并受 [getMaxMemoryForSettings] 的系统预留上限约束。
     * 只在设置项未保存（用户从未手改）时被用作默认值，用户手改的值永不被覆盖。
     */
    fun recommendedRamMb(context: Context): Int {
        if (Architecture.is32BitsDevice) return 696
        val deviceRamMb = getTotalMemory(context).bytesToMB()
        val recommended = when {
            deviceRamMb < 1536 -> 512
            deviceRamMb < 2048 -> 768
            deviceRamMb < 3072 -> 1024
            deviceRamMb < 4096 -> 1536
            deviceRamMb < 6144 -> 2048
            deviceRamMb < 8192 -> 3072
            deviceRamMb < 12288 -> 4096
            else -> 6144
        }
        return min(recommended, getMaxMemoryForSettings(context)).coerceAtLeast(256)
    }
}
