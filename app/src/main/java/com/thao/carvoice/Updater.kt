package com.thao.carvoice

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tự cập nhật từ GitHub Releases: so tag bản mới nhất với versionName, có bản mới thì tải APK
 * và mở màn hình cài đặt của Android (người dùng bấm "Cài đặt" một lần).
 */
object Updater {
    private const val TAG = "CarVoice"
    private const val LATEST_API = "https://api.github.com/repos/Thaoxd171/car-voice-assistant/releases/latest"
    private const val APK_NAME = "car-voice-assistant.apk"
    const val ACTION_INSTALL_STATUS = "com.thao.carvoice.INSTALL_STATUS"

    @Volatile private var running = false
    /** Bản đã tự mở màn hình cài trong lần chạy này: bấm Huỷ thì không tự hỏi lại (nút "Kiểm tra cập nhật" vẫn hỏi). */
    @Volatile private var promptedTag: String? = null

    /** "0.2.1" > "0.2.0"; bản dev (không có số / có hậu tố) coi là cũ hơn mọi bản phát hành. */
    fun isNewer(remote: String, local: String): Boolean {
        fun parts(v: String): List<Int>? {
            val core = v.removePrefix("v")
            if (!Regex("""\d+(\.\d+)*""").matches(core)) return null
            return core.split('.').map { it.toInt() }
        }
        val r = parts(remote) ?: return false
        val l = parts(local) ?: return true
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /** Kiểm tra + tải + mở cài đặt. onStatus chạy trên luồng giao diện. */
    fun checkAndUpdate(activity: Activity, force: Boolean, onStatus: (String) -> Unit) {
        if (running) return
        running = true
        val main = Handler(Looper.getMainLooper())
        val post = { s: String -> Log.i(TAG, s); main.post { onStatus(s) } }
        val local = activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: ""
        Thread {
            try {
                val json = JSONObject(Net.withRetry { httpGet(LATEST_API) })
                val tag = json.getString("tag_name")
                if (!isNewer(tag, local)) {
                    post("Đang dùng bản mới nhất ($local).")
                    return@Thread
                }
                val assets = json.getJSONArray("assets")
                val url = (0 until assets.length()).map { assets.getJSONObject(it) }
                    .firstOrNull { it.getString("name") == APK_NAME }
                    ?.getString("browser_download_url")
                if (url == null) {
                    post("Có bản $tag nhưng chưa có file APK.")
                    return@Thread
                }
                if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
                    post("Có bản $tag. Hãy cho phép app \"Cài ứng dụng không rõ nguồn\" rồi mở lại app.")
                    main.post {
                        activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${activity.packageName}")))
                    }
                    return@Thread
                }
                if (!force && promptedTag == tag) {
                    post("Có bản $tag - bấm \"Kiểm tra cập nhật\" để cài.")
                    return@Thread
                }
                post("Có bản $tag, đang tải…")
                Net.withRetry { install(activity, url) }
                promptedTag = tag
                post("Đã tải bản $tag, đang mở màn hình cài đặt…")
            } catch (t: Throwable) {
                post("Kiểm tra cập nhật lỗi: " + Net.describe(t))
            } finally {
                running = false
            }
        }.start()
    }

    private fun httpGet(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "car-voice-assistant")
            if (c.responseCode !in 200..299) throw IllegalStateException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** Ghi APK vào một phiên PackageInstaller rồi commit; Android hiện màn hình xác nhận. */
    private fun install(context: Context, apkUrl: String) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        val sessionId = installer.createSession(params)
        try {
            writeAndCommit(context, installer, sessionId, apkUrl)
        } catch (t: Throwable) {
            // Tải hỏng giữa chừng: huỷ phiên cài dở để lần thử lại bắt đầu sạch.
            try { installer.abandonSession(sessionId) } catch (_: Throwable) {}
            throw t
        }
    }

    private fun writeAndCommit(context: Context, installer: PackageInstaller, sessionId: Int, apkUrl: String) {
        installer.openSession(sessionId).use { session ->
            val c = URL(apkUrl).openConnection() as HttpURLConnection
            try {
                c.instanceFollowRedirects = true
                c.connectTimeout = 15000
                c.readTimeout = 60000
                c.setRequestProperty("User-Agent", "car-voice-assistant")
                if (c.responseCode !in 200..299) throw IllegalStateException("Tải APK lỗi HTTP ${c.responseCode}")
                c.inputStream.use { input ->
                    session.openWrite("base.apk", 0, -1).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
            } finally {
                c.disconnect()
            }
            val intent = Intent(context, InstallResultReceiver::class.java).setAction(ACTION_INSTALL_STATUS)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(context, sessionId, intent, flags)
            session.commit(pi.intentSender)
        }
    }
}

/** Nhận kết quả cài đặt: cần người dùng xác nhận thì mở màn hình cài đặt của Android. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        Log.i("CarVoice", "Kết quả cài đặt: status=$status msg=$msg")
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(confirm)
        }
    }
}
