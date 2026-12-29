package com.movtery.zalithlauncher.game.version.multiplayer

import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 服务器 ping 长度字段上限回归测试：恶意长度必须在分配前拒绝。 */
class ServerPingLimitsTest {
    @Test
    fun `mc string length guard accepts boundary and rejects illegal values`() {
        requireMcStringLength(0)
        requireMcStringLength(MAX_MC_STRING_BYTES)

        listOf(-1, MAX_MC_STRING_BYTES + 1, Int.MAX_VALUE, Int.MIN_VALUE).forEach { bad ->
            val error = runCatching { requireMcStringLength(bad) }.exceptionOrNull()
            assertTrue("非法长度 $bad 应抛 IllegalArgumentException", error is IllegalArgumentException)
        }
        val custom = runCatching { requireMcStringLength(17, maxBytes = 16) }.exceptionOrNull()
        assertTrue(custom is IllegalArgumentException)
    }

    @Test
    fun `readMCString rejects oversized declared length before allocating`() = runBlocking<Unit> {
        val bytes = buildPacket { writeVarInt(Int.MAX_VALUE) }
        val channel = ByteReadChannel(bytes)
        val error = runCatching { channel.readMCString(1024) }.exceptionOrNull()
        assertTrue("超限长度应抛 IllegalArgumentException: $error", error is IllegalArgumentException)
    }

    @Test
    fun `readMCString decodes valid payload`() = runBlocking<Unit> {
        val expected = "{\"ok\":true}"
        val bytes = buildPacket { writeMCString(expected) }
        assertEquals(expected, ByteReadChannel(bytes).readMCString(1024))
    }
}
