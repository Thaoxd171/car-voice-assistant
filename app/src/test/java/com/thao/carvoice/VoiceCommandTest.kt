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
        // Điều khiển bài đang phát
        "qua bài" to Action.MediaNext,
        "Qua bài đi" to Action.MediaNext,
        "qua bài khác nhé" to Action.MediaNext,
        "bài tiếp theo" to Action.MediaNext,
        "chuyển bài giúp tôi" to Action.MediaNext,
        "next" to Action.MediaNext,
        "bài trước" to Action.MediaPrevious,
        "quay lại bài trước" to Action.MediaPrevious,
        "dừng" to Action.MediaPause,
        "tạm dừng" to Action.MediaPause,
        "dừng nhạc đi" to Action.MediaPause,
        "phát tiếp" to Action.MediaPlay,
        "tiếp tục" to Action.MediaPlay,
        "phát" to Action.MediaPlay,
        // Bỏ qua quảng cáo
        "bỏ qua quảng cáo" to Action.SkipAd,
        "Bỏ qua quảng cáo đi" to Action.SkipAd,
        "bỏ qua" to Action.SkipAd,
        "tắt quảng cáo giùm" to Action.SkipAd,
        "skip ad" to Action.SkipAd,
        // Có từ lệnh nhưng là câu dài → vẫn là tìm kiếm
        "phát nhạc thiếu nhi" to s("nhạc thiếu nhi"),
        "qua bài hát mới của sơn tùng" to s("qua bài hát mới của sơn tùng"),
        "dừng lại em ơi" to s("dừng lại em ơi"),
        // Từ đệm cuối câu không lọt vào từ khoá
        "tìm nhạc bolero đi" to s("nhạc bolero"),
        "mở nhạc trịnh cho tôi" to s("nhạc trịnh"),
        // Câu thật trên xe 2026-12-19
        "Mở YouTube" to Action.OpenYouTube,
        "Tìm bài hát memory" to s("bài hát memory"),
        "Tìm bài hát set Of You" to s("bài hát set of you"),
    )

    /** Lệnh trọn vẹn làm nhanh; câu tìm kiếm (có thể chưa nói hết) chờ lâu hơn. */
    @Test
    fun settleDelayTable() {
        val cases = listOf(
            "Mở YouTube" to 600L, "qua bài" to 600L, "next" to 600L, "dừng" to 600L,
            "bỏ qua quảng cáo" to 600L, "phát tiếp" to 600L,
            "Tìm bài hát" to 1500L, "tìm bài hát memory" to 1500L, "nhạc" to 1500L,
            "tìm" to 1500L, "" to 1500L,
        )
        for ((t, ms) in cases) assertEquals("\"$t\"", ms, VoiceCommand.settleDelayMs(t))
    }

    @Test
    fun commandTable() {
        for ((said, expected) in cases) {
            assertEquals("câu nói: \"$said\"", expected, VoiceCommand.parse(said))
        }
    }
}
