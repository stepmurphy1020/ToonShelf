package com.splishsplash.toonshelf.ui.detail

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
        return h == s || h.endsWith(".$s") || base(h) == base(s)
    }

    // Only pages on the reading site itself (secure ones) become the title's link: never an ad or tracker.
    fun visited(page: String) {
        if (comicId <= 0 || !page.startsWith("https://")) return
        val host = ReadSite.host(page)
        val s = site.value ?: return
        if (isSearch(host) || !sameSite(host, s)) return
        scope.launch {
            val comic = c.repository.get(comicId) ?: return@launch
            val (updated, _) = SharedLink.apply(comic, page)
            if (updated != comic) c.repository.update(updated)
        }
    }

    BackHandler { val w = web.value; if (w != null && w.canGoBack()) w.goBack() else onClose() }
    // Logins stay: cookies are written to the phone when the reader closes.
    DisposableEffect(Unit) { onDispose { android.webkit.CookieManager.getInstance().flush(); web.value?.destroy() } }

    Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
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
                            // Anywhere else (an ad, a tracker): stay where you are.
                            return !sameSite(h, s)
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
        // ✕: small, in the corner, out of the way.
        Box(
            // Bottom corner: clear of the site's own top bar (Log in, menu, search).
            Modifier.align(Alignment.BottomEnd).padding(12.dp).size(34.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Text("✕", color = Color.White, fontWeight = FontWeight.Bold) }
    }
}
