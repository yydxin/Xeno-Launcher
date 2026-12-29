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

import com.movtery.zalithlauncher.setting.catalog.RendererSettingSpecs

/**
 * RendererSettings 的对外引用入口。
 *
 * 所有 key、默认值、类型、取值范围与所属页面统一定义在
 * [com.movtery.zalithlauncher.setting.catalog.RendererSettingSpecs]，本对象只负责绑定与暴露，
 * 保持原有属性名和单元类型不变，调用方无需改动。
 */
object RendererSettings : SettingsRegistry() {
    val renderer = register(RendererSettingSpecs.renderer)
    val sfpewPluginLayer = register(RendererSettingSpecs.sfpewPluginLayer)
    val sfpewRelaxedContext = register(RendererSettingSpecs.sfpewRelaxedContext)
    val vulkanDriver = register(RendererSettingSpecs.vulkanDriver)
    val graphicsApi = register(RendererSettingSpecs.graphicsApi)
    val resolutionRatio = register(RendererSettingSpecs.resolutionRatio)
    val resolutionRule = register(RendererSettingSpecs.resolutionRule)
    val customResolutionWidth = register(RendererSettingSpecs.customResolutionWidth)
    val customResolutionHeight = register(RendererSettingSpecs.customResolutionHeight)
    val gameFullScreen = register(RendererSettingSpecs.gameFullScreen)
    val sustainedPerformance = register(RendererSettingSpecs.sustainedPerformance)
    val requestMaxRefreshRate = register(RendererSettingSpecs.requestMaxRefreshRate)
    val zinkPreferSystemDriver = register(RendererSettingSpecs.zinkPreferSystemDriver)
    val vsyncInZink = register(RendererSettingSpecs.vsyncInZink)
    val dumpShaders = register(RendererSettingSpecs.dumpShaders)
}
