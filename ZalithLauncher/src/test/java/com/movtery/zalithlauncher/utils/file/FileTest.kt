package com.movtery.zalithlauncher.utils.file

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.jackhuang.hmcl.util.DigestUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FileTest {

    @Test
    fun testCalculateFileSha1() = runBlocking(Dispatchers.IO) {
        val dir = Files.createTempDirectory("file-sha1-test").toFile()
        try {
            val file = File(dir, "sample.bin")
            file.writeBytes(ByteArray(20_000) { (it % 251).toByte() })
            val expected = DigestUtils.digestToString("SHA-1", file.toPath()).lowercase()
            assertEquals(expected, calculateFileSha1(file))
        } finally {
            dir.deleteRecursively()
        }
    }
}
