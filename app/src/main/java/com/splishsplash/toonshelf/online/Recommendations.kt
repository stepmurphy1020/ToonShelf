package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.data.ReadStatus
import com.splishsplash.toonshelf.data.TitleKeys
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Recommendations for the Read and Watch tabs. Comics and anime come from AniList: what people who
 * liked your best-rated titles recommend ("For you"), and its catalogue filtered by type, status,
 * genre and sort. TV shows and movies come from TMDB (with your key) the same way. Anything already
 * on your shelf, or that you've waved away, is left out.
 */
object Recommendations {
    /** What a suggestion is: a manhwa, an anime, a TV show… */
    enum class Kind(val label: String, val mediaKind: MediaKind) {
        MANHWA("Manhwa", MediaKind.COMIC), MANHUA("Manhua", MediaKind.COMIC), MANGA("Manga", MediaKind.COMIC),
        ANIME("Anime", MediaKind.ANIME), TV("TV shows", MediaKind.SHOW), MOVIE("Movies", MediaKind.MOVIE),
    }

    enum class Status(val label: String, val anilist: String, val tmdb: String?) {
        ONGOING("Ongoing", "RELEASING", "0"), COMPLETED("Completed", "FINISHED", "3"),
        HIATUS("Hiatus", "HIATUS", null), CANCELLED("Cancelled", "CANCELLED", "4"), UPCOMING("Upcoming", "NOT_YET_RELEASED", "2"),
    }

    enum class Sort(val label: String, val anilist: String, val tmdb: String) {
        BEST("Best match", "SCORE_DESC", "vote_average.desc"), POPULAR("Popular", "POPULARITY_DESC", "popularity.desc"),
        TOP("Top rated", "SCORE_DESC", "vote_average.desc"), TRENDING("Trending", "TRENDING_DESC", "popularity.desc"),
        NEWEST("Newest", "START_DATE_DESC", "first_air_date.desc"),
    }

    data class Filters(
        val kinds: Set<Kind> = emptySet(),
        val statuses: Set<Status> = emptySet(),
        val genres: Set<String> = emptySet(),
        val sort: Sort = Sort.BEST,
        /** Searching by name ("Find new" from your shelf's search): every title that matches, not just recommendations. */
        val query: String = "",
    ) {
        val any get() = kinds.isNotEmpty() || statuses.isNotEmpty() || genres.isNotEmpty() || sort != Sort.BEST || query.isNotBlank()
    }

    /** One suggestion. [key] is "anilist:123" / "tmdb-tv:45", for hiding it. [because] names your titles it came from. */
    data class Rec(
        val key: String,
        val kind: Kind,
        val title: String,
        val altTitles: List<String>,
        val cover: String?,
        val status: String?,
        val score: Int?,
        val genres: List<String>,
        val count: Int?,
        val year: Int?,
        val link: String?,
        val anilistId: Int? = null,
        val malId: Int? = null,
        val tmdbId: Int? = null,
        val because: List<String> = emptyList(),
        val weight: Double = 0.0,
        val overview: String? = null,
    ) {
        /** The shelf entry it becomes when you add it (Plan to read / watch). */
        fun toComic(): Comic = Comic(
            title = title, kind = kind.mediaKind, altTitles = altTitles.filter { it != title },
            type = when (kind) { Kind.MANHWA -> ComicType.MANHWA; Kind.MANHUA -> ComicType.MANHUA; Kind.MANGA -> ComicType.MANGA; else -> null },
            status = ReadStatus.PLAN_TO_READ, totalChapters = count, coverUrl = cover, coverUri = cover, genres = genres,
            // [link] is its AniList / TMDB page: info, not where you read or watch it, so it isn't saved as the link.
            anilistId = anilistId, malId = malId, tmdbId = tmdbId,
        )
    }

    const val ALL_GENRES_ANILIST = "Action,Adventure,Comedy,Drama,Ecchi,Fantasy,Horror,Mahou Shoujo,Mecha,Music,Mystery,Psychological,Romance,Sci-Fi,Slice of Life,Sports,Supernatural,Thriller"

    // ================================================================== shelf matching (pure)

    /** Keys for everything on your shelf: AniList / MAL / TMDB ids and every title, normalised. */
    data class Shelf(val anilist: Set<Int>, val mal: Set<Int>, val tmdb: Set<Int>, val titles: Set<String>) {
        fun has(r: Rec): Boolean = (r.anilistId != null && r.anilistId in anilist) || (r.malId != null && r.malId in mal) ||
            (r.tmdbId != null && r.tmdbId in tmdb) || (listOf(r.title) + r.altTitles).any { TitleKeys.normalize(it).let { k -> k.isNotEmpty() && k in titles } }

        companion object {
            fun of(comics: List<Comic>) = Shelf(
                comics.mapNotNull { it.anilistId }.toSet(), comics.mapNotNull { it.malId }.toSet(), comics.mapNotNull { it.tmdbId }.toSet(),
                comics.flatMap { listOf(it.title) + it.altTitles }.map(TitleKeys::normalize).filter { it.isNotEmpty() }.toSet(),
            )
        }
    }

    /**
     * How much you seem to like an entry, on the 0–10 score scale. Your score when you gave one;
     * otherwise how far you've got: ongoing manhwa rarely end, so chapters read (and being caught
     * up) count, not finishing. Plan to read and Dropped don't count at all (null).
     */
    fun strength(c: Comic): Double? {
        if (c.status == ReadStatus.DROPPED || c.status == ReadStatus.PLAN_TO_READ) return null
        c.score?.takeIf { it > 0 }?.let { return it }
        val done = c.chapter ?: 0.0
        if (!c.kind.hasProgress) return if (c.status == ReadStatus.COMPLETED) 7.0 else null
        // Watching: a finished season is a good sign. Reading: only how far you've read.
        if (c.kind != MediaKind.COMIC && c.status == ReadStatus.COMPLETED) return 7.5
        if (done <= 0) return null
        // How many there are: the latest chapter the daily check found (MangaDex / MangaUpdates), else the
        // total from the databases. Reading most of what exists counts, however short the series is so far.
        val available = listOfNotNull(c.latestRelease, c.totalChapters?.toDouble()).maxOrNull()?.takeIf { it > 0 }
        val share = available?.let { (done / it).coerceIn(0.0, 1.0) } ?: 0.0
        val perUnit = if (c.kind == MediaKind.COMIC) 1.0 else 6.0 // one episode ≈ several chapters of commitment
        return (5.5 + 1.1 * kotlin.math.log10(1 + done * perUnit) + 1.4 * share * share).coerceAtMost(9.0)
    }

    /** Your titles to recommend from: the ones you seem to like most (see [strength]), best first. */
    fun seeds(comics: List<Comic>, max: Int, id: (Comic) -> Int?): List<Comic> = comics
        .filter { id(it) != null }
        .mapNotNull { c -> strength(c)?.takeIf { it >= 7.0 }?.let { c to it } }
        .sortedWith(compareByDescending<Pair<Comic, Double>> { it.second }.thenByDescending { it.first.updatedAt })
        .take(max).map { it.first }

    /** Genres you like most on this shelf (by how often they come up in what you rate well). */
    fun topGenres(comics: List<Comic>, n: Int = 3): List<String> = comics
        .filter { (strength(it) ?: 0.0) >= 7.0 }
        .flatMap { it.genres }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(n).map { it.key }

    fun matches(r: Rec, f: Filters): Boolean =
        (f.kinds.isEmpty() || r.kind in f.kinds) &&
            (f.statuses.isEmpty() || f.statuses.any { it.label.equals(r.status, true) }) &&
            (f.genres.isEmpty() || f.genres.all { g -> r.genres.any { it.equals(g, true) } })

    // ================================================================== AniList (comics, anime)

    private const val FIELDS = "id idMal title { english romaji native } synonyms countryOfOrigin format status(version: 2) chapters episodes averageScore genres coverImage { extraLarge large } siteUrl startDate { year } description(asHtml: false)"

    private fun statusLabel(s: String?): String? = Status.entries.firstOrNull { it.anilist == s }?.label

    fun kindOf(o: JSONObject): Kind? = when {
        o.optString("format") in setOf("TV", "TV_SHORT", "MOVIE", "OVA", "ONA", "SPECIAL", "MUSIC") -> Kind.ANIME
        o.optString("format") == "NOVEL" -> null
        o.optString("countryOfOrigin") == "KR" -> Kind.MANHWA
        o.optString("countryOfOrigin") in setOf("CN", "TW", "HK") -> Kind.MANHUA
        else -> Kind.MANGA
    }

    fun anilistRec(o: JSONObject, because: List<String> = emptyList(), weight: Double = 0.0): Rec? {
        val kind = kindOf(o) ?: return null
        val t = o.optJSONObject("title") ?: JSONObject()
        fun s(x: JSONObject, k: String) = x.optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }
        val titles = listOfNotNull(s(t, "english"), s(t, "romaji"), s(t, "native")) +
            (o.optJSONArray("synonyms")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).ifEmpty { null } } } ?: emptyList())
        val title = titles.firstOrNull() ?: return null
        return Rec(
            key = "anilist:" + o.optInt("id"), kind = kind, title = title, altTitles = titles.drop(1).distinct(),
            cover = o.optJSONObject("coverImage")?.let { s(it, "extraLarge") ?: s(it, "large") },
            status = statusLabel(s(o, "status")), score = o.optInt("averageScore").takeIf { it > 0 },
            genres = o.optJSONArray("genres")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
            count = (if (kind == Kind.ANIME) o.optInt("episodes") else o.optInt("chapters")).takeIf { it > 0 },
            year = o.optJSONObject("startDate")?.optInt("year")?.takeIf { it > 0 }, link = s(o, "siteUrl"),
            anilistId = o.optInt("id").takeIf { it > 0 }, malId = o.optInt("idMal").takeIf { it > 0 }, because = because, weight = weight,
            overview = s(o, "description")?.let(::plain),
        )
    }

    /** One request: each seed's community recommendations, under aliases s0, s1… */
    fun forYouQuery(seedIds: List<Int>): String = buildString {
        append("query {")
        seedIds.forEachIndexed { i, id ->
            append(" s$i: Media(id: $id) { recommendations(perPage: 10, sort: RATING_DESC) { nodes { rating mediaRecommendation { $FIELDS } } } }")
        }
        append(" }")
    }

    /** The answer to [forYouQuery] → suggestions, strongest first: liked by more of your titles, and more strongly. */
    /** AniList descriptions carry a little markup ("<br>", "<i>", "(Source: …)"): plain text, please. */
    fun plain(s: String): String = s.replace(Regex("(?i)<br\\s*/?>"), "\n").replace(Regex("<[^>]+>"), "")
        .replace("&quot;", "\"").replace("&amp;", "&").replace("&#039;", "'").replace(Regex("\n{3,}"), "\n\n").trim()

    fun parseForYou(json: String, seeds: List<Comic>): List<Rec> {
        val data = JSONObject(json).optJSONObject("data") ?: return emptyList()
        val byKey = LinkedHashMap<String, Rec>()
        seeds.forEachIndexed { i, seed ->
            val nodes = data.optJSONObject("s$i")?.optJSONObject("recommendations")?.optJSONArray("nodes") ?: return@forEachIndexed
            for (j in 0 until nodes.length()) {
                val n = nodes.optJSONObject(j) ?: continue
                val m = n.optJSONObject("mediaRecommendation") ?: continue
                val rating = n.optInt("rating").coerceAtLeast(1)
                val w = kotlin.math.ln(1.0 + rating) * ((strength(seed) ?: 7.0) / 7.0)
                val r = anilistRec(m, listOf(seed.title), w) ?: continue
                byKey[r.key] = byKey[r.key]?.let { old -> old.copy(weight = old.weight + w, because = (old.because + seed.title).distinct()) } ?: r
            }
        }
        return byKey.values.sortedByDescending { it.weight }
    }

    /** AniList's catalogue with your filters (no filters: your favourite genres, best first). */
    fun discoverQuery(type: String, f: Filters, genres: List<String>, notIn: List<Int>, page: Int): String {
        val searching = f.query.isNotBlank()
        val args = mutableListOf(
            "type: $type", "isAdult: false",
            // Searching: closest names first (unless you picked a sort).
            "sort: [${if (searching && f.sort == Sort.BEST) "SEARCH_MATCH" else if (f.sort == Sort.BEST) "SCORE_DESC" else f.sort.anilist}, POPULARITY_DESC]",
        )
        if (searching) args += "search: ${JSONObject.quote(f.query.trim())}"
        val countries = f.kinds.mapNotNull { when (it) { Kind.MANHWA -> "\"KR\""; Kind.MANHUA -> "\"CN\""; Kind.MANGA -> "\"JP\""; else -> null } }
        if (type == "MANGA") {
            if (countries.size == 1) args += "countryOfOrigin: ${countries.single()}"
            args += "format_in: [MANGA, ONE_SHOT]"
        }
        if (f.statuses.isNotEmpty()) args += "status_in: [${f.statuses.joinToString { it.anilist }}]"
        if (genres.isNotEmpty()) args += "genre_in: [${genres.joinToString { JSONObject.quote(it) }}]"
        if (notIn.isNotEmpty()) args += "id_not_in: [${notIn.take(400).joinToString()}]"
        if (!searching && (f.sort == Sort.BEST || f.sort == Sort.TOP)) args += "averageScore_greater: 60"
        val perPage = 30
        return "query { Page(page: $page, perPage: $perPage) { pageInfo { hasNextPage } media(${args.joinToString(", ")}) { $FIELDS } } }"
    }

    fun parseDiscover(json: String): Pair<List<Rec>, Boolean> {
        val page = JSONObject(json).optJSONObject("data")?.optJSONObject("Page") ?: return emptyList<Rec>() to false
        val media = page.optJSONArray("media") ?: JSONArray()
        return (0 until media.length()).mapNotNull { media.optJSONObject(it)?.let(::anilistRec) } to
            (page.optJSONObject("pageInfo")?.optBoolean("hasNextPage") == true)
    }

    @Throws(IOException::class)
    fun anilist(query: String): String =
        Http.request(MetaSource.ANILIST, "https://graphql.anilist.co", "POST", JSONObject().put("query", query).toString())
            ?: throw IOException("AniList didn't answer")

    // ================================================================== chapter counts (MangaUpdates)

    /** Chapters out so far for ongoing series AniList leaves blank, by suggestion key; kept while the app runs. */
    private val chapterCache = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /**
     * MangaUpdates search results → the series that is this suggestion: the same title (any of its
     * titles), and a comic, not a novel. Null when none matches closely enough.
     */
    fun pickSeries(json: String, r: Rec): Long? {
        val results = JSONObject(json).optJSONArray("results") ?: return null
        val mine = (listOf(r.title) + r.altTitles).map(TitleKeys::normalize).filter { it.isNotEmpty() }.toSet()
        val types = when (r.kind) { Kind.MANHWA -> setOf("manhwa"); Kind.MANHUA -> setOf("manhua"); else -> setOf("manga") }
        // "Overgeared (Team Argo)": MangaUpdates tells same-named series apart in brackets.
        fun bare(t: String) = TitleKeys.normalize(t.replace(Regex("\\s*\\([^)]*\\)\\s*$"), ""))
        return (0 until results.length()).mapNotNull { results.optJSONObject(it)?.optJSONObject("record") }
            .filter { it.optString("type").lowercase() !in setOf("novel", "doujinshi") }
            .filter { TitleKeys.normalize(it.optString("title")) in mine || bare(it.optString("title")) in mine }
            // Same kind of comic first, then the one that started the same year (two "Overgeared" manhwa: 2017 and 2020).
            .sortedWith(
                compareByDescending<JSONObject> { it.optString("type").lowercase() in types }
                    .thenBy { rec -> r.year?.let { y -> rec.optString("year").take(4).toIntOrNull()?.let { kotlin.math.abs(it - y) } } ?: 99 }
                    .thenByDescending { TitleKeys.normalize(it.optString("title")) in mine }
            )
            .firstOrNull()?.optLong("series_id")?.takeIf { it > 0 }
    }

    /** /series/{id} → the latest chapter out ("161"). */
    fun parseLatest(json: String): Int? = JSONObject(json).optDouble("latest_chapter", Double.NaN).takeIf { !it.isNaN() && it > 0 }?.toInt()

    /** The chapters out so far for [r] (an ongoing comic): from MangaUpdates, two small requests, remembered. */
    @Throws(IOException::class)
    fun chaptersOut(r: Rec): Int? {
        chapterCache[r.key]?.let { return it.takeIf { n -> n > 0 } }
        val body = JSONObject().put("search", r.title).put("perpage", 8).toString()
        val id = Http.request(MetaSource.MANGAUPDATES, "https://api.mangaupdates.com/v1/series/search", "POST", body)?.let { pickSeries(it, r) }
        val n = id?.let { Http.request(MetaSource.MANGAUPDATES, "https://api.mangaupdates.com/v1/series/$it")?.let(::parseLatest) }
        chapterCache[r.key] = n ?: 0
        return n
    }

    // ================================================================== TMDB (TV shows, movies)

    private const val IMG = "https://image.tmdb.org/t/p/w500"

    @Throws(IOException::class)
    fun tmdb(key: String, path: String, params: String = ""): String? {
        val bearer = key.length > 40
        val url = "https://api.themoviedb.org/3/$path?language=en-US" + (if (params.isNotEmpty()) "&$params" else "") + if (bearer) "" else "&api_key=${Http.enc(key)}"
        return Http.request(MetaSource.TMDB, url, headers = if (bearer) mapOf("Authorization" to "Bearer $key") else emptyMap())
    }

    /** TMDB's genre ids by name, for both TV and movies ("Sci-Fi & Fantasy", "Action"…). */
    fun parseGenres(json: String): Map<Int, String> {
        val a = JSONObject(json).optJSONArray("genres") ?: return emptyMap()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.associate { it.optInt("id") to it.optString("name") }
    }

    /** A TMDB list (recommendations or discover) → suggestions. Japanese animation is left to the Anime filter. */
    fun parseTmdb(json: String, movie: Boolean, genreNames: Map<Int, String>, because: List<String> = emptyList(), weight: Double = 0.0): List<Rec> {
        val a = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val ids = o.optJSONArray("genre_ids")?.let { g -> (0 until g.length()).map { g.optInt(it) } } ?: emptyList()
            if (16 in ids && o.optString("original_language") == "ja") return@mapNotNull null
            val title = (if (movie) o.optString("title") else o.optString("name")).trim().ifEmpty { return@mapNotNull null }
            val original = (if (movie) o.optString("original_title") else o.optString("original_name")).trim()
            val date = if (movie) o.optString("release_date") else o.optString("first_air_date")
            val id = o.optInt("id")
            Rec(
                key = (if (movie) "tmdb-movie:" else "tmdb-tv:") + id, kind = if (movie) Kind.MOVIE else Kind.TV, title = title,
                altTitles = listOf(original).filter { it.isNotEmpty() && it != title },
                cover = o.optString("poster_path").takeIf { it.startsWith("/") }?.let { IMG + it }, status = null,
                score = o.optDouble("vote_average").takeIf { !it.isNaN() && it > 0 }?.let { (it * 10).toInt() },
                genres = ids.mapNotNull { genreNames[it] }, count = null, year = date.take(4).toIntOrNull(),
                link = "https://www.themoviedb.org/${if (movie) "movie" else "tv"}/$id", tmdbId = id, because = because, weight = weight,
                overview = o.optString("overview").ifEmpty { null },
            )
        }
    }
}
