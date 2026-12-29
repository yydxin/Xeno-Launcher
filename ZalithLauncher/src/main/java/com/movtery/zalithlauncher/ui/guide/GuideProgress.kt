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

package com.movtery.zalithlauncher.ui.guide

import com.movtery.zalithlauncher.setting.catalog.RuntimeStateSettingSpecs
import com.movtery.zalithlauncher.setting.catalog.SettingsCatalog

/**
 * 引导进度存储。
 *
 * 键名、默认值与所属页面统一登记在 [RuntimeStateSettingSpecs]；
 * 存储仍为独立 MMKV `${BuildKeys.LAUNCHER_IDENTIFIER}_guide`（多进程模式）。
 */
object GuideProgress {
    private fun versionSpecOf(group: GuideKeys.Keys) = when (group) {
        GuideKeys.Main -> RuntimeStateSettingSpecs.guideVersionMain
        GuideKeys.Editor -> RuntimeStateSettingSpecs.guideVersionEditor
        GuideKeys.JoystickEvents -> RuntimeStateSettingSpecs.guideVersionJoystickEvents
    }

    private fun legacySpecOf(group: GuideKeys.Keys) = when (group) {
        GuideKeys.Main -> RuntimeStateSettingSpecs.guideStartedMainLegacy
        GuideKeys.Editor -> RuntimeStateSettingSpecs.guideStartedEditorLegacy
        else -> null
    }

    /**
     * @return 该组引导已播放版本的持久化键
     */
    fun keyOf(group: GuideKeys.Keys): String {
        val spec = versionSpecOf(group)
        SettingsCatalog.require(spec.storage, spec.key)
        return spec.key
    }

    /**
     * @return 该组引导已播放的版本，0 表示从未播放
     */
    fun playedVersion(group: GuideKeys.Keys): Int {
        val version = versionSpecOf(group).read()
        if (version != 0) return version

        // 兼容旧版布尔存储
        val legacy = legacySpecOf(group) ?: return 0
        return if (legacy.read()) 1 else 0
    }

    /**
     * @return 该组引导是否已播放过当前版本
     */
    fun isPlayed(group: GuideKeys.Keys): Boolean {
        return playedVersion(group) >= group.version
    }

    /**
     * 标记该组引导已经播放到指定版本
     */
    fun markPlayed(group: GuideKeys.Keys, version: Int) {
        versionSpecOf(group).write(version)
    }
}
