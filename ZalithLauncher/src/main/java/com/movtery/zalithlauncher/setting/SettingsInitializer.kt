/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.setting

import android.content.Context
import com.movtery.zalithlauncher.game.launch.JvmArgsOptimizer
import com.movtery.zalithlauncher.utils.string.splitPreservingQuotes

private const val LWJGL_LIB_NAME_ARG = "-Dorg.lwjgl.opengl.libname="

/**
 * 初始化处理所有设置项
 * @param reloadAll 是否仅刷新已物化设置项，而不执行一次性初始化
 */
fun loadAllSettings(context: Context, reloadAll: Boolean = false) {
    if (reloadAll) {
        RendererSettings.reloadAll()
        GameSettings.reloadAll()
        ControlSettings.reloadAll()
        LauncherSettings.reloadAll()
        GameUiSettings.reloadAll()
        MiscSettings.reloadAll()
        AllSettings.reloadAll()
        return
    }

    if (GameSettings.ramAllocation.getValue() == null) {
        val ram = findBestRAMAllocation(context)
        GameSettings.ramAllocation.save(ram)
    }
    val jvmArgs = GameSettings.jvmArgs.getValue()
    jvmArgs.splitPreservingQuotes().find { it.startsWith(LWJGL_LIB_NAME_ARG) }?.let { arg ->
        GameSettings.jvmArgs.save(jvmArgs.replace(arg, ""))
    }
}

/**
 * This functions aims at finding the best default RAM amount,
 * according to the RAM amount of the physical device.
 * Put not enough RAM ? Minecraft will lag and crash.
 * Put too much RAM ?
 * The GC will lag, android won't be able to breathe properly.
 * [Modified from PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher/blob/5de6822/app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/prefs/LauncherPreferences.java#L142-L154)
 * @param context Context needed to get the total memory of the device.
 * @return The best default value found.
 */
fun findBestRAMAllocation(context: Context): Int {
    // 1.0.4 起分档收敛到 JvmArgsOptimizer（按总内存动态推荐，含系统预留上限约束）；
    // 本函数仍只在设置未保存（用户从未手改）时被调用，用户手改的值不会被覆盖。
    return JvmArgsOptimizer.recommendedRamMb(context)
}