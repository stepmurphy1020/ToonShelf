package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.CardGame

// Pure: turns the text the camera read on a card into what to look up. Unit-tested on the JVM.

/** One line of recognised text, with its position on the frame (0 = top, 1 = bottom) and relative height. */
data class ScanLine(val text: String, val top: Float, val height: Float)

/** What the scanner thinks it's looking at. */
sealed interface ScanGuess {
    /** A raw card from a database game: search [query], then prefer printings numbered [number] / in [setCode]. */
    data class DatabaseCard(val game: CardGame, val query: String, val number: String?, val setCode: String?, val japanese: Boolean = false) : ScanGuess

    /** A PSA slab: look the cert up with PSA. */
    data class PsaSlab(val cert: String, val gradeHint: String?) : ScanGuess

    /** No database (Naruto, sports, other): pre-fill the by-hand form. */
    data class Manual(val name: String?, val year: String?, val brand: String?, val number: String?) : ScanGuess
}

object ScanReader {
    private val onePiece = Regex("\\b((?:OP|ST|EB|PRB)\\d{2}-\\d{3}|P-\\d{3})\\b")
    // LOB-EN001, MP23-EN123, RA01-EN054; also old region-less codes like LOB-001.
    private val ygo = Regex("\\b([A-Z0-9]{2,4})-([A-Z]{2})?(\\d{3})\\b")
    // 4/102, 025/198, TG05/TG30, SV049/SV094, GG12/GG70
    private val fraction = Regex("\\b([A-Z]{0,3}\\d{1,3})\\s*/\\s*([A-Z]{0,3}\\d{1,3})\\b")
    // Magic's bottom-left line: "0123 R" / "MOM • EN" / "C 0042"
    private val mtgSetLine = Regex("\\b([A-Z0-9]{3,5})\\s*[•·*]\\s*[A-Z]{2}\\b")
    private val psaWord = Regex("\\bPSA\\b")
    private val certDigits = Regex("\\b(\\d{8,10})\\b")
    private val psaGrade = Regex("\\b(GEM MT|GEM MINT|MINT|NM-MT|NM|EX-MT|EX|VG-EX|VG|GOOD|FAIR|PR|AUTH(?:ENTIC)?)\\s*(\\d{1,2}(?:\\.5)?)?", RegexOption.IGNORE_CASE)
    private val year = Regex("\\b(19[0-9]{2}|20[0-4][0-9])\\b")
    private val brands = listOf("Topps", "Panini", "Upper Deck", "Bowman", "Donruss", "Prizm", "Fleer", "Score", "Leaf", "Select", "Optic", "Mosaic", "Chrome", "Kayou")

    private val pokemonWords = listOf("HP", "Weakness", "Resistance", "Retreat", "Basic", "Stage 1", "Stage 2", "Trainer", "Pokémon", "Pokemon", "Energy", "evolves from")
    private val magicWords = listOf("Creature", "Instant", "Sorcery", "Artifact", "Enchantment", "Planeswalker", "Legendary", "Land", "Tribal", "Battle")
    private val noiseName = Regex("^(BASIC|STAGE ?\\d|HP ?\\d*|TRAINER|ITEM|SUPPORTER|STADIUM|ENERGY|MEGA|V|VMAX|VSTAR|EX|GX|TAG TEAM|\\d+)$", RegexOption.IGNORE_CASE)

    /**
     * Reads one frame. [hint] is the game picked on screen (or null for "any"); codes printed on
     * the card (One Piece, Yu-Gi-Oh!, PSA certs) win over the hint because they're unambiguous.
     */
    fun read(lines: List<ScanLine>, hint: CardGame?): ScanGuess? {
        val clean = lines.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }
        if (clean.isEmpty()) return null
        val all = clean.joinToString("\n") { it.text }

        // 1. PSA slab label: "PSA" plus a long cert number.
        if (psaWord.containsMatchIn(all) || hint == null) {
            val cert = clean.firstNotNullOfOrNull { l -> certDigits.find(l.text)?.groupValues?.get(1) }
            if (cert != null && psaWord.containsMatchIn(all)) {
                return ScanGuess.PsaSlab(cert, psaGrade.find(all)?.value?.trim())
            }
        }

        // 2. One Piece card ids.
        if (hint == null || hint == CardGame.ONE_PIECE) onePiece.find(all)?.let { m ->
            return ScanGuess.DatabaseCard(CardGame.ONE_PIECE, m.groupValues[1], m.groupValues[1], m.groupValues[1].substringBefore('-'))
        }

        // 3. Yu-Gi-Oh! set codes (need a region code like EN, or an explicit Yu-Gi-Oh! hint).
        if (hint == null || hint == CardGame.YUGIOH) {
            val m = ygo.findAll(all).firstOrNull { it.groupValues[2].isNotEmpty() || hint == CardGame.YUGIOH }
            if (m != null && !onePiece.matches(m.value)) {
                val code = m.value
                return ScanGuess.DatabaseCard(CardGame.YUGIOH, nameLine(clean) ?: code, code, m.groupValues[1])
            }
        }

        // 4. Pokémon / Magic: name at the top, collector number at the bottom.
        val game = hint?.takeIf { it == CardGame.POKEMON || it == CardGame.MAGIC } ?: when {
            pokemonWords.count { all.contains(it, ignoreCase = true) } >= 2 -> CardGame.POKEMON
            magicWords.any { w -> clean.any { it.text.contains("$w —") || it.text.contains("$w -") || it.text.startsWith(w) } } || mtgSetLine.containsMatchIn(all) -> CardGame.MAGIC
            else -> null
        }
        if (game != null) {
            val name = nameLine(clean) ?: return null
            val bottom = clean.filter { it.top > 0.6f }.joinToString(" ") { it.text }
            val number = fraction.find(bottom)?.groupValues?.get(1)
                ?: if (game == CardGame.MAGIC) Regex("\\b(\\d{1,4})\\b").find(bottom)?.groupValues?.get(1)?.trimStart('0') else null
            val setCode = if (game == CardGame.MAGIC) mtgSetLine.find(all)?.groupValues?.get(1) else null
            return ScanGuess.DatabaseCard(game, name, number?.trimStart('0')?.ifEmpty { "0" }, setCode)
        }

        // 5. Everything else: offer what we read for the by-hand form.
        if (hint == null || !hint.hasDatabase) {
            val y = year.find(all)?.value
            val brand = brands.firstOrNull { all.contains(it, ignoreCase = true) }
            val number = Regex("(?:No\\.?|#)\\s*([A-Z]{0,3}-?\\d{1,4})", RegexOption.IGNORE_CASE).find(all)?.groupValues?.get(1)
            val name = nameLine(clean)
            if (name != null || y != null) return ScanGuess.Manual(name, y, brand, number)
        }
        return null
    }

    /** Search results with the printing the scan points at first (same number, then same set). */
    fun rank(guess: ScanGuess.DatabaseCard, results: List<CardResult>): List<CardResult> {
        fun n(s: String?) = s?.lowercase()?.filter { it.isLetterOrDigit() }?.trimStart('0').orEmpty()
        val num = n(guess.number)
        val set = n(guess.setCode)
        return results.sortedByDescending { r ->
            (if (num.isNotEmpty() && n(r.number) == num) 2 else 0) +
                (if (set.isNotEmpty() && (n(r.setCode) == set || n(r.number).startsWith(set))) 1 else 0)
        }
    }

    /** What to type into the game's search for this guess (the plain name is the fallback). */
    fun query(guess: ScanGuess.DatabaseCard): String = when (guess.game) {
        CardGame.POKEMON -> guess.number?.let { "${guess.query} $it" } ?: guess.query
        CardGame.MAGIC -> guess.setCode?.let { "!\"${guess.query.replace("\"", "")}\" e:${it.lowercase()}" } ?: guess.query
        else -> guess.query
    }

    /** The card's name: the tallest mostly-letters line in the top third (skipping "BASIC", "HP 120"…). */
    fun nameLine(lines: List<ScanLine>): String? = lines
        .filter { it.top < 0.35f }
        .map { l -> l to l.text.replace(Regex("\\bHP\\s*\\d+.*$", RegexOption.IGNORE_CASE), "").replace(Regex("[^\\p{L}0-9' .,:!&-]"), "").trim() }
        .filter { (_, t) -> t.length >= 3 && t.count(Char::isLetter) >= t.length * 0.6 && !noiseName.matches(t) }
        .maxByOrNull { (l, _) -> l.height }
        ?.second
        ?.replace(Regex("\\s+"), " ")
}
