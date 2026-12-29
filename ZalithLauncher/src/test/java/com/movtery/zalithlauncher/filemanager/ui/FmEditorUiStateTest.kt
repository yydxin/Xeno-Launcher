package com.movtery.zalithlauncher.filemanager.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 文件管理器编辑器状态持有者回归测试：初始值、开关持久化、搜索面板重置与字号边界。 */
class FmEditorUiStateTest {
    private class FakePrefs(
        private val values: MutableMap<String, Any> = mutableMapOf()
    ) : FmEditorPreferences {
        val writes = mutableListOf<Pair<String, Any>>()

        private fun bool(key: String, default: Boolean): Boolean =
            values[key] as? Boolean ?: default

        private fun write(key: String, value: Any) {
            values[key] = value
            writes.add(key to value)
        }

        override fun wordwrap(): Boolean = bool("wordwrap", true)
        override fun setWordwrap(value: Boolean) = write("wordwrap", value)
        override fun searchMatchCase(): Boolean = bool("matchCase", false)
        override fun setSearchMatchCase(value: Boolean) = write("matchCase", value)
        override fun searchWholeWord(): Boolean = bool("wholeWord", false)
        override fun setSearchWholeWord(value: Boolean) = write("wholeWord", value)
        override fun searchRegex(): Boolean = bool("regex", false)
        override fun setSearchRegex(value: Boolean) = write("regex", value)
        override fun completionEnabled(): Boolean = bool("completion", true)
        override fun setCompletionEnabled(value: Boolean) = write("completion", value)
        override fun lineNumber(): Boolean = bool("lineNumber", true)
        override fun setLineNumber(value: Boolean) = write("lineNumber", value)
        override fun highlightLine(): Boolean = bool("highlightLine", true)
        override fun setHighlightLine(value: Boolean) = write("highlightLine", value)
        override fun nonPrintable(): Boolean = bool("nonPrintable", false)
        override fun setNonPrintable(value: Boolean) = write("nonPrintable", value)
        override fun fontSize(): Float = values["fontSize"] as? Float ?: 0f
        override fun setFontSize(value: Float) = write("fontSize", value)
    }

    @Test
    fun `initial state reads preferences once and ui-only flags default off`() {
        val prefs = FakePrefs(mutableMapOf(
            "wordwrap" to false,
            "matchCase" to true,
            "wholeWord" to true,
            "regex" to true,
            "completion" to false,
            "lineNumber" to false,
            "highlightLine" to false,
            "nonPrintable" to true,
            "fontSize" to 20f
        ))
        val state = FmEditorUiState(prefs)

        assertFalse(state.wordwrap)
        assertTrue(state.matchCase)
        assertTrue(state.wholeWord)
        assertTrue(state.useRegex)
        assertFalse(state.completionEnabled)
        assertFalse(state.lineNumberEnabled)
        assertFalse(state.highlightLine)
        assertTrue(state.nonPrintableVisible)
        assertEquals(20f, state.fontSizePx)
        assertTrue("初始化只读不写", prefs.writes.isEmpty())

        assertFalse(state.menuExpanded)
        assertFalse(state.fabMenuExpanded)
        assertFalse(state.gotoDialog)
        assertFalse(state.searchVisible)
        assertFalse(state.replaceExpanded)
        assertFalse(state.userReadOnly)
        assertEquals("", state.searchQuery)
        assertEquals("", state.replaceQuery)
        assertEquals(0, state.searchCurrent)
        assertEquals(0, state.searchTotal)
        assertNull(state.editor)
        assertNull(state.language)
        assertNull(state.scheme)
    }

    @Test
    fun `toggles update state and persist settings but not read-only`() {
        val prefs = FakePrefs()
        val state = FmEditorUiState(prefs)

        state.toggleWordwrap()
        assertFalse(state.wordwrap)
        state.toggleCompletion()
        assertFalse(state.completionEnabled)
        state.toggleLineNumber()
        assertFalse(state.lineNumberEnabled)
        state.toggleHighlightLine()
        assertFalse(state.highlightLine)
        state.toggleNonPrintable()
        assertTrue(state.nonPrintableVisible)
        state.toggleMatchCase()
        assertTrue(state.matchCase)
        state.toggleWholeWord()
        assertTrue(state.wholeWord)
        state.toggleRegex()
        assertTrue(state.useRegex)

        assertEquals(
            listOf(
                "wordwrap" to false,
                "completion" to false,
                "lineNumber" to false,
                "highlightLine" to false,
                "nonPrintable" to true,
                "matchCase" to true,
                "wholeWord" to true,
                "regex" to true
            ),
            prefs.writes
        )

        state.toggleReadOnly()
        assertTrue(state.userReadOnly)
        state.toggleReadOnly()
        assertFalse(state.userReadOnly)
        assertTrue("只读开关不持久化", prefs.writes.size == 8)
    }

    @Test
    fun `menu dialogs and fab flags are independent`() {
        val state = FmEditorUiState(FakePrefs())
        state.onMenuExpandedChange(true)
        assertTrue(state.menuExpanded)
        assertFalse(state.fabMenuExpanded)
        state.onFabMenuExpandedChange(true)
        assertTrue(state.fabMenuExpanded)
        assertTrue(state.menuExpanded)
        state.openGotoDialog()
        assertTrue(state.gotoDialog)
        state.dismissGotoDialog()
        assertFalse(state.gotoDialog)
        state.onMenuExpandedChange(false)
        assertFalse(state.menuExpanded)
    }

    @Test
    fun `search query and replace state stay in sync without an editor`() {
        val state = FmEditorUiState(FakePrefs())

        state.openSearch()
        assertTrue(state.searchVisible)
        state.onSearchQueryChange("hello")
        assertEquals("hello", state.searchQuery)
        assertEquals("无编辑器时计数保持 0", 0, state.searchTotal)
        state.toggleReplaceExpanded()
        assertTrue(state.replaceExpanded)
        state.onReplaceQueryChange("world")
        assertEquals("world", state.replaceQuery)

        state.closeSearch()
        assertFalse(state.searchVisible)
        assertEquals("", state.searchQuery)
        assertEquals("", state.replaceQuery)
        assertEquals(0, state.searchCurrent)
        assertEquals(0, state.searchTotal)
        assertFalse(state.replaceExpanded)
    }

    @Test
    fun `font size steps respect bounds and persist`() {
        val prefs = FakePrefs()
        val state = FmEditorUiState(prefs)

        state.increaseFontSize()
        assertEquals(0f, state.fontSizePx)
        assertEquals("0f 属于未设置，增加后仍为 0", 0f, prefs.writes.last().second)

        val startPrefs = FakePrefs(mutableMapOf("fontSize" to 16f))
        val start = FmEditorUiState(startPrefs)
        start.increaseFontSize()
        assertEquals(16f * TEXT_SIZE_STEP, start.fontSizePx, 1e-4f)
        assertEquals(start.fontSizePx, startPrefs.writes.last().second as Float, 0f)
        start.decreaseFontSize()
        assertEquals(16f, start.fontSizePx, 1e-3f)

        repeat(30) { start.decreaseFontSize() }
        assertEquals(MIN_TEXT_SIZE_PX, start.fontSizePx)
        repeat(40) { start.increaseFontSize() }
        assertEquals(MAX_TEXT_SIZE_PX, start.fontSizePx)
    }

    @Test
    fun `language and scheme update together`() {
        val state = FmEditorUiState(FakePrefs())
        state.updateLanguageAndScheme(null, null)
        assertNull(state.language)
        assertNull(state.scheme)
    }
}
