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
        if ("{title}" in address) return withScheme(address.replace("{title}", URLEncoder.encode(t, "UTF-8")))
        // DuckDuckGo's backslash search opens the first result straight away: the comic's page on that site.
        return "https://duckduckgo.com/?q=" + URLEncoder.encode("\\site:${host(address)} $t", "UTF-8")
    }

    companion object {
        /** Ready-made sites with a working search link. */
        val PRESETS = listOf(
            ReadSite("MangaDex", "https://mangadex.org/search?q={title}"),
            ReadSite("Webtoon", "https://www.webtoons.com/en/search?keyword={title}"),
            ReadSite("Tapas", "https://tapas.io/search?q={title}"),
        )

        private fun withScheme(s: String) = if (s.contains("://")) s else "https://$s"

        /** "https://www.example.com/series?x" or "example.com" → "example.com". */
        fun host(address: String): String = runCatching { URI(withScheme(address.trim())).host }.getOrNull()
            ?.removePrefix("www.")?.ifEmpty { null } ?: address.trim().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')

        /** A name for a site from its address: "asura.example.net" → "Asura". */
        fun nameFor(address: String): String = host(address).split('.').let { parts ->
            (if (parts.size >= 2) parts[parts.size - 2] else parts.first()).replaceFirstChar { it.uppercase() }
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
