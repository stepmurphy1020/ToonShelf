package com.splishsplash.toonshelf.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.splishsplash.toonshelf.data.Section
import com.splishsplash.toonshelf.importer.SmartParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** One friend's shelf as listed on the Friends tab. */
data class FriendSummary(
    val ownerId: String,
    val name: String,
    val exportedAt: Long,
    val read: Int,
    val watch: Int,
    /** True when it's followed from a shared file (updates by itself), false when it came as a one-off file. */
    val live: Boolean = false,
    /** Set when the followed file couldn't be read last time (offline, unshared…). */
    val syncError: String? = null,
    val avatar: com.splishsplash.toonshelf.data.Avatar = com.splishsplash.toonshelf.data.Avatar(),
)

/**
 * Friends' shelves, each kept as the file they sent (files/friends/<ownerId>.json). Opening a newer
 * file from the same person replaces theirs. A shelf can also be *followed*: ToonShelf remembers the
 * shared file (e.g. in Google Drive) and re-reads it, so it stays current without resending.
 * Nothing here touches your own shelf.
 */
class FriendStore(private val context: Context) {
    private val dir = File(context.filesDir, "friends").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("friends", Context.MODE_PRIVATE)
    private val cache = ConcurrentHashMap<String, SharedShelf>()
    private val errors = ConcurrentHashMap<String, String>()
    private val _friends = MutableStateFlow<List<FriendSummary>>(emptyList())
    val friends: StateFlow<List<FriendSummary>> = _friends.asStateFlow()

    private fun followedUri(ownerId: String) = prefs.getString("follow.$ownerId", null)?.let(Uri::parse)

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _friends.value = dir.listFiles { f -> f.extension == "json" }.orEmpty()
            .mapNotNull { f -> runCatching { load(f.nameWithoutExtension) }.getOrNull() }
            .map { s ->
                FriendSummary(
                    s.ownerId, s.ownerName, s.exportedAt,
                    read = s.comics.count { it.kind.section == Section.READ },
                    watch = s.comics.count { it.kind.section == Section.WATCH },
                    live = followedUri(s.ownerId) != null,
                    syncError = errors[s.ownerId],
                    avatar = s.ownerAvatar,
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun load(ownerId: String): SharedShelf = withContext(Dispatchers.IO) {
        cache[ownerId] ?: ShelfFile.decode(File(dir, safe(ownerId) + ".json").readText(Charsets.UTF_8)).also { cache[ownerId] = it }
    }

    /** Saves a shelf file someone sent; returns it. Throws if the text isn't a shelf file. */
    suspend fun add(text: String): SharedShelf = withContext(Dispatchers.IO) {
        val shelf = ShelfFile.decode(text)
        File(dir, safe(shelf.ownerId) + ".json").writeText(text, Charsets.UTF_8)
        cache[shelf.ownerId] = shelf
        refresh()
        shelf
    }

    /**
     * Follows a shared shelf file the friend keeps updated (picked from Drive's "Shared with me", or
     * any folder). Returns the shelf; throws if it isn't one.
     */
    suspend fun follow(uri: Uri): SharedShelf = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val shelf = add(read(uri))
        prefs.edit().putString("follow.${shelf.ownerId}", uri.toString()).apply()
        errors.remove(shelf.ownerId)
        refresh()
        shelf
    }

    fun unfollow(ownerId: String) { prefs.edit().remove("follow.$ownerId").apply() }

    /** Re-reads followed files; keeps a newer one, notes an error when a file can't be reached. */
    suspend fun syncFollowed(onlyOwner: String? = null) = withContext(Dispatchers.IO) {
        val owners = prefs.all.keys.filter { it.startsWith("follow.") }.map { it.removePrefix("follow.") }
            .filter { onlyOwner == null || it == onlyOwner }
        for (owner in owners) {
            val uri = followedUri(owner) ?: continue
            runCatching {
                val text = read(uri)
                val fresh = ShelfFile.decode(text)
                val current = runCatching { load(owner) }.getOrNull()
                if (current == null || fresh.exportedAt > current.exportedAt) {
                    File(dir, safe(fresh.ownerId) + ".json").writeText(text, Charsets.UTF_8)
                    cache[fresh.ownerId] = fresh
                }
            }.onSuccess { errors.remove(owner) }
                .onFailure { errors[owner] = "Couldn't reach their shared file (offline, or no longer shared)" }
        }
        refresh()
    }

    private fun read(uri: Uri): String =
        SmartParser.decode(context.contentResolver.openInputStream(uri)!!.use { it.readBytes() })

    suspend fun remove(ownerId: String) = withContext(Dispatchers.IO) {
        followedUri(ownerId)?.let { u -> runCatching { context.contentResolver.releasePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        unfollow(ownerId)
        File(dir, safe(ownerId) + ".json").delete()
        cache.remove(ownerId)
        errors.remove(ownerId)
        refresh()
    }

    private fun safe(id: String) = id.filter { it.isLetterOrDigit() || it == '-' }.ifEmpty { "friend" }

    companion object {
        /** Writes your shelf file to the app's cache and opens the share sheet with it. */
        fun shareMine(context: Context, json: String, ownerName: String) {
            val out = File(context.cacheDir, "shared").apply { mkdirs() }
            val name = ownerName.filter { it.isLetterOrDigit() || it == ' ' }.trim().replace(' ', '-').ifEmpty { "My" }
            val file = File(out, "ToonShelf-$name.json").apply { writeText(json, Charsets.UTF_8) }
            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$ownerName's ToonShelf")
                putExtra(Intent.EXTRA_TEXT, "Here's my ToonShelf. Open the file with ToonShelf to see what I've read and watched.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "Share my shelf").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
