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

import com.movtery.zalithlauncher.setting.catalog.GameUiSettingSpecs

/**
 * GameUiSettings 的对外引用入口。
 *
 * 所有 key、默认值、类型、取值范围与所属页面统一定义在
 * [com.movtery.zalithlauncher.setting.catalog.GameUiSettingSpecs]，本对象只负责绑定与暴露，
 * 保持原有属性名和单元类型不变，调用方无需改动。
 */
object GameUiSettings : SettingsRegistry() {
    val showFPS = register(GameUiSettingSpecs.showFPS)
    val fpsDisplayMode = register(GameUiSettingSpecs.fpsDisplayMode)
    val showMemory = register(GameUiSettingSpecs.showMemory)
    val showMenuBall = register(GameUiSettingSpecs.showMenuBall)
    val menuBallPos = register(GameUiSettingSpecs.menuBallPos)
    val menuBallOpacity = register(GameUiSettingSpecs.menuBallOpacity)
    val hotbarRule = register(GameUiSettingSpecs.hotbarRule)
    val hotbarWidth = register(GameUiSettingSpecs.hotbarWidth)
    val hotbarHeight = register(GameUiSettingSpecs.hotbarHeight)
    val hotbarDoubleClick = register(GameUiSettingSpecs.hotbarDoubleClick)
    val hotbarLongClick = register(GameUiSettingSpecs.hotbarLongClick)
    val hotbarLongClickDelay = register(GameUiSettingSpecs.hotbarLongClickDelay)
    val controlsOpacity = register(GameUiSettingSpecs.controlsOpacity)
    val editorEnableWidgetSnap = register(GameUiSettingSpecs.editorEnableWidgetSnap)
    val editorSnapInAllLayers = register(GameUiSettingSpecs.editorSnapInAllLayers)
    val editorWidgetSnapMode = register(GameUiSettingSpecs.editorWidgetSnapMode)
}
