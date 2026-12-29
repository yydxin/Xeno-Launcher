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

package com.movtery.zalithlauncher.upgrade

import com.movtery.zalithlauncher.setting.AllSettings

/**
 * 启动器更新检查偏好入口。
 *
 * 键名与默认值统一登记在 [com.movtery.zalithlauncher.setting.catalog.AllSettingSpecs]，
 * 这里仅转调既有设置单元，避免与 AllSettings 重复声明同一键。
 */
object UpgradePrefs {
    /**
     * 上次检查更新的时间戳
     */
    var lastUpgradeCheck: Long
        get() = AllSettings.lastUpgradeCheck.getValue()
        set(value) {
            AllSettings.lastUpgradeCheck.save(value)
        }

    /**
     * 用户选择忽略的更新版本号（未设置时为 null，对应存储中不存在该键）
     */
    var lastIgnoredVersion: Int?
        get() = AllSettings.lastIgnoredVersion.getValue()
        set(value) {
            AllSettings.lastIgnoredVersion.save(value)
        }
}
