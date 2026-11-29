package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.CardGame
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The AI photo scan: one photo and a question to Google Gemini with your own key (Settings › AI
 * photo scan). Used for Funko Pops out of their box and for cards the text reader can't place.
 * Only the photo and the question are sent.
 */
object AiScan {
    /** Gemini models to try: the free Flash-Lite, then Google's "latest Flash-Lite" name in case it was retired. */
    private val MODELS = listOf("gemini-3.5-flash-lite", "gemini-flash-lite-latest")

    class KeyException : IOException("Gemini didn't accept the key")

    /** Sends [jpeg] and [prompt] to Gemini; returns its text answer (asked to be JSON), or null if it gave none. */
    @Throws(IOException::class)
    fun ask(jpeg: ByteArray, prompt: String, key: String): String? {
        val b64 = android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP)
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray()
                .put(JSONObject().put("text", prompt))
                .put(JSONObject().put("inlineData", JSONObject().put("mimeType", "image/jpeg").put("data", b64))))))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json").put("temperature", 0))
            .toString()
        var last: IOException? = null
        for (model in MODELS) {
            try {
                val res = post("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent", body, key)
                    ?: continue // 404: that model name is gone, try the next.
                return text(res)
            } catch (e: KeyException) {
                throw e
            } catch (e: IOException) {
                last = e
            }
        }
        throw last ?: IOException("Gemini isn't answering")
    }

    /** The answer's text: candidates[0].content.parts[*].text. */
    fun text(json: String): String? {
        val parts = JSONObject(json).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return null
        return (0 until parts.length()).mapNotNull { parts.optJSONObject(it)?.optString("text")?.takeIf { t -> t.isNotBlank() } }
            .joinToString("").ifBlank { null }
    }

    /** The JSON object inside an answer (tolerates ```json fences or words around it). */
    fun json(text: String): JSONObject? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching { JSONTokener(text.substring(start, end + 1)).nextValue() as JSONObject }.getOrNull()
    }

    fun JSONObject.str(k: String): String? = optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }

    // ---------------------------------------------------------------- cards

    const val CARD_PROMPT = "This photo shows one trading card (it may be in a sleeve, toploader or graded slab). Identify it. " +
        "Answer with JSON only: {\"game\": one of \"pokemon\", \"magic\", \"yugioh\", \"onepiece\", \"naruto\", \"sports\", \"other\", " +
        "\"name\": the card's name exactly as printed (for sports cards, the player), \"set\": the set or product name or null, " +
        "\"setCode\": the printed set code (e.g. \"OP01\", \"SV3\", \"LOB-EN\") or null, \"number\": the collector number as printed " +
        "without the set size (e.g. \"4\" from \"4/102\", \"OP01-001\") or null, \"year\": year or null}. " +
        "If it isn't a trading card, answer {\"name\": null}."

    /** Gemini's answer about a card → what the scanner does next: search the game's database, or fill the form. */
    fun parseCard(text: String, hint: CardGame?): ScanGuess? {
        val o = json(text) ?: return null
        val name = o.str("name") ?: return null
        val game = CardGame.fromWord(o.str("game"))?.takeIf { it != CardGame.FUNKO } ?: hint ?: CardGame.OTHER
        val number = o.str("number")?.trimStart('#')?.substringBefore('/')
        return if (game.hasDatabase) ScanGuess.DatabaseCard(game, name, number, o.str("setCode"))
        else ScanGuess.Manual(name, o.str("year"), o.str("set"), number)
    }

    private fun post(url: String, body: String, key: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true
            connectTimeout = 15_000; readTimeout = 45_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", key)
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code == 200) return conn.inputStream.bufferedReader().use { it.readText() }
            val err = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
            when {
                code == 404 -> return null
                (code == 400 && err.contains("API_KEY_INVALID")) || code == 401 || code == 403 -> throw KeyException()
                code == 429 -> throw IOException("Gemini's free limit is used up for now. Try again in a minute.")
                else -> throw IOException("Gemini error (HTTP $code)")
            }
        } finally { conn.disconnect() }
    }
}
