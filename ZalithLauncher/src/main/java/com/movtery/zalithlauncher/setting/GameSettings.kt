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

import com.movtery.zalithlauncher.setting.catalog.GameSettingSpecs

/**
 * GameSettings 的对外引用入口。
 *
 * 所有 key、默认值、类型、取值范围与所属页面统一定义在
 * [com.movtery.zalithlauncher.setting.catalog.GameSettingSpecs]，本对象只负责绑定与暴露，
 * 保持原有属性名和单元类型不变，调用方无需改动。
 */
object GameSettings : SettingsRegistry() {
    val versionIsolation = register(GameSettingSpecs.versionIsolation)
    val skipGameIntegrityCheck = register(GameSettingSpecs.skipGameIntegrityCheck)
    val versionCustomInfo = register(GameSettingSpecs.versionCustomInfo)
    val javaRuntime = register(GameSettingSpecs.javaRuntime)
    val autoPickJavaRuntime = register(GameSettingSpecs.autoPickJavaRuntime)
    val ramAllocation = register(GameSettingSpecs.ramAllocation)
    val jvmArgs = register(GameSettingSpecs.jvmArgs)
    val jvmGcProfile = register(GameSettingSpecs.jvmGcProfile)
    val disableNativeLibPlugins = register(GameSettingSpecs.disableNativeLibPlugins)
    val showLogAutomatic = register(GameSettingSpecs.showLogAutomatic)
    val logTextSize = register(GameSettingSpecs.logTextSize)
    val logBufferFlushInterval = register(GameSettingSpecs.logBufferFlushInterval)
}
