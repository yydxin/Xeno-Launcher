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

package com.movtery.zalithlauncher.terracotta

import com.movtery.zalithlauncher.setting.AllSettings

/**
 * 陶瓦联机偏好入口。
 *
 * 键名与默认值统一登记在 [com.movtery.zalithlauncher.setting.catalog.AllSettingSpecs]，
 * 这里仅转调既有设置单元，保持原有属性读写方式与存储位置不变。
 */
object TerracottaPrefs {
    /**
     * 玩家已阅读的联机公告版本号
     */
    var noticeVersion: Int
        get() = AllSettings.terracottaNoticeVer.getValue()
        set(value) {
            AllSettings.terracottaNoticeVer.save(value)
        }
}
