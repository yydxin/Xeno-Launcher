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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.PaletteStyle
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.setting.enums.ActionMenuSide
import com.movtery.zalithlauncher.setting.enums.AppLanguage
import com.movtery.zalithlauncher.setting.enums.BackgroundBlur
import com.movtery.zalithlauncher.setting.enums.DarkMode
import com.movtery.zalithlauncher.setting.enums.FpsDisplayMode
import com.movtery.zalithlauncher.setting.enums.AnimationStyle
import com.movtery.zalithlauncher.setting.enums.GlassTheme
import com.movtery.zalithlauncher.setting.enums.RayTracingQuality
import com.movtery.zalithlauncher.ui.glass.GlassTierOverride
import com.movtery.zalithlauncher.ui.theme.ColorThemeType
import com.movtery.zalithlauncher.utils.animation.TransitionAnimationType

object AllSettingSpecs {
    /** 光追总开关。 默认关闭；只有设备能力检测通过、且实例具备光追 Mod 与光影包时才会真正下发参数。 */
    val rayTracingEnabled = booleanSpec(
        owner = "AllSettings.rayTracingEnabled",
        key = "rayTracingEnabled",
        defaultValue = false,
        page = SettingsPage.RAY_TRACING_SETTINGS,
        description = "光追总开关。 默认关闭；只有设备能力检测通过、且实例具备光追 Mod 与光影包时才会真正下发参数。"
    )
    /** 光追质量预设（低/中/高） */
    val rayTracingQuality = enumSpec(
        owner = "AllSettings.rayTracingQuality",
        key = "rayTracingQuality",
        defaultValue = RayTracingQuality.MEDIUM,
        page = SettingsPage.RAY_TRACING_SETTINGS,
        description = "光追质量预设（低/中/高）"
    )
    /** 光追效果：光线追踪阴影 */
    val rtEffectShadows = booleanSpec(
        owner = "AllSettings.rtEffectShadows",
        key = "rtEffectShadows",
        defaultValue = true,
        page = SettingsPage.RAY_TRACING_SETTINGS,
        description = "光追效果：光线追踪阴影"
    )
    /** 光追效果：光线追踪反射 */
    val rtEffectReflections = booleanSpec(
        owner = "AllSettings.rtEffectReflections",
        key = "rtEffectReflections",
        defaultValue = true,
        page = SettingsPage.RAY_TRACING_SETTINGS,
        description = "光追效果：光线追踪反射"
    )
    /** 光追效果：光线追踪环境光遮蔽（RTAO） */
    val rtEffectAmbientOcclusion = booleanSpec(
        owner = "AllSettings.rtEffectAmbientOcclusion",
        key = "rtEffectAmbientOcclusion",
        defaultValue = true,
        page = SettingsPage.RAY_TRACING_SETTINGS,
        description = "光追效果：光线追踪环境光遮蔽（RTAO）"
    )
    /** 外观主题（默认 / 液态玻璃） */
    val glassTheme = enumSpec(
        owner = "AllSettings.glassTheme",
        key = "glassTheme",
        defaultValue = GlassTheme.DEFAULT,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "外观主题（默认 / 液态玻璃）"
    )
    /** 玻璃参数（JSON，逐字段解析，未知字段保留） */
    val glassConfigJson = stringSpec(
        owner = "AllSettings.glassConfigJson",
        key = "glassConfigJson",
        defaultValue = "",
        page = SettingsPage.GLASS_STUDIO,
        description = "玻璃参数（JSON，逐字段解析，未知字段保留）"
    )
    /** 液态玻璃组件：开启后按钮/开关/滑杆/复选/单选换成苹果风液态组件（颜色跟随颜色主题） */
    val glassLiquidComponents = booleanSpec(
        owner = "AllSettings.glassLiquidComponents",
        key = "glassLiquidComponents",
        defaultValue = false,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "液态玻璃组件：开启后按钮/开关/滑杆/复选/单选换成苹果风液态组件（颜色跟随颜色主题）"
    )
    /** 悬浮顶栏：液态玻璃模式下顶栏改悬浮式（左独立返回+标题，右五键滑动液态栏）；关掉变回原顶栏 */
    val glassFloatingTopBar = booleanSpec(
        owner = "AllSettings.glassFloatingTopBar",
        key = "glassFloatingTopBar",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "悬浮顶栏：液态玻璃模式下顶栏改悬浮式（左独立返回+标题，右五键滑动液态栏）；关掉变回原顶栏"
    )
    /** 玻璃样式：0=样式一苹果原味 1=样式二清透 2=样式三厚玻璃（按钮/拖动条/悬浮栏质感） */
    val glassStyle = intSpec(
        owner = "AllSettings.glassStyle",
        key = "glassStyle",
        defaultValue = 0,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "玻璃样式：0=样式一苹果原味 1=样式二清透 2=样式三厚玻璃（按钮/拖动条/悬浮栏质感）"
    )
    /** 悬浮侧栏：液态玻璃模式下设置/下载左侧竖栏移到顶栏下方横向悬浮栏；关掉变回左侧竖栏 */
    val glassFloatingSideBar = booleanSpec(
        owner = "AllSettings.glassFloatingSideBar",
        key = "glassFloatingSideBar",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "悬浮侧栏：液态玻璃模式下设置/下载左侧竖栏移到顶栏下方横向悬浮栏；关掉变回左侧竖栏"
    )
    /** 悬浮栏样式：开=ALH 式厚磨砂大胶囊（图标上字下），关=紧凑横排 */
    val glassNavStyleAlh = booleanSpec(
        owner = "AllSettings.glassNavStyleAlh",
        key = "glassNavStyleAlh",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "悬浮栏样式：开=ALH 式厚磨砂大胶囊（图标上字下），关=紧凑横排"
    )
    /** 悬浮栏小胶囊样式 */
    val glassNavSmallCapsule = booleanSpec(
        owner = "AllSettings.glassNavSmallCapsule",
        key = "glassNavSmallCapsule",
        defaultValue = false,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "悬浮栏小胶囊样式"
    )
    /** 关于界面液态玻璃独立开关 */
    val glassScopeAbout = booleanSpec(
        owner = "AllSettings.glassScopeAbout",
        key = "glassScopeAbout",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "关于界面液态玻璃独立开关"
    )
    /** 启动器界面（主页）液态玻璃独立开关 */
    val glassScopeLauncher = booleanSpec(
        owner = "AllSettings.glassScopeLauncher",
        key = "glassScopeLauncher",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "启动器界面（主页）液态玻璃独立开关"
    )
    /** 控制界面液态玻璃独立开关 */
    val glassScopeControl = booleanSpec(
        owner = "AllSettings.glassScopeControl",
        key = "glassScopeControl",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "控制界面液态玻璃独立开关"
    )
    /** 启动器设置界面液态玻璃独立开关 */
    val glassScopeLauncherSettings = booleanSpec(
        owner = "AllSettings.glassScopeLauncherSettings",
        key = "glassScopeLauncherSettings",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "启动器设置界面液态玻璃独立开关"
    )
    /** 悬浮导航栏平时无字、按住放大显示字 */
    val glassNavLabelsOnPress = booleanSpec(
        owner = "AllSettings.glassNavLabelsOnPress",
        key = "glassNavLabelsOnPress",
        defaultValue = false,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "悬浮导航栏平时无字、按住放大显示字"
    )
    /** 页面切换动画样式（默认/液态玻璃通用） */
    val animationStyle = enumSpec(
        owner = "AllSettings.animationStyle",
        key = "animationStyle",
        defaultValue = AnimationStyle.FADE,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "页面切换动画样式（默认/液态玻璃通用）"
    )
    /** 玻璃应用到卡片 */
    val glassScopeCards = booleanSpec(
        owner = "AllSettings.glassScopeCards",
        key = "glassScopeCards",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "玻璃应用到卡片"
    )
    /** 玻璃应用到按钮（包括启动按钮和图标按钮） */
    val glassScopeButtons = booleanSpec(
        owner = "AllSettings.glassScopeButtons",
        key = "glassScopeButtons",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "玻璃应用到按钮（包括启动按钮和图标按钮）"
    )
    /** 玻璃应用到对话框 */
    val glassScopeDialogs = booleanSpec(
        owner = "AllSettings.glassScopeDialogs",
        key = "glassScopeDialogs",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "玻璃应用到对话框"
    )
    /** 玻璃应用到顶栏 */
    val glassScopeTopBar = booleanSpec(
        owner = "AllSettings.glassScopeTopBar",
        key = "glassScopeTopBar",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "玻璃应用到顶栏"
    )
    /** 设置侧栏；沿用旧存储键，保留已有开关值。项目没有独立底栏。 */
    val glassScopeSideBar = booleanSpec(
        owner = "AllSettings.glassScopeSideBar",
        key = "glassScopeBottomBar",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "设置侧栏；沿用旧存储键，保留已有开关值。项目没有独立底栏。",
        legacyKeys = listOf("glassScopeBottomBar"),
        note = "历史键名为 glassScopeBottomBar，沿用旧存储键以保留已有开关值。"
    )
    /** 档位覆盖（调试） */
    val glassTierOverride = enumSpec(
        owner = "AllSettings.glassTierOverride",
        key = "glassTierOverride",
        defaultValue = com.movtery.zalithlauncher.ui.glass.GlassTierOverride.AUTO,
        page = SettingsPage.GLASS_STUDIO,
        description = "档位覆盖（调试）"
    )
    /** 低性能/省电模式自动降级为默认主题 */
    val glassAutoDowngrade = booleanSpec(
        owner = "AllSettings.glassAutoDowngrade",
        key = "glassAutoDowngrade",
        defaultValue = true,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "低性能/省电模式自动降级为默认主题"
    )
    /** 当前选中的性能预设（PerformancePreset.name），空字符串表示未选择 */
    val performancePreset = stringSpec(
        owner = "AllSettings.performancePreset",
        key = "communityPerformancePreset",
        defaultValue = "",
        page = SettingsPage.GAME_SETTINGS,
        description = "当前选中的性能预设（PerformancePreset.name），空字符串表示未选择"
    )
    /** 是否已完成首次启动的性能预设选择 */
    val performancePresetSelected = booleanSpec(
        owner = "AllSettings.performancePresetSelected",
        key = "communityPerformancePresetSelected",
        defaultValue = false,
        page = SettingsPage.GAME_SETTINGS,
        description = "是否已完成首次启动的性能预设选择"
    )
    /** 预设的渲染距离上限（区块），0 表示不做限制 */
    val presetRenderDistance = intSpec(
        owner = "AllSettings.presetRenderDistance",
        key = "communityPresetRenderDistance",
        defaultValue = 0,
        page = SettingsPage.GAME_SETTINGS,
        description = "预设的渲染距离上限（区块），0 表示不做限制"
    )
    /** 预设的帧率上限，0 表示不做限制 */
    val presetMaxFps = intSpec(
        owner = "AllSettings.presetMaxFps",
        key = "communityPresetMaxFps",
        defaultValue = 0,
        page = SettingsPage.GAME_SETTINGS,
        description = "预设的帧率上限，0 表示不做限制"
    )
    /** 是否已完成手柄输入模式的选择询问 */
    val gamepadInputModePrompted = booleanSpec(
        owner = "AllSettings.gamepadInputModePrompted",
        key = "gamepadInputModePrompted",
        defaultValue = false,
        page = SettingsPage.INTERNAL,
        description = "是否已完成手柄输入模式的选择询问"
    )
    /** 动画倍速 */
    val launcherAnimateSpeed = intSpec(
        owner = "AllSettings.launcherAnimateSpeed",
        key = "launcherAnimateSpeed",
        defaultValue = 5,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "动画倍速",
        note = "当前 UI 未引用；保留原有键、类型、默认值与范围，未删除。",
        valueRange = 0..10
    )
    /** 动画幅度 */
    val launcherAnimateExtent = intSpec(
        owner = "AllSettings.launcherAnimateExtent",
        key = "launcherAnimateExtent",
        defaultValue = 5,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "动画幅度",
        note = "当前 UI 未引用；保留原有键、类型、默认值与范围，未删除。",
        valueRange = 0..10
    )
    /** 启动器页面切换动画类型 */
    val launcherSwapAnimateType = enumSpec(
        owner = "AllSettings.launcherSwapAnimateType",
        key = "launcherSwapAnimateType",
        defaultValue = TransitionAnimationType.JELLY_BOUNCE,
        page = SettingsPage.APPEARANCE_SETTINGS,
        description = "启动器页面切换动画类型",
        note = "当前 UI 未引用；保留原有键、类型、默认值，未删除。"
    )
    /** 启动器上次检查更新时，用户选择忽略的版本号 */
    val lastIgnoredVersion = nullableIntSpec(
        owner = "AllSettings.lastIgnoredVersion",
        key = "lastIgnoredVersion",
        defaultValue = null,
        page = SettingsPage.UPDATE,
        description = "启动器上次检查更新时，用户选择忽略的版本号"
    )
    /** 陶瓦联机公告版本号 */
    val terracottaNoticeVer = intSpec(
        owner = "AllSettings.terracottaNoticeVer",
        key = "terracottaNoticeVer",
        defaultValue = -1,
        page = SettingsPage.MULTIPLAYER,
        description = "陶瓦联机公告版本号"
    )
    /** 上次检查更新的时间戳 */
    val lastUpgradeCheck = longSpec(
        owner = "AllSettings.lastUpgradeCheck",
        key = "lastUpgradeCheck",
        defaultValue = 0L,
        page = SettingsPage.UPDATE,
        description = "上次检查更新的时间戳"
    )
    /** 自动检查 XenoLauncher 更新 */
    val xenoUpdateAutoCheck = booleanSpec(
        owner = "AllSettings.xenoUpdateAutoCheck",
        key = "xenoUpdateAutoCheck",
        defaultValue = true,
        page = SettingsPage.UPDATE,
        description = "自动检查 XenoLauncher 更新"
    )
    /** 检查 XenoLauncher 更新时包含预发布版本 */
    val xenoUpdateIncludePrerelease = booleanSpec(
        owner = "AllSettings.xenoUpdateIncludePrerelease",
        key = "xenoUpdateIncludePrerelease",
        defaultValue = false,
        page = SettingsPage.UPDATE,
        description = "检查 XenoLauncher 更新时包含预发布版本"
    )
    /** XenoLauncher 更新下载镜像 */
    val xenoUpdateMirror = stringSpec(
        owner = "AllSettings.xenoUpdateMirror",
        key = "xenoUpdateMirror",
        defaultValue = "",
        page = SettingsPage.UPDATE,
        description = "XenoLauncher 更新下载镜像"
    )
    /** XenoLauncher 更新忽略的版本号 */
    val xenoUpdateIgnoredVersion = stringSpec(
        owner = "AllSettings.xenoUpdateIgnoredVersion",
        key = "xenoUpdateIgnoredVersion",
        defaultValue = "",
        page = SettingsPage.UPDATE,
        description = "XenoLauncher 更新忽略的版本号"
    )
    /** XenoLauncher 上次检查更新的时间戳 */
    val xenoUpdateLastCheck = longSpec(
        owner = "AllSettings.xenoUpdateLastCheck",
        key = "xenoUpdateLastCheck",
        defaultValue = 0L,
        page = SettingsPage.UPDATE,
        description = "XenoLauncher 上次检查更新的时间戳"
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<LauncherSettingSpec<*, *>> = listOf(rayTracingEnabled, rayTracingQuality, rtEffectShadows, rtEffectReflections, rtEffectAmbientOcclusion, glassTheme, glassConfigJson, glassLiquidComponents, glassFloatingTopBar, glassStyle, glassFloatingSideBar, glassNavStyleAlh, glassNavSmallCapsule, glassScopeAbout, glassScopeLauncher, glassScopeControl, glassScopeLauncherSettings, glassNavLabelsOnPress, animationStyle, glassScopeCards, glassScopeButtons, glassScopeDialogs, glassScopeTopBar, glassScopeSideBar, glassTierOverride, glassAutoDowngrade, performancePreset, performancePresetSelected, presetRenderDistance, presetMaxFps, gamepadInputModePrompted, launcherAnimateSpeed, launcherAnimateExtent, launcherSwapAnimateType, lastIgnoredVersion, terracottaNoticeVer, lastUpgradeCheck, xenoUpdateAutoCheck, xenoUpdateIncludePrerelease, xenoUpdateMirror, xenoUpdateIgnoredVersion, xenoUpdateLastCheck)
}
