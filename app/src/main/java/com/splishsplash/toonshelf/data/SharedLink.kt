package com.splishsplash.toonshelf.data

/**
 * What a share from a browser or reading app looks like: a page address, often with the page's
 * title before it ("Solo Leveling | WEBTOON https://www.webtoons.com/…"). A longer text (a list
 * from Notes) isn't a link share; it goes to Import.
 */
object SharedLink {
    private val URL = Regex("""https?://[^\s<>"']+""")

    /** The page address in [text] when the share is a single link; null for anything else. */
    fun of(text: String?): String? {
        val t = text?.trim().orEmpty()
        val urls = URL.findAll(t).map { it.value.trimEnd('.', ',', ')', ']') }.toList()
        if (urls.size != 1) return null
        val rest = t.replace(urls[0], "").trim()
        // A title or a line of text around it is fine; a whole list isn't.
        if (rest.lines().count { it.isNotBlank() } > 3 || rest.length > 300) return null
        return urls[0]
    }

    /** How long after "Find on…" a shared link still belongs to that title. */
    const val FRESH_MS = 3L * 60 * 60 * 1000
}
