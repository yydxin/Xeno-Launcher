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

import com.movtery.zalithlauncher.BuildKeys

/** 设置值类型，供文档、校验与后续设置页统一渲染使用。 */
enum class SettingValueType(val label: String) {
    BOOLEAN("Boolean"),
    INT("Int"),
    NULLABLE_INT("Int?"),
    FLOAT("Float"),
    LONG("Long"),
    STRING("String"),
    STRING_LIST("List<String>"),
    ENUM("Enum"),
    OFFSET("Offset"),
    PARCELABLE("Parcelable")
}

/** 持久化存储标识。key 只在同一存储内唯一，因此唯一性约束是 (storage, key)。 */
object SettingStorageId {
    /** 启动器主存储 launcherMMKV()，底层 MMKV id 为 BuildKeys.LAUNCHER_IDENTIFIER。 */
    val LAUNCHER: String get() = BuildKeys.LAUNCHER_IDENTIFIER

    /** 文件管理器专用 MMKV，保留旧 id 以兼容已有数据。 */
    const val FILE_MANAGER = "zalith_file_manager"

    /** NoteWeaver 专用 MMKV。 */
    const val NOTE_WEAVER = "note_weaver"

    /** 引导进度专用 MMKV。 */
    val GUIDE: String get() = "${BuildKeys.LAUNCHER_IDENTIFIER}_guide"

    /** 主页网格布局专用 MMKV。 */
    const val HOME_GRID = "home_grid"

    /** 主页服务器卡片专用 MMKV。 */
    const val HOME_SERVER_CARDS = "home_server_cards"

    /** 主页版本卡片专用 MMKV。 */
    const val HOME_VERSION_CARDS = "home_version_cards"

    /** Dango Music SharedPreferences 文件名。 */
    const val MUSIC_PREFS = "dango_music"

    /** 游戏实时更新通知 SharedPreferences 文件名。 */
    const val GAME_LIVE_UPDATE_PREFS = "game_live_update"
}

/**
 * 所有设置项的只读元数据。
 *
 * key、默认值、类型、所属页面与存储位置只允许在 catalog 包内定义一次；
 * 页面与业务代码只能引用 [com.movtery.zalithlauncher.setting.GameSettings] 等既有入口，
 * 不得再自行声明 key 或默认值。
 */
interface SettingDescriptor {
    /** 既有访问入口，格式为 `对象名.属性名`，用于校验绑定关系与追溯调用点。 */
    val owner: String
    val key: String
    val storage: String
    val type: SettingValueType
    val defaultValueText: String
    /** 取值范围的文字描述，无范围限制时为 null。 */
    val rangeText: String?
    val page: SettingsPage
    val description: String
    /** 历史遗留键名（仅用于文档/校验；旧键数据的迁移逻辑保持在各读取实现中）。 */
    val legacyKeys: List<String>
    val note: String
    val isUserFacing: Boolean get() = page != SettingsPage.INTERNAL
}

/** 默认值的统一文本表示，供设置注册表清单与单测比对。 */
fun Any?.toSettingText(): String = when (this) {
    null -> "null"
    is String -> this
    is List<*> -> joinToString(prefix = "[", postfix = "]", separator = ",")
    else -> toString()
}
