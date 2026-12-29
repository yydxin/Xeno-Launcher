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
package com.movtery.zalithlauncher.filemanager.ui.dialogs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.filemanager.logic.compress.CompressFormat
import com.movtery.zalithlauncher.filemanager.logic.compress.CompressMethod
import com.movtery.zalithlauncher.filemanager.logic.compress.CompressOptions

/**
 * 压缩设置对话框的 UI 状态持有者。
 *
 * 输入、格式联动、密码一致性与压缩参数构造全部移到这里；
 * Composable 只负责渲染控件并把用户操作转发给本对象。
 */
class FmCompressDialogState(defaultName: String) {
    var name by mutableStateOf(defaultName)
        private set
    var format by mutableStateOf(CompressFormat.ZIP)
        private set
    var advanced by mutableStateOf(false)
        private set
    var level by mutableIntStateOf(5)
        private set
    var method by mutableStateOf(CompressFormat.ZIP.defaultMethod)
        private set
    var password by mutableStateOf("")
        private set
    var confirmPassword by mutableStateOf("")
        private set
    var passwordMismatch by mutableStateOf(false)
        private set

    val methods: List<CompressMethod>
        get() = when (format) {
            CompressFormat.ZIP -> CompressMethod.zipMethods
            CompressFormat.SEVEN_Z -> CompressMethod.sevenZMethods
            CompressFormat.TAR -> CompressMethod.tarMethods
        }

    fun onNameChange(value: String) {
        name = value
    }

    fun onFormatChange(newFormat: CompressFormat) {
        val baseName = baseNameWithoutSuffix(name)
        format = newFormat
        name = baseName + newFormat.suffix
        method = newFormat.defaultMethod
        if (newFormat == CompressFormat.TAR) {
            password = ""
            confirmPassword = ""
            passwordMismatch = false
        }
    }

    fun onAdvancedChange(value: Boolean) {
        advanced = value
    }

    fun onLevelChange(value: Int) {
        level = value
    }

    fun onMethodChange(value: CompressMethod) {
        method = value
    }

    fun onPasswordChange(value: String) {
        password = value
        passwordMismatch = password != confirmPassword
    }

    fun onConfirmPasswordChange(value: String) {
        confirmPassword = value
        passwordMismatch = password != confirmPassword
    }

    fun confirmEnabled(): Boolean {
        if (name.isBlank()) return false
        if (advanced && format != CompressFormat.TAR && password.isNotEmpty() && password != confirmPassword) return false
        return true
    }

    /** 按当前表单构造确认时回传的压缩选项 */
    fun buildOptions(): CompressOptions = CompressOptions(
        format = format,
        method = method,
        level = if (format == CompressFormat.TAR) null else level,
        password = if (advanced && format != CompressFormat.TAR && password.isNotEmpty()) password else null
    )

    private fun baseNameWithoutSuffix(name: String): String {
        val lower = name.lowercase()
        for (fmt in CompressFormat.entries) {
            if (lower.endsWith(fmt.suffix)) {
                return name.substring(0, name.length - fmt.suffix.length)
            }
        }
        return name
    }
}
