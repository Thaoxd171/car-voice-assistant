package com.thao.carvoice

import android.view.KeyEvent

/** Quyết định cho phím cứng (nút vô lăng) mà dịch vụ Trợ năng nhìn thấy. */
object WheelKey {
    enum class Decision {
        /** Bấm nút Bỏ qua quảng cáo, không chuyển phím cho app (kẻo vừa bỏ quảng cáo vừa nhảy bài). */
        SKIP_AD,
        /** Để phím đi tiếp như bình thường (YouTube tự qua bài). */
        PASS,
    }

    fun decide(keyCode: Int, youtubeInFront: Boolean, skipButtonVisible: Boolean): Decision =
        if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT && youtubeInFront && skipButtonVisible) Decision.SKIP_AD
        else Decision.PASS
}
