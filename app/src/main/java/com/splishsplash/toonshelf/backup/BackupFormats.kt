package com.splishsplash.toonshelf.backup

import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.formatNumber
import com.splishsplash.toonshelf.importer.NotesListParser
import org.json.JSONArray
import org.json.JSONObject

/** Full restore file. SmartParser reads it back through its JSON path. */
object BackupJson {
    fun encode(
        comics: List<Comic>,
        now: Long = System.currentTimeMillis(),
        cards: List<Card> = emptyList(),
        binders: List<Binder> = emptyList(),
    ): String {
        val arr = JSONArray()
        comics.sortedWith(compareBy({ it.addedAt }, { it.id })).forEach { c -> arr.put(item(c)) }
        return JSONObject().apply {
            put("app", "ToonShelf")
            put("version", 1)
            put("exportedAt", now)
            put("comics", arr)
            if (cards.isNotEmpty() || binders.isNotEmpty()) {
                put("cards", JSONArray(cards.map(CardJson::item)))
                put("binders", JSONArray(binders.map(CardJson::binder)))
            }
        }.toString(2)
    }

    /** One entry with every field; the shared-shelf file uses the same shape. */
    fun item(c: Comic): JSONObject = JSONObject().apply {
                put("title", c.title)
                put("kind", c.kind.name)
                put("altTitles", JSONArray(c.altTitles))
                put("type", c.type?.name ?: JSONObject.NULL)
                put("status", c.status.name)
                put("chapter", c.chapter ?: JSONObject.NULL)
                put("totalChapters", c.totalChapters ?: JSONObject.NULL)
                put("episodeMinutes", c.episodeMinutes ?: JSONObject.NULL)
                put("score", c.score ?: JSONObject.NULL)
                put("review", c.review)
                put("coverUri", c.coverUri ?: JSONObject.NULL)
                put("coverUrl", c.coverUrl ?: JSONObject.NULL)
                put("genres", JSONArray(c.genres))
                put("link", c.link ?: JSONObject.NULL)
                put("anilistId", c.anilistId ?: JSONObject.NULL)
                put("mangadexId", c.mangadexId ?: JSONObject.NULL)
                put("mangaUpdatesId", c.mangaUpdatesId ?: JSONObject.NULL)
                put("kitsuId", c.kitsuId ?: JSONObject.NULL)
                put("malId", c.malId ?: JSONObject.NULL)
                put("tmdbId", c.tmdbId ?: JSONObject.NULL)
                put("tvmazeId", c.tvmazeId ?: JSONObject.NULL)
                put("addedAt", c.addedAt)
                put("updatedAt", c.updatedAt)
                put("extraChapters", c.extraChapters)
                put("startedAt", c.startedAt ?: JSONObject.NULL)
                put("completedAt", c.completedAt ?: JSONObject.NULL)
    }
}

/**
 * The notes-app list format: `Title chapter ⁸`, each review paragraph on its own bracketed line
 * underneath, a blank line between entries. NotesListParser reads it back exactly.
 */
object ListText {
    fun encode(comics: List<Comic>): String = buildString {
        comics.sortedWith(compareBy({ it.addedAt }, { it.id })).forEach { c ->
            // Movies have no progress counter, so their line is title and score only.
            append(c.title)
            c.chapter?.let { append(' ').append(formatNumber(it)) }
            c.score?.let { append(' ').append(NotesListParser.toSuperscript(it)) }
            append('\n')
            c.review.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach {
                append('(').append(it).append(")\n")
            }
            append('\n')
        }
    }.trimEnd() + "\n"
}
