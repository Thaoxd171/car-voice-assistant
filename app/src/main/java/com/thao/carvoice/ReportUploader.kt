package com.thao.carvoice

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Gửi báo cáo đầu xe lên GitHub: file reports/<thời gian>_<trigger>.json trên nhánh "reports"
 * của repo car-voice-assistant. Token được gắn lúc build từ secret REPORT_TOKEN (che bằng XOR).
 */
object ReportUploader {
    private const val TAG = "CarVoice"
    private const val API = "https://api.github.com/repos/Thaoxd171/car-voice-assistant/contents/"
    private const val BRANCH = "reports"
    private const val KEY = "carvoice-k"

    fun hasToken(): Boolean = BuildConfig.REPORT_TOKEN_X.isNotEmpty()

    private fun token(): String {
        val hex = BuildConfig.REPORT_TOKEN_X
        return String(CharArray(hex.length / 2) { i ->
            (hex.substring(i * 2, i * 2 + 2).toInt(16) xor KEY[i % KEY.length].code).toChar()
        })
    }

    /** Thu thập + gửi trong luồng nền; onDone chạy trên luồng giao diện với dòng trạng thái. */
    fun send(activity: Activity, trigger: String, intent: Intent?, light: Boolean = false, onDone: (String) -> Unit) {
        val report = try {
            if (light) DeviceReport.collectLight(activity, trigger, intent) else DeviceReport.collect(activity, trigger, intent)
        } catch (t: Throwable) {
            JSONObject().put("collectError", t.toString())
        }
        uploadAsync(trigger, report, onDone)
    }

    /** Gửi riêng nhật ký từ dịch vụ nền (phím vô lăng, việc bấm trên màn hình). */
    fun sendEvents(context: Context, trigger: String) {
        val report = try {
            DeviceReport.collectEvents(context, trigger)
        } catch (t: Throwable) {
            JSONObject().put("collectError", t.toString())
        }
        uploadAsync(trigger, report) {}
    }

    private fun uploadAsync(trigger: String, report: JSONObject, onDone: (String) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        Thread {
            val status = try {
                Net.withRetry { upload(trigger, report) }
            } catch (t: Throwable) {
                Log.e(TAG, "Gửi báo cáo lỗi", t)
                "Gửi báo cáo lỗi: " + Net.describe(t)
            }
            Log.i(TAG, status)
            main.post { onDone(status) }
        }.start()
    }

    private fun upload(trigger: String, report: JSONObject): String {
        if (!hasToken()) return "Chưa có token (bản build không có secret REPORT_TOKEN) - không gửi báo cáo."
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss-SSS", Locale.US).format(Date())
        val safeTrigger = trigger.substringAfterLast('.').replace(Regex("[^A-Za-z0-9_-]"), "_")
        val path = "reports/${stamp}_$safeTrigger.json"
        val body = JSONObject()
            .put("message", "Báo cáo đầu xe: $trigger")
            .put("branch", BRANCH)
            .put("content", Base64.encodeToString(report.toString(2).toByteArray(Charsets.UTF_8), Base64.NO_WRAP))

        val conn = URL(API + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "PUT"
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer ${token()}")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            conn.setRequestProperty("User-Agent", "car-voice-assistant")
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 200..299) return "Đã gửi báo cáo lên GitHub: $path"
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() }?.take(300)
            return "Gửi báo cáo lỗi HTTP $code: $err"
        } finally {
            conn.disconnect()
        }
    }
}
