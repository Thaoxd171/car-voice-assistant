package com.thao.carvoice

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Giao diện chung: nền tối, chữ to, dễ đọc trên màn hình xe nằm ngang. */
object Ui {
    val BG = Color.parseColor("#0B0F14")
    val TEXT = Color.parseColor("#F2F5F8")
    val MUTED = Color.parseColor("#A9B4C0")
    val ACCENT = Color.parseColor("#35C46A")

    fun screen(context: Context, center: Boolean, build: LinearLayout.() -> Unit): View {
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (center) Gravity.CENTER else Gravity.START
            val pad = dp(context, 40)
            setPadding(pad, pad, pad, pad)
            build()
        }
        return ScrollView(context).apply {
            setBackgroundColor(BG)
            isFillViewport = true
            addView(column)
        }
    }

    fun LinearLayout.text(value: String, sizeSp: Float, color: Int = TEXT, bold: Boolean = false, topDp: Int = 0): TextView {
        val tv = TextView(context).apply {
            text = value
            // Đơn vị dp: không nhân theo cỡ chữ hệ thống (đầu xe đặt 1.8x làm chữ tràn màn hình)
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, sizeSp)
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(0f, 1.2f)
            gravity = this@text.gravity
        }
        addView(tv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(context, topDp) })
        return tv
    }

    fun button(context: Context, label: String, onClick: () -> Unit): android.widget.Button =
        android.widget.Button(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 26f)
            val pad = dp(context, 20)
            setPadding(pad * 2, pad, pad * 2, pad)
            setOnClickListener { onClick() }
        }

    fun dp(context: Context, v: Int): Int = (v * context.resources.displayMetrics.density).toInt()
}
