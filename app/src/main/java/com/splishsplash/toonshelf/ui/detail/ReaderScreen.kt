package com.splishsplash.toonshelf.ui.detail

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.splishsplash.toonshelf.ToonShelfApp
import com.splishsplash.toonshelf.data.ReadSite
import com.splishsplash.toonshelf.data.SharedLink
import kotlinx.coroutines.launch

/**
 * A reading site inside ToonShelf, full screen with no address bar. Back goes back a page (then
 * closes); ✕ closes. For a title ([comicId]), each page you open on the site is saved as its link,
 * and a chapter page moves your progress up to that chapter (never down).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ReaderScreen(comicId: Long, url: String, onClose: () -> Unit) {
    val c = (LocalContext.current.applicationContext as ToonShelfApp).container
    val scope = rememberCoroutineScope()
    val web = remember { mutableStateOf<WebView?>(null) }
    // The site's address: pages there count; search engines on the way don't.
    val searchHosts = setOf("duckduckgo.com", "google.com", "bing.com")
    fun isSearch(h: String) = searchHosts.any { h == it || h.endsWith(".$it") }
    // The reading site, once you're on it: links to anywhere else (ads, trackers) are ignored.
    val site = remember { mutableStateOf(ReadSite.host(url).takeUnless(::isSearch)) }
    fun sameSite(h: String, s: String): Boolean {
        fun base(x: String) = x.split('.').takeLast(2).joinToString(".")
        // The same name on another ending (name.to → name.li / .ws / .st): sites that move domains.
        fun name(x: String) = x.split('.').let { if (it.size >= 2) it[it.size - 2] else it.first() }
        return h == s || h.endsWith(".$s") || base(h) == base(s) || name(h) == name(s)
    }

    // Only pages on the reading site itself (secure ones) become the title's link: never an ad or tracker.
    fun visited(page: String) {
        if (comicId <= 0 || !page.startsWith("https://")) return
        val host = ReadSite.host(page)
        val s = site.value ?: return
        if (isSearch(host) || !sameSite(host, s)) return
        // The app's own scope: it still saves as the reader closes.
        c.appScope.launch {
            val comic = c.repository.get(comicId) ?: return@launch
            val (updated, _) = SharedLink.apply(comic, page)
            if (updated != comic) c.repository.update(updated)
        }
    }

    BackHandler { val w = web.value; if (w != null && w.canGoBack()) w.goBack() else onClose() }
    // Logins stay: cookies are written to the phone when the reader closes.
    // Closing the reader: the page you're on is saved (chapter included), then logins are written to the phone.
    DisposableEffect(Unit) { onDispose { web.value?.url?.let(::visited); android.webkit.CookieManager.getInstance().flush(); web.value?.destroy() } }
    // The whole screen while reading: status and navigation bars hide (swipe from an edge to show them).
    val activity = LocalContext.current as? android.app.Activity
    DisposableEffect(activity) {
        val win = activity?.window
        val ctl = win?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
        ctl?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        onDispose { ctl?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
    }
    var menu by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    // Fill the screen (not "as tall as the page"): otherwise the page's screen-height units (vh, dvh)
                    // come out as 0 and the site's pop-ups (chapters, log in) collapse to a sliver.
                    layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                    // Drawn by the graphics card: pop-up panels (chapters, log in) aren't clipped.
                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    // Sized like Chrome on the phone (no "fit the whole page"), so the site's pop-ups (log in) aren't cut off.
                    settings.loadWithOverviewMode = false
                    settings.textZoom = 100
                    settings.useWideViewPort = true
                    // Log in to the site once and stay logged in (its own and its login provider's cookies).
                    android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                    android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    // Pop-up windows (ads) don't open at all.
                    settings.setSupportMultipleWindows(true)
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    webViewClient = object : WebViewClient() {
                        // Stay in here for the site's own pages.
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val u = request.url
                            if (u.scheme != "http" && u.scheme != "https") return true
                            if (!request.isForMainFrame) return false
                            val h = (u.host ?: return true).removePrefix("www.")
                            if (isSearch(h)) return false
                            val s = site.value
                            if (s == null) { site.value = h; return false } // first page after the search: that's the site
                            // The site sent you to its new address (a redirect, not a tap): that's the site now.
                            if (request.isRedirect && !request.hasGesture()) { site.value = h; return false }
                            // Anywhere else (an ad, a tracker): stay where you are.
                            return !sameSite(h, s)
                        }
                        // Sites that change chapter without loading a new page (only the address changes).
                        override fun doUpdateVisitedHistory(view: WebView, page: String?, isReload: Boolean) {
                            page?.let(::visited)
                        }
                        override fun onPageFinished(view: WebView, page: String) {
                            android.webkit.CookieManager.getInstance().flush()
                            visited(page)
                        }
                    }
                    loadUrl(url)
                    web.value = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        // ⋯: open this page in the browser instead (if the site misbehaves in here).
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 54.dp, bottom = 12.dp)) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).clickable { menu = true },
                contentAlignment = Alignment.Center,
            ) { Text("⋯", color = Color.White, fontWeight = FontWeight.Bold) }
            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                androidx.compose.material3.DropdownMenuItem(text = { Text("Open in browser") }, onClick = {
                    menu = false
                    val page = web.value?.url ?: url
                    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(page)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                })
            }
        }
        // ✕: small, in the corner, out of the way.
        Box(
            // Bottom corner: clear of the site's own top bar (Log in, menu, search).
            Modifier.align(Alignment.BottomEnd).padding(12.dp).size(34.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Text("✕", color = Color.White, fontWeight = FontWeight.Bold) }
    }
}
