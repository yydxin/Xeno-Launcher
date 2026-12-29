package com.movtery.zalithlauncher.game.download.engine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

/** 下载落盘完整性校验：校验和不符时不落目标文件，正确时原子替换。 */
class FileSinkIntegrityTest {
    private fun tempDir(): File =
        Files.createTempDirectory("file-sink").toFile().also { it.deleteOnExit() }

    private fun sha1(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun `checksum mismatch deletes temp and keeps target absent`() {
        val dir = tempDir()
        val target = File(dir, "out.bin")
        val payload = "hello integrity".toByteArray()
        val sink = FileSink(target, "0000000000000000000000000000000000000000")
        sink.write(payload, 0, payload.size)
        try {
            sink.finish()
            fail("SHA-1 不匹配必须抛出 ChecksumMismatchException")
        } catch (expected: ChecksumMismatchException) {
            assertTrue(expected.expected.length == 40)
        }
        assertFalse(target.exists())
        assertTrue("失败后不得残留临时文件", dir.listFiles().isNullOrEmpty())
    }

    @Test
    fun `matching checksum commits target file`() {
        val dir = tempDir()
        val target = File(dir, "out.bin")
        val payload = "hello integrity".toByteArray()
        val sink = FileSink(target, sha1(payload))
        sink.write(payload, 0, payload.size)
        sink.finish()
        assertTrue(target.exists())
        assertArrayEquals(payload, target.readBytes())
        assertTrue("成功提交后不得残留临时文件", dir.listFiles()?.size == 1)
    }
}
