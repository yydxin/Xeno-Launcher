package com.movtery.zalithlauncher.filemanager.ui.dialogs

import com.movtery.zalithlauncher.filemanager.logic.compress.CompressFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 压缩对话框状态持有者回归测试：表单联动、密码一致性与选项构造。 */
class FmCompressDialogStateTest {
    @Test
    fun `initial values match dialog defaults`() {
        val state = FmCompressDialogState("archive.zip")
        assertEquals("archive.zip", state.name)
        assertEquals(CompressFormat.ZIP, state.format)
        assertFalse(state.advanced)
        assertEquals(5, state.level)
        assertEquals(CompressFormat.ZIP.defaultMethod, state.method)
        assertEquals("", state.password)
        assertEquals("", state.confirmPassword)
        assertFalse(state.passwordMismatch)
        assertTrue(state.confirmEnabled())
        assertEquals(CompressMethodLists.zip, state.methods)
    }

    @Test
    fun `blank name disables confirmation`() {
        val state = FmCompressDialogState("")
        assertFalse(state.confirmEnabled())
        state.onNameChange("   ")
        assertFalse(state.confirmEnabled())
        state.onNameChange("ok")
        assertTrue(state.confirmEnabled())
    }

    @Test
    fun `format change replaces suffix and resets method`() {
        val state = FmCompressDialogState("backup.zip")
        state.onFormatChange(CompressFormat.SEVEN_Z)
        assertEquals("backup" + CompressFormat.SEVEN_Z.suffix, state.name)
        assertEquals(CompressFormat.SEVEN_Z.defaultMethod, state.method)
        assertEquals(CompressMethodLists.sevenZ, state.methods)

        state.onFormatChange(CompressFormat.TAR)
        assertEquals("backup" + CompressFormat.TAR.suffix, state.name)
        assertEquals(CompressFormat.TAR.defaultMethod, state.method)
        assertEquals(CompressMethodLists.tar, state.methods)
    }

    @Test
    fun `tar clears password fields`() {
        val state = FmCompressDialogState("backup.zip")
        state.onAdvancedChange(true)
        state.onPasswordChange("secret")
        state.onConfirmPasswordChange("secret")
        assertFalse(state.passwordMismatch)

        state.onFormatChange(CompressFormat.TAR)
        assertEquals("", state.password)
        assertEquals("", state.confirmPassword)
        assertFalse(state.passwordMismatch)
        assertTrue(state.confirmEnabled())
    }

    @Test
    fun `password mismatch disables confirmation only when relevant`() {
        val state = FmCompressDialogState("backup.zip")
        state.onPasswordChange("secret")
        state.onConfirmPasswordChange("other")
        assertTrue("未展开高级选项时不校验密码", state.confirmEnabled())

        state.onAdvancedChange(true)
        assertTrue(state.passwordMismatch)
        assertFalse(state.confirmEnabled())

        state.onConfirmPasswordChange("secret")
        assertFalse(state.passwordMismatch)
        assertTrue(state.confirmEnabled())

        state.onPasswordChange("")
        //保留重构前行为：passwordMismatch 仅比较两字段是否相等，空密码+非空确认仍标记不一致
        assertTrue(state.passwordMismatch)
        //但确认按钮只在主密码非空且不一致时禁用，主密码清空后恢复可用
        assertTrue(state.confirmEnabled())
    }

    @Test
    fun `buildOptions mirrors form state`() {
        val state = FmCompressDialogState("backup.zip")
        state.onAdvancedChange(true)
        state.onLevelChange(9)
        state.onPasswordChange("secret")
        state.onConfirmPasswordChange("secret")

        val zipOptions = state.buildOptions()
        assertEquals(CompressFormat.ZIP, zipOptions.format)
        assertEquals(state.method, zipOptions.method)
        assertEquals(9, zipOptions.level)
        assertEquals("secret", zipOptions.password)

        state.onFormatChange(CompressFormat.TAR)
        val tarOptions = state.buildOptions()
        assertEquals(CompressFormat.TAR, tarOptions.format)
        assertNull("TAR 不带压缩等级", tarOptions.level)
        assertNull("TAR 不带密码", tarOptions.password)
    }
}

/** 与 CompressMethod 伴生列表一致的断言引用，避免直接依赖列表内部实现细节。 */
private object CompressMethodLists {
    val zip = com.movtery.zalithlauncher.filemanager.logic.compress.CompressMethod.zipMethods
    val sevenZ = com.movtery.zalithlauncher.filemanager.logic.compress.CompressMethod.sevenZMethods
    val tar = com.movtery.zalithlauncher.filemanager.logic.compress.CompressMethod.tarMethods
}
