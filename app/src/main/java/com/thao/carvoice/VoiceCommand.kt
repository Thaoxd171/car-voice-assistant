package com.thao.carvoice

import java.util.Locale

/**
 * Hiểu câu nói tiếng Việt thành lệnh. Hiện chỉ có YouTube: bỏ các từ lệnh ở đầu/cuối câu,
 * phần còn lại là từ khoá tìm kiếm.
 */
object VoiceCommand {
    sealed class Action {
        data class YouTubeSearch(val query: String) : Action()
        /** Chỉ nói "YouTube" / "mở YouTube": mở app YouTube. */
        object OpenYouTube : Action()
        /** Không nghe được chữ nào có nghĩa. */
        object Empty : Action()
        /** Điều khiển app đang phát (YouTube…) như nút media trên vô lăng. */
        object MediaNext : Action()
        object MediaPrevious : Action()
        object MediaPause : Action()
        object MediaPlay : Action()
        /** Bấm nút "Bỏ qua quảng cáo" trên màn hình (cần Trợ năng). */
        object SkipAd : Action()
    }

    // Lệnh điều khiển: phải khớp CẢ câu (sau khi bỏ từ đệm cuối câu), để "phát nhạc thiếu nhi" vẫn là tìm kiếm.
    private val MEDIA: Map<String, Action> = buildMap {
        listOf("qua bài", "qua bài khác", "qua bài tiếp", "qua", "sang bài", "sang bài khác", "chuyển bài",
            "bài tiếp", "bài tiếp theo", "bài kế", "bài kế tiếp", "bài khác", "tiếp theo", "next",
            "qua video", "qua video khác", "video tiếp", "video tiếp theo", "video khác")
            .forEach { put(it, Action.MediaNext) }
        listOf("bài trước", "quay lại bài trước", "trở lại bài trước", "lùi bài", "video trước")
            .forEach { put(it, Action.MediaPrevious) }
        listOf("dừng", "dừng lại", "tạm dừng", "dừng nhạc", "dừng video", "tắt nhạc", "ngừng", "pause")
            .forEach { put(it, Action.MediaPause) }
        listOf("bỏ qua quảng cáo", "bỏ qua", "bỏ quảng cáo", "qua quảng cáo", "tắt quảng cáo",
            "bỏ qua cái quảng cáo", "skip", "skip ad", "skip ads")
            .forEach { put(it, Action.SkipAd) }
        listOf("phát", "phát tiếp", "tiếp tục", "chơi tiếp", "phát lại", "play")
            .forEach { put(it, Action.MediaPlay) }
    }

    // Từ đệm cuối câu, bỏ trước khi hiểu lệnh.
    private val FILLERS = listOf("giúp tôi", "giùm tôi", "cho tôi", "giùm", "giúp", "đi", "nhé", "nha", "nhá")
        .sortedByDescending { it.length }

    private val VI = Locale("vi", "VN")

    // Dài trước ngắn sau để "tìm kiếm" được bỏ trước "tìm".
    private val PREFIXES = listOf(
        "mở youtube và tìm kiếm", "mở youtube và tìm", "mở youtube tìm kiếm", "mở youtube tìm",
        "tìm kiếm trên youtube", "tìm trên youtube", "youtube tìm kiếm", "youtube tìm",
        "cho tôi xem", "cho tôi nghe", "cho mình xem", "cho mình nghe", "cho xem", "cho nghe",
        "tìm kiếm", "tìm", "mở youtube", "mở", "youtube", "xem", "nghe", "phát", "bật",
    ).sortedByDescending { it.length }

    private val SUFFIXES = listOf("trên youtube", "trong youtube", "ở youtube", "youtube")
        .sortedByDescending { it.length }

    /**
     * Chữ tạm đứng yên bao lâu thì coi như đã nói xong. Lệnh trọn vẹn (mở YouTube, qua bài…) làm gần
     * như ngay; câu tìm kiếm chờ lâu hơn vì người nói có thể ngừng giữa câu.
     */
    fun settleDelayMs(partial: String): Long = when (parse(partial)) {
        is Action.YouTubeSearch -> 1500L
        Action.Empty -> 1500L
        else -> 600L
    }

    fun normalize(raw: String): String =
        raw.lowercase(VI).replace(Regex("""[.,!?;:"“”]"""), " ").replace(Regex("""\s+"""), " ").trim()

    fun parse(raw: String): Action {
        var t = normalize(raw)
        if (t.isEmpty()) return Action.Empty
        var stripped = true
        while (stripped) {
            stripped = false
            for (f in FILLERS) {
                if (t.endsWith(" $f")) { t = t.removeSuffix(f).trim(); stripped = true; break }
            }
        }
        MEDIA[t]?.let { return it }
        val mentionsYouTube = t.contains("youtube")
        var changed = true
        while (changed && t.isNotEmpty()) {
            changed = false
            for (p in PREFIXES) {
                if (t == p || t.startsWith("$p ")) { t = t.removePrefix(p).trim(); changed = true; break }
            }
            for (s in SUFFIXES) {
                if (t == s || t.endsWith(" $s")) { t = t.removeSuffix(s).trim(); changed = true; break }
            }
        }
        return when {
            t.isNotEmpty() -> Action.YouTubeSearch(t)
            mentionsYouTube -> Action.OpenYouTube
            else -> Action.Empty
        }
    }
}
