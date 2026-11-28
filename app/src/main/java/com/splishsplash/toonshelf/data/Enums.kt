package com.splishsplash.toonshelf.data

// No Android imports in this file: the parser and its tests use these on the plain JVM.

/** What an entry is. Comics live on the Read tab; anime, shows and movies on the Watch tab. */
enum class MediaKind(val label: String, val plural: String) {
    COMIC("Comic", "Comics"),
    ANIME("Anime", "Anime"),
    SHOW("Show", "Shows"),
    MOVIE("Movie", "Movies");

    val section: Section get() = if (this == COMIC) Section.READ else Section.WATCH
    val isWatch: Boolean get() = section == Section.WATCH
    /** "Ch" for comics, "Ep" for anime and shows; movies have no progress counter. */
    val unit: String get() = if (this == COMIC) "Ch" else "Ep"
    val unitLong: String get() = if (this == COMIC) "Chapter" else "Episode"
    val hasProgress: Boolean get() = this != MOVIE

    companion object {
        fun fromName(name: String?): MediaKind = entries.firstOrNull { it.name == name } ?: COMIC
    }
}

enum class Section(val label: String, val kinds: List<MediaKind>) {
    READ("Read", listOf(MediaKind.COMIC)),
    WATCH("Watch", listOf(MediaKind.ANIME, MediaKind.SHOW, MediaKind.MOVIE)),
}

enum class ComicType(val label: String) {
    MANHWA("Manhwa"),
    MANHUA("Manhua"),
    MANGA("Manga"),
    WEBTOON("Webtoon"),
    OTHER("Other");

    companion object {
        fun fromName(name: String?): ComicType? = entries.firstOrNull { it.name == name }

        /** Maps a free-text type or country word ("manhwa", "KR", "Chinese"). */
        fun fromWord(word: String?): ComicType? {
            val w = word?.let(::simplifyWord) ?: return null
            return when (w) {
                "manhwa", "korean", "kr", "korea", "south korea" -> MANHWA
                "manhua", "chinese", "cn", "tw", "china", "taiwan" -> MANHUA
                "manga", "japanese", "jp", "japan" -> MANGA
                "webtoon", "webtoons" -> WEBTOON
                "other" -> OTHER
                else -> fromName(word.trim().uppercase())
            }
        }

        /** AniList countryOfOrigin: KR → Manhwa, CN or TW → Manhua, JP → Manga, else Other. */
        fun fromCountry(country: String?): ComicType = when (country?.uppercase()) {
            "KR" -> MANHWA
            "CN", "TW" -> MANHUA
            "JP" -> MANGA
            else -> OTHER
        }
    }
}

enum class ReadStatus(val label: String) {
    READING("Reading"),
    COMPLETED("Completed"),
    ON_HOLD("On hold"),
    DROPPED("Dropped"),
    PLAN_TO_READ("Plan to read");

    companion object {
        fun fromName(name: String?): ReadStatus? = entries.firstOrNull { it.name == name }

        /** Maps status words, including AniList (CURRENT, PAUSED…) and MAL ("On-Hold") names. */
        fun fromWord(word: String?): ReadStatus? {
            val w = word?.let(::simplifyWord) ?: return null
            return when (w) {
                "reading", "current", "currently reading", "caught up", "repeating", "rereading", "re reading",
                "watching", "currently watching", "rewatching", "re watching" -> READING
                "completed", "complete", "finished", "done", "read", "watched" -> COMPLETED
                "on hold", "onhold", "paused", "hiatus" -> ON_HOLD
                "dropped", "abandoned", "quit" -> DROPPED
                "plan to read", "ptr", "planning", "planned", "want to read", "to read", "tbr", "backlog", "later",
                "plan to watch", "ptw", "want to watch", "to watch", "watchlist" -> PLAN_TO_READ
                else -> fromName(word.trim().uppercase().replace(' ', '_').replace('-', '_'))
            }
        }
    }
}

/** "Reading" on the Read tab, "Watching" on the Watch tab. */
fun ReadStatus.labelFor(kind: MediaKind): String = labelFor(kind.section)

fun ReadStatus.labelFor(section: Section): String = when {
    section == Section.WATCH && this == ReadStatus.READING -> "Watching"
    section == Section.WATCH && this == ReadStatus.PLAN_TO_READ -> "Plan to watch"
    else -> label
}

internal fun simplifyWord(s: String): String =
    s.lowercase().replace(Regex("[-_]+"), " ").replace(Regex("\\s+"), " ").trim()
