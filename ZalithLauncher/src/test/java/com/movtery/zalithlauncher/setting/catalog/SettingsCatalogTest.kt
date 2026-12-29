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

import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.ControlSettings
import com.movtery.zalithlauncher.setting.GameSettings
import com.movtery.zalithlauncher.setting.GameUiSettings
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.setting.MiscSettings
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.setting.SettingsRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 设置注册表完整性测试。
 *
 * 基准清单 settings-registry-golden.tsv 从重构前源码逐项提取，
 * 用于确保 key、默认值、类型与取值范围没有任何变化。
 */
class SettingsCatalogTest {
    private data class Row(
        val owner: String,
        val storage: String,
        val key: String,
        val type: String,
        val defaultText: String,
        val rangeText: String?
    )

    private fun loadGolden(): List<Row> {
        val stream = SettingsCatalogTest::class.java.getResourceAsStream("/settings-registry-golden.tsv")
            ?: error("缺少基准清单 settings-registry-golden.tsv")
        return stream.bufferedReader().useLines { lines ->
            lines.filter { it.isNotBlank() && !it.startsWith("#") }
                .map { line ->
                    val parts = line.split('\t')
                    assertEquals("基准清单列数错误: $line", 6, parts.size)
                    Row(
                        owner = parts[0],
                        storage = parts[1],
                        key = parts[2],
                        type = parts[3],
                        defaultText = parts[4],
                        rangeText = parts[5].ifEmpty { null }
                    )
                }
                .toList()
        }
    }

    @Test
    fun registryMatchesPreRefactorManifest() {
        val golden = loadGolden()
        assertEquals("基准清单数量", 216, golden.size)

        val byOwner = SettingsCatalog.all.associateBy { it.owner }
        assertEquals("注册表 owner 不应重复", SettingsCatalog.all.size, byOwner.size)
        assertEquals("注册表项数与基准清单一致", golden.size, SettingsCatalog.all.size)

        golden.forEach { row ->
            val spec = byOwner[row.owner]
            assertNotNull("注册表缺少 ${row.owner}", spec)
            spec!!
            assertEquals("${row.owner} storage", row.storage, spec.storage)
            assertEquals("${row.owner} key", row.key, spec.key)
            assertEquals("${row.owner} type", row.type, spec.type.name)
            if (!row.defaultText.startsWith("@library")) {
                assertEquals("${row.owner} 默认值", row.defaultText, spec.defaultValueText)
            }
            assertEquals("${row.owner} 取值范围", row.rangeText, spec.rangeText)
            assertSame("${row.owner} 索引应命中同一实例", spec, SettingsCatalog.find(row.storage, row.key))
        }
    }

    @Test
    fun keysAreUniquePerStorage() {
        val duplicates = SettingsCatalog.duplicateEntries()
        assertTrue("存在重复的设置键: ${duplicates.map { it.storage + "/" + it.key + "(" + it.owner + ")" }}", duplicates.isEmpty())

        val seen = mutableSetOf<String>()
        SettingsCatalog.all.forEach { spec ->
            assertTrue(
                "owner 重复: ${spec.owner}",
                seen.add(spec.storage + "\u0000" + spec.key)
            )
        }
    }

    @Test
    fun everyLauncherSpecIsBoundExactlyOnce() {
        val registries: List<Pair<String, SettingsRegistry>> = listOf(
            "AllSettings" to AllSettings,
            "GameSettings" to GameSettings,
            "RendererSettings" to RendererSettings,
            "GameUiSettings" to GameUiSettings,
            "LauncherSettings" to LauncherSettings,
            "MiscSettings" to MiscSettings,
            "ControlSettings" to ControlSettings
        )
        val bound = registries.flatMap { (name, registry) ->
            registry.boundSpecs.map { spec ->
                assertTrue(
                    "设置项 ${spec.owner} 被绑定到了错误的分组 $name",
                    spec.owner.startsWith("$name.")
                )
                spec
            }
        }
        assertEquals("主存储设置项数量", 165, SettingsCatalog.launcherSpecs.size)
        assertEquals("每个主存储设置项必须恰好绑定一次", SettingsCatalog.launcherSpecs.size, bound.size)
        assertEquals(
            "绑定集合与注册表一致",
            SettingsCatalog.launcherSpecs.map { it.owner }.toSet(),
            bound.map { it.owner }.toSet()
        )
        bound.forEach { spec ->
            assertSame("绑定必须使用注册表中的同一规格实例", spec, bound.first { it === spec })
            assertSame("单元实例必须唯一", spec.unit, spec.unit)
            assertFalse("测试阶段不应触发存储读取", spec.unit.isMaterialized)
        }
    }

    @Test
    fun legacyAliasKeysStayOnOriginalKeys() {
        assertEquals("glassScopeBottomBar", AllSettings.glassScopeSideBar.key)
        assertEquals(listOf("glassScopeBottomBar"), SettingsCatalog.require(SettingStorageId.LAUNCHER, "glassScopeBottomBar").legacyKeys)
        assertEquals("assetPlatformSource", LauncherSettings.addonPlatformSource.key)
        assertEquals(listOf("assetPlatformSource"), SettingsCatalog.require(SettingStorageId.LAUNCHER, "assetPlatformSource").legacyKeys)
        assertEquals(
            "旧键名只登记为同一项的 key，不应再出现第二个别名项",
            "AllSettings.glassScopeSideBar",
            SettingsCatalog.require(SettingStorageId.LAUNCHER, "glassScopeBottomBar").owner
        )
    }

    @Test
    fun pageLookupCoversEveryEntry() {
        val paged = SettingsPage.entries.sumOf { SettingsCatalog.byPage(it).size }
        assertEquals(SettingsCatalog.all.size, paged)
        assertTrue("存在内部状态项", SettingsCatalog.byPage(SettingsPage.INTERNAL).isNotEmpty())
        assertTrue("存在用户可见设置项", SettingsCatalog.all.any { it.isUserFacing })
        assertTrue(
            "外部存储项也必须登记归属页面",
            SettingsCatalog.externalSpecs.all { it.page in SettingsPage.entries }
        )
    }
}
