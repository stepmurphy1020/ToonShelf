package com.splishsplash.toonshelf.backup

import com.splishsplash.toonshelf.data.Binder
import com.splishsplash.toonshelf.data.BinderKind
import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardCondition
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** The collection inside backups and shared shelves: "cards" and "binders" arrays next to "comics". */
object CardJson {
    fun item(c: Card): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("game", c.game.name)
        put("name", c.name)
        put("setName", c.setName ?: JSONObject.NULL)
        put("setCode", c.setCode ?: JSONObject.NULL)
        put("number", c.number ?: JSONObject.NULL)
        put("rarity", c.rarity ?: JSONObject.NULL)
        put("setTotal", c.setTotal ?: JSONObject.NULL)
        put("imageUrl", c.imageUrl ?: JSONObject.NULL)
        put("imageUri", c.imageUri ?: JSONObject.NULL)
        put("sourceId", c.sourceId ?: JSONObject.NULL)
        put("finish", c.finish.name)
        put("condition", c.condition?.name ?: JSONObject.NULL)
        put("language", c.language ?: JSONObject.NULL)
        put("quantity", c.quantity)
        put("purchasePrice", c.purchasePrice ?: JSONObject.NULL)
        put("marketPrice", c.marketPrice ?: JSONObject.NULL)
        put("priceUpdatedAt", c.priceUpdatedAt ?: JSONObject.NULL)
        put("priceAtAdd", c.priceAtAdd ?: JSONObject.NULL)
        put("manualValue", c.manualValue ?: JSONObject.NULL)
        put("grader", c.grader?.name ?: JSONObject.NULL)
        put("grade", c.grade ?: JSONObject.NULL)
        put("certNumber", c.certNumber ?: JSONObject.NULL)
        put("binderId", c.binderId ?: JSONObject.NULL)
        put("wishlist", c.wishlist)
        put("year", c.year ?: JSONObject.NULL)
        put("subject", c.subject ?: JSONObject.NULL)
        put("team", c.team ?: JSONObject.NULL)
        put("notes", c.notes)
        put("addedAt", c.addedAt)
        put("updatedAt", c.updatedAt)
        put("slot", c.slot ?: JSONObject.NULL)
        put("forTrade", c.forTrade)
        put("alertAbove", c.alertAbove ?: JSONObject.NULL)
        put("alertBelow", c.alertBelow ?: JSONObject.NULL)
    }

    fun binder(b: Binder): JSONObject = JSONObject().put("id", b.id).put("name", b.name).put("color", b.color)
        .put("sortOrder", b.sortOrder).put("createdAt", b.createdAt)
        .put("kind", b.kind.name).put("parentId", b.parentId ?: JSONObject.NULL).put("rule", b.rule ?: JSONObject.NULL)
        .put("columns", b.columns).put("rows", b.rows).put("coverCardId", b.coverCardId ?: JSONObject.NULL)
        .put("icon", b.icon ?: JSONObject.NULL).put("trackProgress", b.trackProgress).put("trackVariants", b.trackVariants)
        .put("pageCount", b.pageCount ?: JSONObject.NULL).put("skipFirstPage", b.skipFirstPage).put("isPrivate", b.isPrivate)

    private fun JSONObject.str(n: String): String? = if (!has(n) || isNull(n)) null else optString(n).ifEmpty { null }
    private fun JSONObject.dbl(n: String): Double? = if (!has(n) || isNull(n)) null else optDouble(n).takeIf { !it.isNaN() }
    private fun JSONObject.lng(n: String): Long? = if (!has(n) || isNull(n)) null else optLong(n)
    private fun JSONObject.int(n: String): Int? = if (!has(n) || isNull(n)) null else optInt(n)

    fun parseCard(o: JSONObject): Card? = Card(
        id = o.optLong("id"),
        game = CardGame.fromName(o.str("game")),
        name = o.str("name") ?: return null,
        setName = o.str("setName"), setCode = o.str("setCode"), number = o.str("number"), rarity = o.str("rarity"),
        setTotal = o.int("setTotal"), imageUrl = o.str("imageUrl"), imageUri = o.str("imageUri"), sourceId = o.str("sourceId"),
        finish = CardFinish.fromName(o.str("finish")), condition = CardCondition.fromName(o.str("condition")),
        language = o.str("language"), quantity = o.optInt("quantity", 1).coerceAtLeast(1),
        purchasePrice = o.dbl("purchasePrice"), marketPrice = o.dbl("marketPrice"), priceUpdatedAt = o.lng("priceUpdatedAt"),
        priceAtAdd = o.dbl("priceAtAdd"), manualValue = o.dbl("manualValue"),
        grader = Grader.fromName(o.str("grader")), grade = o.str("grade"), certNumber = o.str("certNumber"),
        binderId = o.lng("binderId"), wishlist = o.optBoolean("wishlist"),
        year = o.str("year"), subject = o.str("subject"), team = o.str("team"), notes = o.optString("notes"),
        addedAt = o.optLong("addedAt"), updatedAt = o.optLong("updatedAt"), slot = o.int("slot"),
        forTrade = o.optBoolean("forTrade"), alertAbove = o.dbl("alertAbove"), alertBelow = o.dbl("alertBelow"),
    )

    fun parseBinder(o: JSONObject): Binder? = Binder(
        id = o.optLong("id"), name = o.str("name") ?: return null, color = o.optInt("color"),
        sortOrder = o.optInt("sortOrder"), createdAt = o.optLong("createdAt"),
        // Older files have plain binders only.
        kind = BinderKind.fromName(o.str("kind")), parentId = o.lng("parentId"), rule = o.str("rule"),
        columns = o.optInt("columns", 3).coerceIn(1, 6), rows = o.optInt("rows", 3).coerceIn(1, 6), coverCardId = o.lng("coverCardId"),
        icon = o.str("icon"), trackProgress = o.optBoolean("trackProgress", true), trackVariants = o.optBoolean("trackVariants"),
        pageCount = o.int("pageCount")?.takeIf { it > 0 }, skipFirstPage = o.optBoolean("skipFirstPage"), isPrivate = o.optBoolean("isPrivate"),
    )

    /** Cards and binders from a backup or shared shelf; empty when the file has none. */
    fun decode(text: String): Pair<List<Card>, List<Binder>> = runCatching {
        val o = JSONTokener(text.trimStart()).nextValue() as? JSONObject ?: return emptyList<Card>() to emptyList()
        val cards = o.optJSONArray("cards")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::parseCard) } }.orEmpty()
        val binders = o.optJSONArray("binders")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::parseBinder) } }.orEmpty()
        cards to binders
    }.getOrDefault(emptyList<Card>() to emptyList())

    /** Local file paths can't travel to another phone: shared cards show their web image instead. */
    fun forSharing(c: Card): Card = c.copy(imageUri = c.imageUri?.takeIf { it.startsWith("http") } ?: c.imageUrl, alertAbove = null, alertBelow = null)
}
