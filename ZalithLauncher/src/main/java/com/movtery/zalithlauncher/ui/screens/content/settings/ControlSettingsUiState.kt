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
package com.movtery.zalithlauncher.ui.screens.content.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 实体按键呼出输入法的绑定操作状态 */
sealed interface PhysicalKeyOperation {
    data object None : PhysicalKeyOperation
    data object Bind : PhysicalKeyOperation
}

/** 鼠标热点卡片的操作状态（重置提醒/重置/变更热点） */
sealed interface MousePointerOperation {
    data object None : MousePointerOperation
    /** 重置鼠标指针前的提醒 */
    data object PreReset : MousePointerOperation
    /** 重置鼠标指针 */
    data object Reset : MousePointerOperation
    /** 变更鼠标热点 */
    data object Hotspot : MousePointerOperation
}

/**
 * 控制设置页的瞬态 UI 状态持有者。
 *
 * 只保存每张控制卡片当前的操作状态与事件入口，Composable 只负责渲染和转发：
 * 页面进入时 `remember` 一次，生命周期与页面一致。
 */
class ControlSettingsUiState {
    var physicalKeyOperation by mutableStateOf<PhysicalKeyOperation>(PhysicalKeyOperation.None)
        private set

    var arrowMouseOperation by mutableStateOf<MousePointerOperation>(MousePointerOperation.None)
        private set
    var linkMouseOperation by mutableStateOf<MousePointerOperation>(MousePointerOperation.None)
        private set
    var iBeamMouseOperation by mutableStateOf<MousePointerOperation>(MousePointerOperation.None)
        private set
    var crossHairMouseOperation by mutableStateOf<MousePointerOperation>(MousePointerOperation.None)
        private set
    var resizeNSMouseOperation by mutableStateOf<MousePointerOperation>(MousePointerOperation.None)
        private set
    var resizeEWMouseOperation by mutableStateOf<MousePointerOperation>(MousePointerOperation.None)
        private set
    var resizeAllMouseOperation by mutableStateOf<MousePointerOperation>(MousePointerOperation.None)
        private set
    var notAllowedMouseOperation by mutableStateOf<MousePointerOperation>(MousePointerOperation.None)
        private set

    fun requestPhysicalKeyBind() {
        physicalKeyOperation = PhysicalKeyOperation.Bind
    }

    fun onPhysicalKeyOperationChange(operation: PhysicalKeyOperation) {
        physicalKeyOperation = operation
    }

    fun onArrowMouseOperationChange(operation: MousePointerOperation) {
        arrowMouseOperation = operation
    }

    fun onLinkMouseOperationChange(operation: MousePointerOperation) {
        linkMouseOperation = operation
    }

    fun onIBeamMouseOperationChange(operation: MousePointerOperation) {
        iBeamMouseOperation = operation
    }

    fun onCrossHairMouseOperationChange(operation: MousePointerOperation) {
        crossHairMouseOperation = operation
    }

    fun onResizeNSMouseOperationChange(operation: MousePointerOperation) {
        resizeNSMouseOperation = operation
    }

    fun onResizeEWMouseOperationChange(operation: MousePointerOperation) {
        resizeEWMouseOperation = operation
    }

    fun onResizeAllMouseOperationChange(operation: MousePointerOperation) {
        resizeAllMouseOperation = operation
    }

    fun onNotAllowedMouseOperationChange(operation: MousePointerOperation) {
        notAllowedMouseOperation = operation
    }
}
