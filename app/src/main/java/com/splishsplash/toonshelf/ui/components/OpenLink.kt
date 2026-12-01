package com.splishsplash.toonshelf.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Opens a reading link in an app when one can take it (a site installed to the home screen as an
 * app, the Webtoon app…), else in the browser. Returns false when nothing could open it.
 */
fun openReadingLink(context: Context, link: String): Boolean {
    val uri = Uri.parse(if (link.contains("://")) link else "https://$link")
    fun view() = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // Android 11+: ask for an app that isn't a browser first; it's there only if one claims the link.
    if (Build.VERSION.SDK_INT >= 30) {
        try {
            context.startActivity(view().addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER))
            return true
        } catch (_: ActivityNotFoundException) {
            // No app for it: the browser below.
        }
    }
    return try { context.startActivity(view()); true } catch (_: ActivityNotFoundException) { false }
}
