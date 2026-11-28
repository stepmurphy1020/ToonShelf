package com.splishsplash.toonshelf.data

// No Android imports: merge, duplicate and import logic use these on the plain JVM.

/**
 * Online metadata sources, in lookup order. MangaDex goes first for comics (it has the
 * most manhwa and manhua); each source only answers for the kinds it covers.
 */
enum class MetaSource(val label: String, val kinds: Set<MediaKind>, val needsKey: Boolean = false) {
    MANGADEX("MangaDex", setOf(MediaKind.COMIC)),
    ANILIST("AniList", setOf(MediaKind.COMIC, MediaKind.ANIME)),
    MANGAUPDATES("MangaUpdates", setOf(MediaKind.COMIC)),
    KITSU("Kitsu", setOf(MediaKind.COMIC, MediaKind.ANIME)),
    MYANIMELIST("MyAnimeList", setOf(MediaKind.COMIC, MediaKind.ANIME), needsKey = true),
    TMDB("TMDB", setOf(MediaKind.SHOW, MediaKind.MOVIE), needsKey = true),
    TVMAZE("TVmaze", setOf(MediaKind.SHOW));

    companion object {
        fun fromName(name: String?): MetaSource? = entries.firstOrNull { it.name == name }
        fun forKind(kind: MediaKind): List<MetaSource> = entries.filter { kind in it.kinds }
    }
}

/** This entry's id on [source], as text, or null when it isn't linked there. */
fun Comic.idOn(source: MetaSource): String? = when (source) {
    MetaSource.MANGADEX -> mangadexId
    MetaSource.ANILIST -> anilistId?.toString()
    MetaSource.MANGAUPDATES -> mangaUpdatesId?.toString()
    MetaSource.KITSU -> kitsuId
    MetaSource.MYANIMELIST -> malId?.toString()
    MetaSource.TMDB -> tmdbId?.toString()
    MetaSource.TVMAZE -> tvmazeId?.toString()
}

/** A copy linked to [source] under [id]. */
fun Comic.withId(source: MetaSource, id: String): Comic = when (source) {
    MetaSource.MANGADEX -> copy(mangadexId = id)
    MetaSource.ANILIST -> copy(anilistId = id.toIntOrNull() ?: anilistId)
    MetaSource.MANGAUPDATES -> copy(mangaUpdatesId = id.toLongOrNull() ?: mangaUpdatesId)
    MetaSource.KITSU -> copy(kitsuId = id)
    MetaSource.MYANIMELIST -> copy(malId = id.toIntOrNull() ?: malId)
    MetaSource.TMDB -> copy(tmdbId = id.toIntOrNull() ?: tmdbId)
    MetaSource.TVMAZE -> copy(tvmazeId = id.toIntOrNull() ?: tvmazeId)
}

/** The sources this entry is linked to. */
fun Comic.linkedSources(): List<MetaSource> = MetaSource.entries.filter { idOn(it) != null }

/** True when the entry is linked to any online source. */
fun Comic.isLinkedOnline(): Boolean = linkedSources().isNotEmpty()

/**
 * Whether an online lookup is still worth doing. No when the entry is already linked to a source,
 * or when it has a cover and most of the info (at least two of: type, alternate titles, total).
 */
fun Comic.needsLookup(): Boolean {
    if (isLinkedOnline()) return false
    if (coverUri.isNullOrBlank()) return true
    // Movies have no total or comic type, so a cover plus any alternate title is enough.
    if (kind == MediaKind.MOVIE) return altTitles.isEmpty()
    val known = listOf(type != null, altTitles.isNotEmpty(), totalChapters != null).count { it }
    return known < 2
}

/** Linked or not, an entry with no genres yet can get them from a lookup. */
fun Comic.needsGenres(): Boolean = genres.isEmpty() || (kind.isWatch && episodeMinutes == null)

/**
 * "ANIME:MYANIMELIST:52991" keys: two entries sharing one are the same title. The kind is part
 * of the key because MyAnimeList (and Kitsu) number anime and manga separately.
 */
fun Comic.sourceKeys(): Set<String> =
    MetaSource.entries.mapNotNullTo(LinkedHashSet()) { s -> idOn(s)?.let { "${kind.name}:${s.name}:$it" } }

/** Title keys scoped to the entry's kind, so the Solo Leveling manhwa and anime never collide. */
fun Comic.scopedTitleKeys(): Set<String> = TitleKeys.keys(this).mapTo(LinkedHashSet()) { "${kind.name}|$it" }

/** Fills every source id that [this] lacks from [other]; ids already set are kept. */
fun Comic.fillIdsFrom(other: Comic): Comic = MetaSource.entries.fold(this) { acc, s ->
    if (acc.idOn(s) == null) other.idOn(s)?.let { acc.withId(s, it) } ?: acc else acc
}
