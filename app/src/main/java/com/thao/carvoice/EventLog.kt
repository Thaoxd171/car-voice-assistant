package com.thao.carvoice

import android.app.Application
import android.content.Context
import android.util.Log
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Nhật ký ngắn lưu trên máy (mở màn hình nút mic, lỗi làm app dừng), đính kèm vào mọi báo cáo,
 * để biết chuyện gì xảy ra kể cả khi lần đó không gửi được báo cáo.
 */
object EventLog {
    private const val PREFS = "event_log"
    private const val KEY = "events"
    private const val MAX = 80

    fun add(context: Context, text: String) {
        val line = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()) + "  " + text
        Log.i("CarVoice", "event: $line")
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val list = all(context).toMutableList().apply { add(line) }.takeLast(MAX)
        // commit (không apply): khi app sắp dừng vì lỗi vẫn kịp ghi.
        prefs.edit().putString(KEY, JSONArray(list).toString()).commit()
    }

    fun all(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return try {
            val a = JSONArray(raw); (0 until a.length()).map { a.getString(it) }
        } catch (_: Exception) { emptyList() }
    }
}

/** Ghi lỗi làm app dừng vào nhật ký trước khi để Android xử lý như thường. */
class CarVoiceApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                EventLog.add(this, "CRASH [${thread.name}] " + Log.getStackTraceString(error).take(3000))
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, error)
        }
        Accessibility.ensureEnabled(this, "app khởi động")
    }
}
