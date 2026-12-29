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

package com.movtery.zalithlauncher.setting.catalog

import com.movtery.zalithlauncher.setting.enums.GamepadInputMode
import com.movtery.zalithlauncher.setting.enums.GestureActionType
import com.movtery.zalithlauncher.setting.enums.MouseControlMode
import com.movtery.zalithlauncher.setting.enums.MouseTouchBlockMode
import com.movtery.zalithlauncher.ui.control.gamepad.JoystickMode
import com.movtery.zalithlauncher.ui.control.mouse.CENTER_HOTSPOT
import com.movtery.zalithlauncher.ui.control.mouse.CursorHotspot
import com.movtery.zalithlauncher.ui.control.mouse.LEFT_TOP_HOTSPOT

object ControlSettingSpecs {
    /** 实体鼠标控制 */
    val physicalMouseMode = booleanSpec(
        owner = "ControlSettings.physicalMouseMode",
        key = "physicalMouseMode",
        defaultValue = true,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "实体鼠标控制"
    )
    /** 按键键值，按下按键呼出输入法 */
    val physicalKeyImeCode = nullableIntSpec(
        owner = "ControlSettings.physicalKeyImeCode",
        key = "physicalKeyImeCode",
        defaultValue = null,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "按键键值，按下按键呼出输入法"
    )
    /** 隐藏虚拟鼠标 */
    val hideMouse = booleanSpec(
        owner = "ControlSettings.hideMouse",
        key = "hideMouse",
        defaultValue = false,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "隐藏虚拟鼠标"
    )
    /** 虚拟鼠标大小（Dp） */
    val mouseSize = intSpec(
        owner = "ControlSettings.mouseSize",
        key = "mouseSize",
        defaultValue = 24,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标大小（Dp）",
        valueRange = 5..50
    )
    /** 虚拟鼠标箭头热点坐标 */
    val arrowMouseHotspot = parcelableSpec(
        owner = "ControlSettings.arrowMouseHotspot",
        key = "arrowMouseHotspot",
        defaultValue = LEFT_TOP_HOTSPOT,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标箭头热点坐标"
    )
    /** 虚拟鼠标链接选择热点坐标 */
    val linkMouseHotspot = parcelableSpec(
        owner = "ControlSettings.linkMouseHotspot",
        key = "linkMouseHotspot",
        defaultValue = CursorHotspot(xPercent = 23, yPercent = 0),
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标链接选择热点坐标"
    )
    /** 虚拟鼠标输入选择热点坐标 */
    val iBeamMouseHotspot = parcelableSpec(
        owner = "ControlSettings.iBeamMouseHotspot",
        key = "iBeamMouseHotspot",
        defaultValue = CENTER_HOTSPOT,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标输入选择热点坐标"
    )
    /** 虚拟鼠标十字热点坐标 */
    val crossHairMouseHotspot = parcelableSpec(
        owner = "ControlSettings.crossHairMouseHotspot",
        key = "crossHairMouseHotspot",
        defaultValue = CENTER_HOTSPOT,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标十字热点坐标"
    )
    /** 虚拟鼠标调整大小（上下）热点坐标 */
    val resizeNSMouseHotspot = parcelableSpec(
        owner = "ControlSettings.resizeNSMouseHotspot",
        key = "resizeNSMouseHotspot",
        defaultValue = CENTER_HOTSPOT,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标调整大小（上下）热点坐标"
    )
    /** 虚拟鼠标调整大小（左右）热点坐标 */
    val resizeEWMouseHotspot = parcelableSpec(
        owner = "ControlSettings.resizeEWMouseHotspot",
        key = "resizeEWMouseHotspot",
        defaultValue = CENTER_HOTSPOT,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标调整大小（左右）热点坐标"
    )
    /** 虚拟鼠标调整大小（全部方向）热点坐标 */
    val resizeAllMouseHotspot = parcelableSpec(
        owner = "ControlSettings.resizeAllMouseHotspot",
        key = "resizeAllMouseHotspot",
        defaultValue = CENTER_HOTSPOT,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标调整大小（全部方向）热点坐标"
    )
    /** 虚拟鼠标禁止/无效操作热点坐标 */
    val notAllowedMouseHotspot = parcelableSpec(
        owner = "ControlSettings.notAllowedMouseHotspot",
        key = "notAllowedMouseHotspot",
        defaultValue = CENTER_HOTSPOT,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标禁止/无效操作热点坐标"
    )
    /** 虚拟鼠标灵敏度 */
    val cursorSensitivity = intSpec(
        owner = "ControlSettings.cursorSensitivity",
        key = "cursorSensitivity",
        defaultValue = 100,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标灵敏度",
        valueRange = 25..300
    )
    /** 被抓获指针移动灵敏度 */
    val mouseCaptureSensitivity = intSpec(
        owner = "ControlSettings.mouseCaptureSensitivity",
        key = "mouseCaptureSensitivity",
        defaultValue = 100,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "被抓获指针移动灵敏度",
        valueRange = 25..300
    )
    /** 虚拟鼠标控制模式 */
    val mouseControlMode = enumSpec(
        owner = "ControlSettings.mouseControlMode",
        key = "mouseControlMode",
        defaultValue = MouseControlMode.SLIDE,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "虚拟鼠标控制模式"
    )
    /** 阻止半屏触摸虚拟鼠标 */
    val mouseTouchBlockMode = enumSpec(
        owner = "ControlSettings.mouseTouchBlockMode",
        key = "mouseTouchBlockMode",
        defaultValue = MouseTouchBlockMode.NONE,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "阻止半屏触摸虚拟鼠标"
    )
    /** 鼠标控制长按延迟 */
    val mouseLongPressDelay = intSpec(
        owner = "ControlSettings.mouseLongPressDelay",
        key = "mouseLongPressDelay",
        defaultValue = 300,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "鼠标控制长按延迟",
        valueRange = 100..1000
    )
    /** 是否开启虚拟鼠标点击操作 */
    val enableMouseClick = booleanSpec(
        owner = "ControlSettings.enableMouseClick",
        key = "enableMouseClick",
        defaultValue = true,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "是否开启虚拟鼠标点击操作"
    )
    /** 是否启用手柄控制 */
    val gamepadControl = booleanSpec(
        owner = "ControlSettings.gamepadControl",
        key = "gamepadControl",
        defaultValue = true,
        page = SettingsPage.GAMEPAD_SETTINGS,
        description = "是否启用手柄控制"
    )
    /** SDL 下是否允许自动唤起输入法 */
    val sdlAutoShowIme = booleanSpec(
        owner = "ControlSettings.sdlAutoShowIme",
        key = "sdlAutoShowIme",
        defaultValue = true,
        page = SettingsPage.GAME_MENU,
        description = "SDL 下是否允许自动唤起输入法"
    )
    /** 输入时是否默认弹出游戏画面放大镜 */
    val imeMagnifierAutoShow = booleanSpec(
        owner = "ControlSettings.imeMagnifierAutoShow",
        key = "imeMagnifierAutoShow",
        defaultValue = true,
        page = SettingsPage.GAME_MENU,
        description = "输入时是否默认弹出游戏画面放大镜"
    )
    /** 手柄输入模式（映射虚拟按键 / SDL 直通） */
    val gamepadInputMode = enumSpec(
        owner = "ControlSettings.gamepadInputMode",
        key = "gamepadInputMode",
        defaultValue = GamepadInputMode.Mapped,
        page = SettingsPage.GAMEPAD_SETTINGS,
        description = "手柄输入模式（映射虚拟按键 / SDL 直通）"
    )
    /** 摇杆死区缩放 */
    val gamepadDeadZoneScale = intSpec(
        owner = "ControlSettings.gamepadDeadZoneScale",
        key = "gamepadDeadZoneScale",
        defaultValue = 100,
        page = SettingsPage.GAMEPAD_SETTINGS,
        description = "摇杆死区缩放",
        valueRange = 50..200
    )
    /** 手柄映射配置 */
    val gamepadMappingConfig = stringSpec(
        owner = "ControlSettings.gamepadMappingConfig",
        key = "gamepadMappingConfig",
        defaultValue = "default",
        page = SettingsPage.GAMEPAD_SETTINGS,
        description = "手柄映射配置"
    )
    /** 摇杆控制模式 */
    val joystickControlMode = enumSpec(
        owner = "ControlSettings.joystickControlMode",
        key = "joystickControlMode",
        defaultValue = JoystickMode.LeftMovement,
        page = SettingsPage.GAMEPAD_SETTINGS,
        description = "摇杆控制模式"
    )
    /** 手柄摇杆控制鼠标指针时的灵敏度 */
    val gamepadCursorSensitivity = intSpec(
        owner = "ControlSettings.gamepadCursorSensitivity",
        key = "gamepadCursorSensitivity",
        defaultValue = 100,
        page = SettingsPage.GAMEPAD_SETTINGS,
        description = "手柄摇杆控制鼠标指针时的灵敏度",
        valueRange = 25..300
    )
    /** 手柄摇杆控制游戏视角时的灵敏度 */
    val gamepadCameraSensitivity = intSpec(
        owner = "ControlSettings.gamepadCameraSensitivity",
        key = "gamepadCameraSensitivity",
        defaultValue = 100,
        page = SettingsPage.GAMEPAD_SETTINGS,
        description = "手柄摇杆控制游戏视角时的灵敏度",
        valueRange = 25..300
    )
    /** 手势控制 */
    val gestureControl = booleanSpec(
        owner = "ControlSettings.gestureControl",
        key = "gestureControl",
        defaultValue = false,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "手势控制"
    )
    /** 手势控制点击时触发的鼠标按钮 */
    val gestureTapMouseAction = enumSpec(
        owner = "ControlSettings.gestureTapMouseAction",
        key = "gestureTapMouseAction",
        defaultValue = GestureActionType.MOUSE_RIGHT,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "手势控制点击时触发的鼠标按钮"
    )
    /** 手势控制长按时触发的鼠标按钮 */
    val gestureLongPressMouseAction = enumSpec(
        owner = "ControlSettings.gestureLongPressMouseAction",
        key = "gestureLongPressMouseAction",
        defaultValue = GestureActionType.MOUSE_LEFT,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "手势控制长按时触发的鼠标按钮"
    )
    /** 手势控制长按延迟 */
    val gestureLongPressDelay = intSpec(
        owner = "ControlSettings.gestureLongPressDelay",
        key = "gestureLongPressDelay",
        defaultValue = 300,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "手势控制长按延迟",
        valueRange = 100..1000
    )
    /** 陀螺仪控制 */
    val gyroscopeControl = booleanSpec(
        owner = "ControlSettings.gyroscopeControl",
        key = "gyroscopeControl",
        defaultValue = false,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "陀螺仪控制"
    )
    /** 陀螺仪控制灵敏度 */
    val gyroscopeSensitivity = intSpec(
        owner = "ControlSettings.gyroscopeSensitivity",
        key = "gyroscopeSensitivity",
        defaultValue = 100,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "陀螺仪控制灵敏度",
        valueRange = 25..300
    )
    /** 陀螺仪采样率 */
    val gyroscopeSampleRate = intSpec(
        owner = "ControlSettings.gyroscopeSampleRate",
        key = "gyroscopeSampleRate",
        defaultValue = 16,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "陀螺仪采样率",
        valueRange = 5..50
    )
    /** 陀螺仪数值平滑 */
    val gyroscopeSmoothing = booleanSpec(
        owner = "ControlSettings.gyroscopeSmoothing",
        key = "gyroscopeSmoothing",
        defaultValue = true,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "陀螺仪数值平滑"
    )
    /** 陀螺仪平滑处理的窗口大小 */
    val gyroscopeSmoothingWindow = intSpec(
        owner = "ControlSettings.gyroscopeSmoothingWindow",
        key = "gyroscopeSmoothingWindow",
        defaultValue = 4,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "陀螺仪平滑处理的窗口大小",
        valueRange = 2..10
    )
    /** 反转 X 轴 */
    val gyroscopeInvertX = booleanSpec(
        owner = "ControlSettings.gyroscopeInvertX",
        key = "gyroscopeInvertX",
        defaultValue = false,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "反转 X 轴"
    )
    /** 反转 Y 轴 */
    val gyroscopeInvertY = booleanSpec(
        owner = "ControlSettings.gyroscopeInvertY",
        key = "gyroscopeInvertY",
        defaultValue = false,
        page = SettingsPage.CONTROL_SETTINGS,
        description = "反转 Y 轴"
    )
    /** 全局默认控制布局文件名 */
    val controlLayout = stringSpec(
        owner = "ControlSettings.controlLayout",
        key = "controlLayout",
        defaultValue = "",
        page = SettingsPage.CONTROL_MANAGER,
        description = "全局默认控制布局文件名"
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<LauncherSettingSpec<*, *>> = listOf(physicalMouseMode, physicalKeyImeCode, hideMouse, mouseSize, arrowMouseHotspot, linkMouseHotspot, iBeamMouseHotspot, crossHairMouseHotspot, resizeNSMouseHotspot, resizeEWMouseHotspot, resizeAllMouseHotspot, notAllowedMouseHotspot, cursorSensitivity, mouseCaptureSensitivity, mouseControlMode, mouseTouchBlockMode, mouseLongPressDelay, enableMouseClick, gamepadControl, sdlAutoShowIme, imeMagnifierAutoShow, gamepadInputMode, gamepadDeadZoneScale, gamepadMappingConfig, joystickControlMode, gamepadCursorSensitivity, gamepadCameraSensitivity, gestureControl, gestureTapMouseAction, gestureLongPressMouseAction, gestureLongPressDelay, gyroscopeControl, gyroscopeSensitivity, gyroscopeSampleRate, gyroscopeSmoothing, gyroscopeSmoothingWindow, gyroscopeInvertX, gyroscopeInvertY, controlLayout)
}
