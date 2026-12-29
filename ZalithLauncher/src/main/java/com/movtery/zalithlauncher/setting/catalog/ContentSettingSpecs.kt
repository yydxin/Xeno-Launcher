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

import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.game.path.GamePathManager
import com.movtery.zalithlauncher.ui.screens.content.elements.SortByEnum

object ContentSettingSpecs {
    /** 当前选择的账号 */
    val currentAccount = stringSpec(
        owner = "MiscSettings.currentAccount",
        key = "currentAccount",
        defaultValue = "",
        page = SettingsPage.INTERNAL,
        description = "当前选择的账号"
    )
    /** 当前选择的游戏目录id */
    val currentGamePathId = stringSpec(
        owner = "MiscSettings.currentGamePathId",
        key = "currentGamePathId",
        defaultValue = GamePathManager.DEFAULT_ID,
        page = SettingsPage.INTERNAL,
        description = "当前选择的游戏目录id"
    )
    /** 玩家结束运行游戏的次数 */
    val finishedGame = intSpec(
        owner = "MiscSettings.finishedGame",
        key = "finishedGame",
        defaultValue = 0,
        page = SettingsPage.INTERNAL,
        description = "玩家结束运行游戏的次数"
    )
    /** 是否在打开启动器时，根据特定的运行游戏次数，显示赞助支持弹窗 */
    val showSponsorship = booleanSpec(
        owner = "MiscSettings.showSponsorship",
        key = "showSponsorship",
        defaultValue = true,
        page = SettingsPage.INTERNAL,
        description = "是否在打开启动器时，根据特定的运行游戏次数，显示赞助支持弹窗"
    )
    /** 是否启用陶瓦联机 */
    val enableTerracotta = booleanSpec(
        owner = "MiscSettings.enableTerracotta",
        key = "enableTerracotta",
        defaultValue = false,
        page = SettingsPage.MULTIPLAYER,
        description = "是否启用陶瓦联机"
    )
    /** 是否使用自定义 EasyTier 服务器节点 */
    val enableTerracottaNodes = booleanSpec(
        owner = "MiscSettings.enableTerracottaNodes",
        key = "enableTerracottaNodes",
        defaultValue = false,
        page = SettingsPage.MULTIPLAYER,
        description = "是否使用自定义 EasyTier 服务器节点"
    )
    /** 陶瓦联机：自定义 EasyTier 服务器节点 */
    val terracottaNodes = stringSpec(
        owner = "MiscSettings.terracottaNodes",
        key = "terracottaNodes",
        defaultValue = "",
        page = SettingsPage.MULTIPLAYER,
        description = "陶瓦联机：自定义 EasyTier 服务器节点"
    )
    /** 搜索模组的初始搜索平台 */
    val searchModPlatform = enumSpec(
        owner = "MiscSettings.searchModPlatform",
        key = "searchModPlatform",
        defaultValue = Platform.CURSEFORGE,
        page = SettingsPage.SEARCH_MOD,
        description = "搜索模组的初始搜索平台"
    )
    /** 搜索整合包的初始搜索平台 */
    val searchModpackPlatform = enumSpec(
        owner = "MiscSettings.searchModpackPlatform",
        key = "searchModpackPlatform",
        defaultValue = Platform.CURSEFORGE,
        page = SettingsPage.SEARCH_MODPACK,
        description = "搜索整合包的初始搜索平台"
    )
    /** 搜索资源包的初始搜索平台 */
    val searchResourcePackPlatform = enumSpec(
        owner = "MiscSettings.searchResourcePackPlatform",
        key = "searchResourcePackPlatform",
        defaultValue = Platform.CURSEFORGE,
        page = SettingsPage.SEARCH_RESOURCE_PACK,
        description = "搜索资源包的初始搜索平台"
    )
    /** 搜索光影的初始搜索平台 */
    val searchShadersPlatform = enumSpec(
        owner = "MiscSettings.searchShadersPlatform",
        key = "searchShadersPlatform",
        defaultValue = Platform.CURSEFORGE,
        page = SettingsPage.SEARCH_SHADERS,
        description = "搜索光影的初始搜索平台"
    )
    /** 模组管理屏幕的排序方式 */
    val modsSortBy = enumSpec(
        owner = "MiscSettings.modsSortBy",
        key = "modsSortBy",
        defaultValue = SortByEnum.FileName,
        page = SettingsPage.MODS_MANAGER,
        description = "模组管理屏幕的排序方式"
    )
    /** 模组管理屏幕是否升序排列 */
    val modsSortAscending = booleanSpec(
        owner = "MiscSettings.modsSortAscending",
        key = "modsSortAscending",
        defaultValue = true,
        page = SettingsPage.MODS_MANAGER,
        description = "模组管理屏幕是否升序排列"
    )
    /** 存档管理屏幕的排序方式 */
    val savesSortBy = enumSpec(
        owner = "MiscSettings.savesSortBy",
        key = "savesSortBy",
        defaultValue = SortByEnum.Name,
        page = SettingsPage.SAVES_MANAGER,
        description = "存档管理屏幕的排序方式"
    )
    /** 存档管理屏幕是否升序排列 */
    val savesSortAscending = booleanSpec(
        owner = "MiscSettings.savesSortAscending",
        key = "savesSortAscending",
        defaultValue = true,
        page = SettingsPage.SAVES_MANAGER,
        description = "存档管理屏幕是否升序排列"
    )
    /** 资源包管理屏幕的排序方式 */
    val resourcePackSortBy = enumSpec(
        owner = "MiscSettings.resourcePackSortBy",
        key = "resourcePackSortBy",
        defaultValue = SortByEnum.Name,
        page = SettingsPage.RESOURCE_PACK_MANAGER,
        description = "资源包管理屏幕的排序方式"
    )
    /** 资源包管理屏幕是否升序排列 */
    val resourcePackSortAscending = booleanSpec(
        owner = "MiscSettings.resourcePackSortAscending",
        key = "resourcePackSortAscending",
        defaultValue = true,
        page = SettingsPage.RESOURCE_PACK_MANAGER,
        description = "资源包管理屏幕是否升序排列"
    )
    /** 光影包管理屏幕的排序方式 */
    val shadersSortBy = enumSpec(
        owner = "MiscSettings.shadersSortBy",
        key = "shadersSortBy",
        defaultValue = SortByEnum.FileName,
        page = SettingsPage.SHADERS_MANAGER,
        description = "光影包管理屏幕的排序方式"
    )
    /** 光影包管理屏幕是否升序排列 */
    val shadersSortAscending = booleanSpec(
        owner = "MiscSettings.shadersSortAscending",
        key = "shadersSortAscending",
        defaultValue = true,
        page = SettingsPage.SHADERS_MANAGER,
        description = "光影包管理屏幕是否升序排列"
    )
    /** 截图管理屏幕的排序方式 */
    val screenshotsSortBy = enumSpec(
        owner = "MiscSettings.screenshotsSortBy",
        key = "screenshotsSortBy",
        defaultValue = SortByEnum.Name,
        page = SettingsPage.SCREENSHOTS_MANAGER,
        description = "截图管理屏幕的排序方式"
    )
    /** 截图管理屏幕是否升序排列 */
    val screenshotsSortAscending = booleanSpec(
        owner = "MiscSettings.screenshotsSortAscending",
        key = "screenshotsSortAscending",
        defaultValue = false,
        page = SettingsPage.SCREENSHOTS_MANAGER,
        description = "截图管理屏幕是否升序排列"
    )

    /** 本节登记的全部设置规格（供统一注册表汇总）。 */
    val all: List<LauncherSettingSpec<*, *>> = listOf(currentAccount, currentGamePathId, finishedGame, showSponsorship, enableTerracotta, enableTerracottaNodes, terracottaNodes, searchModPlatform, searchModpackPlatform, searchResourcePackPlatform, searchShadersPlatform, modsSortBy, modsSortAscending, savesSortBy, savesSortAscending, resourcePackSortBy, resourcePackSortAscending, shadersSortBy, shadersSortAscending, screenshotsSortBy, screenshotsSortAscending)
}
