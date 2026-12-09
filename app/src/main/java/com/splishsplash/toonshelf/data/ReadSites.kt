package com.splishsplash.toonshelf.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder

/**
 * A site you read comics on. [address] is either the site's own search link with `{title}` where
 * the title goes ("https://mangadex.org/search?q={title}"), or just the site ("example.com"), in
 * which case the search jumps to that site's first match for the title.
 */
data class ReadSite(val name: String, val address: String) {
    /** Where to go to find [title] on this site. */
    fun searchUrl(title: String): String {
        val t = title.trim()
        if ("{title}" in address) return withScheme(address.replace("{title}", URLEncoder.encode(t, "UTF-8").let { e ->
            // In the path (/search/{title}) a space is %20; in the query, +.
            if (address.indexOf("{title}") < address.indexOf('?').let { if (it < 0) Int.MAX_VALUE else it }) e.replace("+", "%20") else e
        }))
        // Just the site: its home page (search engines miss new and moved sites); the title is copied for its search.
        return "https://${host(address)}/"
    }

    /** Whether the site is searched for the title itself (a search link), not just opened. */
    val searchesItself: Boolean get() = "{title}" in address

    companion object {
        /** Ready-made sites with a working search link. */
        val PRESETS = listOf(
            ReadSite("MangaDex", "https://mangadex.org/search?q={title}"),
            ReadSite("Webtoon", "https://www.webtoons.com/en/search?keyword={title}"),
            ReadSite("Tapas", "https://tapas.io/search?q={title}"),
        )

        private fun withScheme(s: String) = if (s.contains("://")) s else "https://$s"

        /** "comix.ws" → "comix": a site's name without its ending, to match the same site on another domain. */
        private fun siteName(host: String) = host.split('.').let { if (it.size >= 2) it[it.size - 2] else it.first() }.lowercase()

        /**
         * [link] when it's a page on [siteAddress]'s site, moved to that address when the site has changed
         * domains (name.to/title/x/chapter-45 → name.ws/title/x/chapter-45). Null when it's another site.
         */
        fun sameSitePage(link: String?, siteAddress: String): String? {
            val l = link?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) } ?: return null
            val from = host(l)
            val to = host(siteAddress)
            if (from.isEmpty() || to.isEmpty() || siteName(from) != siteName(to)) return null
            if (from == to) return l
            val u = runCatching { URI(l) }.getOrNull() ?: return null
            return URI("https", to, u.rawPath?.ifEmpty { "/" } ?: "/", null).toString().substringBefore("?") +
                (u.rawQuery?.let { "?$it" } ?: "") + (u.rawFragment?.let { "#$it" } ?: "")
        }

        private val SEARCH_KEYS = listOf("q", "query", "keyword", "keywords", "search", "s", "k", "term", "title", "name", "w", "word")

        /**
         * A pasted search page → a search link: "site.ws/search?q=solo+leveling" → "site.ws/search?q={title}".
         * Also "/search/solo-leveling" in the path. Anything else (a plain address) comes back as it was.
         */
        fun searchTemplate(pasted: String): String {
            val a = pasted.trim()
            if ("{title}" in a || !a.contains('/')) return a
            val q = a.substringAfter('?', "").substringBefore('#')
            if (q.isNotEmpty()) {
                val params = q.split('&').map { it.substringBefore('=') to it.substringAfter('=', "") }
                val key = params.firstOrNull { (k, v) -> k.lowercase() in SEARCH_KEYS && v.isNotEmpty() }?.first
                if (key != null) {
                    val rebuilt = params.joinToString("&") { (k, v) -> if (k == key) "$k={title}" else if (v.isEmpty()) k else "$k=$v" }
                    return a.substringBefore('?') + "?" + rebuilt
                }
            }
            val path = a.substringBefore('?').substringBefore('#')
            Regex("""/search/[^/]+/?$""", RegexOption.IGNORE_CASE).find(path)?.let { m ->
                return path.substring(0, m.range.first) + "/search/{title}"
            }
            return a
        }

        /** "https://www.example.com/series?x" or "example.com" → "example.com". */
        fun host(address: String): String = runCatching { URI(withScheme(address.trim())).host }.getOrNull()
            ?.removePrefix("www.")?.ifEmpty { null } ?: address.trim().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')

        /** A name for a site from its address: "asura.example.net" → "Asura". */
        fun nameFor(address: String): String = host(address).split('.').let { parts ->
            (if (parts.size >= 2) parts[parts.size - 2] else parts.first()).replaceFirstChar { it.uppercase() }
        }

        /** Info databases: their pages describe a title but aren't where you read it. */
        private val INFO_HOSTS = listOf("anilist.co", "myanimelist.net", "mangaupdates.com", "kitsu.app", "kitsu.io", "themoviedb.org", "tvmaze.com", "anime-planet.com", "mangadex.org")

        /**
         * Whether [link] is somewhere you read: anything you added, except pages on the info
         * databases (set when the title is looked up online). MangaDex counts when it's one of [sites].
         */
        fun isReadingLink(link: String?, sites: List<ReadSite>): Boolean {
            // Not secure (http://): an ad or tracker page, never a reading link.
            if (link?.trim()?.startsWith("http://", ignoreCase = true) == true) return false
            val h = link?.trim()?.takeIf { it.isNotEmpty() }?.let(::host) ?: return false
            if (sites.any { s -> host(s.address).let { it == h || h.endsWith(".$it") } }) return true
            return INFO_HOSTS.none { h == it || h.endsWith(".$it") }
        }

        /** A page on an info database (AniList, MyAnimeList…; not MangaDex, which people read on). */
        fun isInfoPage(link: String?): Boolean {
            val h = link?.trim()?.takeIf { it.isNotEmpty() }?.let(::host) ?: return false
            return INFO_HOSTS.filter { it != "mangadex.org" }.any { h == it || h.endsWith(".$it") }
        }

        fun encode(list: List<ReadSite>): String = JSONArray(list.map { JSONObject().put("name", it.name).put("address", it.address) }).toString()

        fun decode(json: String?): List<ReadSite> = runCatching {
            val a = JSONArray(json ?: return emptyList())
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
                val address = o.optString("address").trim().ifEmpty { return@mapNotNull null }
                ReadSite(o.optString("name").trim().ifEmpty { nameFor(address) }, address)
            }
        }.getOrDefault(emptyList())
    }
}
