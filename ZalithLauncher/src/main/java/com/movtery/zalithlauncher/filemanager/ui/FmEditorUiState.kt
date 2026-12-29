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

package com.movtery.zalithlauncher.filemanager.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.filemanager.config.FmConfig
import io.github.rosemoe.sora.event.PublishSearchResultEvent
import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.EditorSearcher
import io.github.rosemoe.sora.widget.component.EditorAutoCompletion
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/** 不可见字符显示组合：行首 / 行内 / 行尾空白 + 行尾符 */
internal const val NON_PRINTABLE_FLAGS =
    CodeEditor.FLAG_DRAW_WHITESPACE_LEADING or
        CodeEditor.FLAG_DRAW_WHITESPACE_INNER or
        CodeEditor.FLAG_DRAW_WHITESPACE_TRAILING or
        CodeEditor.FLAG_DRAW_LINE_SEPARATOR

internal const val MIN_TEXT_SIZE_PX = 8f
internal const val MAX_TEXT_SIZE_PX = 96f
internal const val TEXT_SIZE_STEP = 1.15f

/**
 * 编辑器偏好持久化入口。
 *
 * 页面默认使用 [DefaultFmEditorPreferences]（委托 [FmConfig]，沿用原存储与 key）；
 * 抽离成接口仅用于让状态逻辑可在 JVM 上单测。
 */
interface FmEditorPreferences {
    fun wordwrap(): Boolean
    fun setWordwrap(value: Boolean)
    fun searchMatchCase(): Boolean
    fun setSearchMatchCase(value: Boolean)
    fun searchWholeWord(): Boolean
    fun setSearchWholeWord(value: Boolean)
    fun searchRegex(): Boolean
    fun setSearchRegex(value: Boolean)
    fun completionEnabled(): Boolean
    fun setCompletionEnabled(value: Boolean)
    fun lineNumber(): Boolean
    fun setLineNumber(value: Boolean)
    fun highlightLine(): Boolean
    fun setHighlightLine(value: Boolean)
    fun nonPrintable(): Boolean
    fun setNonPrintable(value: Boolean)
    fun fontSize(): Float
    fun setFontSize(value: Float)
}

/** 默认实现：直接转调 [FmConfig]，键名与存储位置不变。 */
object DefaultFmEditorPreferences : FmEditorPreferences {
    override fun wordwrap(): Boolean = FmConfig.editorWordwrap()
    override fun setWordwrap(value: Boolean) = FmConfig.setEditorWordwrap(value)
    override fun searchMatchCase(): Boolean = FmConfig.editorSearchMatchCase()
    override fun setSearchMatchCase(value: Boolean) = FmConfig.setEditorSearchMatchCase(value)
    override fun searchWholeWord(): Boolean = FmConfig.editorSearchWholeWord()
    override fun setSearchWholeWord(value: Boolean) = FmConfig.setEditorSearchWholeWord(value)
    override fun searchRegex(): Boolean = FmConfig.editorSearchRegex()
    override fun setSearchRegex(value: Boolean) = FmConfig.setEditorSearchRegex(value)
    override fun completionEnabled(): Boolean = FmConfig.editorCompletionEnabled()
    override fun setCompletionEnabled(value: Boolean) = FmConfig.setEditorCompletionEnabled(value)
    override fun lineNumber(): Boolean = FmConfig.editorLineNumber()
    override fun setLineNumber(value: Boolean) = FmConfig.setEditorLineNumber(value)
    override fun highlightLine(): Boolean = FmConfig.editorHighlightLine()
    override fun setHighlightLine(value: Boolean) = FmConfig.setEditorHighlightLine(value)
    override fun nonPrintable(): Boolean = FmConfig.editorNonPrintable()
    override fun setNonPrintable(value: Boolean) = FmConfig.setEditorNonPrintable(value)
    override fun fontSize(): Float = FmConfig.editorFontSize()
    override fun setFontSize(value: Float) = FmConfig.setEditorFontSize(value)
}

/**
 * 文件管理器文本编辑器的 UI 状态持有者。
 *
 * 原先散落在 [FmEditorScreen] 内的 23 个 `remember` 状态与搜索/替换/开关/字号逻辑全部收拢到这里；
 * Composable 只读取状态、渲染控件并把事件转发给本对象。
 * 状态初始化读取与重构前相同（在页面首次组合时从 [FmEditorPreferences] 读一次），
 * 生命周期由页面侧 `remember` 绑定。
 */
class FmEditorUiState(
    private val prefs: FmEditorPreferences
) {
    var language by mutableStateOf<Language?>(null)
        private set

    var scheme by mutableStateOf<EditorColorScheme?>(null)
        private set

    var editor by mutableStateOf<CodeEditor?>(null)
        private set

    var menuExpanded by mutableStateOf(false)
        private set

    var gotoDialog by mutableStateOf(false)
        private set

    var fabMenuExpanded by mutableStateOf(false)
        private set

    var wordwrap by mutableStateOf(prefs.wordwrap())
        private set

    var searchVisible by mutableStateOf(false)
        private set

    var searchQuery by mutableStateOf("")
        private set

    var searchCurrent by mutableIntStateOf(0)
        private set

    var searchTotal by mutableIntStateOf(0)
        private set

    var replaceExpanded by mutableStateOf(false)
        private set

    var replaceQuery by mutableStateOf("")
        private set

    /** 搜索选项 */
    var matchCase by mutableStateOf(prefs.searchMatchCase())
        private set

    var wholeWord by mutableStateOf(prefs.searchWholeWord())
        private set

    var useRegex by mutableStateOf(prefs.searchRegex())
        private set

    var userReadOnly by mutableStateOf(false)
        private set

    var completionEnabled by mutableStateOf(prefs.completionEnabled())
        private set

    var lineNumberEnabled by mutableStateOf(prefs.lineNumber())
        private set

    var highlightLine by mutableStateOf(prefs.highlightLine())
        private set

    var nonPrintableVisible by mutableStateOf(prefs.nonPrintable())
        private set

    var fontSizePx by mutableFloatStateOf(prefs.fontSize())
        private set

    /** 语法语言与配色解析完成后写入（由页面 LaunchedEffect 调用） */
    fun updateLanguageAndScheme(language: Language?, scheme: EditorColorScheme?) {
        this.language = language
        this.scheme = scheme
    }

    fun onMenuExpandedChange(value: Boolean) {
        menuExpanded = value
    }

    fun onFabMenuExpandedChange(value: Boolean) {
        fabMenuExpanded = value
    }

    fun openGotoDialog() {
        gotoDialog = true
    }

    fun dismissGotoDialog() {
        gotoDialog = false
    }

    fun jumpToLine(line: Int) {
        editor?.jumpToLine(line - 1)
    }

    /** 根据当前选项构造搜索选项 */
    fun currentSearchOptions(): EditorSearcher.SearchOptions {
        val type = when {
            useRegex -> EditorSearcher.SearchOptions.TYPE_REGULAR_EXPRESSION
            wholeWord -> EditorSearcher.SearchOptions.TYPE_WHOLE_WORD
            else -> EditorSearcher.SearchOptions.TYPE_NORMAL
        }
        return EditorSearcher.SearchOptions(type, !matchCase)
    }

    /** 读取搜索器当前匹配计数并同步到界面（无搜索模式时清零） */
    fun updateSearchCount() {
        val searcher = editor?.searcher ?: return
        // stopSearch 后 pattern 为空，访问计数会抛 IllegalStateException，须先判断
        if (!searcher.hasQuery()) {
            searchTotal = 0
            searchCurrent = 0
            return
        }
        searchTotal = searcher.matchedPositionCount
        searchCurrent = (searcher.currentMatchedPositionIndex + 1).coerceAtLeast(0)
    }

    /** 用当前选项执行搜索；非法正则时停止搜索并清零计数 */
    fun applySearch(pattern: String) {
        val searcher = editor?.searcher ?: return
        if (pattern.isEmpty()) {
            searcher.stopSearch()
        } else {
            val searched = runCatching {
                searcher.search(pattern, currentSearchOptions())
            }.isSuccess
            if (!searched) {
                searcher.stopSearch()
            }
        }
        updateSearchCount()
    }

    /** 输入变化时实时搜索 */
    fun onSearchQueryChange(query: String) {
        searchQuery = query
        applySearch(query)
    }

    /** 搜索选项变化时重新搜索 */
    fun onSearchOptionChange() {
        applySearch(searchQuery)
    }

    /** 替换后重新执行搜索以刷新匹配结果 */
    fun refreshSearch() {
        applySearch(searchQuery)
    }

    fun openSearch() {
        searchVisible = true
    }

    /** 关闭搜索面板并清除高亮 */
    fun closeSearch() {
        searchVisible = false
        searchQuery = ""
        searchTotal = 0
        searchCurrent = 0
        replaceExpanded = false
        replaceQuery = ""
        editor?.searcher?.stopSearch()
    }

    fun gotoPrevious() {
        editor?.searcher?.gotoPrevious()
        updateSearchCount()
    }

    fun gotoNext() {
        editor?.searcher?.gotoNext()
        updateSearchCount()
    }

    fun toggleReplaceExpanded() {
        replaceExpanded = !replaceExpanded
    }

    fun onReplaceQueryChange(query: String) {
        replaceQuery = query
    }

    fun replaceCurrent() {
        editor?.searcher?.replaceCurrentMatch(replaceQuery)
        refreshSearch()
    }

    fun replaceAll() {
        editor?.searcher?.replaceAll(replaceQuery) { refreshSearch() }
    }

    fun toggleWordwrap() {
        wordwrap = !wordwrap
        prefs.setWordwrap(wordwrap)
        editor?.isWordwrap = wordwrap
    }

    fun toggleReadOnly() {
        userReadOnly = !userReadOnly
    }

    fun toggleCompletion() {
        completionEnabled = !completionEnabled
        prefs.setCompletionEnabled(completionEnabled)
        editor?.getComponent(EditorAutoCompletion::class.java)
            ?.setEnabled(completionEnabled)
    }

    fun toggleLineNumber() {
        lineNumberEnabled = !lineNumberEnabled
        prefs.setLineNumber(lineNumberEnabled)
        editor?.setLineNumberEnabled(lineNumberEnabled)
    }

    fun toggleHighlightLine() {
        highlightLine = !highlightLine
        prefs.setHighlightLine(highlightLine)
        editor?.setHighlightCurrentLine(highlightLine)
    }

    fun toggleNonPrintable() {
        nonPrintableVisible = !nonPrintableVisible
        prefs.setNonPrintable(nonPrintableVisible)
        editor?.setNonPrintablePaintingFlags(
            if (nonPrintableVisible) NON_PRINTABLE_FLAGS else 0
        )
    }

    fun toggleMatchCase() {
        matchCase = !matchCase
        prefs.setSearchMatchCase(matchCase)
        onSearchOptionChange()
    }

    fun toggleWholeWord() {
        wholeWord = !wholeWord
        prefs.setSearchWholeWord(wholeWord)
        onSearchOptionChange()
    }

    fun toggleRegex() {
        useRegex = !useRegex
        prefs.setSearchRegex(useRegex)
        onSearchOptionChange()
    }

    fun decreaseFontSize() {
        val next = (fontSizePx / TEXT_SIZE_STEP).coerceAtLeast(MIN_TEXT_SIZE_PX)
        fontSizePx = next
        prefs.setFontSize(next)
        editor?.setTextSizePx(next)
    }

    fun increaseFontSize() {
        val next = (fontSizePx * TEXT_SIZE_STEP).coerceAtMost(MAX_TEXT_SIZE_PX)
        fontSizePx = next
        prefs.setFontSize(next)
        editor?.setTextSizePx(next)
    }

    /** 编辑器实例创建完成：应用当前设置、记录字号并订阅搜索计数事件 */
    fun onEditorCreated(editor: CodeEditor) {
        this.editor = editor
        editor.isWordwrap = wordwrap
        editor.setLineNumberEnabled(lineNumberEnabled)
        editor.setHighlightCurrentLine(highlightLine)
        editor.getComponent(EditorAutoCompletion::class.java).setEnabled(completionEnabled)
        editor.setNonPrintablePaintingFlags(if (nonPrintableVisible) NON_PRINTABLE_FLAGS else 0)
        val savedFontSize = fontSizePx
        if (savedFontSize > 0f) {
            editor.setTextSizePx(savedFontSize)
        } else {
            // 未设置过字号时，采用编辑器默认值并回写，后续调整以此为基础
            fontSizePx = editor.textSizePx
        }
        // 搜索匹配在后台线程异步执行，完成（或 stopSearch）时派发事件，
        // 事件线程非主线程，post 回主线程刷新计数
        editor.subscribeEvent(PublishSearchResultEvent::class.java) { _, _ ->
            editor.post {
                updateSearchCount()
            }
        }
    }
}
