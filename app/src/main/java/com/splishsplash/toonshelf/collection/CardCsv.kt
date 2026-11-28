package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardCondition
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader

/** A card read from another app's export, plus the binder / list it was in there. */
data class CardDraft(val card: Card, val binderName: String?)

data class CardImport(val drafts: List<CardDraft>, val app: String, val notes: List<String>)

/**
 * Reads collection exports from ManaBox, Collectr, CollX, TCGplayer, Dragon Shield, Delver Lens and
 * plain spreadsheets by matching column names (case and punctuation ignored). Pure: no network.
 */
object CardCsv {
    enum class Col {
        NAME, SET_NAME, SET_CODE, NUMBER, GAME, QUANTITY, FINISH, CONDITION, LANGUAGE, RARITY,
        GRADE, GRADER, CERT, PAID, MARKET, VALUE, BINDER, WISHLIST, NOTES, SCRYFALL_ID, YEAR, PLAYER, TEAM, BRAND,
    }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    private val names: Map<String, Col> = buildMap {
        fun put(c: Col, vararg n: String) = n.forEach { put(norm(it), c) }
        put(Col.NAME, "name", "card name", "product name", "card", "title", "simple name", "card title")
        put(Col.SET_NAME, "set name", "set", "edition", "expansion", "series", "product set", "edition name")
        put(Col.SET_CODE, "set code", "edition code", "set id", "expansion code")
        put(Col.NUMBER, "collector number", "card number", "number", "card no", "no", "collector no", "card id")
        put(Col.GAME, "game", "category", "product line", "tcg", "sport")
        put(Col.QUANTITY, "quantity", "qty", "count", "copies", "amount", "total quantity")
        put(Col.FINISH, "foil", "finish", "printing", "variance", "variant", "holo", "foil type", "printing type")
        put(Col.CONDITION, "condition", "card condition")
        put(Col.LANGUAGE, "language", "lang")
        put(Col.RARITY, "rarity")
        put(Col.GRADE, "grade", "psa grade", "grade value", "graded")
        put(Col.GRADER, "grading company", "grader", "graded by", "grading service", "grading")
        put(Col.CERT, "cert", "cert number", "certification", "certification number", "cert #", "serial")
        put(Col.PAID, "purchase price", "price paid", "average cost paid", "cost", "paid", "buy price", "acquisition price")
        put(Col.MARKET, "market price", "tcg market price", "price", "current price", "low price")
        put(Col.VALUE, "price override", "value", "my value", "estimated value")
        put(Col.BINDER, "binder", "binder name", "list name", "portfolio name", "portfolio", "folder", "collection", "list", "deck")
        put(Col.WISHLIST, "watchlist", "wishlist", "want", "wanted")
        put(Col.NOTES, "notes", "note", "comment", "comments")
        put(Col.SCRYFALL_ID, "scryfall id", "scryfallid")
        put(Col.YEAR, "year", "season")
        put(Col.PLAYER, "player", "subject", "athlete", "character", "player name")
        put(Col.TEAM, "team")
        put(Col.BRAND, "brand", "manufacturer", "maker")
    }

    /** "Card #" and "#" mean the number; checked before punctuation is dropped, since "card #" would read as "card". */
    fun colFor(header: String): Col? = if (header.contains('#')) Col.NUMBER else names[norm(header)]

    /** Which app it probably came from, for the preview line. */
    private fun guessApp(cols: Set<Col>, headers: List<String>): String {
        val h = headers.map(::norm).toSet()
        return when {
            "manaboxid" in h || (Col.SCRYFALL_ID in cols && "purchasepricecurrency" in h) -> "ManaBox"
            "portfolioname" in h || "averagecostpaid" in h -> "Collectr"
            "tcgplayerid" in h || "productid" in h || "simplename" in h -> "TCGplayer"
            Col.PLAYER in cols -> "CollX / sports spreadsheet"
            "folder" in h -> "Dragon Shield"
            else -> "Spreadsheet"
        }
    }

    fun parse(text: String, defaultGame: CardGame, now: Long = System.currentTimeMillis()): CardImport {
        val rows = readCsv(text.removePrefix("﻿"))
        if (rows.isEmpty()) return CardImport(emptyList(), "Spreadsheet", listOf("The file was empty."))
        val header = rows.first()
        val cols = header.map(::colFor)
        if (Col.NAME !in cols && Col.PLAYER !in cols) {
            return CardImport(emptyList(), "Spreadsheet", listOf("Couldn't find a card name column. Expected something like Name, Card Name or Product Name."))
        }
        val app = guessApp(cols.filterNotNull().toSet(), header)
        val notes = ArrayList<String>()
        if (app == "ManaBox" || Col.SCRYFALL_ID in cols) notes += "Magic cards with Scryfall ids are matched exactly."
        val drafts = rows.drop(1).mapNotNull { cells ->
            if (cells.all { it.isBlank() }) return@mapNotNull null
            fun v(c: Col) = cols.indexOf(c).takeIf { it >= 0 }?.let { cells.getOrNull(it) }?.trim()?.ifEmpty { null }
            val player = v(Col.PLAYER)
            val name = v(Col.NAME) ?: player ?: return@mapNotNull null
            val game = CardGame.fromWord(v(Col.GAME))
                ?: (if (v(Col.SCRYFALL_ID) != null || app == "ManaBox") CardGame.MAGIC else null)
                ?: (if (player != null || v(Col.TEAM) != null) CardGame.SPORTS else null)
                ?: defaultGame
            val grader = Grader.fromWord(v(Col.GRADER)) ?: v(Col.GRADE)?.let { g -> Grader.fromWord(g.split(' ').first()) }
            val grade = v(Col.GRADE)?.let { g -> Regex("\\d+(?:\\.\\d+)?|Authentic", RegexOption.IGNORE_CASE).find(g)?.value }
            val qty = v(Col.QUANTITY)?.toDoubleOrNull()?.toInt()?.coerceAtLeast(1) ?: 1
            val wish = v(Col.WISHLIST)?.lowercase() in setOf("true", "yes", "1", "y", "x")
            val brand = v(Col.BRAND)
            val setName = v(Col.SET_NAME) ?: brand
            val market = money(v(Col.MARKET))
            CardDraft(
                Card(
                    game = game,
                    name = if (game == CardGame.SPORTS && player != null && v(Col.NAME) == null) player else name,
                    setName = setName,
                    setCode = v(Col.SET_CODE)?.uppercase(),
                    number = v(Col.NUMBER)?.removePrefix("#"),
                    rarity = v(Col.RARITY),
                    sourceId = if (game == CardGame.MAGIC) v(Col.SCRYFALL_ID) else null,
                    finish = CardFinish.fromWord(v(Col.FINISH)) ?: CardFinish.NORMAL,
                    condition = CardCondition.fromWord(v(Col.CONDITION)),
                    language = v(Col.LANGUAGE),
                    quantity = qty,
                    purchasePrice = money(v(Col.PAID)),
                    marketPrice = market,
                    priceAtAdd = market,
                    manualValue = money(v(Col.VALUE)),
                    grader = if (grade != null) grader ?: Grader.PSA.takeIf { v(Col.GRADE)?.contains("psa", true) == true } else null,
                    grade = grade,
                    certNumber = v(Col.CERT),
                    wishlist = wish,
                    year = v(Col.YEAR),
                    subject = player,
                    team = v(Col.TEAM),
                    notes = v(Col.NOTES).orEmpty(),
                    addedAt = now,
                    updatedAt = now,
                ),
                binderName = v(Col.BINDER),
            )
        }
        if (drafts.any { it.card.grade != null }) notes += "Graded cards keep their grade and cert number."
        return CardImport(drafts, app, notes)
    }

    /** "$1,234.50", "12.5", "€3,20" → 1234.5 / 12.5 / 3.2. */
    fun money(s: String?): Double? {
        val t = s?.replace(Regex("[^0-9.,-]"), "")?.takeIf { it.isNotEmpty() } ?: return null
        val normalized = if (t.contains(',') && !t.contains('.') && Regex(",\\d{2}$").containsMatchIn(t)) t.replace(',', '.') else t.replace(",", "")
        return normalized.toDoubleOrNull()?.takeIf { it > 0 }
    }

    /** CSV / TSV / semicolon with quotes; the delimiter is whichever appears most in the header line. */
    fun readCsv(text: String): List<List<String>> {
        val first = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return emptyList()
        val d = listOf(',', '\t', ';').maxByOrNull { c -> first.count { it == c } } ?: ','
        val out = ArrayList<List<String>>()
        var cells = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                c == '"' && (quoted || cell.isEmpty()) -> quoted = !quoted
                !quoted && c == d -> { cells += cell.toString(); cell.clear() }
                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                    cells += cell.toString(); cell.clear()
                    if (cells.any { it.isNotBlank() }) out += cells
                    cells = ArrayList()
                }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || cells.isNotEmpty()) { cells += cell.toString(); if (cells.any { it.isNotBlank() }) out += cells }
        return out
    }
}
