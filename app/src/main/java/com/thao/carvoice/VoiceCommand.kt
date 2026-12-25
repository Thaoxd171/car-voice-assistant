package com.thao.carvoice

import java.util.Locale

/**
 * Hiểu câu nói tiếng Việt thành lệnh cho YouTube: bỏ các từ lệnh ở đầu/cuối câu, phần còn lại là
 * từ khoá. "tìm …" → danh sách kết quả; "phát / mở / nghe / bật / xem …" → phát luôn kết quả đầu.
 */
object VoiceCommand {
    sealed class Action {
        data class YouTubeSearch(val query: String) : Action()
        /** Phát luôn kết quả đầu tiên (không cần bấm vào danh sách). */
        data class YouTubePlay(val query: String) : Action()
        /** Bấm video thứ n (1 = đầu tiên) trong danh sách đang hiện (cần Trợ năng). */
        data class OpenResult(val n: Int) : Action()
        /** Bấm phần tử có chữ này trên màn hình đang hiện (cần Trợ năng). */
        data class ClickText(val label: String) : Action()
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
        /** Nghe lại câu kế tiếp bằng tiếng Anh (tên bài hát tiếng Anh bộ tiếng Việt nghe sai). */
        object ListenEnglish : Action()
    }

    // Phải khớp CẢ câu, để "nghe nhạc tiếng anh" vẫn là tìm kiếm.
    private val ENGLISH = setOf("tiếng anh", "nói tiếng anh", "bằng tiếng anh", "bật tiếng anh", "chuyển tiếng anh",
        "chuyển sang tiếng anh", "english", "in english")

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

    // Từ lệnh đầu câu, chia 3 nhóm. Dài trước ngắn sau để "tìm kiếm" được bỏ trước "tìm".
    private val SEARCH_PREFIXES = listOf(
        "mở youtube và tìm kiếm", "mở youtube và tìm", "mở youtube tìm kiếm", "mở youtube tìm",
        "tìm kiếm trên youtube", "tìm trên youtube", "youtube tìm kiếm", "youtube tìm", "tìm kiếm", "tìm",
        "search for", "search", "find",
    )
    private val PLAY_PREFIXES = listOf(
        "cho tôi xem", "cho tôi nghe", "cho mình xem", "cho mình nghe", "cho xem", "cho nghe",
        "phát bài hát", "mở bài hát", "nghe bài hát", "bật bài hát", "phát bài", "mở bài", "nghe bài", "bật bài",
        "phát video", "mở video", "xem video", "phát", "mở", "nghe", "bật", "xem",
        "play the song", "play song", "play",
    )
    private val NEUTRAL_PREFIXES = listOf("mở youtube", "youtube")
    private val PREFIXES: List<Pair<String, Int>> =
        (SEARCH_PREFIXES.map { it to SEARCH } + PLAY_PREFIXES.map { it to PLAY } + NEUTRAL_PREFIXES.map { it to NEUTRAL })
            .sortedByDescending { it.first.length }
    private const val SEARCH = 1
    private const val PLAY = 2
    private const val NEUTRAL = 0

    // "mở bài đầu tiên", "bài thứ hai", "video số 3", "số một"…
    private val ORDINALS = mapOf(
        "đầu tiên" to 1, "thứ nhất" to 1, "số 1" to 1, "số một" to 1, "1" to 1, "một" to 1,
        "thứ hai" to 2, "thứ 2" to 2, "số 2" to 2, "số hai" to 2, "2" to 2, "hai" to 2,
        "thứ ba" to 3, "thứ 3" to 3, "số 3" to 3, "số ba" to 3, "3" to 3, "ba" to 3,
        "thứ tư" to 4, "thứ 4" to 4, "số 4" to 4, "số bốn" to 4, "4" to 4, "bốn" to 4,
        "thứ năm" to 5, "thứ 5" to 5, "số 5" to 5, "số năm" to 5, "5" to 5, "năm" to 5,
    )
    private val ORDINAL_RE = Regex(
        """^(?:(?:mở|phát|bấm|chọn|xem|nghe|bật)\s+)?(?:(bài|video|cái|kết quả|clip)\s+)?(?:số\s+)?(.+)$""")

    // Chữ thừa sau vị trí: "mở video số 2 trên youtube đang mở".
    private val ORDINAL_TAILS = listOf("trên youtube đang mở", "trên youtube", "trong youtube", "ở youtube",
        "đang mở", "đang hiện", "trong danh sách", "trên màn hình", "youtube").sortedByDescending { it.length }

    private fun ordinal(full: String): Int? {
        var t = full
        var cut = true
        while (cut) {
            cut = false
            for (tail in ORDINAL_TAILS) if (t.endsWith(" $tail")) { t = t.removeSuffix(tail).trim(); cut = true; break }
        }
        val m = ORDINAL_RE.matchEntire(t) ?: return null
        val noun = m.groupValues[1]
        val rest = m.groupValues[2].trim()
        val direct = ORDINALS[rest] ?: ORDINALS["số $rest"]
        // Chỉ con số trơn ("hai", "3") phải có danh từ đi kèm ("bài hai"), tránh nhầm câu tìm kiếm "một".
        val bare = rest.length <= 4 && !rest.startsWith("thứ") && rest != "đầu tiên"
        return if (direct != null && (noun.isNotEmpty() || !bare || t.contains("số"))) direct else null
    }

    private val SUFFIXES = listOf("trên youtube", "trong youtube", "ở youtube", "youtube")
        .sortedByDescending { it.length }

    /**
     * Chữ tạm đứng yên bao lâu thì coi như đã nói xong. Lệnh trọn vẹn (mở YouTube, qua bài…) làm gần
     * như ngay; câu tìm kiếm chờ lâu hơn vì người nói có thể ngừng giữa câu.
     */
    fun settleDelayMs(partial: String): Long = when (parse(partial)) {
        is Action.YouTubeSearch, is Action.YouTubePlay -> 1500L
        Action.Empty -> 1500L
        else -> 600L
    }

    private val CLICK_PREFIXES = listOf("bấm vào nút", "nhấn vào nút", "bấm nút", "nhấn nút", "ấn nút", "chọn nút",
        "bấm vào", "nhấn vào", "ấn vào", "bấm", "nhấn", "ấn").sortedByDescending { it.length }
    // Tên nút nói trơn cũng là lệnh bấm.
    private val BARE_BUTTONS = setOf("đăng nhập")

    private fun clickLabel(t: String): String? {
        if (t in BARE_BUTTONS) return t
        for (p in CLICK_PREFIXES) if (t.startsWith("$p ")) return t.removePrefix(p).trim().ifEmpty { null }
        return null
    }

    /** Yêu cầu mở app: tên app nói ra và (nếu có) nút cần bấm sau khi app mở. */
    data class AppRequest(val appName: String, val thenClick: String?)

    private val APP_RE = Regex("""^(?:mở ứng dụng|mở app|khởi động|mở|vào|bật)\s+(.+?)(?:\s+(?:và|rồi)\s+(?:(?:bấm|nhấn|ấn)\s+)?(?:nút\s+)?(.+))?$""")
    private val LOGIN_RE = Regex("""^đăng nhập\s+(?:vào\s+)?(.+)$""")

    /** Chỉ tách câu; app có tồn tại không do AppMatcher quyết định, không có thì hiểu câu theo parse(). */
    fun appRequest(raw: String): AppRequest? {
        val t = stripFillers(normalize(raw))
        LOGIN_RE.matchEntire(t)?.let { return AppRequest(it.groupValues[1], "đăng nhập") }
        val m = APP_RE.matchEntire(t) ?: return null
        return AppRequest(m.groupValues[1], m.groupValues[2].ifEmpty { null })
    }

    private fun stripFillers(text: String): String {
        var t = text
        var stripped = true
        while (stripped) {
            stripped = false
            for (f in FILLERS) {
                if (t.endsWith(" $f")) { t = t.removeSuffix(f).trim(); stripped = true; break }
            }
        }
        return t
    }

    fun normalize(raw: String): String =
        raw.lowercase(VI).replace(Regex("""[.,!?;:"“”]"""), " ").replace(Regex("""\s+"""), " ").trim()

    fun parse(raw: String): Action {
        var t = stripFillers(normalize(raw))
        if (t.isEmpty()) return Action.Empty
        MEDIA[t]?.let { return it }
        if (t in ENGLISH) return Action.ListenEnglish
        ordinal(t)?.let { return Action.OpenResult(it) }
        clickLabel(t)?.let { return Action.ClickText(it) }
        val mentionsYouTube = t.contains("youtube")
        var sawSearch = false
        var sawPlay = false
        var changed = true
        while (changed && t.isNotEmpty()) {
            changed = false
            for ((p, kind) in PREFIXES) {
                if (t == p || t.startsWith("$p ")) {
                    t = t.removePrefix(p).trim(); changed = true
                    if (kind == SEARCH) sawSearch = true
                    if (kind == PLAY) sawPlay = true
                    break
                }
            }
            for (s in SUFFIXES) {
                if (t == s || t.endsWith(" $s")) { t = t.removeSuffix(s).trim(); changed = true; break }
            }
        }
        return when {
            t.isEmpty() && mentionsYouTube -> Action.OpenYouTube
            t.isEmpty() -> Action.Empty
            sawPlay && !sawSearch -> Action.YouTubePlay(t)
            else -> Action.YouTubeSearch(t)
        }
    }
}
