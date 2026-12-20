package com.thao.carvoice

import java.text.Normalizer
import java.util.Locale

/** Tìm app theo tên nói ra ("mở vietmap") trong danh sách app có biểu tượng trên xe. */
object AppMatcher {
    data class App(val label: String, val packageName: String)

    sealed class Result {
        data class Found(val app: App) : Result()
        /** Nhiều app khớp như nhau: không đoán, hỏi lại người dùng. */
        data class Ambiguous(val apps: List<App>) : Result()
        object None : Result()
    }

    /**
     * Tên gọi tắt đã chốt → package. "vietmap" là VIETMAP LIVE (app dẫn đường); muốn app kia thì nói "vietmap s1".
     */
    private val ALIASES = mapOf(
        "vietmap" to "vn.vietmap.live",
        "vietmaplive" to "vn.vietmap.live",
        "vietmaps1" to "com.vietmap.s1OBU",
        "s1" to "com.vietmap.s1OBU",
    )

    /** Bỏ dấu, chữ thường, bỏ mọi ký tự không phải chữ/số: "Việt Map" → "vietmap". */
    fun compact(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT).replace('đ', 'd'), Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "").replace(Regex("""[^a-z0-9]"""), "")

    fun find(spoken: String, apps: List<App>): Result {
        val q = compact(spoken)
        if (q.length < 2) return Result.None
        ALIASES[q]?.let { pkg -> apps.firstOrNull { it.packageName == pkg }?.let { return Result.Found(it) } }
        val exact = apps.filter { compact(it.label) == q }
        if (exact.size == 1) return Result.Found(exact[0])
        if (exact.size > 1) return Result.Ambiguous(exact)
        // Tên app bắt đầu bằng câu nói ("camera" → "Camera 360 độ"). Không khớp "chứa" để "mở nhạc" vẫn là YouTube.
        val starts = if (q.length >= 3) apps.filter { compact(it.label).startsWith(q) } else emptyList()
        return when (starts.size) {
            0 -> Result.None
            1 -> Result.Found(starts[0])
            else -> Result.Ambiguous(starts)
        }
    }
}
