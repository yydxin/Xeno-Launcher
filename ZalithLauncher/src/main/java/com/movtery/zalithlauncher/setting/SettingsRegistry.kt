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

package com.movtery.zalithlauncher.setting

import com.movtery.zalithlauncher.setting.catalog.LauncherSettingSpec
import com.movtery.zalithlauncher.setting.unit.AbstractSettingUnit

/**
 * 设置分组绑定基类。
 *
 * 设置项本身不再在这里声明：key、默认值、类型与所属页面统一来自
 * [com.movtery.zalithlauncher.setting.catalog.SettingsCatalog]，
 * 这里只收集已绑定的单元，供 [loadAllSettings] 的 reloadAll 刷新使用。
 */
abstract class SettingsRegistry {
    private val boundUnits = mutableListOf<AbstractSettingUnit<*>>()
    private val boundSpecList = mutableListOf<LauncherSettingSpec<*, *>>()

    /** 本分组已绑定的设置规格（供注册表完整性单测核对）。 */
    val boundSpecs: List<LauncherSettingSpec<*, *>> get() = boundSpecList

    fun reloadAll() = boundUnits.forEach { unit ->
        if (unit.isMaterialized) unit.init()
    }

    protected fun <V, U : AbstractSettingUnit<V>> register(spec: LauncherSettingSpec<V, U>): U {
        require(boundSpecList.none { it === spec }) {
            "设置项 ${spec.owner} 被重复绑定"
        }
        val unit = spec.unit
        boundUnits.add(unit)
        boundSpecList.add(spec)
        return unit
    }
}
