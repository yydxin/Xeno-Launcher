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

import androidx.compose.ui.geometry.Offset
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.game.version.installed.GraphicsApi
import com.movtery.zalithlauncher.setting.enums.FpsDisplayMode
import com.movtery.zalithlauncher.setting.enums.JvmGcProfile
import com.movtery.zalithlauncher.setting.enums.ResolutionRule
import com.movtery.zalithlauncher.ui.control.HotbarRule
import com.movtery.layer_controller.utils.snap.SnapMode

object GameSettingSpecs {
    /** 版本隔离 */
    val versionIsolation = booleanSpec(
        owner = "GameSettings.versionIsolation",
        key = "versionIsolation",
        defaultValue = true,
        page = SettingsPage.GAME_SETTINGS,
        description = "版本隔离"
    )
    /** 不检查游戏完整性 */
    val skipGameIntegrityCheck = booleanSpec(
        owner = "GameSettings.skipGameIntegrityCheck",
        key = "skipGameIntegrityCheck",
        defaultValue = false,
        page = SettingsPage.GAME_SETTINGS,
        description = "不检查游戏完整性"
    )
    /** 版本自定义信息 */
    val versionCustomInfo = stringSpec(
        owner = "GameSettings.versionCustomInfo",
        key = "versionCustomInfo",
        defaultValue = "${BuildKeys.LAUNCHER_IDENTIFIER}[zl_version]",
        page = SettingsPage.GAME_SETTINGS,
        description = "版本自定义信息"
    )
    /** 启动器的Java环境 */
    val javaRuntime = stringSpec(
        owner = "GameSettings.javaRuntime",
        key = "javaRuntime",
        defaultValue = "",
        page = SettingsPage.GAME_SETTINGS,
        description = "启动器的Java环境"
    )
    /** 自动选择Java环境 */
    val autoPickJavaRuntime = booleanSpec(
        owner = "GameSettings.autoPickJavaRuntime",
        key = "autoPickJavaRuntime",
        defaultValue = true,
        page = SettingsPage.GAME_SETTINGS,
        description = "自动选择Java环境"
    )
    /** 游戏内存分配大小 */
    val ramAllocation = nullableIntSpec(
        owner = "GameSettings.ramAllocation",
        key = "ramAllocation",
        defaultValue = null,
        page = SettingsPage.GAME_SETTINGS,
        description = "游戏内存分配大小",
        valueRange = 256..Int.MAX_VALUE
    )
    /** 自定义Jvm启动参数 */
    val jvmArgs = stringSpec(
        owner = "GameSettings.jvmArgs",
        key = "jvmArgs",
        defaultValue = "",
        page = SettingsPage.GAME_SETTINGS,
        description = "自定义Jvm启动参数"
    )
    /** JVM 垃圾回收档位（仅在未填写自定义参数时用于自动生成启动参数） */
    val jvmGcProfile = enumSpec(
        owner = "GameSettings.jvmGcProfile",
        key = "jvmGcProfile",
        defaultValue = JvmGcProfile.AUTO,
        page = SettingsPage.GAME_SETTINGS,
        description = "JVM 垃圾回收档位（仅在未填写自定义参数时用于自动生成启动参数）"
    )
    /** 已禁用的原生库插件列表 */
    val disableNativeLibPlugins = stringListSpec(
        owner = "GameSettings.disableNativeLibPlugins",
        key = "nativeLibPlugins",
        defaultValue = emptyList(),
        page = SettingsPage.GAME_SETTINGS,
        description = "已禁用的原生库插件列表"
    )
    /** 启动游戏时自动展示日志，直到游戏开始渲染 */
    val showLogAutomatic = booleanSpec(
        owner = "GameSettings.showLogAutomatic",
        key = "showLogAutomatic",
        defaultValue = false,
        page = SettingsPage.GAME_SETTINGS,
        description = "启动游戏时自动展示日志，直到游戏开始渲染"
    )
    /** 日志字体大小 */
    val logTextSize = intSpec(
        owner = "GameSettings.logTextSize",
        key = "logTextSize",
        defaultValue = 15,
        page = SettingsPage.GAME_SETTINGS,
        description = "日志字体大小",
        valueRange = 5..20
    )
    /** 日志缓冲区刷新时间 */
    val logBufferFlushInterval = intSpec(
        owner = "GameSettings.logBufferFlushInterval",
        key = "logBufferFlushInterval",
        defaultValue = 200,
        page = SettingsPage.GAME_SETTINGS,
        description = "日志缓冲区刷新时间",
        valueRange = 100..1000
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<LauncherSettingSpec<*, *>> = listOf(versionIsolation, skipGameIntegrityCheck, versionCustomInfo, javaRuntime, autoPickJavaRuntime, ramAllocation, jvmArgs, jvmGcProfile, disableNativeLibPlugins, showLogAutomatic, logTextSize, logBufferFlushInterval)
}

object RendererSettingSpecs {
    /** 全局渲染器 */
    val renderer = stringSpec(
        owner = "RendererSettings.renderer",
        key = "renderer",
        defaultValue = "",
        page = SettingsPage.RENDERER_SETTINGS,
        description = "全局渲染器"
    )
    /** 为渲染器插件叠加 SFPEW 兼容层 */
    val sfpewPluginLayer = booleanSpec(
        owner = "RendererSettings.sfpewPluginLayer",
        key = "sfpewPluginLayer",
        defaultValue = false,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "为渲染器插件叠加 SFPEW 兼容层"
    )
    /** SFPEW 宽松上下文模式 */
    val sfpewRelaxedContext = booleanSpec(
        owner = "RendererSettings.sfpewRelaxedContext",
        key = "sfpewRelaxedContext",
        defaultValue = false,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "SFPEW 宽松上下文模式"
    )
    /** Vulkan 驱动器 */
    val vulkanDriver = stringSpec(
        owner = "RendererSettings.vulkanDriver",
        key = "vulkanDriver",
        defaultValue = "default turnip",
        page = SettingsPage.RENDERER_SETTINGS,
        description = "Vulkan 驱动器"
    )
    /** 图形 API（Minecraft 26.2+） */
    val graphicsApi = enumSpec(
        owner = "RendererSettings.graphicsApi",
        key = "graphicsApi",
        defaultValue = GraphicsApi.DEFAULT_OPENGL,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "图形 API（Minecraft 26.2+）"
    )
    /** 分辨率 */
    val resolutionRatio = intSpec(
        owner = "RendererSettings.resolutionRatio",
        key = "resolutionRatio",
        defaultValue = 100,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "分辨率",
        valueRange = 25..300
    )
    /** 分辨率规则 */
    val resolutionRule = enumSpec(
        owner = "RendererSettings.resolutionRule",
        key = "resolutionRule",
        defaultValue = ResolutionRule.PERCENTAGE,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "分辨率规则"
    )
    /** 自定义分辨率宽度，0 表示尚未初始化 */
    val customResolutionWidth = intSpec(
        owner = "RendererSettings.customResolutionWidth",
        key = "customResolutionWidth",
        defaultValue = 0,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "自定义分辨率宽度，0 表示尚未初始化"
    )
    /** 自定义分辨率高度，0 表示尚未初始化 */
    val customResolutionHeight = intSpec(
        owner = "RendererSettings.customResolutionHeight",
        key = "customResolutionHeight",
        defaultValue = 0,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "自定义分辨率高度，0 表示尚未初始化"
    )
    /** 游戏页面全屏化 */
    val gameFullScreen = booleanSpec(
        owner = "RendererSettings.gameFullScreen",
        key = "gameFullScreen",
        defaultValue = true,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "游戏页面全屏化"
    )
    /** 持续性能模式 */
    val sustainedPerformance = booleanSpec(
        owner = "RendererSettings.sustainedPerformance",
        key = "sustainedPerformance",
        defaultValue = false,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "持续性能模式"
    )
    /** 游戏运行时请求系统切换到同分辨率最高刷新率档位（关闭则回落系统自适应刷新） */
    val requestMaxRefreshRate = booleanSpec(
        owner = "RendererSettings.requestMaxRefreshRate",
        key = "requestMaxRefreshRate",
        defaultValue = true,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "游戏运行时请求系统切换到同分辨率最高刷新率档位（关闭则回落系统自适应刷新）"
    )
    /** 使用系统的 Vulkan 驱动 */
    val zinkPreferSystemDriver = booleanSpec(
        owner = "RendererSettings.zinkPreferSystemDriver",
        key = "zinkPreferSystemDriver",
        defaultValue = false,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "使用系统的 Vulkan 驱动"
    )
    /** Zink 垂直同步 */
    val vsyncInZink = booleanSpec(
        owner = "RendererSettings.vsyncInZink",
        key = "vsyncInZink",
        defaultValue = false,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "Zink 垂直同步"
    )
    /** 启用着色器日志输出 */
    val dumpShaders = booleanSpec(
        owner = "RendererSettings.dumpShaders",
        key = "dumpShaders",
        defaultValue = false,
        page = SettingsPage.RENDERER_SETTINGS,
        description = "启用着色器日志输出"
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<LauncherSettingSpec<*, *>> = listOf(renderer, sfpewPluginLayer, sfpewRelaxedContext, vulkanDriver, graphicsApi, resolutionRatio, resolutionRule, customResolutionWidth, customResolutionHeight, gameFullScreen, sustainedPerformance, requestMaxRefreshRate, zinkPreferSystemDriver, vsyncInZink, dumpShaders)
}

object GameUiSettingSpecs {
    /** 在游戏菜单悬浮窗上显示帧率 */
    val showFPS = booleanSpec(
        owner = "GameUiSettings.showFPS",
        key = "showFPS",
        defaultValue = true,
        page = SettingsPage.GAME_MENU,
        description = "在游戏菜单悬浮窗上显示帧率"
    )
    /** 游戏内帧率的展示模式 */
    val fpsDisplayMode = enumSpec(
        owner = "GameUiSettings.fpsDisplayMode",
        key = "fpsDisplayMode",
        defaultValue = FpsDisplayMode.NUMBER,
        page = SettingsPage.GAME_MENU,
        description = "游戏内帧率的展示模式"
    )
    /** 在游戏菜单悬浮窗上显示内存 */
    val showMemory = booleanSpec(
        owner = "GameUiSettings.showMemory",
        key = "showMemory",
        defaultValue = false,
        page = SettingsPage.GAME_MENU,
        description = "在游戏菜单悬浮窗上显示内存"
    )
    /** 在游戏画面上展示菜单悬浮窗 */
    val showMenuBall = booleanSpec(
        owner = "GameUiSettings.showMenuBall",
        key = "showMenuBall",
        defaultValue = true,
        page = SettingsPage.GAME_MENU,
        description = "在游戏画面上展示菜单悬浮窗"
    )
    /** 游戏菜单悬浮窗位置 */
    val menuBallPos = offsetSpec(
        owner = "GameUiSettings.menuBallPos",
        key = "menuBallPos",
        defaultValue = Offset.Zero,
        page = SettingsPage.GAME_MENU,
        description = "游戏菜单悬浮窗位置"
    )
    /** 游戏菜单悬浮窗不透明度 */
    val menuBallOpacity = intSpec(
        owner = "GameUiSettings.menuBallOpacity",
        key = "menuBallOpacity",
        defaultValue = 100,
        page = SettingsPage.GAME_MENU,
        description = "游戏菜单悬浮窗不透明度",
        valueRange = 20..100
    )
    /** 快捷栏判定箱计算规则 */
    val hotbarRule = enumSpec(
        owner = "GameUiSettings.hotbarRule",
        key = "hotbarRule",
        defaultValue = HotbarRule.Auto,
        page = SettingsPage.GAME_MENU,
        description = "快捷栏判定箱计算规则"
    )
    /** 快捷栏宽度百分比 */
    val hotbarWidth = intSpec(
        owner = "GameUiSettings.hotbarWidth",
        key = "hotbarWidth",
        defaultValue = 500,
        page = SettingsPage.GAME_MENU,
        description = "快捷栏宽度百分比",
        valueRange = 0..1000
    )
    /** 快捷栏高度百分比 */
    val hotbarHeight = intSpec(
        owner = "GameUiSettings.hotbarHeight",
        key = "hotbarHeight",
        defaultValue = 100,
        page = SettingsPage.GAME_MENU,
        description = "快捷栏高度百分比",
        valueRange = 0..1000
    )
    /** 快捷栏双击与副手交换物品 */
    val hotbarDoubleClick = booleanSpec(
        owner = "GameUiSettings.hotbarDoubleClick",
        key = "hotbarDoubleClick",
        defaultValue = true,
        page = SettingsPage.GAME_MENU,
        description = "快捷栏双击与副手交换物品"
    )
    /** 快捷栏长按丢弃所选物品 */
    val hotbarLongClick = booleanSpec(
        owner = "GameUiSettings.hotbarLongClick",
        key = "hotbarLongClick",
        defaultValue = true,
        page = SettingsPage.GAME_MENU,
        description = "快捷栏长按丢弃所选物品"
    )
    /** 快捷栏长按快捷栏触发延迟 */
    val hotbarLongClickDelay = intSpec(
        owner = "GameUiSettings.hotbarLongClickDelay",
        key = "hotbarLongClickDelay",
        defaultValue = 300,
        page = SettingsPage.GAME_MENU,
        description = "快捷栏长按快捷栏触发延迟",
        valueRange = 100..1000
    )
    /** 游戏内控制布局的整体不透明度 */
    val controlsOpacity = intSpec(
        owner = "GameUiSettings.controlsOpacity",
        key = "controlsOpacity",
        defaultValue = 100,
        page = SettingsPage.GAME_MENU,
        description = "游戏内控制布局的整体不透明度",
        valueRange = 0..100
    )
    /** 控制布局编辑器：是否开启控件吸附功能 */
    val editorEnableWidgetSnap = booleanSpec(
        owner = "GameUiSettings.editorEnableWidgetSnap",
        key = "editorEnableWidgetSnap",
        defaultValue = true,
        page = SettingsPage.CONTROL_EDITOR,
        description = "控制布局编辑器：是否开启控件吸附功能"
    )
    /** 控制布局编辑器：是否在所有控件层范围内吸附 */
    val editorSnapInAllLayers = booleanSpec(
        owner = "GameUiSettings.editorSnapInAllLayers",
        key = "editorSnapInAllLayers",
        defaultValue = false,
        page = SettingsPage.CONTROL_EDITOR,
        description = "控制布局编辑器：是否在所有控件层范围内吸附"
    )
    /** 控制布局编辑器：控件吸附模式 */
    val editorWidgetSnapMode = enumSpec(
        owner = "GameUiSettings.editorWidgetSnapMode",
        key = "editorWidgetSnapMode",
        defaultValue = SnapMode.FullScreen,
        page = SettingsPage.CONTROL_EDITOR,
        description = "控制布局编辑器：控件吸附模式"
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<LauncherSettingSpec<*, *>> = listOf(showFPS, fpsDisplayMode, showMemory, showMenuBall, menuBallPos, menuBallOpacity, hotbarRule, hotbarWidth, hotbarHeight, hotbarDoubleClick, hotbarLongClick, hotbarLongClickDelay, controlsOpacity, editorEnableWidgetSnap, editorSnapInAllLayers, editorWidgetSnapMode)
}
