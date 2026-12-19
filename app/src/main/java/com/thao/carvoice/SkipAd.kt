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
}
