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
 * 全部设置项的唯一注册表。
 *
 * 这里只做汇总、索引与一致性校验；每一项的 key、默认值、类型与所属页面
 * 定义在对应的 `*Specs` 对象中且仅定义一次。页面与业务侧继续通过
 * `GameSettings` / `AllSettings` 等既有入口引用，不允许在页面内自行声明 key。
 */
object SettingsCatalog {
    /** 主存储（launcherMMKV）设置规格，顺序固定，便于生成清单与核对。 */
    val launcherSpecs: List<LauncherSettingSpec<*, *>> = buildList {
        addAll(AllSettingSpecs.all)
        addAll(GameSettingSpecs.all)
        addAll(RendererSettingSpecs.all)
        addAll(GameUiSettingSpecs.all)
        addAll(LauncherSettingSpecs.all)
        addAll(ContentSettingSpecs.all)
        addAll(ControlSettingSpecs.all)
    }

    /** 独立 MMKV / SharedPreferences 中的设置与持久化状态规格。 */
    val externalSpecs: List<SettingDescriptor> = buildList {
        addAll(FileManagerSettingSpecs.all)
        addAll(NoteWeaverSettingSpecs.all)
        addAll(MusicSettingSpecs.all)
        addAll(RuntimeStateSettingSpecs.all)
    }

    /** 全部规格。 */
    val all: List<SettingDescriptor> = launcherSpecs + externalSpecs

    private val index: Map<String, SettingDescriptor> = buildMap {
        all.forEach { spec ->
            val id = storageKey(spec.storage, spec.key)
            require(put(id, spec) == null) {
                "设置注册表存在重复定义：${spec.storage} / ${spec.key}（${spec.owner} 与 ${get(id)?.owner}）"
            }
        }
    }

    /** 按存储 + key 查询设置规格。 */
    fun find(storage: String, key: String): SettingDescriptor? = index[storageKey(storage, key)]

    /** 按存储 + key 查询设置规格，不存在时直接抛错，避免页面继续硬编码 key。 */
    fun require(storage: String, key: String): SettingDescriptor =
        find(storage, key) ?: error("设置注册表中不存在：$storage / $key")

    /** 某页面归属的全部设置项。 */
    fun byPage(page: SettingsPage): List<SettingDescriptor> = all.filter { it.page == page }

    /** 是否存在重复键（初始化时已强制校验，此方法供单测读取）。 */
    fun duplicateEntries(): List<SettingDescriptor> {
        val seen = mutableSetOf<String>()
        return all.filter { !seen.add(storageKey(it.storage, it.key)) }
    }

    private fun storageKey(storage: String, key: String) = "$storage\u0000$key"
}
