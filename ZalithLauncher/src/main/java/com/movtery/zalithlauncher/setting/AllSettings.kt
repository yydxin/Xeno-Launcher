/*
 * Zalith Launcher 2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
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

import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.PaletteStyle
import com.movtery.layer_controller.utils.snap.SnapMode
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.game.path.GamePathManager
import com.movtery.zalithlauncher.game.version.installed.GraphicsApi
import com.movtery.zalithlauncher.setting.enums.ActionMenuSide
import com.movtery.zalithlauncher.setting.enums.AppLanguage
import com.movtery.zalithlauncher.setting.enums.BackgroundBlur
import com.movtery.zalithlauncher.setting.enums.DarkMode
import com.movtery.zalithlauncher.setting.enums.FpsDisplayMode
import com.movtery.zalithlauncher.setting.enums.GamepadInputMode
import com.movtery.zalithlauncher.setting.enums.GestureActionType
import com.movtery.zalithlauncher.setting.enums.GlassTheme
import com.movtery.zalithlauncher.setting.enums.MirrorSourceType
import com.movtery.zalithlauncher.setting.enums.MouseControlMode
import com.movtery.zalithlauncher.setting.enums.RayTracingQuality
import com.movtery.zalithlauncher.setting.enums.ResolutionRule
import com.movtery.zalithlauncher.ui.control.HotbarRule
import com.movtery.zalithlauncher.ui.control.gamepad.JoystickMode
import com.movtery.zalithlauncher.ui.control.mouse.CENTER_HOTSPOT
import com.movtery.zalithlauncher.ui.control.mouse.CursorHotspot
import com.movtery.zalithlauncher.ui.control.mouse.LEFT_TOP_HOTSPOT
import com.movtery.zalithlauncher.ui.theme.ColorThemeType
import com.movtery.zalithlauncher.utils.animation.TransitionAnimationType

object AllSettings : SettingsRegistry() {
    // ---- 光线追踪（仅 MC 26.2+ 原生 Vulkan + Adreno 硬件光追） ----

    /**
     * 光追总开关。
     * 默认关闭；只有设备能力检测通过、且实例具备光追 Mod 与光影包时才会真正下发参数。
     */
    val rayTracingEnabled = boolSetting("rayTracingEnabled", false)

    /**
     * 光追质量预设（低/中/高）
     */
    val rayTracingQuality = enumSetting("rayTracingQuality", RayTracingQuality.MEDIUM)

    /**
     * 光追效果：光线追踪阴影
     */
    val rtEffectShadows = boolSetting("rtEffectShadows", true)

    /**
     * 光追效果：光线追踪反射
     */
    val rtEffectReflections = boolSetting("rtEffectReflections", true)

    /**
     * 光追效果：光线追踪环境光遮蔽（RTAO）
     */
    val rtEffectAmbientOcclusion = boolSetting("rtEffectAmbientOcclusion", true)

    // ---- 外观：液态玻璃 ----

    /**
     * 外观主题（默认 / 液态玻璃）
     */
    val glassTheme = enumSetting("glassTheme", GlassTheme.DEFAULT)

    /**
     * 玻璃参数（JSON，逐字段解析，未知字段保留）
     */
    val glassConfigJson = stringSetting("glassConfigJson", "")

    /** 玻璃应用到卡片 */
    val glassScopeCards = boolSetting("glassScopeCards", true)

    /** 玻璃应用到按钮（包括启动按钮和图标按钮） */
    val glassScopeButtons = boolSetting("glassScopeButtons", true)

    /** 玻璃应用到对话框 */
    val glassScopeDialogs = boolSetting("glassScopeDialogs", true)

    /** 玻璃应用到顶栏 */
    val glassScopeTopBar = boolSetting("glassScopeTopBar", true)

    /** 设置侧栏；沿用旧存储键，保留已有开关值。项目没有独立底栏。 */
    val glassScopeSideBar = boolSetting("glassScopeBottomBar", true)

    /** 档位覆盖（调试） */
    val glassTierOverride = enumSetting("glassTierOverride", com.movtery.zalithlauncher.ui.glass.GlassTierOverride.AUTO)

    /** 低性能/省电模式自动降级为默认主题 */
    val glassAutoDowngrade = boolSetting("glassAutoDowngrade", true)

    //社区版性能预设
    /**
     * 当前选中的性能预设（PerformancePreset.name），空字符串表示未选择
     */
    val performancePreset = stringSetting("communityPerformancePreset", "")

    /**
     * 是否已完成首次启动的性能预设选择
     */
    val performancePresetSelected = boolSetting("communityPerformancePresetSelected", false)

    /**
     * 预设的渲染距离上限（区块），0 表示不做限制
     */
    val presetRenderDistance = intSetting("communityPresetRenderDistance", 0)

    /**
     * 预设的帧率上限，0 表示不做限制
     */
    val presetMaxFps = intSetting("communityPresetMaxFps", 0)

    /**
     * 是否已完成手柄输入模式的选择询问
     */
    val gamepadInputModePrompted = boolSetting("gamepadInputModePrompted", false)

    /**
     * 动画倍速
     */
    val launcherAnimateSpeed = intSetting("launcherAnimateSpeed", 5, 0..10)

    /**
     * 动画幅度
     */
    val launcherAnimateExtent = intSetting("launcherAnimateExtent", 5, 0..10)

    /**
     * 启动器页面切换动画类型
     */
    val launcherSwapAnimateType = enumSetting("launcherSwapAnimateType", TransitionAnimationType.JELLY_BOUNCE)

    /**
     * 启动器上次检查更新时，用户选择忽略的版本号
     */
    val lastIgnoredVersion = intSetting("lastIgnoredVersion", null)

    // 资源平台下载源已随上游重构迁至 LauncherSettings.addonPlatformSource
    // （持久化键仍为 "assetPlatformSource"，旧数据兼容），此处不再重复定义。

    /**
     * 陶瓦联机公告版本号
     */
    val terracottaNoticeVer = intSetting("terracottaNoticeVer", -1)

    /**
     * 上次检查更新的时间戳
     */
    val lastUpgradeCheck = longSetting("lastUpgradeCheck", 0L)
    // XenoLauncher 自有更新检查（不访问上游）
    val xenoUpdateAutoCheck = boolSetting("xenoUpdateAutoCheck", true)
    val xenoUpdateIncludePrerelease = boolSetting("xenoUpdateIncludePrerelease", false)
    val xenoUpdateMirror = stringSetting("xenoUpdateMirror", "")
    val xenoUpdateIgnoredVersion = stringSetting("xenoUpdateIgnoredVersion", "")
    val xenoUpdateLastCheck = longSetting("xenoUpdateLastCheck", 0L)

}
