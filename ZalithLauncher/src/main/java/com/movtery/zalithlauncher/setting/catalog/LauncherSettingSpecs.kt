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

import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.PaletteStyle
import com.movtery.zalithlauncher.setting.enums.ActionMenuSide
import com.movtery.zalithlauncher.setting.enums.AppLanguage
import com.movtery.zalithlauncher.setting.enums.BackgroundBlur
import com.movtery.zalithlauncher.setting.enums.DarkMode
import com.movtery.zalithlauncher.setting.enums.MirrorSourceType
import com.movtery.zalithlauncher.setting.enums.TitlePosition
import com.movtery.zalithlauncher.ui.theme.ColorThemeType

object LauncherSettingSpecs {
    /** 颜色主题色 Android 12+ 默认动态主题色 */
    val launcherColorTheme = enumSpec(
        owner = "LauncherSettings.launcherColorTheme",
        key = "launcherColorTheme",
        defaultValue = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ColorThemeType.DYNAMIC else ColorThemeType.EMBERMIRE,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "颜色主题色 Android 12+ 默认动态主题色"
    )
    /** 自定义颜色主题色 */
    val launcherCustomColor = intSpec(
        owner = "LauncherSettings.launcherCustomColor",
        key = "launcherCustomColor",
        defaultValue = Color.Blue.toArgb(),
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "自定义颜色主题色"
    )
    /** 自定义颜色配色风格 */
    val launcherCustomPaletteStyle = enumSpec(
        owner = "LauncherSettings.launcherCustomPaletteStyle",
        key = "launcherCustomPaletteStyle",
        defaultValue = PaletteStyle.TonalSpot,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "自定义颜色配色风格"
    )
    /** 启动器UI深色主题 */
    val launcherDarkMode = enumSpec(
        owner = "LauncherSettings.launcherDarkMode",
        key = "launcherDarkMode",
        defaultValue = DarkMode.FollowSystem,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启动器UI深色主题"
    )
    /** 启动器语言 */
    val launcherLanguage = enumSpec(
        owner = "LauncherSettings.launcherLanguage",
        key = "launcherLanguage",
        defaultValue = AppLanguage.FOLLOW_SYSTEM,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启动器语言"
    )
    /** 启动器部分屏幕全屏 */
    val launcherFullScreen = booleanSpec(
        owner = "LauncherSettings.launcherFullScreen",
        key = "launcherFullScreen",
        defaultValue = true,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启动器部分屏幕全屏"
    )
    /** 持续型节日彩蛋效果 */
    val launcherFestivalEffects = booleanSpec(
        owner = "LauncherSettings.launcherFestivalEffects",
        key = "launcherFestivalEffects",
        defaultValue = true,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "持续型节日彩蛋效果"
    )
    /** 首页顶栏标题（启动器名）是否显示；关闭只隐藏首页标题，设置/下载等子页面的标题不受影响 */
    val showHomeTitle = booleanSpec(
        owner = "LauncherSettings.showHomeTitle",
        key = "showHomeTitle",
        defaultValue = true,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "首页顶栏标题（启动器名）是否显示；关闭只隐藏首页标题，设置/下载等子页面的标题不受影响"
    )
    /** 顶栏标题位置（靠左与 ZL2 一致 / 居中），所有页面共用 */
    val titlePosition = enumSpec(
        owner = "LauncherSettings.titlePosition",
        key = "titlePosition",
        defaultValue = TitlePosition.START,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "顶栏标题位置（靠左与 ZL2 一致 / 居中），所有页面共用"
    )
    /** 启用页面切换动画 */
    val launcherSwapAnimEnabled = booleanSpec(
        owner = "LauncherSettings.launcherSwapAnimEnabled",
        key = "launcherSwapAnimEnabled",
        defaultValue = true,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启用页面切换动画"
    )
    /** 动画速度 */
    val launcherAnimateSpeedLevel = intSpec(
        owner = "LauncherSettings.launcherAnimateSpeedLevel",
        key = "launcherAnimateSpeedLevel",
        defaultValue = 10,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "动画速度",
        valueRange = 1..30
    )
    /** 主界面操作菜单的停泊侧 */
    val launcherActionMenuSide = enumSpec(
        owner = "LauncherSettings.launcherActionMenuSide",
        key = "launcherActionMenuSide",
        defaultValue = ActionMenuSide.END,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "主界面操作菜单的停泊侧",
        note = "游戏主界面操作菜单停泊侧；非设置页内控件，保留原键。"
    )
    /** 启动器任务菜单是否展开 */
    val launcherTaskMenuExpanded = booleanSpec(
        owner = "LauncherSettings.launcherTaskMenuExpanded",
        key = "launcherTaskMenuExpanded",
        defaultValue = true,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启动器任务菜单是否展开",
        note = "主界面任务菜单展开状态；非设置页内控件，保留原键。"
    )
    /** 启动器背景元素不透明度 */
    val launcherBackgroundOpacity = intSpec(
        owner = "LauncherSettings.launcherBackgroundOpacity",
        key = "launcherBackgroundOpacity",
        defaultValue = 80,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启动器背景元素不透明度",
        valueRange = 20..100
    )
    /** 启动器视频背景音量 */
    val videoBackgroundVolume = intSpec(
        owner = "LauncherSettings.videoBackgroundVolume",
        key = "videoBackgroundVolume",
        defaultValue = 0,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启动器视频背景音量",
        valueRange = 0..100
    )
    /** 启动器背景模糊效果 */
    val backgroundBlur = intSpec(
        owner = "LauncherSettings.backgroundBlur",
        key = "backgroundBlur",
        defaultValue = 0,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启动器背景模糊效果",
        valueRange = 0..40
    )
    /** 启动器背景模糊效果类型 */
    val backgroundBlurType = enumSpec(
        owner = "LauncherSettings.backgroundBlurType",
        key = "backgroundBlurType",
        defaultValue = BackgroundBlur.Background,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启动器背景模糊效果类型"
    )
    /** 启动器日志保留天数 */
    val launcherLogRetentionDays = intSpec(
        owner = "LauncherSettings.launcherLogRetentionDays",
        key = "launcherLogRetentionDays",
        defaultValue = 7,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "启动器日志保留天数",
        valueRange = 1..14
    )
    /** 游戏内容下载源 */
    val gameDownloadSource = enumSpec(
        owner = "LauncherSettings.gameDownloadSource",
        key = "gameDownloadSource",
        defaultValue = MirrorSourceType.AUTO,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "游戏内容下载源",
        legacyNames = MirrorSourceType.LEGACY_NAMES
    )
    /** 资源平台下载源 */
    val addonPlatformSource = enumSpec(
        owner = "LauncherSettings.addonPlatformSource",
        key = "assetPlatformSource",
        defaultValue = MirrorSourceType.AUTO,
        page = SettingsPage.LAUNCHER_SETTINGS,
        description = "资源平台下载源",
        legacyKeys = listOf("assetPlatformSource"),
        note = "历史键名为 assetPlatformSource，沿用旧存储键以兼容旧数据。",
        legacyNames = MirrorSourceType.LEGACY_NAMES
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<LauncherSettingSpec<*, *>> = listOf(launcherColorTheme, launcherCustomColor, launcherCustomPaletteStyle, launcherDarkMode, launcherLanguage, launcherFullScreen, launcherFestivalEffects, showHomeTitle, titlePosition, launcherSwapAnimEnabled, launcherAnimateSpeedLevel, launcherActionMenuSide, launcherTaskMenuExpanded, launcherBackgroundOpacity, videoBackgroundVolume, backgroundBlur, backgroundBlurType, launcherLogRetentionDays, gameDownloadSource, addonPlatformSource)
}
