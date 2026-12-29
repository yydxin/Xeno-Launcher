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

import com.movtery.zalithlauncher.setting.launcherMMKV
import com.tencent.mmkv.MMKV

/**
 * 非主存储的 MMKV 实例集中入口。
 *
 * 实例保持懒加载，只有真正读写对应设置时才初始化 MMKV，
 * 存储 id、进程模式与重构前完全一致。
 */
object SettingStores {
    private val fileManager: MMKV by lazy {
        MMKV.mmkvWithID(SettingStorageId.FILE_MANAGER, MMKV.SINGLE_PROCESS_MODE)
    }

    private val noteWeaver: MMKV by lazy {
        MMKV.mmkvWithID(SettingStorageId.NOTE_WEAVER, MMKV.SINGLE_PROCESS_MODE)
    }

    private val guide: MMKV by lazy {
        MMKV.mmkvWithID(SettingStorageId.GUIDE, MMKV.MULTI_PROCESS_MODE)
    }

    private val homeGrid: MMKV by lazy {
        MMKV.mmkvWithID(SettingStorageId.HOME_GRID)
    }

    private val homeServerCards: MMKV by lazy {
        MMKV.mmkvWithID(SettingStorageId.HOME_SERVER_CARDS)
    }

    private val homeVersionCards: MMKV by lazy {
        MMKV.mmkvWithID(SettingStorageId.HOME_VERSION_CARDS)
    }

    internal fun fileManager(): MMKV = fileManager

    internal fun noteWeaver(): MMKV = noteWeaver

    internal fun guide(): MMKV = guide

    internal fun homeGrid(): MMKV = homeGrid

    internal fun homeServerCards(): MMKV = homeServerCards

    internal fun homeVersionCards(): MMKV = homeVersionCards

    internal fun launcher(): MMKV = launcherMMKV()
}
