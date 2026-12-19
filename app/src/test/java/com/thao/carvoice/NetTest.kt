package com.thao.carvoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class NetTest {
    /** Lỗi nào là lỗi mạng (thử lại), lỗi nào không. */
    @Test
    fun networkErrorTable() {
        val cases = listOf(
            UnknownHostException("github.com") to true,   // gặp trên xe 2026-12-19
            ConnectException("refused") to true,
            SocketTimeoutException("timeout") to true,
            javax.net.ssl.SSLHandshakeException("handshake") to true,
            IOException("Connection reset") to true,
            IllegalStateException("HTTP 404") to false,
            FileNotFoundException("x") to false,
            RuntimeException("bug") to false,
        )
        for ((t, expected) in cases) assertEquals(t.toString(), expected, Net.isNetworkError(t))
    }

    @Test
    fun retriesNetworkErrorsThenSucceeds() {
        var calls = 0
        val r = Net.withRetry(attempts = 3, delayMs = 1) {
            calls++; if (calls < 3) throw UnknownHostException("github.com"); "ok"
        }
        assertEquals("ok", r); assertEquals(3, calls)
    }

    @Test
    fun givesUpAfterAttempts() {
        var calls = 0
        try {
            Net.withRetry(attempts = 3, delayMs = 1) { calls++; throw UnknownHostException("github.com") }
            fail("phải ném lỗi")
        } catch (e: UnknownHostException) { assertEquals(3, calls) }
    }

    @Test
    fun doesNotRetryOtherErrors() {
        var calls = 0
        try {
            Net.withRetry(attempts = 3, delayMs = 1) { calls++; throw IllegalStateException("HTTP 404") }
            fail("phải ném lỗi")
        } catch (e: IllegalStateException) { assertEquals(1, calls) }
    }

    @Test
    fun networkMessageIsVietnamese() {
        assertTrue(Net.describe(UnknownHostException("github.com")).startsWith("Xe chưa vào được Internet"))
    }
}
