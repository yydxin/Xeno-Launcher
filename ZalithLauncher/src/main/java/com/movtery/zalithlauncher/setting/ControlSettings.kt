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

import com.movtery.zalithlauncher.setting.catalog.ControlSettingSpecs

/**
 * ControlSettings 的对外引用入口。
 *
 * 所有 key、默认值、类型、取值范围与所属页面统一定义在
 * [com.movtery.zalithlauncher.setting.catalog.ControlSettingSpecs]，本对象只负责绑定与暴露，
 * 保持原有属性名和单元类型不变，调用方无需改动。
 */
object ControlSettings : SettingsRegistry() {
    val physicalMouseMode = register(ControlSettingSpecs.physicalMouseMode)
    val physicalKeyImeCode = register(ControlSettingSpecs.physicalKeyImeCode)
    val hideMouse = register(ControlSettingSpecs.hideMouse)
    val mouseSize = register(ControlSettingSpecs.mouseSize)
    val arrowMouseHotspot = register(ControlSettingSpecs.arrowMouseHotspot)
    val linkMouseHotspot = register(ControlSettingSpecs.linkMouseHotspot)
    val iBeamMouseHotspot = register(ControlSettingSpecs.iBeamMouseHotspot)
    val crossHairMouseHotspot = register(ControlSettingSpecs.crossHairMouseHotspot)
    val resizeNSMouseHotspot = register(ControlSettingSpecs.resizeNSMouseHotspot)
    val resizeEWMouseHotspot = register(ControlSettingSpecs.resizeEWMouseHotspot)
    val resizeAllMouseHotspot = register(ControlSettingSpecs.resizeAllMouseHotspot)
    val notAllowedMouseHotspot = register(ControlSettingSpecs.notAllowedMouseHotspot)
    val cursorSensitivity = register(ControlSettingSpecs.cursorSensitivity)
    val mouseCaptureSensitivity = register(ControlSettingSpecs.mouseCaptureSensitivity)
    val mouseControlMode = register(ControlSettingSpecs.mouseControlMode)
    val mouseTouchBlockMode = register(ControlSettingSpecs.mouseTouchBlockMode)
    val mouseLongPressDelay = register(ControlSettingSpecs.mouseLongPressDelay)
    val enableMouseClick = register(ControlSettingSpecs.enableMouseClick)
    val gamepadControl = register(ControlSettingSpecs.gamepadControl)
    val sdlAutoShowIme = register(ControlSettingSpecs.sdlAutoShowIme)
    val imeMagnifierAutoShow = register(ControlSettingSpecs.imeMagnifierAutoShow)
    val gamepadInputMode = register(ControlSettingSpecs.gamepadInputMode)
    val gamepadDeadZoneScale = register(ControlSettingSpecs.gamepadDeadZoneScale)
    val gamepadMappingConfig = register(ControlSettingSpecs.gamepadMappingConfig)
    val joystickControlMode = register(ControlSettingSpecs.joystickControlMode)
    val gamepadCursorSensitivity = register(ControlSettingSpecs.gamepadCursorSensitivity)
    val gamepadCameraSensitivity = register(ControlSettingSpecs.gamepadCameraSensitivity)
    val gestureControl = register(ControlSettingSpecs.gestureControl)
    val gestureTapMouseAction = register(ControlSettingSpecs.gestureTapMouseAction)
    val gestureLongPressMouseAction = register(ControlSettingSpecs.gestureLongPressMouseAction)
    val gestureLongPressDelay = register(ControlSettingSpecs.gestureLongPressDelay)
    val gyroscopeControl = register(ControlSettingSpecs.gyroscopeControl)
    val gyroscopeSensitivity = register(ControlSettingSpecs.gyroscopeSensitivity)
    val gyroscopeSampleRate = register(ControlSettingSpecs.gyroscopeSampleRate)
    val gyroscopeSmoothing = register(ControlSettingSpecs.gyroscopeSmoothing)
    val gyroscopeSmoothingWindow = register(ControlSettingSpecs.gyroscopeSmoothingWindow)
    val gyroscopeInvertX = register(ControlSettingSpecs.gyroscopeInvertX)
    val gyroscopeInvertY = register(ControlSettingSpecs.gyroscopeInvertY)
    val controlLayout = register(ControlSettingSpecs.controlLayout)
}
