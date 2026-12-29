package com.movtery.zalithlauncher.update

import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XenoUpdateErrorHandlingTest {

    @Test
    fun `build metadata is ignored when comparing versions`() {
        assertEquals(0, XenoUpdateChecker.semverCompare("1.2.3+4", "1.2.3"))
        assertEquals(0, XenoUpdateChecker.semverCompare("1.2.3+build.5", "1.2.3+build.99"))
        assertTrue(XenoUpdateChecker.semverCompare("1.2.3+4", "1.2.4") < 0)
        assertTrue(XenoUpdateChecker.semverCompare("1.2.3-alpha+1", "1.2.3") < 0)
        assertTrue(XenoUpdateChecker.semverCompare("1.2.3", "1.2.3-rc.1") > 0)
    }

    @Test
    fun `numeric and missing version segments compare consistently`() {
        assertEquals(0, XenoUpdateChecker.semverCompare("1.0", "1.0.0"))
        assertTrue(XenoUpdateChecker.semverCompare("1.0.0-beta.2", "1.0.0-beta.10") < 0)
        assertTrue(XenoUpdateChecker.semverCompare("1.0.0-beta", "1.0.0-beta.1") < 0)
        assertTrue(XenoUpdateChecker.semverCompare("2.0.0", "10.0.0") < 0)
    }

    @Test
    fun `malformed release payload reports parse kind`() {
        val malformed = runCatching {
            XenoUpdateChecker.parseReleasesJson("{not-json", includePrerelease = false)
        }.exceptionOrNull()
        assertTrue(malformed is XenoUpdateException)
        assertEquals(XenoUpdateException.Kind.PARSE, (malformed as XenoUpdateException).kind)

        val objectWithPrerelease = runCatching {
            XenoUpdateChecker.parseReleasesJson("""{"tag_name":"v1.0.0"}""", includePrerelease = true)
        }.exceptionOrNull()
        assertTrue(objectWithPrerelease is XenoUpdateException)
        assertEquals(XenoUpdateException.Kind.PARSE, (objectWithPrerelease as XenoUpdateException).kind)
    }

    @Test
    fun `empty and filtered release lists are not errors`() {
        assertTrue(XenoUpdateChecker.parseReleasesJson("[]", includePrerelease = false).isEmpty())
        val onlyPrerelease = """[{"tag_name":"v2.0.0-rc.1","prerelease":true,"assets":[]}]"""
        assertTrue(XenoUpdateChecker.parseReleasesJson(onlyPrerelease, includePrerelease = false).isEmpty())
        assertEquals(1, XenoUpdateChecker.parseReleasesJson(onlyPrerelease, includePrerelease = true).size)
    }

    @Test
    fun `releases are sorted by semantic version not string order`() {
        val json = """
            [
              {"tag_name":"v1.9.0","assets":[]},
              {"tag_name":"v1.10.0","assets":[]},
              {"tag_name":"v1.2.0","assets":[]}
            ]
        """.trimIndent()
        val releases = XenoUpdateChecker.parseReleasesJson(json, includePrerelease = false)
        assertEquals(listOf("1.10.0", "1.9.0", "1.2.0"), releases.map { it.versionName })
    }

    @Test
    fun `version normalization strips prefix and build metadata`() {
        assertEquals("1.2.3", XenoUpdateChecker.normalizeVersion("v1.2.3+meta"))
        assertEquals("1.2.3", XenoUpdateChecker.normalizeVersion(" V1.2.3 "))
        assertEquals("1.2.3-beta.1", XenoUpdateChecker.normalizeVersion("v1.2.3-beta.1+meta"))
    }

    @Test
    fun `checksum parser normalizes hash and ignores malformed entries`() {
        val hash = "A".repeat(64)
        val text = """
            # comment
            $hash  XenoLauncher-1.2.3-arm64-v8a.apk
            ${"b".repeat(63)}  short.apk
            ${"c".repeat(64)}  *SHA256SUMS.txt
        """.trimIndent()
        val entries = XenoUpdateChecker.parseChecksums(text)
        assertEquals(2, entries.size)
        assertEquals("a".repeat(64), entries[0].sha256)
        assertEquals("XenoLauncher-1.2.3-arm64-v8a.apk", entries[0].name)
        assertEquals("SHA256SUMS.txt", entries[1].name)
    }

    @Test
    fun `update error message keeps explicit text and falls back by kind`() {
        assertEquals(
            "GitHub API 返回 HTTP 503",
            XenoUpdateException("GitHub API 返回 HTTP 503", XenoUpdateException.Kind.SERVER).toXenoUpdateErrorMessage()
        )
        assertEquals(
            "网络连接失败，请检查网络后重试",
            XenoUpdateException("", XenoUpdateException.Kind.NETWORK).toXenoUpdateErrorMessage()
        )
        assertEquals(
            "请求过于频繁，请稍后再试",
            XenoUpdateException("   ", XenoUpdateException.Kind.RATE_LIMIT).toXenoUpdateErrorMessage()
        )
        assertEquals(
            "更新包中没有适配当前设备的安装包",
            XenoUpdateException("", XenoUpdateException.Kind.NO_ASSET).toXenoUpdateErrorMessage()
        )
        assertEquals(
            "未找到可用的更新",
            XenoUpdateException("", XenoUpdateException.Kind.NOT_FOUND).toXenoUpdateErrorMessage()
        )
        assertEquals(
            "更新数据格式异常，请稍后重试",
            XenoUpdateException("", XenoUpdateException.Kind.PARSE).toXenoUpdateErrorMessage()
        )
    }

    @Test
    fun `generic network errors map to friendly update messages`() {
        assertEquals(
            "请求超时，请稍后重试",
            SocketTimeoutException("read timed out").toXenoUpdateErrorMessage()
        )
        assertEquals(
            "网络连接失败，请检查网络后重试",
            UnknownHostException("api.github.com").toXenoUpdateErrorMessage()
        )
        assertEquals("boom", IllegalStateException("boom").toXenoUpdateErrorMessage())
        assertEquals("操作失败，请稍后重试", RuntimeException().toXenoUpdateErrorMessage())
    }
}
