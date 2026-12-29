package com.movtery.zalithlauncher.ui.screens.content.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** 控制设置页状态持有者回归测试：每张卡片的操作状态相互独立、事件转发正确。 */
class ControlSettingsUiStateTest {
    @Test
    fun `initial operations are all none`() {
        val state = ControlSettingsUiState()
        assertEquals(PhysicalKeyOperation.None, state.physicalKeyOperation)
        assertEquals(MousePointerOperation.None, state.arrowMouseOperation)
        assertEquals(MousePointerOperation.None, state.linkMouseOperation)
        assertEquals(MousePointerOperation.None, state.iBeamMouseOperation)
        assertEquals(MousePointerOperation.None, state.crossHairMouseOperation)
        assertEquals(MousePointerOperation.None, state.resizeNSMouseOperation)
        assertEquals(MousePointerOperation.None, state.resizeEWMouseOperation)
        assertEquals(MousePointerOperation.None, state.resizeAllMouseOperation)
        assertEquals(MousePointerOperation.None, state.notAllowedMouseOperation)
    }

    @Test
    fun `physical key bind request and reset round trip`() {
        val state = ControlSettingsUiState()
        state.requestPhysicalKeyBind()
        assertEquals(PhysicalKeyOperation.Bind, state.physicalKeyOperation)
        state.onPhysicalKeyOperationChange(PhysicalKeyOperation.None)
        assertEquals(PhysicalKeyOperation.None, state.physicalKeyOperation)
    }

    @Test
    fun `each mouse operation updates only its own card`() {
        val state = ControlSettingsUiState()
        state.onArrowMouseOperationChange(MousePointerOperation.Hotspot)
        state.onLinkMouseOperationChange(MousePointerOperation.PreReset)
        state.onIBeamMouseOperationChange(MousePointerOperation.Reset)
        state.onCrossHairMouseOperationChange(MousePointerOperation.Hotspot)
        state.onResizeNSMouseOperationChange(MousePointerOperation.PreReset)
        state.onResizeEWMouseOperationChange(MousePointerOperation.Reset)
        state.onResizeAllMouseOperationChange(MousePointerOperation.Hotspot)
        state.onNotAllowedMouseOperationChange(MousePointerOperation.PreReset)

        assertEquals(MousePointerOperation.Hotspot, state.arrowMouseOperation)
        assertEquals(MousePointerOperation.PreReset, state.linkMouseOperation)
        assertEquals(MousePointerOperation.Reset, state.iBeamMouseOperation)
        assertEquals(MousePointerOperation.Hotspot, state.crossHairMouseOperation)
        assertEquals(MousePointerOperation.PreReset, state.resizeNSMouseOperation)
        assertEquals(MousePointerOperation.Reset, state.resizeEWMouseOperation)
        assertEquals(MousePointerOperation.Hotspot, state.resizeAllMouseOperation)
        assertEquals(MousePointerOperation.PreReset, state.notAllowedMouseOperation)
        assertEquals(PhysicalKeyOperation.None, state.physicalKeyOperation)
    }
}
