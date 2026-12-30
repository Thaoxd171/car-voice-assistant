package com.thao.carvoice

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Dịch vụ Trợ năng: bấm nút trên màn hình theo lệnh giọng nói, và tự bấm "Bỏ qua" khi YouTube hiện
 * quảng cáo bỏ qua được.
 */
class ScreenControlService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        instance = this
        log("Trợ năng đã bật")
        scheduleUpload(2_000)
        main.removeCallbacks(autoSkipTick)
        main.post(autoSkipTick)
    }

    /** Bị tắt trong Cài đặt thì có dòng này; bị đầu xe dừng hẳn app thì không (để phân biệt từ xa). */
    override fun onUnbind(intent: Intent?): Boolean {
        EventLog.add(this, "Trợ năng bị tắt")
        return super.onUnbind(intent)
    }

    private val autoSkip = AutoSkip()
    private val autoSkipTick = object : Runnable {
        override fun run() {
            try { autoSkipOnce() } catch (t: Throwable) { Log.w("CarVoice", "Tự bỏ qua quảng cáo lỗi", t) }
            main.postDelayed(this, AUTO_SKIP_EVERY_MS)
        }
    }

    /** YouTube đang hiện nút Bỏ qua thì bấm luôn, không cần nút vô lăng hay lệnh giọng nói. */
    private fun autoSkipOnce() {
        val node = findSkip(youtubeOnly = true)
        if (!autoSkip.shouldClick(SystemClock.uptimeMillis(), node != null)) return
        log("Tự bỏ qua quảng cáo: lần ${autoSkip.tries} (${clickSkip(node!!)})")
        if (autoSkip.tries == AutoSkip.MAX_TRIES) log("Nút Bỏ qua vẫn còn. Màn hình có: " + visibleLabels().take(40))
        scheduleUpload()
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

    /**
     * Trong 20 giây sau một phím cứng: ghi app nào lên trước, để biết phím đó làm đầu xe mở gì.
     * Các loại sự kiện khác (nội dung đổi, cuộn) không xử lý ở đây nhưng vẫn phải đăng ký trong
     * accessibility_config: không nhận chúng thì Android trả màn hình cũ (nút đã mất vẫn thấy còn).
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val window = "${event.packageName}/${event.className}"
        if (window == lastWindow) return
        lastWindow = window
        if (System.currentTimeMillis() - lastKeyAt < 20_000) log("Sau phím cứng: cửa sổ lên trước = $window")
    }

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
        val skip = if (youtubeInFront) findSkip(youtubeOnly = true) else null
        return when (WheelKey.decide(code, youtubeInFront, skip != null)) {
            WheelKey.Decision.SKIP_AD -> {
                finished("Nút ▶ vô lăng: bỏ qua quảng cáo (${clickSkip(skip!!)})")
                consumedKey = code
                true
            }
            WheelKey.Decision.PASS -> false
        }
    }

    override fun onDestroy() {
        main.removeCallbacks(uploadLog)
        main.removeCallbacks(autoSkipTick)
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** Tìm và bấm nút Bỏ qua; quảng cáo còn đếm ngược thì thử lại tới hết timeoutMs. */
    fun skipAd(timeoutMs: Long = 10_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        fun attempt() {
            val node = findSkip()
            if (node != null) {
                val how = clickSkip(node)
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

    /**
     * Nút Bỏ qua đang bấm được (đã hết đếm ngược). Nhiều phần tử khớp (khung + chữ bên trong) thì lấy
     * phần tử bấm được, rồi tới phần tử nhỏ nhất.
     */
    private fun findSkip(youtubeOnly: Boolean = false): AccessibilityNodeInfo? {
        val found = mutableListOf<AccessibilityNodeInfo>()
        for (root in roots()) {
            if (youtubeOnly && root.packageName?.toString() != YouTube.PACKAGE) continue
            walk(root) { n ->
                if (n.isVisibleToUser && SkipAd.isSkipButton(n.text, n.contentDescription, n.viewIdResourceName)) found.add(n)
            }
        }
        // refresh() hỏi thẳng app đang hiện: nút vừa biến mất thì loại, kẻo bấm trúng quảng cáo nằm dưới nó.
        return found.filter { n ->
            n.refresh() && n.isVisibleToUser &&
                SkipAd.isSkipButton(n.text, n.contentDescription, n.viewIdResourceName) &&
                !SkipAd.isCountingDown(labelsIn(n))
        }.minWithOrNull(
            compareBy<AccessibilityNodeInfo>({ !it.isClickable }, { n ->
                Rect().also { n.getBoundsInScreen(it) }.let { it.width().toLong() * it.height() }
            }))
    }

    /** Mọi chữ / mô tả của phần tử và các phần tử con. */
    private fun labelsIn(node: AccessibilityNodeInfo): List<CharSequence?> {
        val out = mutableListOf<CharSequence?>()
        walk(node) { out.add(it.text); out.add(it.contentDescription) }
        return out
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

    /** Bấm nút Bỏ qua: chỉ bấm chính nó hoặc khung vừa sát nó, không bấm lan ra cả vùng quảng cáo. */
    private fun clickSkip(node: AccessibilityNodeInfo): String {
        val r = Rect().also { node.getBoundsInScreen(it) }
        return click(node) { parent ->
            val p = Rect().also { parent.getBoundsInScreen(it) }
            SkipAd.isButtonFrame(r.width(), r.height(), p.width(), p.height())
        }
    }

    /** Bấm phần tử (hoặc phần tử cha bấm được, nếu cha được phép); không được thì chạm vào giữa nó. */
    private fun click(node: AccessibilityNodeInfo, allowed: (AccessibilityNodeInfo) -> Boolean = { true }): String {
        var n: AccessibilityNodeInfo? = node
        while (n != null) {
            if (n.isClickable && (n === node || allowed(n)) && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return "click"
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

        private const val AUTO_SKIP_EVERY_MS = 1_000L
    }
}
