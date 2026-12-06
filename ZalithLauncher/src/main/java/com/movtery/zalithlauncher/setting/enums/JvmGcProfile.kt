/*
 * XenoLauncher - unofficial community fork of ZalithLauncher2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.setting.enums

/**
 * 游戏 JVM 垃圾回收档位。
 *
 * 档位只在用户没有填写任何自定义 JVM 参数（版本级与全局均为空）时生效：
 * 启动器按档位 + 运行时 Java 版本 + 设备内存自动生成参数，
 * 用户手填的参数永远优先，档位不会覆盖它。
 */
enum class JvmGcProfile {
    /** 自动：按设备内存与 Java 版本在 G1 均衡档与省内存档之间选择 */
    AUTO,

    /** G1GC 均衡档：针对 Android 环境调优的 G1 参数（Aikar flags 的移动端裁剪版） */
    G1_BALANCED,

    /** 分代 ZGC 档：仅 Java 21+ 运行时可用，低停顿；低版本运行时自动回退 G1 */
    ZGC_GENERATIONAL,

    /** 省内存档：Serial GC，堆外开销最小，适合低内存设备 */
    LOW_MEMORY
}
