package com.thao.carvoice

import java.util.Locale

/** Nhận ra một ô video trong danh sách kết quả YouTube từ mô tả (content description) của nó. */
object YouTubeResults {
    private val DURATION = Regex("""\b\d{1,2}:\d{2}(:\d{2})?\b""")
    private val WORDS = listOf("phút", "giây", "giờ", "lượt xem", "minutes", "seconds", "hours", "views")

    fun isVideoItem(description: CharSequence?): Boolean {
        val d = description?.toString()?.lowercase(Locale("vi", "VN")) ?: return false
        if (d.length < 20) return false
        if (d.contains("quảng cáo") || d.contains("sponsored") || d.startsWith("ad ")) return false
        if (d.startsWith("tác vụ khác") || d.startsWith("action menu") || d.startsWith("đi tới kênh") ||
            d.startsWith("go to channel")) return false
        return DURATION.containsMatchIn(d) || WORDS.any { d.contains(it) }
    }
}
