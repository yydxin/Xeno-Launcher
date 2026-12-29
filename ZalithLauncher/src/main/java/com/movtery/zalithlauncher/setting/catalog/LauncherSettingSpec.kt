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

import android.os.Parcelable
import androidx.compose.ui.geometry.Offset
import com.movtery.zalithlauncher.setting.unit.AbstractSettingUnit
import com.movtery.zalithlauncher.setting.unit.BooleanSettingUnit
import com.movtery.zalithlauncher.setting.unit.DEFAULT_FLOAT_RANGE
import com.movtery.zalithlauncher.setting.unit.DEFAULT_INT_RANGE
import com.movtery.zalithlauncher.setting.unit.DEFAULT_LONG_RANGE
import com.movtery.zalithlauncher.setting.unit.EnumSettingUnit
import com.movtery.zalithlauncher.setting.unit.FloatSettingUnit
import com.movtery.zalithlauncher.setting.unit.IntSettingUnit
import com.movtery.zalithlauncher.setting.unit.LongSettingUnit
import com.movtery.zalithlauncher.setting.unit.NullableIntSettingUnit
import com.movtery.zalithlauncher.setting.unit.OffsetSettingUnit
import com.movtery.zalithlauncher.setting.unit.ParcelableSettingUnit
import com.movtery.zalithlauncher.setting.unit.StringListSettingUnit
import com.movtery.zalithlauncher.setting.unit.StringSettingUnit

/**
 * 主存储（launcherMMKV）设置项定义。
 *
 * 每个 spec 只有一个懒创建的状态单元实例；既有的 `GameSettings` 等对象通过
 * [com.movtery.zalithlauncher.setting.SettingsRegistry.register] 绑定同一个实例，
 * 因此调用方与刷新逻辑看到的状态与重构前完全一致。
 */
sealed class LauncherSettingSpec<V, U : AbstractSettingUnit<V>>(
    final override val owner: String,
    final override val key: String,
    final override val type: SettingValueType,
    val defaultValue: V,
    final override val page: SettingsPage,
    final override val description: String,
    final override val rangeText: String? = null,
    final override val legacyKeys: List<String> = emptyList(),
    final override val note: String = ""
) : SettingDescriptor {
    final override val storage: String get() = SettingStorageId.LAUNCHER
    final override val defaultValueText: String get() = defaultValue.toSettingText()

    abstract fun createUnit(): U

    val unit: U by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { createUnit() }
}

class BooleanSpec(
    owner: String,
    key: String,
    defaultValue: Boolean,
    page: SettingsPage,
    description: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<Boolean, BooleanSettingUnit>(
    owner, key, SettingValueType.BOOLEAN, defaultValue, page, description,
    legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): BooleanSettingUnit = BooleanSettingUnit(key, defaultValue)
}

class IntSpec(
    owner: String,
    key: String,
    defaultValue: Int,
    page: SettingsPage,
    description: String,
    val valueRange: IntRange = DEFAULT_INT_RANGE,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<Int, IntSettingUnit>(
    owner, key, SettingValueType.INT, defaultValue, page, description,
    rangeText = valueRange.toString(), legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): IntSettingUnit = IntSettingUnit(key, defaultValue, valueRange)
}

class NullableIntSpec(
    owner: String,
    key: String,
    defaultValue: Int?,
    page: SettingsPage,
    description: String,
    val valueRange: IntRange = DEFAULT_INT_RANGE,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<Int?, NullableIntSettingUnit>(
    owner, key, SettingValueType.NULLABLE_INT, defaultValue, page, description,
    rangeText = valueRange.toString(), legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): NullableIntSettingUnit = NullableIntSettingUnit(key, defaultValue, valueRange)
}

class FloatSpec(
    owner: String,
    key: String,
    defaultValue: Float,
    page: SettingsPage,
    description: String,
    val valueRange: ClosedFloatingPointRange<Float> = DEFAULT_FLOAT_RANGE,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<Float, FloatSettingUnit>(
    owner, key, SettingValueType.FLOAT, defaultValue, page, description,
    rangeText = valueRange.toString(), legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): FloatSettingUnit = FloatSettingUnit(key, defaultValue, valueRange)
}

class LongSpec(
    owner: String,
    key: String,
    defaultValue: Long,
    page: SettingsPage,
    description: String,
    val valueRange: LongRange = DEFAULT_LONG_RANGE,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<Long, LongSettingUnit>(
    owner, key, SettingValueType.LONG, defaultValue, page, description,
    rangeText = valueRange.toString(), legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): LongSettingUnit = LongSettingUnit(key, defaultValue, valueRange)
}

class StringSpec(
    owner: String,
    key: String,
    defaultValue: String,
    page: SettingsPage,
    description: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<String, StringSettingUnit>(
    owner, key, SettingValueType.STRING, defaultValue, page, description,
    legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): StringSettingUnit = StringSettingUnit(key, defaultValue)
}

class StringListSpec(
    owner: String,
    key: String,
    defaultValue: List<String>,
    page: SettingsPage,
    description: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<List<String>, StringListSettingUnit>(
    owner, key, SettingValueType.STRING_LIST, defaultValue, page, description,
    legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): StringListSettingUnit = StringListSettingUnit(key, defaultValue)
}

class OffsetSpec(
    owner: String,
    key: String,
    defaultValue: Offset,
    page: SettingsPage,
    description: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<Offset, OffsetSettingUnit>(
    owner, key, SettingValueType.OFFSET, defaultValue, page, description,
    legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): OffsetSettingUnit = OffsetSettingUnit(key, defaultValue)
}

class EnumSpec<E : Enum<E>>(
    owner: String,
    key: String,
    defaultValue: E,
    page: SettingsPage,
    description: String,
    private val enumParser: (String) -> E?,
    private val legacyNames: Map<String, E> = emptyMap(),
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<E, EnumSettingUnit<E>>(
    owner, key, SettingValueType.ENUM, defaultValue, page, description,
    legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): EnumSettingUnit<E> =
        EnumSettingUnit(key, defaultValue) { raw -> enumParser(raw) ?: legacyNames[raw] }
}

inline fun <reified E : Enum<E>> enumSpec(
    owner: String,
    key: String,
    defaultValue: E,
    page: SettingsPage,
    description: String,
    legacyNames: Map<String, E> = emptyMap(),
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): EnumSpec<E> = EnumSpec(
    owner = owner,
    key = key,
    defaultValue = defaultValue,
    page = page,
    description = description,
    enumParser = { raw -> enumValues<E>().firstOrNull { it.name == raw } },
    legacyNames = legacyNames,
    legacyKeys = legacyKeys,
    note = note
)

class ParcelableSpec<E : Parcelable>(
    owner: String,
    key: String,
    defaultValue: E,
    page: SettingsPage,
    description: String,
    private val valueClass: Class<E>,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : LauncherSettingSpec<E, ParcelableSettingUnit<E>>(
    owner, key, SettingValueType.PARCELABLE, defaultValue, page, description,
    legacyKeys = legacyKeys, note = note
) {
    override fun createUnit(): ParcelableSettingUnit<E> =
        ParcelableSettingUnit(key, defaultValue, valueClass)
}

inline fun <reified E : Parcelable> parcelableSpec(
    owner: String,
    key: String,
    defaultValue: E,
    page: SettingsPage,
    description: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): ParcelableSpec<E> = ParcelableSpec(
    owner = owner,
    key = key,
    defaultValue = defaultValue,
    page = page,
    description = description,
    valueClass = E::class.java,
    legacyKeys = legacyKeys,
    note = note
)

fun booleanSpec(
    owner: String,
    key: String,
    defaultValue: Boolean,
    page: SettingsPage,
    description: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): BooleanSpec = BooleanSpec(owner, key, defaultValue, page, description, legacyKeys, note)

fun intSpec(
    owner: String,
    key: String,
    defaultValue: Int,
    page: SettingsPage,
    description: String,
    valueRange: IntRange = DEFAULT_INT_RANGE,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): IntSpec = IntSpec(owner, key, defaultValue, page, description, valueRange, legacyKeys, note)

fun nullableIntSpec(
    owner: String,
    key: String,
    defaultValue: Int?,
    page: SettingsPage,
    description: String,
    valueRange: IntRange = DEFAULT_INT_RANGE,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): NullableIntSpec = NullableIntSpec(owner, key, defaultValue, page, description, valueRange, legacyKeys, note)

fun floatSpec(
    owner: String,
    key: String,
    defaultValue: Float,
    page: SettingsPage,
    description: String,
    valueRange: ClosedFloatingPointRange<Float> = DEFAULT_FLOAT_RANGE,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): FloatSpec = FloatSpec(owner, key, defaultValue, page, description, valueRange, legacyKeys, note)

fun longSpec(
    owner: String,
    key: String,
    defaultValue: Long,
    page: SettingsPage,
    description: String,
    valueRange: LongRange = DEFAULT_LONG_RANGE,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): LongSpec = LongSpec(owner, key, defaultValue, page, description, valueRange, legacyKeys, note)

fun stringSpec(
    owner: String,
    key: String,
    defaultValue: String,
    page: SettingsPage,
    description: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): StringSpec = StringSpec(owner, key, defaultValue, page, description, legacyKeys, note)

fun stringListSpec(
    owner: String,
    key: String,
    defaultValue: List<String>,
    page: SettingsPage,
    description: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): StringListSpec = StringListSpec(owner, key, defaultValue, page, description, legacyKeys, note)

fun offsetSpec(
    owner: String,
    key: String,
    defaultValue: Offset,
    page: SettingsPage,
    description: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
): OffsetSpec = OffsetSpec(owner, key, defaultValue, page, description, legacyKeys, note)
