package com.movtery.zalithlauncher.utils.error

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppErrorTest {

    @Test
    fun `io failure maps to network and keeps context`() {
        val cause = IOException("offline")
        val error = cause.toAppError("load accounts")
        assertEquals(ErrorCategory.NETWORK, error.category)
        assertEquals("load accounts: offline", error.message)
        assertSame(cause, error.cause)
        assertTrue(error.retryable)
    }

    @Test
    fun `timeout maps to timeout category`() {
        val error = SocketTimeoutException("slow").toAppError()
        assertEquals(ErrorCategory.TIMEOUT, error.category)
        assertEquals("slow", error.message)
        assertTrue(error.retryable)
    }

    @Test
    fun `unknown host maps to network category`() {
        val error = UnknownHostException("example.invalid").toAppError("check update")
        assertEquals(ErrorCategory.NETWORK, error.category)
        assertEquals("check update: example.invalid", error.message)
        assertTrue(error.retryable)
    }

    @Test
    fun `illegal argument maps to non retryable validation`() {
        val error = IllegalArgumentException("bad path").toAppError()
        assertEquals(ErrorCategory.VALIDATION, error.category)
        assertEquals("bad path", error.message)
        assertFalse(error.retryable)
    }

    @Test
    fun `blank message falls back to exception class name`() {
        val error = IllegalStateException("  ").toAppError("apply")
        assertEquals(ErrorCategory.UNKNOWN, error.category)
        assertEquals("apply: IllegalStateException", error.message)
        assertFalse(error.retryable)
    }

    @Test
    fun `category retryability is stable`() {
        assertTrue(ErrorCategory.NETWORK.retryable)
        assertTrue(ErrorCategory.TIMEOUT.retryable)
        assertTrue(ErrorCategory.RATE_LIMIT.retryable)
        assertTrue(ErrorCategory.DATABASE.retryable)
        assertTrue(ErrorCategory.STORAGE.retryable)
        assertFalse(ErrorCategory.NOT_FOUND.retryable)
        assertFalse(ErrorCategory.PARSE.retryable)
        assertFalse(ErrorCategory.VALIDATION.retryable)
        assertFalse(ErrorCategory.UNKNOWN.retryable)

        val overridden = AppError(ErrorCategory.UNKNOWN, "x", retryable = true)
        assertTrue(overridden.retryable)
    }
}
