package com.splishsplash.toonshelf.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.splishsplash.toonshelf.importer.PlanRow
import com.splishsplash.toonshelf.importer.toComic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import com.splishsplash.toonshelf.online.Http
import com.splishsplash.toonshelf.online.OnlineResult
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class ImportOutcome(val addedIds: List<Long>, val updatedIds: List<Long>)

class ComicRepository(
    private val context: Context,
    private val db: ToonDatabase,
    private val onChanged: () -> Unit,
) {
    private val dao = db.comics()
    private val coversDir = File(context.filesDir, "covers").apply { mkdirs() }

    val comics: Flow<List<Comic>> = dao.observeAll()

    fun observe(id: Long): Flow<Comic?> = dao.observe(id)
    suspend fun get(id: Long): Comic? = dao.get(id)
    suspend fun getAll(): List<Comic> = dao.getAll()

    suspend fun add(comic: Comic): Long {
        val now = System.currentTimeMillis()
        val id = dao.insert(comic.copy(id = 0, addedAt = now, updatedAt = now, altTitles = cleanAlts(comic)))
        onChanged()
        return id
    }

    suspend fun update(comic: Comic, touch: Boolean = true) {
        val old = dao.get(comic.id)
        // Watching a show's new episode clears its "new" badge.
        val seen = if (old != null && old.chapter != comic.chapter && comic.kind != MediaKind.COMIC) comic.copy(newReleaseAt = null) else comic
        dao.update(seen.copy(altTitles = cleanAlts(seen), updatedAt = if (touch) System.currentTimeMillis() else seen.updatedAt))
        if (old != null && old.coverUri != comic.coverUri) deleteLocalCover(old.coverUri)
        onChanged()
    }

    suspend fun delete(comic: Comic) {
        dao.delete(comic)
        deleteLocalCover(comic.coverUri)
        onChanged()
    }

    /** +1 / −1 chapter. Returns the updated entry. */
    suspend fun bumpChapter(id: Long, delta: Int): Comic? {
        val c = dao.get(id) ?: return null
        val next = ((c.chapter ?: 0.0) + delta).coerceAtLeast(0.0)
        val updated = c.copy(chapter = next, updatedAt = System.currentTimeMillis(), newReleaseAt = if (c.kind == MediaKind.COMIC) c.newReleaseAt else null)
        dao.update(updated)
        onChanged()
        return updated
    }

    /** Results of the daily release check; doesn't count as you changing the entries. */
    suspend fun saveReleases(comics: List<Comic>) {
        if (comics.isEmpty()) return
        comics.forEach { dao.update(it) }
        onChanged()
    }

    /** Clears the "new" badges on one tab (Read or Watch) without counting as you updating them. */
    suspend fun clearNew(section: com.splishsplash.toonshelf.data.Section) {
        val seen = dao.getAll().filter { it.kind.section == section && it.newReleaseAt != null }
        if (seen.isEmpty()) return
        seen.forEach { dao.update(it.copy(newReleaseAt = null)) }
        onChanged()
    }

    suspend fun setExtras(id: Long, extras: Int) {
        val c = dao.get(id) ?: return
        dao.update(c.copy(extraChapters = extras.coerceAtLeast(0), updatedAt = System.currentTimeMillis()))
        onChanged()
    }

    suspend fun setStatus(id: Long, status: ReadStatus) {
        val c = dao.get(id) ?: return
        dao.update(c.copy(status = status, updatedAt = System.currentTimeMillis()))
        onChanged()
    }

    /** Merges [otherIds] into [keptId] with the shared merge rules; the others are deleted. */
    suspend fun merge(keptId: Long, otherIds: List<Long>): Comic? {
        val result = db.withTransaction {
            val kept = dao.get(keptId) ?: return@withTransaction null
            val others = otherIds.filter { it != keptId }.mapNotNull { dao.get(it) }
            val merged = mergeComics(kept, others)
            dao.update(merged)
            dao.deleteIds(others.map { it.id })
            others.map { it.coverUri }.filter { it != merged.coverUri }.forEach(::deleteLocalCover)
            merged
        }
        onChanged()
        return result
    }

    /** Saves [draft] merged into an existing entry (the Save dialog's "Merge into existing"). */
    suspend fun mergeNewInto(existingId: Long, draft: Comic): Comic? {
        val result = db.withTransaction {
            val kept = dao.get(existingId) ?: return@withTransaction null
            val merged = mergeComics(kept, listOf(draft.copy(addedAt = System.currentTimeMillis())))
            dao.update(merged)
            if (draft.id != 0L && draft.id != existingId) dao.deleteIds(listOf(draft.id))
            merged
        }
        onChanged()
        return result
    }

    suspend fun runImport(rows: List<PlanRow>, defaultStatus: ReadStatus): ImportOutcome {
        val now = System.currentTimeMillis()
        val outcome = db.withTransaction {
            val included = rows.filter { it.included }
            val newOnes = included.filter { it.isNew }.map { it.draft.toComic(defaultStatus, now) }
            val added = if (newOnes.isEmpty()) emptyList() else dao.insertAll(newOnes)
            val updates = included.filter { it.changesExisting }.mapNotNull { it.updated?.copy(updatedAt = now) }
            if (updates.isNotEmpty()) dao.updateAll(updates)
            ImportOutcome(added, updates.map { it.id })
        }
        onChanged()
        return outcome
    }

    /** Applies online info without bumping anything you typed. */
    suspend fun applyOnline(comic: Comic) {
        dao.update(comic)
        onChanged()
    }

    /** Copies a picked gallery image into app storage so it survives the original being deleted. */
    suspend fun copyCover(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(coversDir, UUID.randomUUID().toString() + ".jpg")
            context.contentResolver.openInputStream(uri)!!.use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            file.absolutePath
        }.getOrNull()
    }

    /**
     * The cover to store for an online result. MangaDex covers are downloaded once into app storage
     * (MangaDex asks apps not to hotlink its images); other sources keep their image URL.
     */
    suspend fun coverFor(r: OnlineResult): String? {
        val url = r.coverUrl ?: return null
        if (r.source != MetaSource.MANGADEX) return url
        return downloadCover(url) ?: url
    }

    private suspend fun downloadCover(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000; readTimeout = 20_000
                setRequestProperty("User-Agent", Http.USER_AGENT)
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val file = File(coversDir, UUID.randomUUID().toString() + ".jpg")
                conn.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
                file.absolutePath
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /**
     * After a restore from Google backup (which leaves downloaded cover files behind) or on a new
     * phone, any cover whose file is gone falls back to its web link, or to the initials tile.
     */
    suspend fun repairMissingCovers() = withContext(Dispatchers.IO) {
        val broken = dao.getAll().filter { c ->
            val path = c.coverUri ?: return@filter false
            path.startsWith("/") && !File(path).exists()
        }
        if (broken.isNotEmpty()) dao.updateAll(broken.map { it.copy(coverUri = it.coverUrl) })
    }

    /** Removes a copied cover that no saved entry points at (e.g. a picked-then-discarded one). */
    fun discardCover(path: String?) = deleteLocalCover(path)

    private fun deleteLocalCover(uri: String?) {
        if (uri == null || !uri.startsWith(coversDir.absolutePath)) return
        runCatching { File(uri).delete() }
    }

    private fun cleanAlts(c: Comic) = TitleKeys.dedupe(c.altTitles, c.title)
}
