package com.thao.carvoice

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Dùng chung cho cập nhật và gửi báo cáo: thử lại khi mạng chập chờn, báo lỗi mạng dễ hiểu. */
object Net {
    /** Lỗi do mạng (nên thử lại) chứ không phải lỗi của GitHub hay của app. */
    fun isNetworkError(t: Throwable): Boolean =
        t is UnknownHostException || t is ConnectException || t is SocketTimeoutException ||
            t is SSLException || (t is IOException && t.message?.contains("reset", true) == true)

    fun <T> withRetry(attempts: Int = 3, delayMs: Long = 2000, block: () -> T): T {
        var last: Throwable? = null
        repeat(attempts) { i ->
            try {
                return block()
            } catch (t: Throwable) {
                last = t
                if (!isNetworkError(t) || i == attempts - 1) throw t
                Thread.sleep(delayMs * (i + 1))
            }
        }
        throw last!!
    }

    fun describe(t: Throwable): String =
        if (isNetworkError(t)) "Xe chưa vào được Internet (${t.javaClass.simpleName}). Kiểm tra Wi-Fi/4G rồi thử lại."
        else "${t.javaClass.simpleName}: ${t.message}"
}
