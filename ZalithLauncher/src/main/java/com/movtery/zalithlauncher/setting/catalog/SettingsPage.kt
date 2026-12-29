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

/**
 * 设置项的所属页面（主入口）。
 *
 * 一处设置可能同时被多个页面/悬浮窗读取，这里记录用户修改该设置的主页面；
 * 其余只读引用不改变归属。内部状态类设置没有用户设置页，归入 [INTERNAL]。
 */
enum class SettingsPage(val title: String, val route: String) {
    LAUNCHER_SETTINGS("设置 → 启动器", "settings/launcher"),
    APPEARANCE_SETTINGS("设置 → 外观", "settings/appearance"),
    GLASS_STUDIO("设置 → 外观 → 液态玻璃工坊", "settings/appearance/glass_studio"),
    GAME_SETTINGS("设置 → 游戏", "settings/game"),
    RENDERER_SETTINGS("设置 → 渲染器", "settings/renderer"),
    MOBILE_GLUES_SETTINGS("设置 → 渲染器 → MobileGlues", "settings/mobile_glues"),
    RAY_TRACING_SETTINGS("设置 → 光线追踪", "settings/ray_tracing"),
    CONTROL_SETTINGS("设置 → 控制", "settings/control"),
    GAMEPAD_SETTINGS("设置 → 手柄", "settings/gamepad"),
    CONTROL_MANAGER("设置 → 控制 → 布局管理", "settings/control/manager"),
    VERSION_CONFIG("版本设置", "versions/config"),
    MODS_MANAGER("版本管理 → 模组管理", "versions/mods"),
    SAVES_MANAGER("版本管理 → 存档管理", "versions/saves"),
    RESOURCE_PACK_MANAGER("版本管理 → 资源包管理", "versions/resource_packs"),
    SHADERS_MANAGER("版本管理 → 光影包管理", "versions/shaders"),
    SCREENSHOTS_MANAGER("版本管理 → 截图管理", "versions/screenshots"),
    SEARCH_MOD("下载 → 搜索模组", "download/search/mod"),
    SEARCH_MODPACK("下载 → 搜索整合包", "download/search/modpack"),
    SEARCH_RESOURCE_PACK("下载 → 搜索资源包", "download/search/resource_pack"),
    SEARCH_SHADERS("下载 → 搜索光影包", "download/search/shaders"),
    GAME_MENU("游戏内菜单", "game/menu"),
    CONTROL_EDITOR("控制布局编辑器", "game/control_editor"),
    MULTIPLAYER("联机", "multiplayer"),
    MUSIC_PLAYER("Dango Music 音乐播放器", "music"),
    NOTE_WEAVER("NoteWeaver 音符织机", "note_weaver"),
    UPDATE("检查更新", "update"),
    HOME("主页", "home"),
    FILE_MANAGER("文件管理器", "file_manager"),
    FILE_TRASH("文件管理器 → 回收站", "file_manager/trash"),
    FILE_EDITOR("文件管理器 → 编辑器", "file_manager/editor"),
    LOG_VIEW("日志查看", "log"),
    ABOUT_SETTINGS("设置 → 关于", "settings/about"),
    INTERNAL("内部状态（无直接设置页）", "-")
}
