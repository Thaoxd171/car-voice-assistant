package com.thao.carvoice

import org.junit.Assert.assertEquals
import org.junit.Test

/** Bảng mọi kiểu so sánh phiên bản: tag GitHub (remote) với versionName của app (local). */
class UpdaterTest {
    private val cases = listOf(
        // remote, local, có cập nhật?
        Triple("v0.2.1", "0.2.0", true),     // tăng số cuối
        Triple("v0.3.0", "0.2.9", true),     // tăng số giữa
        Triple("v1.0.0", "0.9.9", true),     // tăng số đầu
        Triple("v0.10.0", "0.9.0", true),    // so số, không so chữ
        Triple("v0.2.0", "0.2.0", false),    // bằng nhau
        Triple("v0.2.0", "0.2.1", false),    // remote cũ hơn
        Triple("v0.2", "0.2.0", false),      // thiếu số = 0
        Triple("v0.2.0.1", "0.2.0", true),   // thêm số
        Triple("0.2.1", "0.2.0", true),      // tag không có "v"
        Triple("v0.2.1", "0.1.0-dev", true), // bản build tay luôn được cập nhật
        Triple("v0.2.1", "", true),          // không đọc được version local
        Triple("latest", "0.2.0", false),    // tag lạ: không cập nhật
        Triple("v0.3.0-beta", "0.2.0", false), // tag có hậu tố: không tự cập nhật
    )

    @Test
    fun versionTable() {
        for ((remote, local, expected) in cases) {
            assertEquals("remote=$remote local=$local", expected, Updater.isNewer(remote, local))
        }
    }
}
