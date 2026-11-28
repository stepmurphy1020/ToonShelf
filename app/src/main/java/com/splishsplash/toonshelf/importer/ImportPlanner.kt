package com.splishsplash.toonshelf.importer

import com.splishsplash.toonshelf.data.Comic
import com.splishsplash.toonshelf.data.TitleKeys
import com.splishsplash.toonshelf.data.IdAwareGroups
import com.splishsplash.toonshelf.data.fillIdsFrom
import com.splishsplash.toonshelf.data.idsConflict
import com.splishsplash.toonshelf.data.sourceIds
import com.splishsplash.toonshelf.data.scopedTitleKeys
import com.splishsplash.toonshelf.data.sourceKeys
import com.splishsplash.toonshelf.data.mergeComics

/** One preview row: a (possibly merged) draft and what importing it would do. */
data class PlanRow(
    val rowId: Int,
    val draft: ImportDraft,
    val sourceCount: Int,
    val existing: Comic?,
    /** The existing entry after the import update, when [existing] is set. */
    val updated: Comic?,
    val conflictScores: List<Double>,
    val scorePicked: Boolean,
    val droppedHint: Boolean,
    val included: Boolean = true,
) {
    val isNew get() = existing == null
    val changesExisting get() = existing != null && updated != null && updated != existing
    val needsScorePick get() = conflictScores.size > 1 && !scorePicked
}

data class PlanSummary(val found: Int, val new: Int, val updates: Int, val merged: Int, val unchanged: Int)

object ImportPlanner {
    private val droppedPhrases = Regex("dropping it|dropped bc|stopped read", RegexOption.IGNORE_CASE)

    fun mentionsDropping(review: String) = droppedPhrases.containsMatchIn(review)

    fun plan(drafts: List<ImportDraft>, shelf: List<Comic>): List<PlanRow> {
        // 1. Merge drafts inside the import that share a key or AniList id; the first keeps its title.
        val groups = groupDrafts(drafts)
        val merged = groups.map { g -> mergeDrafts(g) to g }

        // 2. Match against the shelf; drafts that hit the same existing entry become one row.
        val index = ShelfIndex(shelf)
        val byExisting = LinkedHashMap<Any, MutableList<Pair<ImportDraft, List<ImportDraft>>>>()
        merged.forEachIndexed { i, pair ->
            val key: Any = index.match(pair.first.comic)?.id ?: "new-$i"
            byExisting.getOrPut(key) { mutableListOf() } += pair
        }

        var rowId = 0
        return byExisting.map { (key, items) ->
            val sources = items.flatMap { it.second }
            val d = if (items.size == 1) items[0].first else mergeDrafts(items.map { it.first })
            val existing = (key as? Long)?.let { id -> shelf.first { it.id == id } }
            buildRow(rowId++, d, sources.size, existing, conflictsOf(sources))
        }
    }

    /** Re-matches one row after you edit it in the preview. */
    fun rematch(row: PlanRow, edited: ImportDraft, shelf: List<Comic>): PlanRow {
        val existing = ShelfIndex(shelf).match(edited.comic)
        val conflicts = if (edited.comic.score == row.draft.comic.score) row.conflictScores else emptyList()
        return buildRow(row.rowId, edited, row.sourceCount, existing, conflicts).copy(
            included = row.included,
            scorePicked = row.scorePicked || conflicts.isEmpty(),
        )
    }

    fun pickScore(row: PlanRow, score: Double, shelf: List<Comic>): PlanRow {
        val d = row.draft.copy(comic = row.draft.comic.copy(score = score))
        val existing = row.existing
        return row.copy(
            draft = d,
            updated = existing?.let { applyImportUpdate(it, d.comic) },
            scorePicked = true,
        )
    }

    fun summary(rows: List<PlanRow>): PlanSummary = PlanSummary(
        found = rows.sumOf { it.sourceCount },
        new = rows.count { it.included && it.isNew },
        updates = rows.count { it.included && it.changesExisting },
        merged = rows.sumOf { it.sourceCount - 1 },
        unchanged = rows.count { !it.isNew && !it.changesExisting },
    )

    /**
     * Applies an import to an existing entry: adds new alternates, raises the chapter if higher and
     * fills empty fields, never overwriting values you already set. Returns [existing] itself
     * when nothing would change.
     */
    fun applyImportUpdate(existing: Comic, incoming: Comic, now: Long = System.currentTimeMillis()): Comic {
        val alts = TitleKeys.dedupe(existing.altTitles + incoming.title + incoming.altTitles, existing.title)
        val chapter = listOfNotNull(existing.chapter, incoming.chapter).maxOrNull()
        val candidate = existing.copy(
            altTitles = alts,
            chapter = chapter,
            totalChapters = existing.totalChapters ?: incoming.totalChapters,
            score = existing.score ?: incoming.score,
            coverUri = existing.coverUri ?: incoming.coverUri,
            coverUrl = existing.coverUrl ?: incoming.coverUrl,
            episodeMinutes = existing.episodeMinutes ?: incoming.episodeMinutes,
            genres = existing.genres.ifEmpty { incoming.genres },
            link = existing.link ?: incoming.link,
            review = existing.review.ifBlank { incoming.review },
            type = existing.type ?: incoming.type,
            extraChapters = maxOf(existing.extraChapters, incoming.extraChapters),
        )
        val withIds = candidate.fillIdsFrom(incoming)
        return if (withIds == existing) existing else withIds.copy(updatedAt = now)
    }

    // ------------------------------------------------------------------------------------------

    private fun buildRow(id: Int, d: ImportDraft, sourceCount: Int, existing: Comic?, conflicts: List<Double>) = PlanRow(
        rowId = id,
        draft = d,
        sourceCount = sourceCount,
        existing = existing,
        updated = existing?.let { applyImportUpdate(it, d.comic) },
        conflictScores = conflicts,
        scorePicked = conflicts.size <= 1,
        droppedHint = !d.statusSet && mentionsDropping(d.comic.review),
    )

    private fun conflictsOf(sources: List<ImportDraft>): List<Double> =
        sources.mapNotNull { it.comic.score }.distinct().let { if (it.size > 1) it else emptyList() }

    private fun mergeDrafts(group: List<ImportDraft>): ImportDraft {
        if (group.size == 1) return group[0]
        val comic = mergeComics(group[0].comic, group.drop(1).map { it.comic }, now = 0)
        return ImportDraft(comic.copy(updatedAt = 0), statusSet = group.any { it.statusSet }, line = group[0].line)
    }

    /** Drafts sharing a key merge — unless their source ids differ (separate seasons stay separate). */
    private fun groupDrafts(drafts: List<ImportDraft>): List<List<ImportDraft>> {
        val uf = IdAwareGroups(drafts.map { it.comic.sourceIds() })
        uf.unionByKeys({ i -> drafts[i].comic.scopedTitleKeys() + drafts[i].comic.sourceKeys() }, drafts.size)
        return uf.groups().map { idx -> idx.map { drafts[it] } }
    }

    private class ShelfIndex(shelf: List<Comic>) {
        private val byKey = HashMap<String, MutableList<Comic>>()
        private val bySource = HashMap<String, Comic>()

        init {
            shelf.sortedWith(compareBy({ it.addedAt }, { it.id })).forEach { c ->
                c.scopedTitleKeys().forEach { byKey.getOrPut(it) { mutableListOf() } += c }
                c.sourceKeys().forEach { bySource.putIfAbsent(it, c) }
            }
        }

        /** Same source id first; else a shared title, skipping entries linked to a different id (another season). */
        fun match(c: Comic): Comic? {
            c.sourceKeys().firstNotNullOfOrNull { bySource[it] }?.let { return it }
            val mine = c.sourceIds()
            return c.scopedTitleKeys().firstNotNullOfOrNull { k ->
                byKey[k]?.firstOrNull { !idsConflict(it.sourceIds(), mine) }
            }
        }
    }
}
