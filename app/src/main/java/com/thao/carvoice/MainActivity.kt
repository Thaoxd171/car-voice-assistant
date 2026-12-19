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

            addView(bigButton(getString(R.string.open_settings)) { openDefaultAppsSettings() })
            addView(bigButton("Bật Trợ năng (để bỏ qua quảng cáo)") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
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
        a11yStatus.text = if (ScreenControlService.isEnabled(this)) "Trợ năng: đã bật"
        else "Trợ năng: CHƯA bật - cần để nói \"bỏ qua quảng cáo\""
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
