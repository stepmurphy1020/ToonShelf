package com.splishsplash.toonshelf.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast

/**
 * Opens a reading link in the site's own app when there is one (a site installed to the home
 * screen as an app, the Webtoon app…), else in the browser. Returns false when nothing could open it.
 *
 * [siteHost] is the reading site the link is for. A search that goes through DuckDuckGo (a site
 * added by its address only) can't open in that site's app, so when the site has an app, the app
 * opens at its home page instead and [title] is copied, ready to paste into its search.
 */
fun openReadingLink(context: Context, link: String, siteHost: String? = null, title: String? = null): Boolean {
    var uri = Uri.parse(if (link.contains("://")) link else "https://$link")
    val host = (siteHost ?: uri.host)?.removePrefix("www.")
    val app = host?.let { appFor(context, it) }
    if (app != null) {
        // Webtoon's app only takes the mobile site's pages (m.webtoons.com).
        if (app == WEBTOON && uri.host?.removePrefix("www.") == "webtoons.com") uri = uri.buildUpon().authority("m.webtoons.com").build()
        // A page the app doesn't take (a search): open the app itself, with the title copied for its search.
        if (!claims(context, app, uri)) {
            val launch = context.packageManager.getLaunchIntentForPackage(app)
            if (launch != null && runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) {
                if (!title.isNullOrBlank()) {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("title", title))
                    Toast.makeText(context, "$title copied: paste it into the search", Toast.LENGTH_LONG).show()
                }
                return true
            }
        }
        val onSite = uri.host?.removePrefix("www.")?.let { it == host || it.endsWith(".$host") } == true
        val target = if (onSite) uri else Uri.parse("https://$host/")
        val opened = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, target).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (opened) {
            if (!onSite && !title.isNullOrBlank()) {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("title", title))
                Toast.makeText(context, "$title copied: paste it into the search", Toast.LENGTH_LONG).show()
            }
            return true
        }
    }
    fun view() = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // Android 11+: an app that isn't a browser first, if one claims the link.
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

/**
 * Opens [url] in a site added to the home screen through Firefox (its "web app" mode: full screen,
 * no address bar). Firefox has no official way for other apps to do this, so it may not work on
 * every version; returns false when it didn't.
 */
fun copyTitle(context: Context, title: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("title", title))
    Toast.makeText(context, "$title copied: paste it into the site's search", Toast.LENGTH_LONG).show()
}

fun openFirefoxWebApp(context: Context, url: String): Boolean {
    val firefoxes = listOf("org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix")
    val installed = firefoxes.firstOrNull { runCatching { context.packageManager.getPackageInfo(it, 0) }.isSuccess } ?: return false
    val intent = Intent("mozilla.components.feature.pwa.VIEW_PWA", Uri.parse(url)).setPackage(installed).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent) }.isSuccess
}

/**
 * The app (not a browser) that opens [host]'s pages, if one is installed: a site added to the home
 * screen as an app, or the site's own app. Browsers open every site, so they're left out.
 */
private const val WEBTOON = "com.naver.linewebtoon"
/** Reading sites with their own apps, which don't claim every page of the site (Webtoon only takes m.webtoons.com). */
private val KNOWN_APPS = mapOf("webtoons.com" to WEBTOON, "tapas.io" to "com.tapastic")

/** Whether [app] opens [uri] itself. */
private fun claims(context: Context, app: String, uri: Uri): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(app)
    @Suppress("DEPRECATION")
    return context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
}

fun appFor(context: Context, host: String): String? {
    val pm = context.packageManager
    // Webtoon, Tapas: their apps by name, when installed.
    KNOWN_APPS.entries.firstOrNull { (h, _) -> host == h || host.endsWith(".$h") }?.value
        ?.takeIf { runCatching { pm.getPackageInfo(it, 0) }.isSuccess }?.let { return it }
    @Suppress("DEPRECATION")
    fun handlers(url: String): Set<String> {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        val list = if (Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        else pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return list.mapNotNull { it.activityInfo?.packageName }.toSet()
    }
    val browsers = handlers("https://toonshelf-no-such-site.invalid/")
    val own = context.packageName
    return (handlers("https://$host/") + handlers("https://www.$host/")).firstOrNull { it !in browsers && it != own }
}
