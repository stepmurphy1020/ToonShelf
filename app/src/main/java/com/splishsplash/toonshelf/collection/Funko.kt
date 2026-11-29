package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Funko Pops in the collection. A Pop is a [Card] with game FUNKO: [Card.name] is the figure
 * ("Kakashi Hatake"), [Card.setName] the series or licence ("Naruto Shippuden"), [Card.number]
 * the box number, [Card.rarity] the sticker ("Hot Topic Exclusive", "Chase", "Glow"), and
 * [Card.condition] the box's condition. There's no free Funko database, so a Pop is filled in
 * from its barcode, the text on its box, a Gemini look at a photo, or by hand.
 */
object Funko {
    /** What a lookup found, before you check it in the form. */
    data class Guess(
        val name: String,
        val series: String? = null,
        val number: String? = null,
        val sticker: String? = null,
        val year: String? = null,
        val imageUrl: String? = null,
        val upc: String? = null,
    ) {
        fun toDraft(): Card = Card(
            game = CardGame.FUNKO, name = name, setName = series, number = number, rarity = sticker,
            year = year, imageUrl = imageUrl, imageUri = imageUrl, sourceId = upc?.let { "upc:$it" },
        )
    }

    private val NUMBER = Regex("""#\s*(\d{1,4}[A-Za-z]?)""")
    private val STICKERS = listOf(
        "Chase", "Glow in the Dark", "GITD", "Flocked", "Metallic", "Diamond", "Chrome", "Jumbo", "10 inch", "Super Sized",
        "Special Edition", "Convention", "SDCC", "NYCC", "ECCC", "Funko Shop", "Hot Topic", "BoxLunch", "GameStop", "Target",
        "Walmart", "Amazon", "Barnes & Noble", "FYE", "Spencer's", "Chalice", "Entertainment Earth", "Px Previews", "Crunchyroll",
    )

    /** Stickers named in [text] ("Hot Topic Exclusive · Glow"). */
    fun stickers(text: String): String? {
        val found = STICKERS.filter { Regex("""(?i)\b${Regex.escape(it)}\b""").containsMatchIn(text) }
            .map { if (it == "GITD") "Glow in the Dark" else it }.distinct()
        if (found.isEmpty()) return if (Regex("""(?i)\bexclusive\b""").containsMatchIn(text)) "Exclusive" else null
        val shops = setOf("Hot Topic", "BoxLunch", "GameStop", "Target", "Walmart", "Amazon", "Barnes & Noble", "FYE", "Spencer's",
            "Chalice", "Entertainment Earth", "Px Previews", "Crunchyroll", "Funko Shop", "SDCC", "NYCC", "ECCC", "Convention")
        return found.joinToString(" · ") { if (it in shops && Regex("""(?i)\bexclusive\b""").containsMatchIn(text)) "$it Exclusive" else it }
    }

    /**
     * A shop listing title → a Pop: "Funko POP! Animation: Naruto Shippuden - Kakashi Hatake #182
     * Vinyl Figure" → Kakashi Hatake, Naruto Shippuden, 182.
     */
    fun parseTitle(title: String): Guess {
        val number = NUMBER.find(title)?.groupValues?.get(1)
        var t = title.replace(NUMBER, " ")
            .replace(Regex("""(?i)\b(funko|pop!?|vinyl|figure|collectible|toy|bobble[- ]?head|with protector|w/ protector)\b"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\s+"""), " ").trim().trim('-', ':', ',', ' ')
        // "Animation: Naruto Shippuden - Kakashi Hatake" — the line before the colon, series before the dash.
        val afterLine = t.substringAfter(':', t).trim()
        val parts = afterLine.split(Regex("""\s+[-–—]\s+""")).map { it.trim(' ', ',', ':') }.filter { it.isNotBlank() }
        val (series, name) = when {
            parts.size >= 2 -> parts[0] to parts.drop(1).joinToString(" - ")
            else -> null to afterLine
        }
        t = name.replace(Regex("""(?i)\b(exclusive|chase|glow in the dark|gitd|flocked|metallic)\b"""), " ").replace(Regex("""\s+"""), " ").trim(' ', '-', ',')
        return Guess(name = t.ifBlank { title.trim() }, series = series?.takeIf { it.isNotBlank() }, number = number, sticker = stickers(title))
    }

    /** UPCitemdb's free lookup (no key, about 100 a day): the box's barcode → a Pop. Null when unknown. */
    @Throws(IOException::class)
    fun lookupUpc(upc: String): Guess? {
        val body = get("https://api.upcitemdb.com/prod/trial/lookup?upc=" + URLEncoder.encode(upc, "UTF-8")) ?: return null
        return parseUpc(body, upc)
    }

    fun parseUpc(json: String, upc: String): Guess? {
        val items = JSONObject(json).optJSONArray("items") ?: return null
        val item = (0 until items.length()).mapNotNull { items.optJSONObject(it) }
            .firstOrNull { it.optString("title").contains("funko", ignoreCase = true) || it.optString("brand").contains("funko", ignoreCase = true) }
            ?: items.optJSONObject(0) ?: return null
        val title = item.optString("title").trim().ifEmpty { return null }
        val image = item.optJSONArray("images")?.let { a -> (0 until a.length()).map { a.optString(it) }.firstOrNull { it.startsWith("https://") } }
        return parseTitle(title).copy(imageUrl = image, upc = upc)
    }

    /** One line read off the box, with its letter height (bigger text is the name). */
    data class BoxLine(val text: String, val height: Int)

    /**
     * The text on a Pop's box → a guess: the box number (the lone number in the top corner),
     * the figure's name (the biggest words that aren't Funko's own branding), and stickers.
     */
    fun readBox(lines: List<BoxLine>): Guess? {
        val all = lines.joinToString(" ") { it.text }
        val number = NUMBER.find(all)?.groupValues?.get(1)
            ?: lines.map { it.text.trim() }.firstOrNull { Regex("""^\d{1,4}$""").matches(it) }
        val brand = Regex("""(?i)^(pop!?|funko|vinyl|vinyl figure|figurine en vinyle|figura de vinilo|bobble-?head|ages \d+.*|warning.*|\d+\+?|#?\d{1,4})$""")
        val name = lines.filter { l -> l.text.length >= 3 && !brand.matches(l.text.trim()) && l.text.any(Char::isLetter) }
            .maxByOrNull { it.height }?.text?.trim()
            ?.let { s -> s.lowercase().split(' ').joinToString(" ") { w -> w.replaceFirstChar(Char::uppercase) } }
            ?: return null
        return Guess(name = name, number = number, sticker = stickers(all))
    }

    /** The question Gemini gets with the photo. */
    const val PROMPT = "This photo shows one Funko Pop vinyl figure, in or out of its box. Identify it. " +
        "Answer with JSON only, no other text: {\"name\": figure name as Funko titles it, \"series\": the licence or line " +
        "(e.g. \"Naruto Shippuden\", \"Marvel\"), \"number\": the box number without #, or null if unsure, \"sticker\": exclusive " +
        "or special sticker or finish (e.g. \"Hot Topic Exclusive\", \"Chase\", \"Glow in the Dark\", \"Flocked\"), or null, " +
        "\"year\": release year or null, \"confidence\": \"high\", \"medium\" or \"low\"}. If it isn't a Funko Pop, answer {\"name\": null}."

    /** Gemini's answer → a guess, or null when it couldn't tell. Tolerates text around the JSON. */
    fun parseAi(text: String): Guess? {
        val o = AiScan.json(text) ?: return null
        fun s(k: String) = o.optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }
        val name = s("name") ?: return null
        return Guess(name = name, series = s("series"), number = s("number")?.trimStart('#'), sticker = s("sticker"), year = s("year"))
    }

    /** Sends [jpeg] to Gemini with your key; returns its guess, or null when it couldn't identify a Pop. */
    @Throws(IOException::class)
    fun identify(jpeg: ByteArray, key: String): Guess? = AiScan.ask(jpeg, PROMPT, key)?.let(::parseAi)

    private fun get(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "ToonShelf (Android)")
        }
        try {
            return when (val code = conn.responseCode) {
                200 -> conn.inputStream.bufferedReader().use { it.readText() }
                404 -> null
                429 -> throw IOException("The barcode lookup's daily limit is used up. Try again tomorrow, or scan the box text.")
                else -> throw IOException("Barcode lookup failed (HTTP $code)")
            }
        } finally { conn.disconnect() }
    }
}
