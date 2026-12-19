package com.thao.carvoice

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import com.thao.carvoice.Ui.text

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val info = packageManager.getPackageInfo(packageName, 0)
        val versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()

        setContentView(Ui.screen(this, center = false) {
            text(getString(R.string.app_name), 40f, Ui.ACCENT, bold = true)
            text("Phiên bản ${info.versionName} (build $versionCode)", 24f, Ui.MUTED, topDp = 8)
            text(getString(R.string.howto_title), 30f, bold = true, topDp = 32)
            text(getString(R.string.howto_body), 24f, topDp = 12)

            val button = Button(context).apply {
                text = getString(R.string.open_settings)
                textSize = 24f
                setOnClickListener { openDefaultAppsSettings() }
            }
            addView(button, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(context, 24) })
        })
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
