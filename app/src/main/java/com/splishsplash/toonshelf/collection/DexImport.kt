package com.splishsplash.toonshelf.collection

import com.splishsplash.toonshelf.data.Card
import com.splishsplash.toonshelf.data.CardFinish
import com.splishsplash.toonshelf.data.CardGame
import org.json.JSONObject

/**
 * Reads a public Dex (dextcg.com) collection. Dex has no free export, but a public profile's
 * collection page links every card it shows, so ToonShelf opens that page, scrolls it and reads
 * the links: `/cards/base2-21` is the Pokémon TCG API's own id for the card.
 */
object DexImport {
    /** One card on the page: Dex's id for that copy, the card id, its variant badge and its picture. */
    data class Tile(val entryId: String, val cardId: String, val variant: String?, val image: String?, val folder: String? = null, val wanted: Boolean = false)

    /** One card id + finish, with how many copies were on the page. */
    data class Entry(val cardId: String, val finish: CardFinish, val quantity: Int, val image: String?, val entryIds: List<String>, val folder: String? = null, val wanted: Boolean = false) {
        /** Dex numbers Japanese sets `jpn_…`; the Pokémon TCG API only has English cards. */
        val japanese: Boolean get() = cardId.startsWith("jpn_")
        val number: String get() = cardId.substringAfterLast('-')
    }

    private val userInLink = Regex("/users/([A-Za-z0-9_.\\-]+)")
    private val plainName = Regex("^@?([A-Za-z0-9_.\\-]{2,40})$")

    /** "https://dextcg.com/users/Name", "app.dextcg.com/public/users/Name/collection" or just "Name". */
    fun profileName(input: String): String? {
        val t = input.trim()
        return userInLink.find(t)?.groupValues?.get(1) ?: plainName.find(t)?.groupValues?.get(1)
    }

    fun collectionUrl(name: String) = "https://app.dextcg.com/public/users/$name/collection"
    fun folderListUrl(name: String) = "https://app.dextcg.com/public/users/$name/folders"
    fun cardPageUrl(cardId: String) = "https://dextcg.com/cards/$cardId"

    /** Dex's card pages refuse anything but a web-page request (asking for JSON gets a 406). */
    val PAGE_HEADERS = mapOf("Accept" to "text/html,application/xhtml+xml")

    private val fromDexNote = Regex("From Dex \\(([^)]+)\\)")

    /**
     * A card imported while Dex's page couldn't be read: it was named after its Dex id. Returns that
     * id so the real name can be looked up, or null for a card that's fine.
     */
    fun placeholderId(c: Card): String? = fromDexNote.find(c.notes)?.groupValues?.get(1)?.takeIf { it == c.name }

    /** A card's Dex id: its database id, or the one in its "From Dex (id)" note. */
    fun dexIdOf(c: Card): String? = c.sourceId ?: fromDexNote.find(c.notes)?.groupValues?.get(1)

    /**
     * Reading a profile again: [add] are new cards; [got] are cards on your wishlist here that you
     * now own on Dex (the wanted card becomes owned instead of a second copy); [alreadyHave] counts
     * wanted cards left out because they're already here.
     */
    data class Sync(val add: List<CardDraft>, val got: List<Pair<Card, CardDraft>>, val alreadyHave: Int)

    fun sync(drafts: List<CardDraft>, existing: List<Card>): Sync {
        val wish = existing.filter { it.wishlist }.groupBy { dexIdOf(it) }
        val owned = existing.filter { !it.wishlist }.mapNotNull { dexIdOf(it) }.toSet()
        val used = HashSet<Long>()
        val add = ArrayList<CardDraft>()
        val got = ArrayList<Pair<Card, CardDraft>>()
        var already = 0
        for (d in drafts) {
            val id = dexIdOf(d.card)
            if (id == null) { add += d; continue }
            if (d.card.wishlist) {
                if (id in owned || wish[id].orEmpty().isNotEmpty()) already += d.card.quantity else add += d
            } else {
                val w = wish[id].orEmpty().firstOrNull { it.id !in used }
                if (w != null) { got += w to d; used += w.id } else add += d
            }
        }
        return Sync(add, got, already)
    }

    /** Variant badge file name ("firstEdition", "reverseHolo"…) to a finish; no badge = the card's normal print. */
    fun finishOf(variant: String?): CardFinish = when (variant?.lowercase()?.filter(Char::isLetterOrDigit)) {
        null, "", "normal", "unlimited" -> CardFinish.NORMAL
        "firstedition", "1stedition" -> CardFinish.FIRST_EDITION
        "reverseholo", "reverse", "reverseholofoil" -> CardFinish.REVERSE_HOLO
        "holo", "holofoil" -> CardFinish.HOLO
        else -> CardFinish.fromWord(variant) ?: CardFinish.OTHER
    }

    /** Copies are counted by Dex's per-copy id, so a tile seen twice while scrolling counts once. */
    fun group(tiles: List<Tile>): List<Entry> = tiles
        .distinctBy { it.entryId }
        .groupBy { listOf(it.cardId, finishOf(it.variant), it.folder, it.wanted) }
        .map { (_, ts) -> val t = ts.first(); Entry(t.cardId, finishOf(t.variant), ts.size, ts.firstNotNullOfOrNull { it.image }, ts.map { it.entryId }, t.folder, t.wanted) }

    /** A folder link's Dex type ("deck", "binder", "standard", "smart"…), from its ?type= part. */
    fun folderType(href: String): String? = Regex("[?&]type=([A-Za-z_]+)").find(href)?.groupValues?.get(1)?.lowercase()

    /** What the folders turn into: cards placed in binders (owned and wanted), and decks. */
    data class FolderPlan(val tiles: List<Tile>, val decks: List<Pair<String, List<Tile>>>)

    /**
     * Every Dex folder (decks too) becomes a binder of the same name: your cards go in by their
     * per-copy id, and cards the folder lists that aren't in your collection come in as wanted cards
     * in that binder. Without shared ids, cards are matched by card instead and nothing is added as wanted.
     */
    fun planFolders(collection: List<Tile>, folders: List<Triple<String, String?, List<Tile>>>): FolderPlan {
        val decks = emptyList<Pair<String, List<Tile>>>()
        val others = folders
        val placed = assignFolders(collection, others.map { it.first to it.third })
        val ids = collection.map { it.entryId }.toSet()
        val wanted = others.flatMap { (name, _, tiles) ->
            if (tiles.none { it.entryId in ids }) emptyList()
            else tiles.filter { it.entryId !in ids }.map { it.copy(folder = name, wanted = true) }
        }.distinctBy { it.entryId }
        return FolderPlan(placed + wanted, decks)
    }

    /** A Dex deck's cards as a deck list: one entry per card, counted by how many times it appears. */
    fun deckCards(tiles: List<Tile>, found: Map<String, CardResult>, titles: Map<String, Pair<String, String?>>): List<DeckCard> =
        tiles.groupBy { it.cardId }.map { (id, ts) ->
            val r = found[id]
            val t = titles[id]
            DeckCard(
                name = r?.name ?: t?.first ?: id, count = ts.size,
                setName = r?.setName ?: t?.second, number = r?.number ?: id.substringAfterLast('-'),
                sourceId = r?.sourceId, image = r?.imageUrl ?: ts.firstNotNullOfOrNull { it.image },
            )
        }

    /** A folder link on the profile ("/users/Name/folders/abc") as a page signed-out visitors can open. */
    fun folderUrl(href: String): String = when {
        href.startsWith("http") -> href
        href.startsWith("/public/") -> "https://app.dextcg.com$href"
        else -> "https://app.dextcg.com/public" + (if (href.startsWith("/")) href else "/$href")
    }

    /**
     * Puts each collection card in the Dex folder it was seen in: the same copy (by Dex's per-copy id)
     * when folder pages use those ids, else the same card and variant, one copy per sighting. A copy in
     * several folders goes to the first; copies in none keep no folder.
     */
    fun assignFolders(collection: List<Tile>, folders: List<Pair<String, List<Tile>>>): List<Tile> {
        val byEntry = HashMap<String, String>()
        val byCard = HashMap<String, ArrayDeque<String>>()
        for ((name, tiles) in folders) for (t in tiles.distinctBy { it.entryId }) {
            byEntry.putIfAbsent(t.entryId, name)
            byCard.getOrPut(t.cardId + "|" + finishOf(t.variant)) { ArrayDeque() }.addLast(name)
        }
        val used = HashSet<String>()
        return collection.distinctBy { it.entryId }.map { t ->
            val direct = byEntry[t.entryId]
            if (direct != null) { used += t.entryId; return@map t.copy(folder = direct) }
            val q = byCard[t.cardId + "|" + finishOf(t.variant)]
            t.copy(folder = q?.removeFirstOrNull())
        }
    }

    /** The folder list's report: {"folders":[[href, name]], "atEnd":bool, "empty":bool}. */
    data class FolderList(val folders: List<Pair<String, String>>, val atEnd: Boolean, val empty: Boolean)

    fun parseFolders(json: String): FolderList {
        val t = json.trim()
        val o = JSONObject(if (t.startsWith("\"")) org.json.JSONArray("[$t]").getString(0) else t)
        val arr = o.optJSONArray("folders")
        val list = (0 until (arr?.length() ?: 0)).mapNotNull { i ->
            val f = arr!!.optJSONArray(i) ?: return@mapNotNull null
            val href = f.optString(0).ifBlank { return@mapNotNull null }
            href to f.optString(1).trim().ifBlank { "Dex folder ${i + 1}" }
        }.distinctBy { it.first }
        return FolderList(list, o.optBoolean("atEnd"), o.optBoolean("empty"))
    }

    /** Runs on a profile's Folders page: notes every folder link and its name, and scrolls. */
    const val FOLDERS_SCRIPT = """
(function(){
  var seen = window.__toonshelfFolders || (window.__toonshelfFolders = {});
  var links = document.querySelectorAll('a[href*="/folders/"]');
  for (var i = 0; i < links.length; i++) {
    var a = links[i], h = a.getAttribute('href') || '';
    if (/\/folders\/?(\?.*)?$/.test(h)) continue;
    var lines = (a.innerText || a.getAttribute('aria-label') || '').split('\n').map(function(s){ return s.trim(); }).filter(function(s){ return s.length > 0; });
    seen[h] = [h, lines.length ? lines[0] : ''];
  }
  var box = null, e = links.length ? links[0] : null;
  while (e && e !== document.body) {
    var st = getComputedStyle(e);
    if (/(auto|scroll)/.test(st.overflowY) && e.scrollHeight > e.clientHeight + 4) { box = e; break; }
    e = e.parentElement;
  }
  var atEnd;
  if (box) { atEnd = box.scrollTop + box.clientHeight >= box.scrollHeight - 4; box.scrollTop += Math.round(box.clientHeight * 0.85); }
  else { var d = document.scrollingElement; atEnd = d.scrollTop + window.innerHeight >= d.scrollHeight - 4; window.scrollBy(0, Math.round(window.innerHeight * 0.85)); }
  var text = document.body ? document.body.innerText : '';
  var out = []; for (var k in seen) out.push(seen[k]);
  var empty = out.length === 0 && (text.indexOf('find any folder') >= 0 || text.indexOf('Something went wrong') >= 0);
  return JSON.stringify({ folders: out, atEnd: atEnd, empty: empty });
})();
"""

    /** What the page script reports: {"tiles":[[entryId, href, variant, image]], "atEnd":bool, "error":bool}. */
    data class Snapshot(val tiles: List<Tile>, val atEnd: Boolean, val error: Boolean)

    fun parseSnapshot(json: String): Snapshot {
        // WebView hands the script's string back JSON-quoted ("\"{...}\""); unwrap it first.
        val t = json.trim()
        val o = JSONObject(if (t.startsWith("\"")) org.json.JSONArray("[$t]").getString(0) else t)
        val arr = o.optJSONArray("tiles")
        val tiles = (0 until (arr?.length() ?: 0)).mapNotNull { i ->
            val t = arr!!.optJSONArray(i) ?: return@mapNotNull null
            val href = t.optString(1)
            val id = href.substringAfter("/cards/", "").substringBefore('?').takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Tile(t.optString(0).ifBlank { "$id#$i" }, id, t.optString(2).ifBlank { null }, t.optString(3).ifBlank { null })
        }
        return Snapshot(tiles, o.optBoolean("atEnd"), o.optBoolean("error"))
    }

    /**
     * A card's prices off its Dex page, in US dollars: the price Dex shows for each variant
     * ("Holo $1.66"), and the lowest marketplace offer as a fallback. Japanese cards get their
     * prices this way, since the Pokémon card database only has English ones.
     */
    data class Prices(val byFinish: Map<CardFinish, Double>, val low: Double?) {
        fun priceFor(f: CardFinish): Double? = byFinish[f] ?: byFinish.values.singleOrNull() ?: byFinish[CardFinish.NORMAL] ?: low
        val isEmpty get() = byFinish.isEmpty() && low == null
    }

    fun parsePrices(html: String): Prices {
        // The variant list as text: "|Holo|$1.66|Reverse Holo|$0.40|".
        val text = html.replace(Regex("(?s)<script.*?</script>"), "").replace(Regex("<[^>]+>"), "|").replace(Regex("\\|[\\s|]*"), "|")
        val area = "|" + text.substringAfter("|Notes|", text)
        val byFinish = LinkedHashMap<CardFinish, Double>()
        Regex("\\|([A-Za-z1][A-Za-z0-9 ]{1,24})\\|\\$(\\d[\\d,]*(?:\\.\\d+)?)(?=\\|)").findAll(area).take(8).forEach { m ->
            val price = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: return@forEach
            val f = finishOf(m.groupValues[1])
            if (f != CardFinish.OTHER) byFinish.putIfAbsent(f, price)
        }
        val low = Regex("\"lowPrice\"\\s*:\\s*\"?(\\d[\\d.]*)").find(html)?.groupValues?.get(1)?.toDoubleOrNull()
        return Prices(byFinish, low)
    }

    /** "Mega Kangaskhan ex - Mega Symphonia | Dex - for TCG Collectors" → name and set. */
    fun parseTitle(html: String): Pair<String, String?>? {
        val raw = Regex("<title>([^<]+)</title>").find(html)?.groupValues?.get(1) ?: return null
        val t = raw.replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"").substringBefore(" | Dex").trim()
        if (t.isEmpty() || t.startsWith("Dex")) return null
        val cut = t.lastIndexOf(" - ")
        return if (cut > 0) t.substring(0, cut).trim() to t.substring(cut + 3).trim() else t to null
    }

    /** Builds the cards: from the Pokémon database when it knows the id, else from Dex's own card page. */
    fun drafts(entries: List<Entry>, found: Map<String, CardResult>, titles: Map<String, Pair<String, String?>>, binder: String, now: Long): List<CardDraft> =
        entries.map { e ->
            val r = found[e.cardId]
            val card = if (r != null) {
                val finish = e.finish.takeIf { it in r.finishes } ?: if (e.finish == CardFinish.NORMAL) r.finishes.first() else e.finish
                r.toCard(finish, now).copy(quantity = e.quantity)
            } else {
                val (name, set) = titles[e.cardId] ?: (e.cardId to null)
                Card(
                    game = CardGame.POKEMON, name = name, setName = set, number = e.number, finish = e.finish,
                    quantity = e.quantity, imageUrl = e.image, imageUri = e.image,
                    language = if (e.japanese) "Japanese" else null, addedAt = now, updatedAt = now,
                    notes = "From Dex (${e.cardId})",
                )
            }
            CardDraft(if (e.wanted) card.copy(wishlist = true, priceAtAdd = null) else card, e.folder ?: binder)
        }

    /**
     * Runs in the Dex page: remembers every card link seen so far (the list only draws what's on
     * screen), scrolls one screen further and reports. Called again and again until the end.
     */
    const val STEP_SCRIPT = """
(function(){
  var seen = window.__toonshelf || (window.__toonshelf = {});
  var links = document.querySelectorAll('a[href^="/cards/"]');
  var anyId = false;
  for (var n = 0; n < links.length; n++) { if (links[n].id) { anyId = true; break; } }
  for (var i = 0; i < links.length; i++) {
    if (anyId && !links[i].id) continue;
    var a = links[i], imgs = a.querySelectorAll('img'), variant = '', image = '';
    for (var j = 0; j < imgs.length; j++) {
      var s = imgs[j].getAttribute('src') || '';
      var m = s.match(/resources\/variants\/([A-Za-z0-9_-]+)\./);
      if (m) variant = m[1]; else if (!image && s.indexOf('/cards/') >= 0) image = s;
    }
    var id = a.id || (a.getAttribute('href') + '#' + i);
    seen[id] = [id, a.getAttribute('href'), variant, image];
  }
  var box = null, e = links.length ? links[0] : null;
  while (e && e !== document.body) {
    var st = getComputedStyle(e);
    if (/(auto|scroll)/.test(st.overflowY) && e.scrollHeight > e.clientHeight + 4) { box = e; break; }
    e = e.parentElement;
  }
  var atEnd;
  if (box) { atEnd = box.scrollTop + box.clientHeight >= box.scrollHeight - 4; box.scrollTop += Math.round(box.clientHeight * 0.85); }
  else { var d = document.scrollingElement; atEnd = d.scrollTop + window.innerHeight >= d.scrollHeight - 4; window.scrollBy(0, Math.round(window.innerHeight * 0.85)); }
  var text = document.body ? document.body.innerText : '';
  var out = []; for (var k in seen) out.push(seen[k]);
  return JSON.stringify({ tiles: out, atEnd: atEnd, error: text.indexOf('Something went wrong') >= 0 && out.length === 0 });
})();
"""
}
