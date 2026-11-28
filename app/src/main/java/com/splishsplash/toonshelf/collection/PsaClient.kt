package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import com.splishsplash.toonshelf.online.Http
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** One PSA cert, as the PSA Public API returns it. */
data class PsaCert(
    val cert: String,
    val year: String?,
    val brand: String?,
    val category: String?,
    val cardNumber: String?,
    val subject: String?,
    val variety: String?,
    val gradeText: String?,
    val population: Int?,
    val populationHigher: Int?,
    val imageUrl: String? = null,
) {
    /** "GEM MT 10" → "10", "NM-MT 8.5" → "8.5", "AUTHENTIC" → "Authentic". */
    val grade: String? get() = gradeText?.let { g ->
        Regex("(\\d{1,2}(?:\\.5)?)\\s*$").find(g.trim())?.groupValues?.get(1)
            ?: g.trim().lowercase().replaceFirstChar { it.uppercase() }.ifEmpty { null }
    }

    val game: CardGame get() {
        val b = "${brand.orEmpty()} ${category.orEmpty()}".uppercase()
        return when {
            "POKEMON" in b || "POKÉMON" in b -> CardGame.POKEMON
            "MAGIC" in b -> CardGame.MAGIC
            "YU-GI-OH" in b || "YUGIOH" in b -> CardGame.YUGIOH
            "ONE PIECE" in b -> CardGame.ONE_PIECE
            "NARUTO" in b -> CardGame.NARUTO
            listOf("BASEBALL", "BASKETBALL", "FOOTBALL", "HOCKEY", "SOCCER", "GOLF", "BOXING", "WRESTLING", "RACING", "TENNIS", "SPORT")
                .any { it in b } && "NON-SPORT" !in b -> CardGame.SPORTS
            else -> CardGame.OTHER
        }
    }

    /** A draft card for the Add form: graded PSA with the cert filled in. */
    fun toCard(): Card = Card(
        game = game,
        name = subject?.let(::tidy) ?: "PSA $cert",
        setName = brand?.let(::tidy),
        number = cardNumber?.trim()?.ifEmpty { null },
        year = year?.trim()?.ifEmpty { null },
        subject = if (game == CardGame.SPORTS) subject?.let(::tidy) else null,
        grader = Grader.PSA,
        grade = grade,
        certNumber = cert,
        imageUrl = imageUrl,
        notes = listOfNotNull(
            variety?.trim()?.ifEmpty { null },
            population?.let { p -> "PSA pop $p" + (populationHigher?.let { h -> ", $h higher" } ?: "") },
        ).joinToString(" · "),
    )

    private fun tidy(s: String): String = s.trim().split(Regex("\\s+")).joinToString(" ") { w ->
        if (w.length <= 3 && w.any(Char::isDigit)) w else w.lowercase().replaceFirstChar { it.uppercase() }
    }
}

class PsaTokenException : IOException("PSA didn't accept your token. Generate a new one at psacard.com/publicapi and paste it in Settings.")
class PsaLimitException : IOException("You've used today's 100 free PSA lookups. They reset tomorrow.")

/** PSA Public API (free tier: 100 calls a day). The token is the user's own, from psacard.com/publicapi. */
object PsaClient {
    private const val BASE = "https://api.psacard.com/publicapi/cert"

    /** Cert numbers are digits only; slabs print 8 (older) to 10 digits. */
    fun cleanCert(raw: String): String? = raw.filter(Char::isDigit).takeIf { it.length in 6..10 }

    /** Null when PSA has no such cert. */
    fun parse(json: String): PsaCert? {
        val o = JSONObject(json)
        val c = o.optJSONObject("PSACert") ?: return null
        val cert = c.str("CertNumber") ?: return null
        return PsaCert(
            cert = cert,
            year = c.str("Year"),
            brand = c.str("Brand"),
            category = c.str("Category"),
            cardNumber = c.str("CardNumber"),
            subject = c.str("Subject"),
            variety = c.str("Variety"),
            gradeText = c.str("CardGrade") ?: c.str("GradeDescription"),
            population = c.optInt("TotalPopulation", -1).takeIf { it >= 0 },
            populationHigher = c.optInt("PopulationHigher", -1).takeIf { it >= 0 },
        )
    }

    /** The images call isn't documented; take the front image if there's a flag, else the first URL. */
    fun parseImage(json: String): String? {
        val t = json.trim()
        val items = when {
            t.startsWith("[") -> JSONArray(t)
            t.startsWith("{") -> JSONObject(t).let { o -> o.optJSONArray("Images") ?: o.optJSONArray("images") ?: JSONArray().put(o) }
            else -> return null
        }
        val urls = (0 until items.length()).mapNotNull { i ->
            val o = items.optJSONObject(i) ?: return@mapNotNull null
            val url = o.keys().asSequence().map { o.optString(it) }.firstOrNull { it.startsWith("http") } ?: return@mapNotNull null
            val front = o.keys().asSequence().firstOrNull { it.contains("front", ignoreCase = true) }?.let { o.optBoolean(it, false) } ?: false
            url to front
        }
        return (urls.firstOrNull { it.second } ?: urls.firstOrNull())?.first
    }

    /** Looks a cert up (one call, plus one for the image). Null when PSA has no such cert. */
    @Throws(IOException::class)
    fun lookup(token: String, rawCert: String, withImage: Boolean = true): PsaCert? {
        val cert = cleanCert(rawCert) ?: throw IOException("That doesn't look like a PSA cert number.")
        val body = get("$BASE/GetByCertNumber/$cert", token) ?: return null
        val found = parse(body) ?: return null
        if (!withImage) return found
        val img = runCatching { get("$BASE/GetImagesByCertNumber/$cert", token)?.let(::parseImage) }.getOrNull()
        return found.copy(imageUrl = img)
    }

    private fun get(url: String, token: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", Http.USER_AGENT)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "bearer ${token.trim().removePrefix("bearer ").removePrefix("Bearer ")}")
        }
        try {
            val code = conn.responseCode
            if (code == 404 || code == 204) return null
            if (code == 429) throw PsaLimitException()
            // PSA answers a bad or expired token with 401, or 500 on some endpoints.
            if (code == 401 || code == 403 || code == 500) {
                val err = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
                if (code != 500 || err.isBlank() || err.contains("auth", ignoreCase = true) || err.contains("token", ignoreCase = true)) throw PsaTokenException()
                throw IOException("PSA HTTP $code")
            }
            if (code !in 200..299) throw IOException("PSA HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).trim().ifEmpty { null }
}

/**
 * Looks a cert up with the token from Settings, counting toward PSA's 100-a-day limit. When PSA has
 * no photo, borrows the raw card's image from the game's database (just the picture, not its price).
 */
suspend fun com.splishsplash.toonshelf.AppContainer.lookupPsa(cert: String): PsaCert? {
    val token = prefs.psaToken.value ?: throw IOException("Add your PSA API token in Settings › Collection first.")
    if (prefs.psaCallsToday() >= 99) throw PsaLimitException()
    val found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { PsaClient.lookup(token, cert) }
    prefs.countPsaCalls(2)
    if (found == null || found.imageUrl != null || !found.game.hasDatabase) return found
    val draft = found.toCard()
    val name = draft.name.replace(Regex("(?i)-?(holo|reverse|1st edition|shadowless)\\b.*$"), "").trim()
    val image = runCatching { bestMatch(draft.copy(name = name, setName = null, setCode = null), cards.search(found.game, name))?.imageUrl }.getOrNull()
    return found.copy(imageUrl = image)
}
