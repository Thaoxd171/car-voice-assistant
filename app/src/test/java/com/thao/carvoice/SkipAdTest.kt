package com.thao.carvoice

import org.junit.Assert.assertEquals
import org.junit.Test

/** Bảng phần tử trên màn hình → có phải nút "Bỏ qua quảng cáo" không. */
class SkipAdTest {
    private data class C(val text: String?, val desc: String?, val id: String?, val skip: Boolean)

    private val cases = listOf(
        C("Bỏ qua", null, null, true),
        C("Bỏ qua quảng cáo", null, null, true),
        C(null, "Bỏ qua quảng cáo", null, true),
        C("Bỏ qua ›", null, null, true),
        C("Skip ad", null, null, true),
        C("Skip Ads", null, null, true),
        C("SKIP", null, null, true),
        C(null, null, "com.google.android.youtube:id/skip_ad_button", true),
        C(null, null, "com.google.android.youtube:id/modern_skip_ad_text", true),
        // Đếm ngược: chưa bấm được
        C("Bỏ qua sau 5", null, null, false),
        C("Có thể bỏ qua quảng cáo sau 3 giây", null, null, false),
        C("Ad will end in 5", null, null, false),
        // Phần tử khác
        C("Quảng cáo", null, null, false),
        C("Truy cập trang web", null, null, false),
        C(null, null, "com.google.android.youtube:id/player_view", false),
        C(null, null, null, false),
        C("", "", "", false),
    )

    @Test
    fun skipButtonTable() {
        for (c in cases) {
            assertEquals("text=${c.text} desc=${c.desc} id=${c.id}", c.skip, SkipAd.isSkipButton(c.text, c.desc, c.id))
        }
    }
}
