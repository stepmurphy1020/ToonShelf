package com.splishsplash.toonshelf.data

/** The one merge function every merge path uses (Duplicates screen, Save dialog, import). */
fun mergeComics(kept: Comic, others: List<Comic>, now: Long = System.currentTimeMillis()): Comic {
    if (others.isEmpty()) return kept
    val all = listOf(kept) + others

    val allTitles = all.flatMap { listOf(it.title) + it.altTitles }
    val alts = TitleKeys.dedupe(allTitles, excludeTitle = kept.title)

    fun <T> keptOrFirst(pick: (Comic) -> T?): T? = pick(kept) ?: others.firstNotNullOfOrNull(pick)

    val status = if (kept.status == ReadStatus.PLAN_TO_READ) {
        others.map { it.status }.firstOrNull { it != ReadStatus.PLAN_TO_READ } ?: kept.status
    } else kept.status

    val reviews = all.map { it.review.trim() }.filter { it.isNotEmpty() }.distinct()

    // Source ids: the kept entry's, else the first from the others.
    val withIds = others.fold(kept) { acc, o -> acc.fillIdsFrom(o) }

    return withIds.copy(
        altTitles = alts,
        chapter = all.mapNotNull { it.chapter }.maxOrNull(),
        totalChapters = all.mapNotNull { it.totalChapters }.maxOrNull(),
        score = keptOrFirst { it.score },
        coverUri = keptOrFirst { it.coverUri },
        coverUrl = keptOrFirst { it.coverUrl },
        episodeMinutes = keptOrFirst { it.episodeMinutes },
        genres = Genres.tidy(all.flatMap { it.genres }),
        link = keptOrFirst { it.link },
        type = keptOrFirst { it.type },
        status = status,
        review = reviews.joinToString("\n\n"),
        addedAt = all.map { it.addedAt }.filter { it > 0 }.minOrNull() ?: kept.addedAt,
        updatedAt = now,
        extraChapters = all.maxOf { it.extraChapters },
    )
}

/** Source → id for an entry. */
fun Comic.sourceIds(): Map<MetaSource, String> = MetaSource.entries.mapNotNull { s -> idOn(s)?.let { s to it } }.toMap()

/**
 * True when both are linked to the same site under different ids. They are then different titles —
 * typically two seasons of one anime, which often share a Japanese name or a synonym — however
 * alike their names are.
 */
fun idsConflict(a: Map<MetaSource, String>, b: Map<MetaSource, String>): Boolean =
    a.any { (s, id) -> b[s]?.let { it != id } == true }

/**
 * Union-find that refuses to join two groups whose source ids disagree, so a shared title can't
 * chain season 1, 2 and 3 together. The lowest index stays the root (the first occurrence wins).
 */
class IdAwareGroups(ids: List<Map<MetaSource, String>>) {
    private val parent = IntArray(ids.size) { it }
    private val groupIds = ids.map { it.toMutableMap() }

    fun find(i: Int): Int {
        var x = i
        while (parent[x] != x) { parent[x] = parent[parent[x]]; x = parent[x] }
        return x
    }

    /** Joins the two groups unless their ids conflict; returns whether they are now one group. */
    fun union(a: Int, b: Int): Boolean {
        val ra = find(a); val rb = find(b)
        if (ra == rb) return true
        val (root, child) = if (ra < rb) ra to rb else rb to ra
        if (idsConflict(groupIds[root], groupIds[child])) return false
        parent[child] = root
        groupIds[root].putAll(groupIds[child])
        return true
    }

    /**
     * Joins every pair of items that share a key. Each key keeps all the items seen with it, so an
     * item refused by one (a different season) can still join another that matches.
     */
    fun unionByKeys(keysOf: (Int) -> Collection<String>, count: Int) {
        val byKey = HashMap<String, MutableList<Int>>()
        for (i in 0 until count) {
            for (k in keysOf(i)) {
                val seen = byKey.getOrPut(k) { mutableListOf() }
                for (j in seen) union(j, i)
                seen += i
            }
        }
    }

    fun groups(): List<List<Int>> = parent.indices.groupBy(::find).toSortedMap().values.toList()
}

/** Groups of entries that share a normalized title/alt key or any source id, never across different ids. */
fun findDuplicateGroups(comics: List<Comic>): List<List<Comic>> {
    val uf = IdAwareGroups(comics.map { it.sourceIds() })
    // Title keys and "KIND:SOURCE:id" keys share one map; the prefixes keep them from colliding.
    uf.unionByKeys({ i -> comics[i].scopedTitleKeys() + comics[i].sourceKeys() }, comics.size)
    return uf.groups().filter { it.size > 1 }.map { idx -> idx.map { comics[it] } }
}

/** A stable signature for a duplicate group, so "Keep both" can be remembered. */
fun groupSignature(group: List<Comic>): String = group.map { it.id }.sorted().joinToString(",")

/**
 * Entries (other than [selfId]) of the same [kind] that collide with the given titles or any of
 * [sourceKeys]. A manhwa and its anime are different entries, so other kinds never collide.
 */
fun findCollisions(
    shelf: List<Comic>,
    title: String,
    altTitles: List<String>,
    sourceKeys: Set<String>,
    selfId: Long,
    kind: MediaKind = MediaKind.COMIC,
): List<Comic> {
    val keys = TitleKeys.keys(title, altTitles)
    // "KIND:SOURCE:id" → SOURCE to id, so a different season's id rules a title match out.
    val mine = sourceKeys.mapNotNull { k ->
        val parts = k.split(":", limit = 3)
        MetaSource.fromName(parts.getOrNull(1))?.let { s -> parts.getOrNull(2)?.let { s to it } }
    }.toMap()
    return shelf.filter { c ->
        c.id != selfId && c.kind == kind && (
            c.sourceKeys().any { it in sourceKeys } ||
                (TitleKeys.keys(c).any { it in keys } && !idsConflict(c.sourceIds(), mine))
            )
    }
}

/** Live "Already on your shelf" matches of the same kind: normalized query (3+ chars) contained in any key. */
fun liveMatches(shelf: List<Comic>, query: String, selfId: Long = 0, kind: MediaKind = MediaKind.COMIC): List<Comic> {
    val q = TitleKeys.normalize(query)
    if (q.length < 3) return emptyList()
    return shelf.filter { c -> c.id != selfId && c.kind == kind && TitleKeys.keys(c).any { it.contains(q) } }
}
