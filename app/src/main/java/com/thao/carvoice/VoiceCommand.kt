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
    }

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

    fun normalize(raw: String): String =
        raw.lowercase(VI).replace(Regex("""[.,!?;:"“”]"""), " ").replace(Regex("""\s+"""), " ").trim()

    fun parse(raw: String): Action {
        var t = normalize(raw)
        if (t.isEmpty()) return Action.Empty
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
