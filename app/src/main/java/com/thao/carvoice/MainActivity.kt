package com.thao.carvoice

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.thao.carvoice.Ui.text

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var updateStatus: TextView
    private lateinit var a11yStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val info = packageManager.getPackageInfo(packageName, 0)
        @Suppress("DEPRECATION")
        val versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

        setContentView(Ui.screen(this, center = false) {
            text(getString(R.string.app_name), 40f, Ui.ACCENT, bold = true)
            text("Phiên bản ${info.versionName} (build $versionCode)", 24f, Ui.MUTED, topDp = 8)
            updateStatus = text("Đang kiểm tra bản mới…", 20f, Ui.MUTED, topDp = 8)
            status = text("Đang gửi báo cáo đầu xe lên GitHub…", 20f, Ui.MUTED, topDp = 4)
            a11yStatus = text("", 20f, Ui.MUTED, topDp = 4)
            text(getString(R.string.howto_title), 30f, bold = true, topDp = 32)
            text(getString(R.string.howto_body), 24f, topDp = 12)

            addView(bigButton("Bật Trợ năng (cần cho nút ▶ vô lăng và bỏ qua quảng cáo)") { openAccessibilitySettings() })
            addView(bigButton(getString(R.string.open_settings)) { openDefaultAppsSettings() })
            addView(bigButton("Gửi lại báo cáo đầu xe") { sendReport() })
            addView(bigButton("Kiểm tra cập nhật") { checkUpdate(force = true) })
        })
        sendReport()
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        // Mỗi lần quay lại app (kể cả sau khi bật quyền cài ứng dụng) đều kiểm tra bản mới.
        checkUpdate(force = false)
        val enabled = ScreenControlService.isEnabled(this)
        a11yStatus.text = if (enabled) "Trợ năng: đã bật"
        else "Trợ năng: CHƯA BẬT - nút ▶ vô lăng và \"bỏ qua quảng cáo\" chưa chạy được. Bấm nút \"Bật Trợ năng\" bên dưới, " +
            "chọn \"${getString(R.string.app_name)}\" rồi gạt Bật."
        a11yStatus.setTextColor(if (enabled) Ui.MUTED else 0xFFFF5252.toInt())
        // Vừa đi bật Trợ năng về: ghi kết quả và gửi báo cáo, để biết từ xa đầu xe có cho bật không.
        if (askedAccessibility) {
            askedAccessibility = false
            EventLog.add(this, "Quay lại từ màn hình Trợ năng: đã bật=$enabled, dịch vụ đang chạy=${ScreenControlService.instance != null}")
            sendReport()
        }
    }

    private var askedAccessibility = false

    /** Mở màn hình Trợ năng của đầu xe; ghi lại màn hình nào nhận (đầu xe có thể đã bỏ màn hình này). */
    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        val handler = intent.resolveActivity(packageManager)?.flattenToShortString()
        try {
            startActivity(intent)
            askedAccessibility = true
            EventLog.add(this, "Bấm \"Bật Trợ năng\": mở $handler")
        } catch (t: Exception) {
            EventLog.add(this, "Bấm \"Bật Trợ năng\": đầu xe không mở được màn hình Trợ năng ($handler): $t")
            a11yStatus.text = "Đầu xe không mở được màn hình Trợ năng. Vào Cài đặt của xe và tìm mục Trợ năng / Accessibility."
            sendReport()
        }
    }

    private fun checkUpdate(force: Boolean) {
        updateStatus.text = "Đang kiểm tra bản mới…"
        Updater.checkAndUpdate(this, force) { updateStatus.text = it }
    }

    private fun sendReport() {
        status.text = "Đang gửi báo cáo đầu xe lên GitHub…"
        ReportUploader.send(this, "MAIN", intent) { status.text = it }
    }

    private fun LinearLayout.bigButton(label: String, onClick: () -> Unit): Button =
        Button(context).apply {
            text = label
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 24f)
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(context, 24) }
        }

    private fun openDefaultAppsSettings() {
        val candidates = listOf(
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (i in candidates) {
            try {
                startActivity(i)
                return
            } catch (_: Exception) {
                // Đầu xe có thể không có màn hình này, thử cái tiếp theo.
            }
        }
    }
}
