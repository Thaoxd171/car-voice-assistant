package com.thao.carvoice

import org.junit.Assert.assertEquals
import org.junit.Test

class AutoSkipTest {
    /** Dòng thời gian: (giây, nút Bỏ qua bấm được chưa, có bấm không). */
    private fun timeline(vararg steps: Triple<Double, Boolean, Boolean>) {
        val a = AutoSkip()
        for ((sec, ready, click) in steps) {
            assertEquals("giây $sec", click, a.shouldClick((sec * 1000).toLong(), ready))
        }
    }

    @Test
    fun noAd() = timeline(Triple(0.0, false, false), Triple(1.0, false, false))

    @Test
    fun clickOnceThenGone() = timeline(
        Triple(0.0, false, false), Triple(1.0, true, true), Triple(2.0, false, false))

    @Test
    fun stuckButtonStopsAfterThreeTries() = timeline(
        Triple(0.0, true, true), Triple(1.0, true, false), Triple(2.0, true, true),
        Triple(4.0, true, true), Triple(6.0, true, false), Triple(60.0, true, false))

    @Test
    fun secondAdRightAfterFirst() = timeline(
        Triple(0.0, true, true), Triple(1.0, false, false), Triple(1.5, true, true))

    @Test
    fun newAdAfterStuckButton() = timeline(
        Triple(0.0, true, true), Triple(2.0, true, true), Triple(4.0, true, true), Triple(6.0, true, false),
        Triple(7.0, false, false), Triple(8.0, true, true))

    @Test
    fun countingDownTable() {
        val cases = listOf(
            listOf<CharSequence?>("Bỏ qua") to false,
            listOf<CharSequence?>(null, "Bỏ qua quảng cáo") to false,
            listOf<CharSequence?>() to false,
            listOf<CharSequence?>("Bỏ qua sau 5") to true,
            listOf<CharSequence?>(null, null, "5") to true, // số nằm ở phần tử con
        )
        for ((labels, expected) in cases) assertEquals("$labels", expected, SkipAd.isCountingDown(labels))
    }

    /** Khung cha nào được bấm thay cho chữ "Bỏ qua" (100x40). */
    @Test
    fun buttonFrameTable() {
        assertEquals("khung sát nút", true, SkipAd.isButtonFrame(100, 40, 220, 96))
        assertEquals("cả vùng quảng cáo", false, SkipAd.isButtonFrame(100, 40, 2000, 1000))
        assertEquals("thanh dài dưới video", false, SkipAd.isButtonFrame(100, 40, 1200, 90))
        assertEquals("nút không có kích thước", false, SkipAd.isButtonFrame(0, 0, 100, 40))
    }

    /** Danh sách Trợ năng đang bật trong Android → đã có app chưa, và danh sách sau khi tự bật lại. */
    @Test
    fun enabledServicesTable() {
        val me = Accessibility.SERVICE
        val short = "com.thao.carvoice/.ScreenControlService"
        val other = "com.abc/com.abc.Service"
        val cases = listOf(
            Triple(null, false, me),
            Triple("", false, me),
            Triple("null", false, me),
            Triple(me, true, me),
            Triple(short, true, short),
            Triple(other, false, "$other:$me"),
            Triple("$other:$me", true, "$other:$me"),
        )
        for ((list, has, after) in cases) {
            assertEquals("có trong [$list]", has, Accessibility.contains(list))
            assertEquals("bật lại từ [$list]", after, Accessibility.withService(list))
        }
    }
}
