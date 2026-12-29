package com.movtery.zalithlauncher.game.download.engine

import com.movtery.zalithlauncher.utils.io.ContentLimitExceededException
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

/**
 * 下载响应大小上限回归测试：超大响应必须立即失败、不重试、不留下目标文件或临时文件。
 */
class FetcherLimitTest {
    private val servers = mutableListOf<MockWebServer>()
    private var workDir: File? = null

    @After
    fun tearDown() {
        servers.forEach { runCatching { it.close() } }
        workDir?.takeIf { it.exists() }?.deleteRecursively()
    }

    private fun startServer(hits: AtomicInteger, response: () -> MockResponse): MockWebServer =
        MockWebServer().also { server ->
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    hits.incrementAndGet()
                    return response()
                }
            }
            server.start()
            servers.add(server)
        }

    private fun newWorkDir(): File =
        Files.createTempDirectory("fetcher-limit").toFile().also { workDir = it }

    private fun assertRejectedByLimit(hits: AtomicInteger, failure: Throwable?) {
        assertTrue("整体失败应为 AllSourcesFailedException: $failure", failure is AllSourcesFailedException)
        val candidateFailure = failure!!.cause
        assertTrue("候选源失败应为 DownloadException: $candidateFailure", candidateFailure is DownloadException)
        assertTrue(
            "根因应为 ContentLimitExceededException: ${candidateFailure!!.cause}",
            candidateFailure.cause is ContentLimitExceededException
        )
        assertEquals("超限属于确定性失败，不得重试/换源后再次请求", 1, hits.get())
    }

    @Test
    fun `rejects response whose declared content length exceeds limit`() = runBlocking<Unit> {
        val hits = AtomicInteger()
        val server = startServer(hits) {
            MockResponse.Builder()
                .code(200)
                .body(Buffer().write(ByteArray(128) { 1 }))
                .build()
        }
        val dir = newWorkDir()
        val target = File(dir, "out.bin")

        val failure = runCatching {
            Fetcher.downloadFile(listOf(server.url("/big").toString()), target, retry = 3, maxBytes = 16)
        }.exceptionOrNull()

        assertRejectedByLimit(hits, failure)
        assertFalse(target.exists())
        assertTrue("失败后不得遗留临时文件", dir.listFiles().isNullOrEmpty())
    }

    @Test
    fun `rejects chunked response that exceeds limit while streaming`() = runBlocking<Unit> {
        val hits = AtomicInteger()
        val server = startServer(hits) {
            MockResponse.Builder()
                .code(200)
                .chunkedBody(Buffer().write(ByteArray(128) { 2 }), 16)
                .build()
        }
        val dir = newWorkDir()
        val target = File(dir, "out.bin")

        val failure = runCatching {
            Fetcher.downloadFile(listOf(server.url("/chunked").toString()), target, retry = 3, maxBytes = 32)
        }.exceptionOrNull()

        assertRejectedByLimit(hits, failure)
        assertFalse(target.exists())
        assertTrue("失败后不得遗留临时文件", dir.listFiles().isNullOrEmpty())
    }
}
