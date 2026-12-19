package com.thao.carvoice

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import com.thao.carvoice.Ui.text
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Được mở khi bấm nút mic trên vô lăng (VOICE_COMMAND / ASSIST / SEARCH_LONG_PRESS).
 * Hiện action đã nhận và giờ, rồi gửi báo cáo đầu xe (kèm intent đã nhận) lên GitHub.
 */
class VoiceActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        show(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show(intent)
    }

    private fun show(intent: Intent?) {
        val action = intent?.action ?: "(không có action)"
        val time = SimpleDateFormat("HH:mm:ss  dd/MM/yyyy", Locale.getDefault()).format(Date())
        Log.i(TAG, "Nhận intent: action=$action extras=${intent?.extras?.keySet()} lúc $time")
        EventLog.add(this, "VoiceActivity mở: action=$action flags=0x${Integer.toHexString(intent?.flags ?: 0)} " +
            "từ=${referrer ?: "?"}")

        lateinit var status: TextView
        setContentView(Ui.screen(this, center = true) {
            text(getString(R.string.received_title), 44f, Ui.ACCENT, bold = true)
            text(action, 28f, topDp = 24)
            text(time, 28f, Ui.MUTED, topDp = 16)
            status = text("Đang gửi báo cáo lên GitHub…", 20f, Ui.MUTED, topDp = 24)
        })
        ReportUploader.send(this, action, intent) { status.text = it }
    }

    companion object {
        private const val TAG = "CarVoice"
    }
}
