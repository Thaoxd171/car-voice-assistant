package com.thao.carvoice

/** Chấm điểm một phần tử trên màn hình so với chữ người dùng bảo bấm ("đăng nhập"). 0 = không khớp. */
object TextMatch {
    fun rank(spoken: String, candidate: CharSequence?): Int {
        val q = AppMatcher.compact(spoken)
        val c = AppMatcher.compact(candidate?.toString() ?: return 0)
        if (q.isEmpty() || c.isEmpty()) return 0
        return when {
            c == q -> 3
            c.startsWith(q) && c.length <= q.length * 2 -> 2
            q.length >= 4 && c.contains(q) && c.length <= q.length * 3 -> 1
            else -> 0
        }
    }
}
