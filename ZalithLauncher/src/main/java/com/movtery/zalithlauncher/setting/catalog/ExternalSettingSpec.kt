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

import android.content.Context
import android.content.SharedPreferences
import com.tencent.mmkv.MMKV

/**
 * 非主存储（独立 MMKV 或 SharedPreferences）中的设置项定义。
 *
 * 这些设置项沿用原有独立存储与同步读写 API，不改成 StateFlow，
 * 以免影响跨进程可见性或原有“每次直读”的语义；注册表只负责集中元数据，
 * 原来的封装对象（FmConfig、NoteWeaverConfig 等）委托到这里读写。
 */
sealed class MmkvSettingSpec<V>(
    final override val owner: String,
    final override val key: String,
    private val storageId: String,
    final override val type: SettingValueType,
    val defaultValue: V,
    final override val page: SettingsPage,
    final override val description: String,
    private val storeProvider: () -> MMKV,
    final override val rangeText: String? = null,
    final override val legacyKeys: List<String> = emptyList(),
    final override val note: String = ""
) : SettingDescriptor {
    final override val storage: String get() = storageId
    final override val defaultValueText: String get() = defaultValue.toSettingText()

    protected val mmkv: MMKV by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { storeProvider() }

    abstract fun read(): V

    abstract fun write(value: V)
}

class MmkvBooleanSpec(
    owner: String,
    key: String,
    defaultValue: Boolean,
    page: SettingsPage,
    description: String,
    storeProvider: () -> MMKV,
    storageId: String = SettingStorageId.LAUNCHER,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : MmkvSettingSpec<Boolean>(
    owner, key, storageId, SettingValueType.BOOLEAN, defaultValue, page, description,
    storeProvider, legacyKeys = legacyKeys, note = note
) {
    override fun read(): Boolean = mmkv.decodeBool(key, defaultValue)

    override fun write(value: Boolean) {
        mmkv.putBoolean(key, value)
    }
}

class MmkvIntSpec(
    owner: String,
    key: String,
    defaultValue: Int,
    page: SettingsPage,
    description: String,
    storeProvider: () -> MMKV,
    storageId: String = SettingStorageId.LAUNCHER,
    rangeText: String? = null,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : MmkvSettingSpec<Int>(
    owner, key, storageId, SettingValueType.INT, defaultValue, page, description,
    storeProvider, rangeText = rangeText, legacyKeys = legacyKeys, note = note
) {
    override fun read(): Int = mmkv.getInt(key, defaultValue)

    override fun write(value: Int) {
        mmkv.putInt(key, value)
    }
}

class MmkvFloatSpec(
    owner: String,
    key: String,
    defaultValue: Float,
    page: SettingsPage,
    description: String,
    storeProvider: () -> MMKV,
    storageId: String = SettingStorageId.LAUNCHER,
    rangeText: String? = null,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : MmkvSettingSpec<Float>(
    owner, key, storageId, SettingValueType.FLOAT, defaultValue, page, description,
    storeProvider, rangeText = rangeText, legacyKeys = legacyKeys, note = note
) {
    override fun read(): Float = mmkv.decodeFloat(key, defaultValue)

    override fun write(value: Float) {
        mmkv.putFloat(key, value)
    }
}

class MmkvStringSpec(
    owner: String,
    key: String,
    defaultValue: String,
    page: SettingsPage,
    description: String,
    storeProvider: () -> MMKV,
    storageId: String = SettingStorageId.LAUNCHER,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : MmkvSettingSpec<String>(
    owner, key, storageId, SettingValueType.STRING, defaultValue, page, description,
    storeProvider, legacyKeys = legacyKeys, note = note
) {
    override fun read(): String = mmkv.decodeString(key, defaultValue) ?: defaultValue

    override fun write(value: String) {
        mmkv.putString(key, value)
    }
}

class MmkvNullableStringSpec(
    owner: String,
    key: String,
    defaultValue: String?,
    page: SettingsPage,
    description: String,
    storeProvider: () -> MMKV,
    storageId: String = SettingStorageId.LAUNCHER,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : MmkvSettingSpec<String?>(
    owner, key, storageId, SettingValueType.STRING, defaultValue, page, description,
    storeProvider, legacyKeys = legacyKeys, note = note
) {
    override fun read(): String? = mmkv.getString(key, defaultValue)

    override fun write(value: String?) {
        if (value == null) {
            mmkv.remove(key)
        } else {
            mmkv.putString(key, value)
        }
    }
}

/** SharedPreferences 设置项。读取自带坏数据自愈，与 MusicPlayerController 原有逻辑一致。 */
sealed class PrefsSettingSpec<V>(
    final override val owner: String,
    final override val key: String,
    private val prefsName: String,
    final override val type: SettingValueType,
    val defaultValue: V,
    final override val page: SettingsPage,
    final override val description: String,
    final override val rangeText: String? = null,
    final override val legacyKeys: List<String> = emptyList(),
    final override val note: String = ""
) : SettingDescriptor {
    final override val storage: String get() = "shared_prefs:$prefsName"
    final override val defaultValueText: String get() = defaultValue.toSettingText()

    fun read(context: Context): V = readFrom(open(context))

    fun write(context: Context, value: V) = writeTo(open(context), value)

    protected fun open(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    protected abstract fun readFrom(prefs: SharedPreferences): V

    protected abstract fun writeTo(prefs: SharedPreferences, value: V)
}

class PrefsStringSpec(
    owner: String,
    key: String,
    defaultValue: String,
    page: SettingsPage,
    description: String,
    prefsName: String = SettingStorageId.MUSIC_PREFS,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : PrefsSettingSpec<String>(
    owner, key, prefsName, SettingValueType.STRING, defaultValue, page, description,
    legacyKeys = legacyKeys, note = note
) {
    override fun readFrom(prefs: SharedPreferences): String = try {
        prefs.getString(key, null) ?: defaultValue
    } catch (e: ClassCastException) {
        runCatching { prefs.edit().remove(key).apply() }
        defaultValue
    }

    override fun writeTo(prefs: SharedPreferences, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}

class PrefsBooleanSpec(
    owner: String,
    key: String,
    defaultValue: Boolean,
    page: SettingsPage,
    description: String,
    prefsName: String = SettingStorageId.MUSIC_PREFS,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : PrefsSettingSpec<Boolean>(
    owner, key, prefsName, SettingValueType.BOOLEAN, defaultValue, page, description,
    legacyKeys = legacyKeys, note = note
) {
    override fun readFrom(prefs: SharedPreferences): Boolean = try {
        prefs.getBoolean(key, defaultValue)
    } catch (e: ClassCastException) {
        runCatching { prefs.edit().remove(key).apply() }
        defaultValue
    }

    override fun writeTo(prefs: SharedPreferences, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }
}

class PrefsFloatSpec(
    owner: String,
    key: String,
    defaultValue: Float,
    page: SettingsPage,
    description: String,
    prefsName: String = SettingStorageId.MUSIC_PREFS,
    rangeText: String? = null,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : PrefsSettingSpec<Float>(
    owner, key, prefsName, SettingValueType.FLOAT, defaultValue, page, description,
    rangeText = rangeText, legacyKeys = legacyKeys, note = note
) {
    override fun readFrom(prefs: SharedPreferences): Float = try {
        prefs.getFloat(key, defaultValue)
    } catch (e: ClassCastException) {
        runCatching { prefs.edit().remove(key).apply() }
        defaultValue
    }

    override fun writeTo(prefs: SharedPreferences, value: Float) {
        prefs.edit().putFloat(key, value).apply()
    }
}

class PrefsNullableStringSpec(
    owner: String,
    key: String,
    defaultValue: String?,
    page: SettingsPage,
    description: String,
    prefsName: String,
    legacyKeys: List<String> = emptyList(),
    note: String = ""
) : PrefsSettingSpec<String?>(
    owner, key, prefsName, SettingValueType.STRING, defaultValue, page, description,
    legacyKeys = legacyKeys, note = note
) {
    override fun readFrom(prefs: SharedPreferences): String? = prefs.getString(key, defaultValue)

    override fun writeTo(prefs: SharedPreferences, value: String?) {
        prefs.edit().putString(key, value).apply()
    }
}
