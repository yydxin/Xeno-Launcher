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

package com.movtery.zalithlauncher.viewmodel

import com.movtery.layer_controller.data.ButtonStyle
import com.movtery.layer_controller.data.JoystickStyle
import com.movtery.layer_controller.data.cloneNew
import com.movtery.layer_controller.observable.ObservableButtonStyle
import com.movtery.layer_controller.observable.ObservableJoystickStyle
import com.movtery.zalithlauncher.game.control.CabinetStyleItem
import com.movtery.zalithlauncher.ui.screens.main.control_editor.EditorOperation
import com.movtery.zalithlauncher.ui.screens.main.control_editor.style_cabinet.OpenCabinetSource

/**
 * 将控件外观样式收藏到样式收藏柜
 * 已收藏同 uuid 样式时转入冲突处理
 */
fun EditorViewModel.favoriteStyle(style: ObservableButtonStyle, onResult: (Boolean) -> Unit) {
    if (styleCabinet.exists(isJoystick = false, uuid = style.uuid)) {
        editorOperation = EditorOperation.FavoriteButtonStyleConflict(style)
    } else {
        performFavorite(style.pack(), independent = false, onResult)
    }
}

/**
 * 将摇杆样式收藏到样式收藏柜
 * 已收藏同 uuid 样式时转入冲突处理
 */
fun EditorViewModel.favoriteJoystickStyle(style: ObservableJoystickStyle, onResult: (Boolean) -> Unit) {
    if (styleCabinet.exists(isJoystick = true, uuid = style.uuid)) {
        editorOperation = EditorOperation.FavoriteJoystickStyleConflict(style)
    } else {
        performFavorite(style.pack(), independent = false, onResult)
    }
}

/**
 * 处理收藏冲突
 * @param independent 为 true 时生成新 uuid 作为独立收藏，否则覆盖现有
 */
fun EditorViewModel.resolveFavoriteConflict(
    independent: Boolean,
    onResult: (Boolean) -> Unit
) {
    when (val operation = editorOperation) {
        is EditorOperation.FavoriteButtonStyleConflict -> {
            performFavorite(operation.style.pack(), independent, onResult)
            editorOperation = EditorOperation.OpenStyleList
        }
        is EditorOperation.FavoriteJoystickStyleConflict -> {
            performFavorite(operation.style.pack(), independent, onResult)
            editorOperation = EditorOperation.OpenJoystickStyleList
        }
        else -> {}
    }
}

/**
 * 取消收藏冲突处理，直接回到来源的样式列表
 */
fun EditorViewModel.cancelFavoriteConflict() {
    when (editorOperation) {
        is EditorOperation.FavoriteButtonStyleConflict -> editorOperation = EditorOperation.OpenStyleList
        is EditorOperation.FavoriteJoystickStyleConflict -> editorOperation = EditorOperation.OpenJoystickStyleList
        else -> {}
    }
}

/**
 * 打开样式收藏柜
 * @param source 来源
 */
fun EditorViewModel.openStyleCabinet(source: OpenCabinetSource) {
    editorOperation = EditorOperation.OpenStyleCabinet(source)
}

/**
 * 关闭样式收藏柜，返回打开它的样式列表
 */
fun EditorViewModel.closeStyleCabinet() {
    val source = (editorOperation as? EditorOperation.OpenStyleCabinet)?.source
    val back = when (source) {
        OpenCabinetSource.ControlStyle -> EditorOperation.OpenStyleList
        OpenCabinetSource.JoystickStyle -> EditorOperation.OpenJoystickStyleList
        else -> EditorOperation.None
    }
    editorOperation = back
}

/**
 * 编辑收藏柜中的一个样式项
 */
fun EditorViewModel.editCabinetItem(item: CabinetStyleItem) {
    val source = (editorOperation as? EditorOperation.OpenStyleCabinet)?.source ?: OpenCabinetSource.Menu
    editorOperation = when (item) {
        is CabinetStyleItem.Button -> EditorOperation.EditCabinetButtonStyle(item, source)
        is CabinetStyleItem.Joystick -> EditorOperation.EditCabinetJoystickStyle(item, source)
    }
}

/**
 * 删除一个收藏项
 */
fun EditorViewModel.deleteCabinetItem(item: CabinetStyleItem) {
    styleCabinet.delete(item)
}

/**
 * 将柜内样式加入当前控制布局
 * 布局内已存在同 uuid 样式时转入冲突处理对话框
 * @param onAdded 成功加入后的回调
 */
fun EditorViewModel.addCabinetStyleToLayout(item: CabinetStyleItem, onAdded: () -> Unit) {
    val source = (editorOperation as? EditorOperation.OpenStyleCabinet)?.source ?: OpenCabinetSource.Menu
    when (item) {
        is CabinetStyleItem.Button -> {
            if (observableLayout.styles.value.any { it.uuid == item.style.uuid }) {
                editorOperation = EditorOperation.AddToLayoutButtonStyleConflict(item, source)
            } else {
                observableLayout.addStyle(item.style.pack())
                onAdded()
            }
        }
        is CabinetStyleItem.Joystick -> {
            if (observableLayout.joystickStyles.value.any { it.uuid == item.style.uuid }) {
                editorOperation = EditorOperation.AddToLayoutJoystickStyleConflict(item, source)
            } else {
                observableLayout.addJoystickStyle(item.style.pack())
                onAdded()
            }
        }
    }
}

/**
 * 处理加入布局冲突
 * @param overwrite 为 true 时以柜内样式覆盖布局内同 uuid 样式，
 *                  为 false 时创建新的样式
 */
fun EditorViewModel.resolveAddToLayoutConflict(overwrite: Boolean) {
    when (val operation = editorOperation) {
        is EditorOperation.AddToLayoutButtonStyleConflict -> {
            if (overwrite) {
                observableLayout.replaceStyle(operation.item.style.pack())
            } else {
                observableLayout.addStyle(operation.item.style.pack().cloneNew())
            }
            editorOperation = EditorOperation.OpenStyleCabinet(operation.source)
        }
        is EditorOperation.AddToLayoutJoystickStyleConflict -> {
            if (overwrite) {
                observableLayout.replaceJoystickStyle(operation.item.style.pack())
            } else {
                observableLayout.addJoystickStyle(operation.item.style.pack().cloneNew())
            }
            editorOperation = EditorOperation.OpenStyleCabinet(operation.source)
        }
        else -> {}
    }
}

/**
 * 取消加入布局冲突处理，直接回到样式收藏柜
 */
fun EditorViewModel.cancelAddToLayoutConflict() {
    val source = when (val operation = editorOperation) {
        is EditorOperation.AddToLayoutButtonStyleConflict -> operation.source
        is EditorOperation.AddToLayoutJoystickStyleConflict -> operation.source
        else -> return
    }
    editorOperation = EditorOperation.OpenStyleCabinet(source)
}

/**
 * 关闭柜内样式编辑器，返回样式收藏柜
 */
fun EditorViewModel.closeCabinetEdit(item: CabinetStyleItem, source: OpenCabinetSource) {
    styleCabinet.save(item) // 立即保存编辑结果
    editorOperation = EditorOperation.OpenStyleCabinet(source)
}

/**
 * 关闭控件外观样式编辑器，并按来源分派后续状态
 */
fun EditorViewModel.closeButtonStyleEdit() {
    when (val operation = editorOperation) {
        is EditorOperation.EditCabinetButtonStyle -> {
            closeCabinetEdit(operation.item, operation.source)
        }
        is EditorOperation.EditButtonStyle -> {
            editorOperation = EditorOperation.None
        }
        else -> {}
    }
}

/**
 * 关闭摇杆样式编辑器，并按来源分派后续状态
 */
fun EditorViewModel.closeJoystickStyleEdit() {
    when (val operation = editorOperation) {
        is EditorOperation.EditCabinetJoystickStyle -> {
            closeCabinetEdit(operation.item, operation.source)
        }
        is EditorOperation.EditJoystickStyle -> {
            editorOperation = EditorOperation.None
        }
        else -> {}
    }
}

/**
 * 保存柜内样式当前的编辑结果
 */
fun EditorViewModel.saveCabinetItem(item: CabinetStyleItem) {
    styleCabinet.save(item)
}

/**
 * 执行一次样式收藏写入
 * @param independent 为 true 时生成新 uuid 作为独立收藏，否则同 uuid 覆盖
 */
private fun EditorViewModel.performFavorite(style: ButtonStyle, independent: Boolean, onResult: (Boolean) -> Unit) {
    val data = if (independent) style.cloneNew() else style
    styleCabinet.favorite(data, onResult)
}

private fun EditorViewModel.performFavorite(style: JoystickStyle, independent: Boolean, onResult: (Boolean) -> Unit) {
    val data = if (independent) style.cloneNew() else style
    styleCabinet.favorite(data, onResult)
}
