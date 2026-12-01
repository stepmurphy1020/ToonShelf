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

    // "…/chapter-123", "…/chapter/123", "…/ch-45", "…/ep12", "chapter=12", "episode_no=45" (Webtoon).
    private val IN_PATH = Regex("""(?i)(?<![a-z])(?:chapter|chap|ch|episode|ep)s?[-_/.]?(\d{1,5}(?:\.\d)?)(?![\d])""")
    private val IN_QUERY = Regex("""(?i)[?&](?:chapter|chapter_no|ch|episode|episode_no|ep)=(\d{1,5}(?:\.\d)?)(?![\d])""")

    /** The chapter (or episode) a reading page is on, from its address; null when it doesn't say. */
    fun chapterIn(url: String?): Double? {
        val u = url ?: return null
        val path = u.substringBefore('?').substringAfter("://").substringAfter('/')
        val m = IN_QUERY.find(u) ?: IN_PATH.findAll(path).lastOrNull() ?: return null
        return m.groupValues[1].toDoubleOrNull()?.takeIf { it > 0 }
    }

    /**
     * [url] pointing at chapter [chapter] instead: the chapter number in its address swapped
     * ("…/chapter-45" → "…/chapter-51"). Null when the address has no chapter number.
     */
    fun withChapter(url: String, chapter: Double): String? {
        val n = formatNumber(chapter)
        var out = url
        var changed = false
        // In the query ("?episode_no=45")…
        IN_QUERY.find(out)?.let { m -> out = out.replaceRange(m.groups[1]!!.range, n); changed = true }
        // …and in the path ("…/ep-45/"); Webtoon has both.
        val start = out.indexOf("://").let { if (it < 0) 0 else out.indexOf('/', it + 3).coerceAtLeast(0) }
        val end = out.indexOf('?').let { if (it < 0) out.length else it }
        IN_PATH.findAll(out.substring(start, end)).lastOrNull()?.let { m ->
            val r = m.groups[1]!!.range
            out = out.replaceRange(start + r.first, start + r.last + 1, n); changed = true
        }
        return out.takeIf { changed }
    }

    /**
     * [comic] with [link] saved, and its progress moved up to the chapter the page is on (never
     * down). Plan to read becomes Reading. Returns the updated entry and the chapter it moved to.
     */
    fun apply(comic: Comic, link: String): Pair<Comic, Double?> {
        val ch = chapterIn(link)?.takeIf { comic.kind.hasProgress && it > (comic.chapter ?: 0.0) }
        val total = comic.totalChapters?.toDouble()
        val moved = ch?.let { if (total != null && it > total * 3) null else it } // a number in the address that can't be a chapter
        var c = comic.copy(link = link)
        if (moved != null) {
            c = c.copy(chapter = moved)
            if (c.status == ReadStatus.PLAN_TO_READ) c = c.copy(status = ReadStatus.READING)
        }
        return c to moved
    }

    /** The page's title from a share ("Solo Leveling Chapter 12 | Reader https://…" → "Solo Leveling"); null when there's none. */
    fun titleIn(text: String?, link: String): String? {
        val t = text?.replace(link, "")?.lines()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() } ?: return null
        return t.split(" | ", " - ", " – ", " — ").first()
            .replace(Regex("""(?i)^read\s+"""), "")
            .replace(Regex("""(?i)\s*[,:]?\s*(chapter|chap|ch\.?|episode|ep\.?)\s*\d+.*$"""), "")
            .replace(Regex("""(?i)\s+(manhwa|manga|manhua|webtoon|online|free)\b.*$"""), "")
            .trim().takeIf { it.length >= 2 }
    }

    /** A new entry for a shared page: its title, the link, and the chapter it's on (as Reading). */
    fun draft(title: String?, link: String): Comic {
        val ch = chapterIn(link)
        return Comic(title = title.orEmpty(), status = ReadStatus.READING, chapter = ch, link = link)
    }

    /** How long after "Find on…" a shared link still belongs to that title. */
    const val FRESH_MS = 3L * 60 * 60 * 1000
}
