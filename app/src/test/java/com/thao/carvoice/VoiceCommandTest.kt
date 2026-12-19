package com.thao.carvoice

import com.thao.carvoice.VoiceCommand.Action
import org.junit.Assert.assertEquals
import org.junit.Test

/** Bảng câu nói → lệnh. Thêm câu mới vào đây khi gặp câu app hiểu sai trên xe. */
class VoiceCommandTest {
    private fun s(q: String) = Action.YouTubeSearch(q)

    private val cases: List<Pair<String, Action>> = listOf(
        // Chỉ có từ khoá
        "Sơn Tùng MTP" to s("sơn tùng mtp"),
        "nhạc bolero" to s("nhạc bolero"),
        // Từ lệnh ở đầu
        "tìm Sơn Tùng" to s("sơn tùng"),
        "Tìm kiếm nhạc trữ tình" to s("nhạc trữ tình"),
        "mở YouTube tìm hài Hoài Linh" to s("hài hoài linh"),
        "mở youtube và tìm nhạc thiếu nhi" to s("nhạc thiếu nhi"),
        "tìm trên YouTube nhạc bolero" to s("nhạc bolero"),
        "YouTube Sơn Tùng" to s("sơn tùng"),
        "cho tôi xem bóng đá" to s("bóng đá"),
        "cho tôi nghe nhạc Trịnh" to s("nhạc trịnh"),
        "phát nhạc thiếu nhi" to s("nhạc thiếu nhi"),
        "mở bài hát em của ngày hôm qua" to s("bài hát em của ngày hôm qua"),
        // Từ lệnh ở cuối
        "nhạc bolero trên YouTube" to s("nhạc bolero"),
        "tìm hài trên youtube" to s("hài"),
        // Lặp từ lệnh, dấu câu, khoảng trắng
        "tìm tìm nhạc" to s("nhạc"),
        "  Tìm,   nhạc  Trịnh! " to s("nhạc trịnh"),
        // Từ lệnh dính liền không phải từ lệnh
        "tìmkiếm" to s("tìmkiếm"),
        "xemphim" to s("xemphim"),
        // Chỉ nói YouTube
        "YouTube" to Action.OpenYouTube,
        "mở YouTube" to Action.OpenYouTube,
        "trên youtube" to Action.OpenYouTube,
        // Không có gì để tìm
        "" to Action.Empty,
        "   " to Action.Empty,
        "tìm" to Action.Empty,
        "Tìm." to Action.Empty,
        "mở" to Action.Empty,
    )

    @Test
    fun commandTable() {
        for ((said, expected) in cases) {
            assertEquals("câu nói: \"$said\"", expected, VoiceCommand.parse(said))
        }
    }
}
