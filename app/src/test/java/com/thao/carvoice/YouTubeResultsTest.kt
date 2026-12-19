package com.thao.carvoice

import org.junit.Assert.assertEquals
import org.junit.Test

/** Mô tả của phần tử trên màn hình YouTube → có phải ô video trong danh sách không. */
class YouTubeResultsTest {
    private val cases = listOf(
        "Ed Sheeran - Shape of You (Official Music Video) - 4 phút, 24 giây - Go to channel - Ed Sheeran - 6,4 tỷ lượt xem - 9 năm trước - phát video" to true,
        "Memory - Sơn Tùng M-TP - 3:45 - 12 Tr lượt xem" to true,
        "Nhạc Bolero tuyển chọn 2026 - 2 giờ, 5 phút" to true,
        "Shape of You - Ed Sheeran - 4 minutes, 24 seconds - 6.4B views" to true,
        // Không phải video
        "Quảng cáo - Mua ngay - 0:15" to false,
        "Sponsored - Shop now 0:30" to false,
        "Tác vụ khác" to false,
        "Đi tới kênh Ed Sheeran, 55 Tr người đăng ký" to false,
        "Tìm kiếm" to false,
        "Bộ lọc tìm kiếm" to false,
        "Shorts" to false,
        "" to false,
        null to false,
    )

    @Test
    fun videoItemTable() {
        for ((desc, expected) in cases) assertEquals("\"$desc\"", expected, YouTubeResults.isVideoItem(desc))
    }
}
