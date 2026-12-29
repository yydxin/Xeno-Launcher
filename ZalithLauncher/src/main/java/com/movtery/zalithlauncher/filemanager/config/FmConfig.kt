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

package com.movtery.zalithlauncher.filemanager.config

import com.movtery.zalithlauncher.setting.catalog.FileManagerSettingSpecs

/**
 * 文件管理器配置读取门面。
 *
 * 键名、默认值、类型与所属页面统一在 [FileManagerSettingSpecs] 中登记；
 * 存储仍为独立 MMKV `zalith_file_manager`（单进程模式），保证旧数据直接沿用。
 */
object FmConfig {
    /** 设置是否显示隐藏文件 */
    fun setShowHidden(value: Boolean) = FileManagerSettingSpecs.showHidden.write(value)

    /** 是否显示隐藏文件 */
    fun showHidden(): Boolean = FileManagerSettingSpecs.showHidden.read()

    /** 设置主列表的排序字段 */
    fun setSortField(value: String) = FileManagerSettingSpecs.sortField.write(value)

    /** 主列表排序字段 */
    fun sortField(): String = FileManagerSettingSpecs.sortField.read()

    /** 设置主列表是否升序排序 */
    fun setSortAscending(value: Boolean) = FileManagerSettingSpecs.sortAscending.write(value)

    /** 主列表是否升序排序 */
    fun sortAscending(): Boolean = FileManagerSettingSpecs.sortAscending.read()

    /** 设置主列表是否目录优先 */
    fun setFolderFirst(value: Boolean) = FileManagerSettingSpecs.folderFirst.write(value)

    /** 主列表是否目录优先 */
    fun folderFirst(): Boolean = FileManagerSettingSpecs.folderFirst.read()

    /** 设置回收站列表的排序字段 */
    fun setTrashSortField(value: String) = FileManagerSettingSpecs.trashSortField.write(value)

    /** 回收站列表排序字段 */
    fun trashSortField(): String = FileManagerSettingSpecs.trashSortField.read()

    /** 设置回收站列表是否升序排序 */
    fun setTrashSortAscending(value: Boolean) = FileManagerSettingSpecs.trashSortAscending.write(value)

    /** 回收站列表是否升序排序 */
    fun trashSortAscending(): Boolean = FileManagerSettingSpecs.trashSortAscending.read()

    /** 设置回收站列表是否目录优先 */
    fun setTrashFolderFirst(value: Boolean) = FileManagerSettingSpecs.trashFolderFirst.write(value)

    /** 回收站列表是否目录优先 */
    fun trashFolderFirst(): Boolean = FileManagerSettingSpecs.trashFolderFirst.read()

    /** 设置编辑器自动换行 */
    fun setEditorWordwrap(value: Boolean) = FileManagerSettingSpecs.editorWordwrap.write(value)

    /** 编辑器自动换行 */
    fun editorWordwrap(): Boolean = FileManagerSettingSpecs.editorWordwrap.read()

    /** 设置编辑器代码补全开关 */
    fun setEditorCompletionEnabled(value: Boolean) = FileManagerSettingSpecs.editorCompletionEnabled.write(value)

    /** 编辑器代码补全开关 */
    fun editorCompletionEnabled(): Boolean = FileManagerSettingSpecs.editorCompletionEnabled.read()

    /** 设置编辑器显示行号 */
    fun setEditorLineNumber(value: Boolean) = FileManagerSettingSpecs.editorLineNumber.write(value)

    /** 编辑器显示行号 */
    fun editorLineNumber(): Boolean = FileManagerSettingSpecs.editorLineNumber.read()

    /** 设置编辑器当前行高亮 */
    fun setEditorHighlightLine(value: Boolean) = FileManagerSettingSpecs.editorHighlightLine.write(value)

    /** 编辑器当前行高亮 */
    fun editorHighlightLine(): Boolean = FileManagerSettingSpecs.editorHighlightLine.read()

    /** 设置编辑器显示不可见字符 */
    fun setEditorNonPrintable(value: Boolean) = FileManagerSettingSpecs.editorNonPrintable.write(value)

    /** 编辑器显示不可见字符 */
    fun editorNonPrintable(): Boolean = FileManagerSettingSpecs.editorNonPrintable.read()

    /** 设置编辑器字号（px，0 表示未设置使用默认值） */
    fun setEditorFontSize(value: Float) = FileManagerSettingSpecs.editorFontSize.write(value)

    /** 编辑器字号（px，0 表示未设置使用默认值） */
    fun editorFontSize(): Float = FileManagerSettingSpecs.editorFontSize.read()

    /** 设置搜索区分大小写 */
    fun setEditorSearchMatchCase(value: Boolean) = FileManagerSettingSpecs.editorSearchMatchCase.write(value)

    /** 搜索区分大小写 */
    fun editorSearchMatchCase(): Boolean = FileManagerSettingSpecs.editorSearchMatchCase.read()

    /** 设置搜索全字匹配 */
    fun setEditorSearchWholeWord(value: Boolean) = FileManagerSettingSpecs.editorSearchWholeWord.write(value)

    /** 搜索全字匹配 */
    fun editorSearchWholeWord(): Boolean = FileManagerSettingSpecs.editorSearchWholeWord.read()

    /** 设置搜索正则表达式 */
    fun setEditorSearchRegex(value: Boolean) = FileManagerSettingSpecs.editorSearchRegex.write(value)

    /** 搜索正则表达式 */
    fun editorSearchRegex(): Boolean = FileManagerSettingSpecs.editorSearchRegex.read()

    enum class SortField { NAME, SIZE, MODIFIED }

    enum class TrashSortField { NAME, DELETED }
}
