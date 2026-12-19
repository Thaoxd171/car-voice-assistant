package com.thao.carvoice

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Mở YouTube: tìm kiếm bằng app YouTube, không được thì mở trang tìm kiếm trên web. */
object YouTube {
    const val PACKAGE = "com.google.android.youtube"

    fun search(context: Context, query: String): String {
        val app = Intent(Intent.ACTION_SEARCH).setPackage(PACKAGE)
            .putExtra(SearchManager.QUERY, query)
            .putExtra("query", query)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(app)
            "app"
        } catch (_: Exception) {
            context.startActivity(Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "web"
        }
    }

    fun open(context: Context): String {
        val launch = context.packageManager.getLaunchIntentForPackage(PACKAGE)
        return if (launch != null) {
            context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); "app"
        } else {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); "web"
        }
    }
}
