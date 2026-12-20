package com.thao.carvoice

import com.thao.carvoice.AppMatcher.App
import com.thao.carvoice.AppMatcher.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class AppMatcherTest {
    // App có biểu tượng trên đầu xe Gotech (báo cáo 2026-12-19).
    private val live = App("VIETMAP LIVE", "vn.vietmap.live")
    private val s1 = App("VIETMAP S1", "com.vietmap.s1OBU")
    private val zalo = App("Zalo", "com.zing.zalo")
    private val youtube = App("YouTube", "com.google.android.youtube")
    private val music = App("Máy nghe nhạc", "com.syu.music")
    private val map = App("Bản đồ", "com.syu.onekeynavi")
    private val cam = App("Camera 360 độ", "com.syu.fourcamera2")
    private val radio = App("Radio", "com.syu.radio")
    private val video = App("Trình phát video", "com.syu.video")
    private val gstore = App("G-Store", "com.gotech.gtstore")
    private val gservice = App("G-SERVICE", "vn.gotech.baohanh")
    private val apps = listOf(live, s1, zalo, youtube, music, map, cam, radio, video, gstore, gservice)

    private val cases: List<Pair<String, Result>> = listOf(
        "vietmap" to Result.Found(live),          // tên gọi tắt đã chốt
        "Việt Map" to Result.Found(live),         // Google viết có dấu, tách chữ
        "viet map live" to Result.Found(live),
        "vietmap s1" to Result.Found(s1),
        "s1" to Result.Found(s1),
        "zalo" to Result.Found(zalo),
        "Za lô" to Result.Found(zalo),
        "youtube" to Result.Found(youtube),
        "bản đồ" to Result.Found(map),
        "ban do" to Result.Found(map),
        "radio" to Result.Found(radio),
        "camera" to Result.Found(cam),            // bắt đầu bằng
        "máy nghe nhạc" to Result.Found(music),
        "g" to Result.None,                       // quá ngắn
        "g s" to Result.Ambiguous(listOf(gstore, gservice)),
        "nhạc" to Result.None,                    // "mở nhạc" là YouTube, không phải Máy nghe nhạc
        "video" to Result.None,
        "bài hát em" to Result.None,
        "" to Result.None,
    )

    @Test
    fun matchTable() {
        for ((spoken, expected) in cases) assertEquals("\"$spoken\"", expected, AppMatcher.find(spoken, apps))
    }

    @Test
    fun aliasNeedsInstalledApp() {
        assertEquals(Result.Found(s1), AppMatcher.find("vietmap", listOf(s1, zalo))) // không có LIVE → còn một app khớp
    }

    /** Chữ bảo bấm ↔ chữ của phần tử trên màn hình. */
    @Test
    fun textRankTable() {
        val cases = listOf(
            Triple("đăng nhập", "Đăng nhập", 3),
            Triple("đăng nhập", "ĐĂNG NHẬP", 3),
            Triple("dang nhap", "Đăng nhập", 3),
            Triple("đăng nhập", "Đăng nhập ngay", 2),
            Triple("đăng nhập", "Hoặc đăng nhập bằng", 1),
            Triple("đăng nhập", "Bạn chưa có tài khoản? Đăng ký hoặc đăng nhập bằng Google tại đây", 0),
            Triple("đăng nhập", "Đăng ký", 0),
            Triple("ok", "OK", 3),
            Triple("ok", "Book", 0),
            Triple("đăng nhập", "", 0),
            Triple("đăng nhập", null, 0),
        )
        for ((spoken, cand, expected) in cases) assertEquals("\"$spoken\" ~ \"$cand\"", expected, TextMatch.rank(spoken, cand))
    }
}
