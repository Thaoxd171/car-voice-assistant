package com.thao.carvoice

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Trạng thái bật/tắt của Trợ năng. Đầu xe Gotech tự tắt Trợ năng của app (báo cáo 26-12: 05:51 bật,
 * 07:58 đã tắt), nên mọi chỗ cần biết / nhắc bật / tự bật lại đều dùng các hàm ở đây.
 */
object Accessibility {
    private const val PKG = "com.thao.carvoice"
    const val SERVICE = "$PKG/$PKG.ScreenControlService"
    private const val SERVICE_SHORT = "$PKG/.ScreenControlService"

    /** Danh sách dịch vụ đang bật (Android ghi cách nhau bằng dấu ":") có dịch vụ của app không. */
    fun contains(list: String?): Boolean = list.orEmpty().split(':')
        .any { it.trim().equals(SERVICE, true) || it.trim().equals(SERVICE_SHORT, true) }

    /** Thêm dịch vụ của app vào danh sách, giữ nguyên dịch vụ của app khác. */
    fun withService(list: String?): String {
        if (contains(list)) return list!!
        return (list.orEmpty().split(':').map { it.trim() }.filter { it.isNotEmpty() && it != "null" } + SERVICE)
            .joinToString(":")
    }

    private fun current(context: Context): String? =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)

    fun isEnabled(context: Context): Boolean = contains(current(context))

    /** Quyền này chỉ cấp được một lần từ máy tính (adb pm grant), không có hộp thoại xin trên xe. */
    fun canSelfEnable(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Trợ năng đang tắt mà app có quyền thì tự bật lại. Trả về: sau đó có đang bật không. */
    fun ensureEnabled(context: Context, reason: String): Boolean {
        if (isEnabled(context)) return true
        if (!canSelfEnable(context)) return false
        return try {
            val cr = context.contentResolver
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, withService(current(context)))
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            EventLog.add(context, "Trợ năng đang tắt: app tự bật lại ($reason)")
            isEnabled(context)
        } catch (t: Throwable) {
            EventLog.add(context, "Tự bật lại Trợ năng lỗi ($reason): $t")
            false
        }
    }

    /** Mở màn hình Trợ năng của đầu xe; ghi lại màn hình nào nhận. false = đầu xe không mở được. */
    fun openSettings(activity: Activity, from: String): Boolean {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val handler = intent.resolveActivity(activity.packageManager)?.flattenToShortString()
        return try {
            activity.startActivity(intent)
            EventLog.add(activity, "Bật Trợ năng ($from): mở $handler")
            true
        } catch (t: Exception) {
            EventLog.add(activity, "Bật Trợ năng ($from): đầu xe không mở được màn hình Trợ năng ($handler): $t")
            false
        }
    }
}

/** Đầu xe khởi động xong hoặc app vừa cập nhật: tự bật lại Trợ năng (nếu đã được cấp quyền). */
class RestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Accessibility.ensureEnabled(context, intent.action?.substringAfterLast('.') ?: "?")
    }
}
