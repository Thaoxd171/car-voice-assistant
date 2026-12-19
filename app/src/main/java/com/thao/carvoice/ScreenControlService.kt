package com.thao.carvoice

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
        EventLog.add(this, "Trợ năng đã bật")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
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
                EventLog.add(this, "Bỏ qua quảng cáo: đã bấm ($how)")
                return
            }
            if (System.currentTimeMillis() < deadline) {
                main.postDelayed({ attempt() }, 500)
            } else {
                EventLog.add(this, "Bỏ qua quảng cáo: không thấy nút. Màn hình có: " + visibleLabels().take(40))
            }
        }
        attempt()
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

        fun isEnabled(context: Context): Boolean {
            val me = ComponentName(context, ScreenControlService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            return enabled.split(':').any { it.equals(me, true) ||
                it.equals(me.replace("/com.thao.carvoice.", "/."), true) }
        }
    }
}
