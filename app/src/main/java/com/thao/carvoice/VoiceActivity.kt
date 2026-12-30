package com.thao.carvoice

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.thao.carvoice.Ui.text
import java.util.Locale

/**
 * Mở khi bấm nút mic vô lăng (VOICE_ASSIST từ com.syu.ms trên xe FYT).
 * Hỏi "Bạn muốn tìm gì?" → nghe tiếng Việt → mở YouTube tìm câu vừa nói.
 */
class VoiceActivity : Activity() {

    private lateinit var title: TextView
    private lateinit var heard: TextView
    private lateinit var status: TextView
    private lateinit var retry: Button
    private lateinit var a11yWarning: LinearLayout

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var listening = false
    private var session = 0
    private var trigger = "?"
    private var listenStart = 0L
    private var lastPartial = ""
    // Số liệu của lượt nghe, ghi vào nhật ký để phân tích từ xa (ngôn ngữ, độ to micro, các chữ tạm…).
    private var language = LANG_VI
    private var rmsMax = -100f
    private var speechBeganMs = -1L
    private val partials = mutableListOf<String>()
    private var bundleNotes = ""
    private val decide = Runnable { decideFromPartial() }
    private val noSpeech = Runnable {
        if (listening && lastPartial.isBlank()) fail("Không nghe rõ. Bấm \"Nói lại\" hoặc nút mic.", "không nghe thấy chữ nào sau ${NO_SPEECH_MS / 1000} giây")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(Ui.screen(this, center = true) {
            title = text("Mời bạn nói", 40f, Ui.ACCENT, bold = true)
            text("Ví dụ: \"phát nhạc bolero\" · \"mở bài đầu tiên\" · \"next\" · \"bỏ qua quảng cáo\" · \"mở Vietmap\" · \"bấm đăng nhập\" · \"tiếng Anh\" (rồi nói tên bài tiếng Anh)", 22f, Ui.MUTED, topDp = 8)
            heard = text("", 36f, topDp = 24)
            status = text("", 22f, Ui.MUTED, topDp = 16)
            a11yWarning = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER
                visibility = View.GONE
                text("Trợ năng đang TẮT: chưa tự bỏ qua quảng cáo được.", 26f, 0xFFFF5252.toInt(), bold = true, topDp = 24)
                addView(Ui.button(context, "Bật Trợ năng") { openAccessibilitySettings() })
            }
            addView(a11yWarning)
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            retry = Ui.button(context, "Nói lại") { start("nút Nói lại") }
            row.addView(retry)
            row.addView(Ui.button(context, "Đóng") { finish() }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = Ui.dp(context, 24) })
            addView(row, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(context, 32) })
        })
        tts = TextToSpeech(this) { ok ->
            ttsReady = ok == TextToSpeech.SUCCESS &&
                (tts?.setLanguage(Locale("vi", "VN")) ?: TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
        }
        onTrigger(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        onTrigger(intent)
    }

    /** Mỗi lần màn hình này hiện: Trợ năng đang tắt thì tự bật lại, không được thì hiện nhắc màu đỏ. */
    override fun onResume() {
        super.onResume()
        val enabled = Accessibility.ensureEnabled(this, "nút mic")
        a11yWarning.visibility = if (enabled) View.GONE else View.VISIBLE
    }

    /** Dừng nghe rồi mở màn hình Trợ năng của đầu xe. */
    private fun openAccessibilitySettings() {
        session++
        stopListening()
        tts?.stop()
        retry.isEnabled = true
        status.text = if (Accessibility.openSettings(this, "màn hình nút mic"))
            "Chọn \"${getString(R.string.app_name)}\" rồi gạt Bật."
        else "Đầu xe không mở được màn hình Trợ năng. Vào Cài đặt của xe và tìm mục Trợ năng / Accessibility."
    }

    private fun onTrigger(intent: Intent?) {
        trigger = intent?.action ?: "(không có action)"
        EventLog.add(this, "VoiceActivity mở: action=$trigger flags=0x${Integer.toHexString(intent?.flags ?: 0)} " +
            "từ=${referrer ?: "?"}")
        start("nút mic")
    }

    /** Bắt đầu một lượt: xin quyền micro nếu cần → hỏi → nghe. */
    private fun start(reason: String, lang: String = LANG_VI) {
        session++
        stopListening()
        language = lang
        retry.isEnabled = false
        heard.text = ""
        title.text = if (lang == LANG_EN) "Speak English" else "Mời bạn nói"
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            status.text = "Cần quyền micro - bấm \"Cho phép\"."
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            fail("Máy không có bộ nhận giọng nói.")
            return
        }
        Log.i(TAG, "Bắt đầu lượt nghe ($reason)")
        promptThenListen(session)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode != REQ_MIC) return
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) start("vừa cấp quyền micro")
        else fail("Chưa có quyền micro. Vào Cài đặt → Ứng dụng → Trợ lý giọng nói xe → Quyền → Micro.")
    }

    /** Nói câu hỏi rồi mới nghe (để micro không thu lại tiếng loa). TTS lỗi/chậm thì nghe luôn. */
    private fun promptThenListen(s: Int) {
        val engine = tts
        if (!ttsReady || engine == null) {
            // TTS có thể chưa khởi tạo xong: chờ tối đa 1.5 giây rồi nghe.
            status.text = "Mời nói…"
            main.postDelayed({ if (s == session && !listening) listen(s) }, if (engine == null) 0 else 1500)
            return
        }
        status.text = "Mời nói…"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { main.post { if (s == session && !listening) listen(s) } }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { main.post { if (s == session && !listening) listen(s) } }
        })
        engine.speak(if (language == LANG_EN) "Mời nói tiếng Anh" else "Mời bạn nói", TextToSpeech.QUEUE_FLUSH, null, "ask$s")
        main.postDelayed({ if (s == session && !listening) listen(s) }, 4000)
    }

    private fun listen(s: Int) {
        if (s != session || isFinishing) return
        listening = true
        listenStart = System.currentTimeMillis()
        lastPartial = ""
        rmsMax = -100f
        speechBeganMs = -1L
        partials.clear()
        bundleNotes = ""
        main.postDelayed(noSpeech, NO_SPEECH_MS)
        requestAudioFocus()
        val rec = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = rec
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status.text = "Đang nghe…" }
            override fun onBeginningOfSpeech() {
                status.text = "Đang nghe…"
                if (speechBeganMs < 0) speechBeganMs = System.currentTimeMillis() - listenStart
            }
            override fun onRmsChanged(rmsdB: Float) { if (rmsdB > rmsMax) rmsMax = rmsdB }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                status.text = "Đang hiểu…"
                // Đầu xe này chờ kết quả cuối rất lâu (10-20 giây): đã có chữ thì làm luôn.
                if (s == session && lastPartial.isNotBlank()) { main.removeCallbacks(decide); main.post(decide) }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partial: Bundle?) {
                if (s != session) return
                val text = partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    ?.takeIf { it.isNotBlank() } ?: return
                heard.text = text
                if (text == lastPartial) return
                lastPartial = text
                if (partials.size < 12) partials.add(text)
                bundleNotes = describeBundle(partial)
                // Chữ đứng yên một lúc thì coi như nói xong: lệnh ngắn chờ ít, tìm kiếm chờ lâu hơn.
                main.removeCallbacks(decide)
                main.postDelayed(decide, VoiceCommand.settleDelayMs(text))
            }
            override fun onResults(results: Bundle?) {
                if (s != session) return
                val all = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                bundleNotes = describeBundle(results)
                done(all)
            }
            override fun onError(error: Int) {
                if (s != session) return
                fail(errorText(error), "lỗi nhận giọng nói $error")
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        // Lượt tiếng Việt: xin bộ nhận dạng Google tự nhận thêm tiếng Anh (tham số không chính thức,
        // bản Google nào không hỗ trợ thì bỏ qua). Lượt tiếng Anh (sau lệnh "tiếng Anh"): chỉ en-US.
        if (language == LANG_VI) i.putExtra(EXTRA_ADDITIONAL_LANGUAGES, arrayOf(LANG_EN))
        try {
            rec.startListening(i)
        } catch (t: Throwable) {
            fail("Không bật được micro: ${t.javaClass.simpleName}", "startListening lỗi $t")
        }
    }

    private fun decideFromPartial() {
        if (!listening || lastPartial.isBlank()) return
        done(listOf(lastPartial), "kết quả tạm")
    }

    private fun done(all: List<String>, source: String = "kết quả cuối") {
        val seconds = (System.currentTimeMillis() - listenStart) / 100 / 10.0
        val source = "$source, $language"
        val details = listenDetails()
        stopListening()
        val best = all.firstOrNull().orEmpty()
        heard.text = best
        EventLog.add(this, details)
        if (VoiceCommand.parse(best) == VoiceCommand.Action.ListenEnglish) {
            EventLog.add(this, "Nghe được ($source, ${seconds}s): ${all.take(3)} → nghe lại bằng tiếng Anh")
            start("lệnh tiếng Anh", LANG_EN)
            return
        }
        // "mở <tên app>": có app trên xe khớp tên thì mở app; không thì hiểu theo lệnh YouTube như cũ.
        val request = VoiceCommand.appRequest(best)
        val match = request?.let { AppMatcher.find(it.appName, launcherApps()) } ?: AppMatcher.Result.None
        if (match is AppMatcher.Result.Ambiguous) {
            val names = match.apps.joinToString(", ") { it.label }
            EventLog.add(this, "Nghe được ($source, ${seconds}s): ${all.take(3)} → nhiều app khớp: $names")
            fail("Có nhiều app tên giống vậy: $names. Hãy nói rõ tên.")
            return
        }
        val action = if (match is AppMatcher.Result.Found) null else VoiceCommand.parse(best)
        val result = try {
            when (action) {
                null -> openApp((match as AppMatcher.Result.Found).app, request?.thenClick)
                is VoiceCommand.Action.ClickText -> clickText(action.label)
                is VoiceCommand.Action.YouTubeSearch -> {
                    status.text = "Đang mở YouTube: ${action.query}"
                    "YouTube tìm \"${action.query}\" (" + YouTube.search(this, action.query) + ")"
                }
                VoiceCommand.Action.OpenYouTube -> { status.text = "Đang mở YouTube"; "mở YouTube (" + YouTube.open(this) + ")" }
                VoiceCommand.Action.Empty, VoiceCommand.Action.ListenEnglish -> null
                VoiceCommand.Action.MediaNext -> media(KeyEvent.KEYCODE_MEDIA_NEXT, "Qua bài tiếp")
                VoiceCommand.Action.MediaPrevious -> media(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Về bài trước")
                VoiceCommand.Action.MediaPause -> media(KeyEvent.KEYCODE_MEDIA_PAUSE, "Tạm dừng")
                VoiceCommand.Action.MediaPlay -> media(KeyEvent.KEYCODE_MEDIA_PLAY, "Phát tiếp")
                VoiceCommand.Action.SkipAd -> skipAd()
                is VoiceCommand.Action.YouTubePlay -> {
                    status.text = "Đang phát trên YouTube: ${action.query}"
                    val how = YouTube.play(this, action.query)
                    // YouTube không nhận lệnh phát: đã tìm kiếm, bấm kết quả đầu bằng Trợ năng (nếu bật).
                    if (how == "search") ScreenControlService.instance?.let { sv -> main.postDelayed({ sv.openResult(1) }, 1500) }
                    "YouTube phát \"${action.query}\" ($how)"
                }
                is VoiceCommand.Action.OpenResult -> openResult(action.n)
            }
        } catch (t: Throwable) {
            "mở YouTube lỗi: $t"
        }
        EventLog.add(this, "Nghe được ($source, ${seconds}s): ${all.take(3)} → ${result ?: "không có lệnh"}")
        if (result == null) {
            fail("Không nghe rõ. Bấm \"Nói lại\" hoặc nút mic.")
            return
        }
        sendLightReport("VOICE_RESULT")
        if (!result.contains("lỗi")) finish() else fail("Không mở được YouTube.")
    }

    /**
     * Phím media cho app đang phát. Chờ một chút sau khi trả quyền âm thanh (lúc nghe đã tạm dừng
     * YouTube) để YouTube nhận lại rồi mới bấm phím.
     */
    private fun media(keyCode: Int, label: String): String {
        status.text = label
        val app = applicationContext
        main.postDelayed({ MediaControl.press(app, keyCode) }, 600)
        return "phím media: $label"
    }

    private fun launcherApps(): List<AppMatcher.App> =
        packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        ).filter { it.activityInfo.packageName != packageName }
            .map { AppMatcher.App(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }

    /** Mở app; có thenClick thì chờ app hiện rồi bấm nút đó (cần Trợ năng). */
    private fun openApp(app: AppMatcher.App, thenClick: String?): String {
        val launch = packageManager.getLaunchIntentForPackage(app.packageName)
            ?: return "mở ${app.label} lỗi: không có màn hình khởi động"
        status.text = "Đang mở ${app.label}"
        startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        if (thenClick == null) return "mở app ${app.label}"
        val service = ScreenControlService.instance
            ?: return "mở app ${app.label}; chưa bật Trợ năng nên không bấm được \"$thenClick\""
        main.postDelayed({ service.clickText(thenClick, 15_000) }, 1500)
        return "mở app ${app.label} rồi bấm \"$thenClick\""
    }

    private fun clickText(label: String): String {
        val service = ScreenControlService.instance
            ?: return skipAd().replace("bỏ qua quảng cáo", "bấm \"$label\"")
        status.text = "Bấm \"$label\""
        main.postDelayed({ service.clickText(label) }, 700)
        return "bấm \"$label\": đang tìm"
    }

    private fun openResult(n: Int): String {
        val service = ScreenControlService.instance
            ?: return skipAd().replace("bỏ qua quảng cáo", "mở video số $n") // cùng thông báo cần bật Trợ năng
        status.text = "Mở video số $n"
        main.postDelayed({ service.openResult(n) }, 700)
        return "mở video số $n: đang tìm"
    }

    /** Đóng màn hình nghe để lộ YouTube, rồi dịch vụ Trợ năng tìm và bấm nút Bỏ qua. */
    private fun skipAd(): String {
        val service = ScreenControlService.instance
        if (service == null) {
            openAccessibilitySettings()
            return "bỏ qua quảng cáo lỗi: chưa bật Trợ năng"
        }
        status.text = "Bỏ qua quảng cáo"
        main.postDelayed({ service.skipAd() }, 700)
        return "bỏ qua quảng cáo: đang tìm nút"
    }

    private fun fail(message: String, log: String? = null) {
        val details = if (listening) listenDetails() else null
        stopListening()
        status.text = message
        retry.isEnabled = true
        if (log != null) {
            if (details != null) EventLog.add(this, details)
            EventLog.add(this, log)
            // Lượt hỏng cũng gửi báo cáo ngay, không chờ tới lượt thành công kế tiếp.
            ReportUploader.send(this, "VOICE_FAIL", intent, light = true) {}
        }
    }

    /** Một dòng số liệu của lượt nghe vừa xong, để đọc từ xa vì sao nghe sai / không nghe được. */
    private fun listenDetails(): String =
        "Lượt nghe: ngôn ngữ=$language" + (if (language == LANG_VI) "+$LANG_EN" else "") +
            " micToNhất=${"%.1f".format(Locale.US, rmsMax)}dB" +
            " bắtĐầuNói=${if (speechBeganMs < 0) "chưa" else "${speechBeganMs}ms"}" +
            " chữTạm=${partials.joinToString(" | ")}" +
            (if (bundleNotes.isNotEmpty()) " thêm={$bundleNotes}" else "")

    /** Mọi thứ bộ nhận dạng trả kèm ngoài câu chữ (độ tin cậy, ngôn ngữ nhận ra… tuỳ bản Google). */
    private fun describeBundle(b: Bundle?): String {
        if (b == null) return ""
        return b.keySet().filter { it != SpeechRecognizer.RESULTS_RECOGNITION }.sorted().joinToString("; ") { k ->
            @Suppress("DEPRECATION")
            val v = when (val raw = b.get(k)) {
                is FloatArray -> raw.joinToString(",") { "%.2f".format(Locale.US, it) }
                is Array<*> -> raw.joinToString(",")
                else -> raw.toString()
            }
            "${k.substringAfterLast('.')}=${v.take(120)}"
        }.take(400)
    }

    private fun errorText(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "Không nghe rõ. Bấm \"Nói lại\" hoặc nút mic."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
            "Lỗi mạng khi nhận giọng nói (mã $code)."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Thiếu quyền micro (mã $code)."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Bộ nhận giọng nói đang bận, thử lại (mã $code)."
        SpeechRecognizer.ERROR_AUDIO -> "Lỗi micro (mã $code)."
        else -> "Lỗi nhận giọng nói (mã $code)."
    }

    private fun stopListening() {
        listening = false
        main.removeCallbacks(decide)
        main.removeCallbacks(noSpeech)
        recognizer?.let { try { it.cancel(); it.destroy() } catch (_: Throwable) {} }
        recognizer = null
        abandonAudioFocus()
    }

    // Vặn nhỏ/tạm dừng nhạc trong lúc nghe.
    private val focusListener = AudioManager.OnAudioFocusChangeListener { }
    @Suppress("DEPRECATION")
    private fun requestAudioFocus() {
        (getSystemService(Context.AUDIO_SERVICE) as AudioManager)
            .requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
    }
    @Suppress("DEPRECATION")
    private fun abandonAudioFocus() {
        (getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocus(focusListener)
    }

    private fun sendLightReport(name: String) {
        // Việc bấm bằng Trợ năng xong sau khi màn hình này đóng: gửi thêm một báo cáo có kết quả.
        ScreenControlService.onResult = { ReportUploader.send(this, "ACTION_RESULT", intent, light = true) {} }
        ReportUploader.send(this, name, intent, light = true) {}
    }

    override fun onDestroy() {
        session++
        stopListening()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CarVoice"
        private const val REQ_MIC = 1
        private const val NO_SPEECH_MS = 10_000L
        private const val LANG_VI = "vi-VN"
        private const val LANG_EN = "en-US"
        private const val EXTRA_ADDITIONAL_LANGUAGES = "android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES"
    }
}
