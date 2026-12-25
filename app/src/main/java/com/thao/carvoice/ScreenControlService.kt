package com.thao.carvoice

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Dịch vụ Trợ năng: chỉ làm việc khi có lệnh giọng nói (không theo dõi gì khác).
 * Hiện có: bấm nút "Bỏ qua quảng cáo" trên màn hình.
 */
class ScreenControlService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        instance = this
        log("Trợ năng đã bật")
        scheduleUpload(2_000)
        if (Build.VERSION.SDK_INT >= 26) try {
            (getSystemService(Context.AUDIO_SERVICE) as AudioManager).registerAudioPlaybackCallback(playbackWatcher, main)
        } catch (t: Throwable) { log("Không theo dõi được nguồn phát: $t") }
    }

    // Nhật ký có dòng mới từ dịch vụ này thì tự gửi lên GitHub (gom các dòng trong vài giây thành một lần gửi).
    private var dirty = false
    private val uploadLog = Runnable {
        if (dirty) { dirty = false; ReportUploader.sendEvents(applicationContext, "KEY") }
    }
    private fun log(text: String) { EventLog.add(this, text); dirty = true }
    private fun scheduleUpload(delayMs: Long = 20_000) {
        main.removeCallbacks(uploadLog)
        main.postDelayed(uploadLog, delayMs)
    }

    private var lastKeyAt = 0L
    private var lastWindow = ""

    /** Trong 20 giây sau một phím cứng: ghi app nào lên trước, để biết phím đó làm đầu xe mở gì. */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val window = "${event.packageName}/${event.className}"
        if (window == lastWindow) return
        lastWindow = window
        if (System.currentTimeMillis() - lastKeyAt < 20_000) log("Sau phím cứng: cửa sổ lên trước = $window")
        // Bản chẩn đoán: nút ▶ vô lăng không tới đây dưới dạng phím (báo cáo xe 26-12), nên ghi mọi lần
        // đổi app lên trước để thấy đầu xe làm gì khi bấm nút đó.
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg != lastPackage && pkg != packageName) {
            lastPackage = pkg
            log("Cửa sổ lên trước: $window")
            scheduleUpload()
        }
    }

    private var lastPackage = ""
    private var lastPlayers = ""

    /** Bản chẩn đoán: ghi khi số nguồn đang phát nhạc đổi (bấm nút vô lăng có làm app khác phát không). */
    private val playbackWatcher by lazy { object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            val now = configs.orEmpty().map { it.audioAttributes.usage }.sorted().joinToString(",")
            if (now == lastPlayers) return
            lastPlayers = now
            log("Nguồn đang phát (usage): [$now], app lên trước = ${rootInActiveWindow?.packageName}")
            scheduleUpload()
        }
    } }
    override fun onInterrupt() {}

    /** Ghi kết quả một việc bấm rồi báo cho bên nghe (để gửi báo cáo có kết quả, không chờ lần sau). */
    private fun finished(message: String) {
        EventLog.add(this, message)
        try { onResult?.invoke() } catch (_: Throwable) {}
    }

    private var consumedKey = -1
    private val loggedKeys = mutableSetOf<Int>()

    /**
     * Phím cứng (nút vô lăng). Nút ▶ (MEDIA_NEXT) khi YouTube đang hiện quảng cáo có nút Bỏ qua → bấm
     * Bỏ qua; còn lại để phím đi tiếp (YouTube tự qua bài).
     */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (event.action == KeyEvent.ACTION_UP) {
            if (code == consumedKey) { consumedKey = -1; return true }
            return false
        }
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return code == consumedKey
        // Ghi mỗi loại phím không phải chữ một lần, để biết nút vô lăng gửi phím gì.
        if (!event.isPrintingKey && loggedKeys.add(code)) {
            log("Phím cứng: ${KeyEvent.keyCodeToString(code)} ($code) thiết bị=${event.device?.name}")
        }
        if (!event.isPrintingKey) { lastKeyAt = System.currentTimeMillis(); scheduleUpload() }
        if (code != KeyEvent.KEYCODE_MEDIA_NEXT) return false
        val youtubeInFront = rootInActiveWindow?.packageName?.toString() == YouTube.PACKAGE
        log("Nút ▶: app đang hiện = ${rootInActiveWindow?.packageName}")
        val skip = if (youtubeInFront) findSkip() else null
        return when (WheelKey.decide(code, youtubeInFront, skip != null)) {
            WheelKey.Decision.SKIP_AD -> {
                finished("Nút ▶ vô lăng: bỏ qua quảng cáo (${click(skip!!)})")
                consumedKey = code
                true
            }
            WheelKey.Decision.PASS -> false
        }
    }

    override fun onDestroy() {
        main.removeCallbacks(uploadLog)
        if (Build.VERSION.SDK_INT >= 26) try {
            (getSystemService(Context.AUDIO_SERVICE) as AudioManager).unregisterAudioPlaybackCallback(playbackWatcher)
        } catch (_: Throwable) {}
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** Tìm và bấm nút Bỏ qua; quảng cáo còn đếm ngược thì thử lại tới hết timeoutMs. */
    fun skipAd(timeoutMs: Long = 10_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        fun attempt() {
            val node = findSkip()
            if (node != null) {
                val how = click(node)
                finished("Bỏ qua quảng cáo: đã bấm ($how)")
                return
            }
            if (System.currentTimeMillis() < deadline) {
                main.postDelayed({ attempt() }, 500)
            } else {
                finished("Bỏ qua quảng cáo: không thấy nút. Màn hình có: " + visibleLabels().take(40))
            }
        }
        attempt()
    }

    /** Bấm phần tử có chữ khớp nhất với label ở app đang hiện; chưa thấy thì chờ tới hết timeout. */
    fun clickText(label: String, timeoutMs: Long = 8_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        fun attempt() {
            var best: AccessibilityNodeInfo? = null
            var bestScore = 0
            for (root in roots()) {
                if (root.packageName?.toString() == packageName) continue // không bấm vào chính app này
                walk(root) { n ->
                    if (n.isVisibleToUser) {
                        val rank = maxOf(TextMatch.rank(label, n.text), TextMatch.rank(label, n.contentDescription))
                        // Cùng độ khớp thì ưu tiên phần tử bấm được (nút) hơn dòng chữ.
                        val score = if (rank == 0) 0 else rank * 2 + (if (n.isClickable) 1 else 0)
                        if (score > bestScore) { bestScore = score; best = n }
                    }
                }
            }
            val node = best
            if (node != null) {
                val how = click(node)
                finished("Bấm \"$label\": đã bấm ($how) \"${(node.text ?: node.contentDescription)?.take(40)}\" trong ${node.packageName}")
                return
            }
            if (System.currentTimeMillis() < deadline) {
                main.postDelayed({ attempt() }, 500)
            } else {
                finished("Bấm \"$label\": không thấy. Màn hình có: " + visibleLabels().take(40))
            }
        }
        attempt()
    }

    /** Bấm video thứ n trong danh sách YouTube đang hiện; danh sách chưa tải xong thì chờ tới hết timeout. */
    fun openResult(n: Int, timeoutMs: Long = 8_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        fun attempt() {
            val items = videoItems()
            if (items.size >= n) {
                val target = items[n - 1]
                val how = click(target)
                finished("Mở video số $n: đã bấm ($how) \"${target.contentDescription?.take(60)}\"")
                return
            }
            if (System.currentTimeMillis() < deadline) {
                main.postDelayed({ attempt() }, 500)
            } else {
                finished("Mở video số $n: chỉ thấy ${items.size} video. Màn hình có: " + visibleLabels().take(40))
            }
        }
        attempt()
    }

    /** Các ô video trong cửa sổ YouTube, theo thứ tự từ trên xuống, trái sang phải. */
    private fun videoItems(): List<AccessibilityNodeInfo> {
        val found = mutableListOf<Pair<Rect, AccessibilityNodeInfo>>()
        for (root in roots()) {
            if (root.packageName?.toString() != YouTube.PACKAGE) continue
            walk(root) { n ->
                if (n.isVisibleToUser && YouTubeResults.isVideoItem(n.contentDescription)) {
                    val r = Rect().also { n.getBoundsInScreen(it) }
                    if (r.height() > 80 && found.none { it.first == r }) found.add(r to n)
                }
            }
        }
        return found.sortedWith(compareBy({ it.first.top }, { it.first.left })).map { it.second }
    }

    private fun roots(): List<AccessibilityNodeInfo> {
        val list = windows.orEmpty().mapNotNull { it.root }
        return list.ifEmpty { listOfNotNull(rootInActiveWindow) }
    }

    private fun findSkip(): AccessibilityNodeInfo? {
        for (root in roots()) {
            walk(root) { n ->
                if (n.isVisibleToUser && SkipAd.isSkipButton(n.text, n.contentDescription, n.viewIdResourceName)) return n
            }
        }
        return null
    }

    private inline fun walk(node: AccessibilityNodeInfo, visit: (AccessibilityNodeInfo) -> Unit) {
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.add(node)
        while (stack.isNotEmpty()) {
            val n = stack.removeLast()
            visit(n)
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
    }

    /** Bấm phần tử (hoặc phần tử cha bấm được); không được thì chạm vào giữa nó. */
    private fun click(node: AccessibilityNodeInfo): String {
        var n: AccessibilityNodeInfo? = node
        while (n != null) {
            if (n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return "click"
            n = n.parent
        }
        val r = Rect().also { node.getBoundsInScreen(it) }
        val path = Path().apply { moveTo(r.exactCenterX(), r.exactCenterY()) }
        dispatchGesture(GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60)).build(), null, null)
        return "chạm ${r.centerX()},${r.centerY()}"
    }

    private fun visibleLabels(): List<String> {
        val out = mutableListOf<String>()
        for (root in roots()) {
            walk(root) { n ->
                if (n.isVisibleToUser) {
                    val label = n.text ?: n.contentDescription
                    if (!label.isNullOrBlank()) out.add(label.toString().take(40))
                    else n.viewIdResourceName?.let { out.add("#" + it.substringAfter(":id/")) }
                }
            }
        }
        return out.distinct()
    }

    companion object {
        @Volatile var instance: ScreenControlService? = null
            private set
        /** Được gọi sau mỗi việc bấm (xong hoặc không thấy). */
        @Volatile var onResult: (() -> Unit)? = null

        fun isEnabled(context: Context): Boolean {
            val me = ComponentName(context, ScreenControlService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            return enabled.split(':').any { it.equals(me, true) ||
                it.equals(me.replace("/com.thao.carvoice.", "/."), true) }
        }
    }
}
