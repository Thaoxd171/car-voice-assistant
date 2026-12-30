package com.thao.carvoice

import java.util.Locale

/** Nhận ra nút "Bỏ qua quảng cáo" của YouTube từ chữ / mô tả / id của một phần tử trên màn hình. */
object SkipAd {
    private val LABELS = setOf(
        "bỏ qua", "bỏ qua quảng cáo", "bỏ qua các quảng cáo", "skip", "skip ad", "skip ads",
    )

    fun isSkipButton(text: CharSequence?, description: CharSequence?, viewId: String?): Boolean {
        val id = viewId?.lowercase(Locale.ROOT).orEmpty()
        if (id.contains("skip_ad") || id.contains("ad_skip") || id.contains("skip_button")) return true
        return listOf(text, description).any { label ->
            val t = label?.toString()?.lowercase(Locale("vi", "VN"))
                ?.replace(Regex("""[›>▶︎»]"""), " ")?.replace(Regex("""\s+"""), " ")?.trim()
            t != null && t in LABELS
        }
    }

    /** Nút (và chữ bên trong nó) còn số đếm ngược, ví dụ "Bỏ qua sau 5": chưa bấm được. */
    fun isCountingDown(labels: List<CharSequence?>): Boolean = labels.any { l -> l?.any { it.isDigit() } == true }

    /**
     * Phần tử cha có đúng là khung của nút không. Cha to hơn nhiều (cả vùng quảng cáo) thì không được
     * bấm vào cha, vì sẽ mở trang của nhà quảng cáo.
     */
    fun isButtonFrame(width: Int, height: Int, parentWidth: Int, parentHeight: Int): Boolean =
        width > 0 && height > 0 && parentWidth <= width * 3 && parentHeight <= height * 4
}

/**
 * Khi nào tự bấm nút Bỏ qua: cách nhau ít nhất 2 giây, tối đa 3 lần cho một lần nút hiện
 * (bấm mãi không được thì thôi); nút biến mất rồi hiện lại thì tính từ đầu.
 */
class AutoSkip {
    var tries = 0
        private set
    private var lastAt = Long.MIN_VALUE

    fun shouldClick(now: Long, buttonReady: Boolean): Boolean {
        if (!buttonReady) { tries = 0; lastAt = Long.MIN_VALUE; return false }
        if (tries >= MAX_TRIES) return false
        if (lastAt != Long.MIN_VALUE && now - lastAt < GAP_MS) return false
        tries++
        lastAt = now
        return true
    }

    companion object {
        const val MAX_TRIES = 3
        const val GAP_MS = 2_000L
    }
}
