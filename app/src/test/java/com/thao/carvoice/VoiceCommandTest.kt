package com.thao.carvoice

import com.thao.carvoice.VoiceCommand.Action
import org.junit.Assert.assertEquals
import org.junit.Test

/** Bảng câu nói → lệnh. Thêm câu mới vào đây khi gặp câu app hiểu sai trên xe. */
class VoiceCommandTest {
    private fun s(q: String) = Action.YouTubeSearch(q)
    private fun p(q: String) = Action.YouTubePlay(q)
    private fun n(i: Int) = Action.OpenResult(i)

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
        "cho tôi xem bóng đá" to p("bóng đá"),
        "cho tôi nghe nhạc Trịnh" to p("nhạc trịnh"),
        "phát nhạc thiếu nhi" to p("nhạc thiếu nhi"),
        "mở bài hát em của ngày hôm qua" to p("em của ngày hôm qua"),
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
        "phát nhạc thiếu nhi" to p("nhạc thiếu nhi"),
        "qua bài hát mới của sơn tùng" to s("qua bài hát mới của sơn tùng"),
        "dừng lại em ơi" to s("dừng lại em ơi"),
        // Từ đệm cuối câu không lọt vào từ khoá
        "tìm nhạc bolero đi" to s("nhạc bolero"),
        "mở nhạc trịnh cho tôi" to p("nhạc trịnh"),
        // Phát luôn (không qua danh sách)
        "phát bài hát memory" to p("memory"),
        "mở bài Em của ngày hôm qua" to p("em của ngày hôm qua"),
        "nghe nhạc Trịnh" to p("nhạc trịnh"),
        "bật nhạc bolero" to p("nhạc bolero"),
        "xem video hài" to p("hài"),
        "mở YouTube phát nhạc thiếu nhi" to p("nhạc thiếu nhi"),
        "phát nhạc bolero trên YouTube" to p("nhạc bolero"),
        // "tìm" thắng "phát": luôn ra danh sách
        "tìm và phát nhạc bolero" to s("và phát nhạc bolero"),
        "mở YouTube tìm nhạc bolero" to s("nhạc bolero"),
        "YouTube nhạc bolero" to s("nhạc bolero"),
        // Mở video trong danh sách
        "mở bài đầu tiên" to n(1),
        "bài đầu tiên" to n(1),
        "đầu tiên" to n(1),
        "mở video thứ hai" to n(2),
        "bài thứ hai" to n(2),
        "thứ ba" to n(3),
        "số 3" to n(3),
        "mở số 2" to n(2),
        "chọn kết quả thứ tư" to n(4),
        "bài số năm" to n(5),
        "bài hai" to n(2),
        "mở bài đầu tiên đi" to n(1),
        "mở video số 2 trên YouTube đang mở" to n(2),   // câu thật trên xe 2026-12-20, v0.4.5 hiểu sai thành phát
        "bài thứ ba trong danh sách" to n(3),
        "mở bài đầu tiên trên màn hình" to n(1),
        "số 2 trên YouTube" to n(2),
        "mở bài hát thứ hai trên youtube" to p("thứ hai"),  // "bài hát thứ hai" là tên, không phải vị trí
        // Con số trơn không có danh từ: là từ khoá, không phải vị trí
        "hai" to s("hai"),
        "mở 3" to p("3"),
        "một" to s("một"),
        // Bấm nút theo chữ trên màn hình
        "bấm đăng nhập" to Action.ClickText("đăng nhập"),
        "Bấm nút Đăng nhập" to Action.ClickText("đăng nhập"),
        "đăng nhập" to Action.ClickText("đăng nhập"),
        "đăng nhập đi" to Action.ClickText("đăng nhập"),
        "nhấn vào tìm kiếm" to Action.ClickText("tìm kiếm"),
        "bấm" to s("bấm"),
        "bấm số 2" to n(2),
        // Nghe lại bằng tiếng Anh: chỉ khi cả câu là lệnh đó
        "tiếng Anh" to Action.ListenEnglish,
        "Tiếng Anh đi" to Action.ListenEnglish,
        "nói tiếng Anh" to Action.ListenEnglish,
        "chuyển sang tiếng Anh nhé" to Action.ListenEnglish,
        "English" to Action.ListenEnglish,
        "nghe nhạc tiếng Anh" to p("nhạc tiếng anh"),
        "tìm bài hát tiếng Anh" to s("bài hát tiếng anh"),
        "học tiếng Anh" to s("học tiếng anh"),
        // Câu nói lúc đang nghe tiếng Anh
        "Shape of You" to s("shape of you"),
        "play Shape of You" to p("shape of you"),
        "play the song Yesterday" to p("yesterday"),
        "search for Christmas songs" to s("christmas songs"),
        "find Ed Sheeran" to s("ed sheeran"),
        "play" to Action.MediaPlay,
        "playlist nhạc trẻ" to s("playlist nhạc trẻ"),
        "search" to Action.Empty,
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

    /** Tách câu mở app: (tên app, nút bấm sau đó). Có app thật hay không do AppMatcher quyết định. */
    @Test
    fun appRequestTable() {
        val cases = listOf(
            "mở vietmap" to VoiceCommand.AppRequest("vietmap", null),
            "Mở Việt Map đi" to VoiceCommand.AppRequest("việt map", null),
            "vào zalo" to VoiceCommand.AppRequest("zalo", null),
            "mở ứng dụng radio" to VoiceCommand.AppRequest("radio", null),
            "mở vietmap và đăng nhập" to VoiceCommand.AppRequest("vietmap", "đăng nhập"),
            "mở vietmap rồi bấm nút đăng nhập" to VoiceCommand.AppRequest("vietmap", "đăng nhập"),
            "đăng nhập vietmap" to VoiceCommand.AppRequest("vietmap", "đăng nhập"),
            "đăng nhập vào vietmap" to VoiceCommand.AppRequest("vietmap", "đăng nhập"),
            "mở bài hát em và anh" to VoiceCommand.AppRequest("bài hát em", "anh"), // không có app tên vậy → parse()
            "đăng nhập" to null,
            "tìm vietmap" to null,
            "next" to null,
            "" to null,
        )
        for ((said, expected) in cases) assertEquals("\"$said\"", expected, VoiceCommand.appRequest(said))
    }

    @Test
    fun commandTable() {
        for ((said, expected) in cases) {
            assertEquals("câu nói: \"$said\"", expected, VoiceCommand.parse(said))
        }
    }
}
