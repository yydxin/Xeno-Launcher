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

import com.movtery.zalithlauncher.setting.catalog.AllSettingSpecs

/**
 * AllSettings 的对外引用入口。
 *
 * 所有 key、默认值、类型、取值范围与所属页面统一定义在
 * [com.movtery.zalithlauncher.setting.catalog.AllSettingSpecs]，本对象只负责绑定与暴露，
 * 保持原有属性名和单元类型不变，调用方无需改动。
 */
object AllSettings : SettingsRegistry() {
    val rayTracingEnabled = register(AllSettingSpecs.rayTracingEnabled)
    val rayTracingQuality = register(AllSettingSpecs.rayTracingQuality)
    val rtEffectShadows = register(AllSettingSpecs.rtEffectShadows)
    val rtEffectReflections = register(AllSettingSpecs.rtEffectReflections)
    val rtEffectAmbientOcclusion = register(AllSettingSpecs.rtEffectAmbientOcclusion)
    val glassTheme = register(AllSettingSpecs.glassTheme)
    val glassConfigJson = register(AllSettingSpecs.glassConfigJson)
    val glassLiquidComponents = register(AllSettingSpecs.glassLiquidComponents)
    val glassFloatingTopBar = register(AllSettingSpecs.glassFloatingTopBar)
    val glassStyle = register(AllSettingSpecs.glassStyle)
    val glassFloatingSideBar = register(AllSettingSpecs.glassFloatingSideBar)
    val glassNavStyleAlh = register(AllSettingSpecs.glassNavStyleAlh)
    val glassNavSmallCapsule = register(AllSettingSpecs.glassNavSmallCapsule)
    val glassScopeAbout = register(AllSettingSpecs.glassScopeAbout)
    val glassScopeLauncher = register(AllSettingSpecs.glassScopeLauncher)
    val glassScopeControl = register(AllSettingSpecs.glassScopeControl)
    val glassScopeLauncherSettings = register(AllSettingSpecs.glassScopeLauncherSettings)
    val glassNavLabelsOnPress = register(AllSettingSpecs.glassNavLabelsOnPress)
    val animationStyle = register(AllSettingSpecs.animationStyle)
    val glassScopeCards = register(AllSettingSpecs.glassScopeCards)
    val glassScopeButtons = register(AllSettingSpecs.glassScopeButtons)
    val glassScopeDialogs = register(AllSettingSpecs.glassScopeDialogs)
    val glassScopeTopBar = register(AllSettingSpecs.glassScopeTopBar)
    val glassScopeSideBar = register(AllSettingSpecs.glassScopeSideBar)
    val glassTierOverride = register(AllSettingSpecs.glassTierOverride)
    val glassAutoDowngrade = register(AllSettingSpecs.glassAutoDowngrade)
    val performancePreset = register(AllSettingSpecs.performancePreset)
    val performancePresetSelected = register(AllSettingSpecs.performancePresetSelected)
    val presetRenderDistance = register(AllSettingSpecs.presetRenderDistance)
    val presetMaxFps = register(AllSettingSpecs.presetMaxFps)
    val gamepadInputModePrompted = register(AllSettingSpecs.gamepadInputModePrompted)
    val launcherAnimateSpeed = register(AllSettingSpecs.launcherAnimateSpeed)
    val launcherAnimateExtent = register(AllSettingSpecs.launcherAnimateExtent)
    val launcherSwapAnimateType = register(AllSettingSpecs.launcherSwapAnimateType)
    val lastIgnoredVersion = register(AllSettingSpecs.lastIgnoredVersion)
    val terracottaNoticeVer = register(AllSettingSpecs.terracottaNoticeVer)
    val lastUpgradeCheck = register(AllSettingSpecs.lastUpgradeCheck)
    val xenoUpdateAutoCheck = register(AllSettingSpecs.xenoUpdateAutoCheck)
    val xenoUpdateIncludePrerelease = register(AllSettingSpecs.xenoUpdateIncludePrerelease)
    val xenoUpdateMirror = register(AllSettingSpecs.xenoUpdateMirror)
    val xenoUpdateIgnoredVersion = register(AllSettingSpecs.xenoUpdateIgnoredVersion)
    val xenoUpdateLastCheck = register(AllSettingSpecs.xenoUpdateLastCheck)
}
