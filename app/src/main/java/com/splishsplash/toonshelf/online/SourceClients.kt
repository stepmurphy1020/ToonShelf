package com.splishsplash.toonshelf.online

import com.splishsplash.toonshelf.data.ComicType
import com.splishsplash.toonshelf.data.Genres
import com.splishsplash.toonshelf.data.MediaKind
import com.splishsplash.toonshelf.data.MetaSource
import com.splishsplash.toonshelf.data.TitleKeys
import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.str(name: String): String? =
    if (!has(name) || isNull(name)) null else optString(name).trim().ifEmpty { null }

private fun JSONObject.int(name: String): Int? = if (!has(name) || isNull(name)) null else optInt(name)

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).trim().ifEmpty { null } }

private fun yearOf(date: String?): Int? = date?.take(4)?.toIntOrNull()

/**
 * MangaDex (comics) — no key. About 5 requests/second per IP; we keep to one a second. Its rules ask
 * for a real User-Agent, credit to MangaDex, and no ads or selling access.
 */
class MangaDexSource : MetadataSource {
    override val source = MetaSource.MANGADEX
    override val minIntervalMs = 1_000L

    override fun search(text: String, kind: MediaKind): List<OnlineResult> {
        if (kind != MediaKind.COMIC) return emptyList()
        val url = "https://api.mangadex.org/manga?title=${Http.enc(text)}&limit=8&includes%5B%5D=cover_art" +
            "&contentRating%5B%5D=safe&contentRating%5B%5D=suggestive&contentRating%5B%5D=erotica&order%5Brelevance%5D=desc"
        return parse(Http.request(source, url) ?: return emptyList())
    }

    companion object {
        fun typeOf(lang: String?): ComicType = when (lang?.lowercase()) {
            "ko" -> ComicType.MANHWA
            "zh", "zh-hk", "zh-tw" -> ComicType.MANHUA
            "ja" -> ComicType.MANGA
            else -> ComicType.OTHER
        }

        fun parse(json: String): List<OnlineResult> = JSONObject(json).optJSONArray("data").objects().mapNotNull { m ->
            val id = m.str("id") ?: return@mapNotNull null
            val a = m.optJSONObject("attributes") ?: return@mapNotNull null
            val titleMap = a.optJSONObject("title") ?: JSONObject()
            val mainTitles = titleMap.str("en")?.let { listOf(it) } ?: titleMap.keys().asSequence().mapNotNull { titleMap.str(it) }.toList()
            val alts = a.optJSONArray("altTitles").objects().flatMap { o -> o.keys().asSequence().mapNotNull { o.str(it) }.toList() }
            // Latin-script alternates first, so they win over other languages when there is no "en" title.
            val ordered = mainTitles + alts.sortedBy { if (it.all { c -> c.code < 0x250 }) 0 else 1 }
            val fileName = m.optJSONArray("relationships").objects()
                .firstOrNull { it.str("type") == "cover_art" }?.optJSONObject("attributes")?.str("fileName")
            val completed = a.str("status") == "completed"
            val tags = a.optJSONArray("tags").objects().mapNotNull { t ->
                val ta = t.optJSONObject("attributes") ?: return@mapNotNull null
                if (ta.str("group") in setOf("genre", "theme")) ta.optJSONObject("name")?.str("en") else null
            }
            OnlineResult.of(
                MetaSource.MANGADEX, id, ordered,
                genres = tags,
                coverUrl = fileName?.let { "https://uploads.mangadex.org/covers/$id/$it.512.jpg" },
                chapters = if (completed) a.str("lastChapter")?.toDoubleOrNull()?.toInt() else null,
                type = typeOf(a.str("originalLanguage")),
                year = a.int("year"),
                siteUrl = "https://mangadex.org/title/$id",
            )
        }
    }
}

/** AniList (comics and anime) — no key. Free for non-commercial use; currently about 30 requests/minute. */
class AniListSource : MetadataSource {
    override val source = MetaSource.ANILIST
    override val minIntervalMs = 2_200L

    override fun search(text: String, kind: MediaKind): List<OnlineResult> {
        val type = when (kind) { MediaKind.COMIC -> "MANGA"; MediaKind.ANIME -> "ANIME"; else -> return emptyList() }
        val vars = JSONObject().put("search", text).put("type", type)
        val body = JSONObject().put("query", QUERY).put("variables", vars).toString()
        return parse(Http.request(source, "https://graphql.anilist.co", "POST", body) ?: return emptyList(), kind)
    }

    companion object {
        val QUERY = """
            query (${'$'}search: String, ${'$'}type: MediaType) {
              Page(perPage: 8) {
                media(search: ${'$'}search, type: ${'$'}type, sort: SEARCH_MATCH) {
                  id
                  title { romaji english native }
                  synonyms
                  coverImage { large }
                  chapters
                  episodes
                  format
                  duration
                  genres
                  countryOfOrigin
                  startDate { year }
                  siteUrl
                }
              }
            }
        """.trimIndent()

        fun parse(json: String, kind: MediaKind = MediaKind.COMIC): List<OnlineResult> {
            val media = JSONObject(json).optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media")
            return media.objects().mapNotNull { o ->
                val t = o.optJSONObject("title") ?: JSONObject()
                // english, else romaji, else native.
                OnlineResult.of(
                    MetaSource.ANILIST, o.optInt("id").toString(),
                    listOf(t.str("english"), t.str("romaji"), t.str("native")) + o.optJSONArray("synonyms").strings(),
                    coverUrl = o.optJSONObject("coverImage")?.str("large"),
                    chapters = if (kind == MediaKind.ANIME) o.int("episodes") else o.int("chapters"),
                    type = ComicType.fromCountry(o.str("countryOfOrigin")),
                    year = o.optJSONObject("startDate")?.int("year"),
                    siteUrl = o.str("siteUrl"),
                    kind = kind,
                    genres = o.optJSONArray("genres").strings(),
                    episodeMinutes = if (kind == MediaKind.ANIME) o.int("duration") else null,
                )
            }
        }
    }
}

/**
 * MangaUpdates (comics) — no key for search. Its policy asks for credit, reasonable spacing between
 * requests and caching. Search results lack alternate names, so a match needs one more call.
 */
class MangaUpdatesSource : MetadataSource {
    override val source = MetaSource.MANGAUPDATES
    override val minIntervalMs = 1_500L

    override fun search(text: String, kind: MediaKind): List<OnlineResult> {
        if (kind != MediaKind.COMIC) return emptyList()
        val body = JSONObject().put("search", text).put("perpage", 8).toString()
        return parseSearch(Http.request(source, "https://api.mangaupdates.com/v1/series/search", "POST", body) ?: return emptyList())
    }

    override fun details(result: OnlineResult): OnlineResult {
        val json = Http.request(source, "https://api.mangaupdates.com/v1/series/${result.id}") ?: return result
        return applyDetails(result, json)
    }

    companion object {
        fun typeOf(t: String?): ComicType? = when (t?.lowercase()) {
            "manhwa" -> ComicType.MANHWA
            "manhua" -> ComicType.MANHUA
            "manga" -> ComicType.MANGA
            "novel" -> null // not a comic; skipped
            else -> ComicType.OTHER
        }

        fun parseSearch(json: String): List<OnlineResult> = JSONObject(json).optJSONArray("results").objects().mapNotNull { r ->
            val rec = r.optJSONObject("record") ?: return@mapNotNull null
            val type = typeOf(rec.str("type")) ?: return@mapNotNull null
            OnlineResult.of(
                MetaSource.MANGAUPDATES, rec.optLong("series_id").toString(),
                listOf(rec.str("title"), r.str("hit_title")),
                coverUrl = rec.optJSONObject("image")?.optJSONObject("url")?.str("original"),
                chapters = null,
                type = type,
                year = rec.str("year")?.take(4)?.toIntOrNull(),
                siteUrl = rec.str("url"),
            )
        }

        fun applyDetails(result: OnlineResult, json: String): OnlineResult {
            val o = JSONObject(json)
            val associated = o.optJSONArray("associated").objects().mapNotNull { it.str("title") }
            val total = if (o.optBoolean("completed")) o.int("latest_chapter")?.takeIf { it > 0 } else null
            val genres = o.optJSONArray("genres").objects().mapNotNull { it.str("genre") }
            return result.copy(
                altTitles = TitleKeys.dedupe(result.altTitles + associated, result.mainTitle),
                chapters = result.chapters ?: total,
                genres = result.genres.ifEmpty { Genres.tidy(genres) },
            )
        }
    }
}

/** Kitsu (comics and anime) — no key for reading. */
class KitsuSource : MetadataSource {
    override val source = MetaSource.KITSU
    override val minIntervalMs = 1_000L

    override fun search(text: String, kind: MediaKind): List<OnlineResult> {
        val path = when (kind) { MediaKind.COMIC -> "manga"; MediaKind.ANIME -> "anime"; else -> return emptyList() }
        val url = "https://kitsu.io/api/edge/$path?filter%5Btext%5D=${Http.enc(text)}&page%5Blimit%5D=8&include=categories"
        val json = Http.request(source, url, headers = mapOf("Accept" to "application/vnd.api+json")) ?: return emptyList()
        return parse(json, kind)
    }

    companion object {
        fun parse(json: String, kind: MediaKind = MediaKind.COMIC): List<OnlineResult> {
            val root = JSONObject(json)
            // Categories come once in "included"; each title points at them by id.
            val categories = root.optJSONArray("included").objects()
                .filter { it.str("type") == "categories" }
                .associate { it.str("id") to it.optJSONObject("attributes")?.str("title") }
            return root.optJSONArray("data").objects().mapNotNull { m ->
                val a = m.optJSONObject("attributes") ?: return@mapNotNull null
                val type = when (a.str("subtype")?.lowercase()) {
                    "manhwa" -> ComicType.MANHWA
                    "manhua" -> ComicType.MANHUA
                    "manga", "oneshot" -> ComicType.MANGA
                    "novel" -> return@mapNotNull null
                    else -> ComicType.OTHER
                }
                val titles = a.optJSONObject("titles")
                val titleValues = titles?.let { t -> t.keys().asSequence().sortedBy { if (it.startsWith("en")) 0 else 1 }.mapNotNull { t.str(it) }.toList() }.orEmpty()
                OnlineResult.of(
                    MetaSource.KITSU, m.str("id") ?: return@mapNotNull null,
                    // For anime the English title reads better than the romaji canonical one.
                    (if (kind == MediaKind.ANIME) listOf(titles?.str("en")) else emptyList()) +
                        listOf(a.str("canonicalTitle")) + titleValues + a.optJSONArray("abbreviatedTitles").strings(),
                    coverUrl = a.optJSONObject("posterImage")?.str("large"),
                    chapters = if (kind == MediaKind.ANIME) a.int("episodeCount") else a.int("chapterCount"),
                    type = type,
                    year = yearOf(a.str("startDate")),
                    siteUrl = a.str("slug")?.let { "https://kitsu.app/${if (kind == MediaKind.ANIME) "anime" else "manga"}/$it" },
                    kind = kind,
                    genres = m.optJSONObject("relationships")?.optJSONObject("categories")?.optJSONArray("data").objects()
                        .mapNotNull { ref -> categories[ref.str("id")] },
                    episodeMinutes = if (kind == MediaKind.ANIME) a.int("episodeLength") else null,
                )
            }
        }
    }
}

/**
 * MyAnimeList's official API (comics and anime). Needs a free Client ID you register yourself
 * (Settings); off until one is entered. Personal, non-commercial apps are allowed by its developer agreement.
 */
class MyAnimeListSource(private val clientId: () -> String?) : MetadataSource {
    override val source = MetaSource.MYANIMELIST
    override val minIntervalMs = 1_000L

    override fun search(text: String, kind: MediaKind): List<OnlineResult> {
        val id = clientId()?.trim()?.ifEmpty { null } ?: return emptyList()
        val path = when (kind) { MediaKind.COMIC -> "manga"; MediaKind.ANIME -> "anime"; else -> return emptyList() }
        val q = text.take(64).let { if (it.length < 3) "$it  " else it }
        val count = if (kind == MediaKind.ANIME) "num_episodes" else "num_chapters"
        val url = "https://api.myanimelist.net/v2/$path?q=${Http.enc(q)}&limit=8" +
            "&fields=alternative_titles,$count,media_type,start_date,main_picture,status,genres" +
            (if (kind == MediaKind.ANIME) ",average_episode_duration" else "")
        return parse(Http.request(source, url, headers = mapOf("X-MAL-CLIENT-ID" to id)) ?: return emptyList(), kind)
    }

    companion object {
        /** Parses one MAL "node" (search results and user lists share this shape). */
        fun parseNode(n: JSONObject, kind: MediaKind): OnlineResult? {
            val type = when (n.str("media_type")?.lowercase()) {
                "manhwa" -> ComicType.MANHWA
                "manhua" -> ComicType.MANHUA
                "manga", "one_shot" -> ComicType.MANGA
                "novel", "light_novel" -> if (kind == MediaKind.COMIC) return null else ComicType.OTHER
                else -> ComicType.OTHER
            }
            val alt = n.optJSONObject("alternative_titles")
            val finished = n.str("status")?.startsWith("finished") == true
            return OnlineResult.of(
                MetaSource.MYANIMELIST, n.optInt("id").toString(),
                listOf(alt?.str("en"), n.str("title"), alt?.str("ja")) + alt?.optJSONArray("synonyms").strings(),
                coverUrl = n.optJSONObject("main_picture")?.let { it.str("large") ?: it.str("medium") },
                chapters = if (!finished) null else if (kind == MediaKind.ANIME) n.int("num_episodes") else n.int("num_chapters"),
                type = type,
                year = yearOf(n.str("start_date")),
                siteUrl = "https://myanimelist.net/${if (kind == MediaKind.ANIME) "anime" else "manga"}/${n.optInt("id")}",
                kind = kind,
                genres = n.optJSONArray("genres").objects().mapNotNull { it.str("name") },
                episodeMinutes = n.int("average_episode_duration")?.let { s -> (s + 30) / 60 },
            )
        }

        fun parse(json: String, kind: MediaKind = MediaKind.COMIC): List<OnlineResult> =
            JSONObject(json).optJSONArray("data").objects().mapNotNull { w -> w.optJSONObject("node")?.let { parseNode(it, kind) } }
    }
}

/**
 * TMDB (shows and movies). Needs a free API key you register yourself (Settings). Free for
 * non-commercial use with the credit "This product uses the TMDB API but is not endorsed or
 * certified by TMDB." Accepts either the v3 API key or the v4 read access token.
 */
class TmdbSource(private val key: () -> String?) : MetadataSource {
    override val source = MetaSource.TMDB
    override val minIntervalMs = 300L

    private fun get(path: String, params: String): String? {
        val k = key()?.trim()?.ifEmpty { null } ?: return null
        // A v4 read access token is a long JWT; a v3 key is 32 hex characters.
        val bearer = k.length > 40
        val url = "https://api.themoviedb.org/3/$path?$params" + if (bearer) "" else "&api_key=${Http.enc(k)}"
        return Http.request(source, url, headers = if (bearer) mapOf("Authorization" to "Bearer $k") else emptyMap())
    }

    override fun search(text: String, kind: MediaKind): List<OnlineResult> {
        val path = when (kind) { MediaKind.SHOW -> "search/tv"; MediaKind.MOVIE -> "search/movie"; else -> return emptyList() }
        return parseSearch(get(path, "query=${Http.enc(text)}&include_adult=false") ?: return emptyList(), kind)
    }

    override fun details(result: OnlineResult): OnlineResult {
        val path = if (result.kind == MediaKind.MOVIE) "movie/${result.id}" else "tv/${result.id}"
        return applyDetails(result, get(path, "append_to_response=alternative_titles") ?: return result)
    }

    companion object {
        private const val IMG = "https://image.tmdb.org/t/p/w342"

        fun parseSearch(json: String, kind: MediaKind): List<OnlineResult> =
            JSONObject(json).optJSONArray("results").objects().take(8).mapNotNull { o ->
                val movie = kind == MediaKind.MOVIE
                OnlineResult.of(
                    MetaSource.TMDB, o.optInt("id").toString(),
                    if (movie) listOf(o.str("title"), o.str("original_title")) else listOf(o.str("name"), o.str("original_name")),
                    coverUrl = o.str("poster_path")?.let { IMG + it },
                    chapters = null,
                    type = ComicType.OTHER,
                    year = yearOf(if (movie) o.str("release_date") else o.str("first_air_date")),
                    siteUrl = "https://www.themoviedb.org/${if (movie) "movie" else "tv"}/${o.optInt("id")}",
                    kind = kind,
                )
            }

        /** Adds alternate titles, and the episode total once a show has ended. */
        fun applyDetails(result: OnlineResult, json: String): OnlineResult {
            val o = JSONObject(json)
            val alt = o.optJSONObject("alternative_titles")
            val altTitles = (alt?.optJSONArray("titles") ?: alt?.optJSONArray("results")).objects().mapNotNull { it.str("title") }
            val ended = o.str("status") in setOf("Ended", "Canceled")
            val genres = o.optJSONArray("genres").objects().mapNotNull { it.str("name") }
            val minutes = o.int("runtime")?.takeIf { it > 0 }
                ?: o.optJSONArray("episode_run_time")?.optInt(0)?.takeIf { it > 0 }
                ?: o.optJSONObject("last_episode_to_air")?.int("runtime")?.takeIf { it > 0 }
            return result.copy(
                episodeMinutes = result.episodeMinutes ?: minutes,
                altTitles = TitleKeys.dedupe(result.altTitles + altTitles, result.mainTitle),
                chapters = result.chapters ?: if (ended) o.int("number_of_episodes")?.takeIf { it > 0 } else null,
                genres = result.genres.ifEmpty { Genres.tidy(genres) },
            )
        }
    }
}

/** TVmaze (shows) — no key. Data is CC BY-SA; about 20 requests per 10 seconds allowed. */
class TvMazeSource : MetadataSource {
    override val source = MetaSource.TVMAZE
    override val minIntervalMs = 600L

    override fun search(text: String, kind: MediaKind): List<OnlineResult> {
        if (kind != MediaKind.SHOW) return emptyList()
        return parseSearch(Http.request(source, "https://api.tvmaze.com/search/shows?q=${Http.enc(text)}") ?: return emptyList())
    }

    override fun details(result: OnlineResult): OnlineResult {
        val json = Http.request(source, "https://api.tvmaze.com/shows/${result.id}?embed%5B%5D=akas&embed%5B%5D=episodes") ?: return result
        return applyDetails(result, json)
    }

    companion object {
        fun parseSearch(json: String): List<OnlineResult> = JSONArray(json).objects().take(8).mapNotNull { hit ->
            val s = hit.optJSONObject("show") ?: return@mapNotNull null
            OnlineResult.of(
                MetaSource.TVMAZE, s.optInt("id").toString(), listOf(s.str("name")),
                coverUrl = s.optJSONObject("image")?.let { it.str("medium") ?: it.str("original") },
                chapters = null,
                type = ComicType.OTHER,
                year = yearOf(s.str("premiered")),
                siteUrl = s.str("url"),
                kind = MediaKind.SHOW,
                genres = s.optJSONArray("genres").strings(),
                episodeMinutes = s.int("averageRuntime") ?: s.int("runtime"),
            )
        }

        fun applyDetails(result: OnlineResult, json: String): OnlineResult {
            val o = JSONObject(json)
            val e = o.optJSONObject("_embedded")
            val akas = e?.optJSONArray("akas").objects().mapNotNull { it.str("name") }
            val episodes = e?.optJSONArray("episodes")?.length() ?: 0
            return result.copy(
                altTitles = TitleKeys.dedupe(result.altTitles + akas, result.mainTitle),
                chapters = result.chapters ?: if (o.str("status") == "Ended" && episodes > 0) episodes else null,
            )
        }
    }
}
