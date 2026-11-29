package com.splishsplash.toonshelf.backup

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.importer.SmartParser
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** A friend's shelf, read from the file they shared. Their entries are never mixed into yours. */
data class SharedShelf(
    /** Random id of the sender's install, so a newer file from the same person replaces the old one. */
    val ownerId: String,
    val ownerName: String,
    val exportedAt: Long,
    val comics: List<Comic>,
    /** Their card collection (empty for files from before cards existed). */
    val cards: List<com.splishsplash.toonshelf.data.Card> = emptyList(),
    val binders: List<com.splishsplash.toonshelf.data.Binder> = emptyList(),
    /** Their profile picture (empty for older files). */
    val ownerAvatar: com.splishsplash.toonshelf.data.Avatar = com.splishsplash.toonshelf.data.Avatar(),
)

/**
 * The file "Share my shelf" sends: the backup's entry shape plus who it's from. Local cover files
 * can't travel, so each cover becomes its web link; reviews are left out when the sender chooses.
 */
object ShelfFile {
    const val TYPE = "shelf"

    fun encode(
        comics: List<Comic>,
        ownerName: String,
        ownerId: String,
        includeReviews: Boolean,
        now: Long = System.currentTimeMillis(),
        cards: List<com.splishsplash.toonshelf.data.Card> = emptyList(),
        binders: List<com.splishsplash.toonshelf.data.Binder> = emptyList(),
        avatar: com.splishsplash.toonshelf.data.Avatar = com.splishsplash.toonshelf.data.Avatar(),
    ): String {
        val hidden = binders.filter { it.isPrivate }.map { it.id }.toSet()
        @Suppress("NAME_SHADOWING") val cards = cards.filter { it.binderId == null || it.binderId !in hidden }
        @Suppress("NAME_SHADOWING") val binders = binders.filter { !it.isPrivate && (it.parentId == null || it.parentId !in hidden) }
        val arr = JSONArray()
        comics.sortedWith(compareBy({ it.addedAt }, { it.id })).forEach { c ->
            val webCover = c.coverUri?.takeIf { it.startsWith("http") } ?: c.coverUrl
            val shared = c.copy(coverUri = webCover, coverUrl = webCover, review = if (includeReviews) c.review else "")
            arr.put(BackupJson.item(shared))
        }
        return JSONObject().apply {
            put("app", "ToonShelf")
            put("type", TYPE)
            put("version", 1)
            put("exportedAt", now)
            put("owner", JSONObject().put("id", ownerId).put("name", ownerName).apply { if (!avatar.isEmpty) put("avatar", avatar.toJson()) })
            put("comics", arr)
            if (cards.isNotEmpty() || binders.isNotEmpty()) {
                // Local photos and downloaded images can't travel; friends see the web image.
                put("cards", JSONArray(cards.map { CardJson.item(CardJson.forSharing(it)) }))
                put("binders", JSONArray(binders.map(CardJson::binder)))
            }
        }.toString(2)
    }

    /** True for a shared-shelf file (as opposed to a backup or a list to import). */
    fun isShelf(text: String): Boolean = runCatching {
        val o = JSONTokener(text.trimStart()).nextValue() as? JSONObject
        o?.optString("app") == "ToonShelf" && o.optString("type") == TYPE
    }.getOrDefault(false)

    fun decode(text: String): SharedShelf {
        val o = JSONTokener(text.trimStart()).nextValue() as JSONObject
        require(o.optString("type") == TYPE) { "Not a ToonShelf shelf file" }
        val owner = o.optJSONObject("owner") ?: JSONObject()
        // The entries use the backup's shape, so the JSON importer reads them.
        val comics = SmartParser.parse(text).drafts.mapIndexed { i, d -> d.comic.copy(id = i + 1L) }
        return SharedShelf(
            ownerId = owner.optString("id").ifEmpty { "unknown" },
            ownerName = owner.optString("name").trim().ifEmpty { "Friend" },
            exportedAt = o.optLong("exportedAt"),
            comics = comics,
            cards = CardJson.decode(text).first,
            binders = CardJson.decode(text).second,
            ownerAvatar = com.splishsplash.toonshelf.data.Avatar.fromJson(owner.optJSONObject("avatar")),
        )
    }
}
