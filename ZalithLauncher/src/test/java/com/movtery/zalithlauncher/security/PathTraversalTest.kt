package com.movtery.zalithlauncher.security

import com.movtery.zalithlauncher.utils.file.extractFromZip
import com.movtery.zalithlauncher.utils.file.resolveInside
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * 路径穿越防护回归测试：覆盖 resolveInside 边界、ZIP 条目穿越、
 * 以及目标目录内预先存在的符号链接逃逸。
 */
class PathTraversalTest {
    private fun tempDir(prefix: String): File =
        Files.createTempDirectory(prefix).toFile().also { it.deleteOnExit() }

    @Test
    fun resolveInsideAllowsChildrenAndRejectsEscapes() {
        val base = tempDir("resolve-inside")
        val outside = tempDir("resolve-outside")

        val child = File(base, "sub/child.txt")
        assertNotNull("目录内子路径应允许", child.resolveInside(base))

        assertNull(".. 穿越必须拒绝", File(base, "../outside.txt").resolveInside(base))
        assertNull("base 目录本身不算内部路径", base.resolveInside(base))
        assertNull("外部绝对路径必须拒绝", File(outside, "evil.txt").resolveInside(base))
    }

    @Test
    fun resolveInsideRejectsSymlinkEscape() {
        val base = tempDir("resolve-symlink-base")
        val outside = tempDir("resolve-symlink-outside")
        val link = File(base, "link")
        try {
            Files.createSymbolicLink(link.toPath(), outside.toPath())
        } catch (e: UnsupportedOperationException) {
            return // 不支持符号链接的文件系统跳过
        }

        assertNull(
            "经由目录内符号链接写出到目录外必须拒绝",
            File(link, "evil.txt").resolveInside(base)
        )
    }

    private fun createZip(dir: File, entries: Map<String, String>): File {
        val zip = File(dir, "crafted.zip")
        ZipOutputStream(zip.outputStream()).use { out ->
            entries.forEach { (name, content) ->
                out.putNextEntry(ZipEntry(name))
                out.write(content.toByteArray())
                out.closeEntry()
            }
        }
        return zip
    }

    @Test
    fun zipEntryTraversalIsRejectedWithoutWritingOutside() = runBlocking<Unit> {
        val work = tempDir("zip-traversal")
        val output = File(work, "out").apply { mkdirs() }
        val zip = createZip(work, linkedMapOf(
            "safe/ok.txt" to "safe",
            "../evil.txt" to "evil"
        ))

        try {
            ZipFile(zip).use { it.extractFromZip("", output) }
            fail("包含 ../ 的 ZIP 条目必须抛出 SecurityException")
        } catch (expected: SecurityException) {
            // expected
        }

        assertFalse("不得写出到输出目录之外", File(work, "evil.txt").exists())
    }

    @Test
    fun zipEntryCannotEscapeThroughPreexistingSymlink() = runBlocking<Unit> {
        val work = tempDir("zip-symlink")
        val output = File(work, "out").apply { mkdirs() }
        val outside = File(work, "outside").apply { mkdirs() }
        val link = File(output, "link")
        try {
            Files.createSymbolicLink(link.toPath(), outside.toPath())
        } catch (e: UnsupportedOperationException) {
            return@runBlocking
        }
        val zip = createZip(work, linkedMapOf("link/evil.txt" to "evil"))

        try {
            ZipFile(zip).use { it.extractFromZip("", output) }
            fail("经由符号链接逃逸的 ZIP 条目必须抛出 SecurityException")
        } catch (expected: SecurityException) {
            // expected
        }

        assertFalse("不得透过符号链接写到目录外", File(outside, "evil.txt").exists())
    }
}
