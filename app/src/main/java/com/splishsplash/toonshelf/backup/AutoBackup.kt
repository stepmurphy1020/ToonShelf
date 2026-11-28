package com.splishsplash.toonshelf.backup

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.splishsplash.toonshelf.ToonShelfApp
import com.splishsplash.toonshelf.data.ComicRepository
import com.splishsplash.toonshelf.data.Section
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** One place auto-backup writes to. */
enum class BackupTarget(val label: String) {
    /** A folder (usually on the phone): backup JSON plus the two list files. */
    FOLDER("Backup folder"),
    /** One backup file, typically in Google Drive, overwritten in place. */
    DRIVE_FILE("Backup file"),
    /** Your shared shelf file for friends, overwritten in place. */
    SHELF_FILE("Shared shelf file"),
}

data class TargetState(val uri: Uri?, val name: String?, val last: Long, val error: String?, val permissionLost: Boolean)

data class BackupState(val targets: Map<BackupTarget, TargetState> = emptyMap()) {
    fun of(t: BackupTarget) = targets[t] ?: TargetState(null, null, 0, null, false)
    val anySet get() = targets.values.any { it.uri != null }
    val permissionLost get() = targets.values.any { it.permissionLost }
    val lastBackup get() = targets.values.maxOfOrNull { it.last } ?: 0L
}

/**
 * Keeps up to three copies current — daily, and a minute after any edit: a folder, a single backup
 * file (Google Drive hands out single files, not folders), and the shared shelf file friends follow.
 */
class AutoBackup(
    private val context: Context,
    private val repo: () -> ComicRepository,
    /** The full backup (comics, cards, binders). */
    private val backupJson: suspend () -> String,
    /** Your shelf in the shared format (name, reviews choice), for [BackupTarget.SHELF_FILE]. */
    private val shelfJson: suspend () -> String,
) {
    private val prefs = context.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(readState())
    val state: StateFlow<BackupState> = _state.asStateFlow()

    private fun key(t: BackupTarget) = when (t) {
        BackupTarget.FOLDER -> "folder"
        BackupTarget.DRIVE_FILE -> "driveFile"
        BackupTarget.SHELF_FILE -> "shelfFile"
    }

    private fun uriOf(t: BackupTarget) = prefs.getString(key(t), null)?.let(Uri::parse)

    private fun readState(): BackupState = BackupState(BackupTarget.entries.associateWith { t ->
        val uri = uriOf(t)
        TargetState(
            uri = uri,
            name = prefs.getString(key(t) + ".name", null),
            last = prefs.getLong(key(t) + ".last", if (t == BackupTarget.FOLDER) prefs.getLong("last", 0) else 0),
            error = prefs.getString(key(t) + ".error", null),
            permissionLost = uri != null && !hasPermission(uri),
        )
    })

    fun refresh() { _state.value = readState() }

    private fun hasPermission(uri: Uri) =
        context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }

    /** Remembers a folder (tree) or a single file the picker returned, with lasting write access. */
    fun setTarget(t: BackupTarget, uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(uri, flags)
        val name = if (t == BackupTarget.FOLDER) {
            runCatching { DocumentsContract.getTreeDocumentId(uri).substringAfter(':').ifEmpty { "Root" } }.getOrNull()
        } else displayName(uri)
        prefs.edit().putString(key(t), uri.toString()).putString(key(t) + ".name", name).remove(key(t) + ".error").apply()
        refresh()
        scheduleDaily()
        scheduleSoon(delaySeconds = 0)
    }

    fun clearTarget(t: BackupTarget) {
        uriOf(t)?.let { u -> runCatching { context.contentResolver.releasePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } }
        prefs.edit().remove(key(t)).remove(key(t) + ".name").remove(key(t) + ".error").apply()
        if (!readState().anySet) WorkManager.getInstance(context).cancelUniqueWork(DAILY)
        refresh()
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private val anySet get() = BackupTarget.entries.any { uriOf(it) != null }

    /** Debounced: a run a minute after the latest edit. Cloud files need a connection, so wait for one. */
    fun scheduleSoon(delaySeconds: Long = 60) {
        if (!anySet) return
        val req = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(SOON, ExistingWorkPolicy.REPLACE, req)
    }

    fun scheduleDaily() {
        if (!anySet) return
        val req = PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Writes every target that's set. Succeeds when at least one was written; each target keeps its own error. */
    suspend fun backupNow(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!anySet) return@withContext Result.failure(IllegalStateException("No backup place picked yet"))
        val comics = repo().getAll()
        val backup = backupJson()
        var wrote = 0
        var firstError: Throwable? = null
        for (t in BackupTarget.entries) {
            val uri = uriOf(t) ?: continue
            val r = runCatching {
                if (!hasPermission(uri)) throw SecurityException("ToonShelf lost access to it. Pick it again.")
                when (t) {
                    BackupTarget.FOLDER -> {
                        writeInFolder(uri, "ToonShelf-backup.json", "application/json", backup)
                        writeInFolder(uri, "ToonShelf-list.txt", "text/plain", ListText.encode(comics.filter { it.kind.section == Section.READ }))
                        writeInFolder(uri, "ToonShelf-watch.txt", "text/plain", ListText.encode(comics.filter { it.kind.section == Section.WATCH }))
                    }
                    BackupTarget.DRIVE_FILE -> overwrite(uri, backup)
                    BackupTarget.SHELF_FILE -> overwrite(uri, shelfJson())
                }
            }
            val e = prefs.edit()
            r.onSuccess { wrote++; e.putLong(key(t) + ".last", System.currentTimeMillis()).remove(key(t) + ".error") }
                .onFailure { err -> firstError = firstError ?: err; e.putString(key(t) + ".error", err.message ?: "Couldn't write") }
            e.apply()
        }
        refresh()
        if (wrote > 0) Result.success(Unit) else Result.failure(firstError ?: IllegalStateException("Nothing written"))
    }

    private fun overwrite(uri: Uri, content: String) {
        val resolver = context.contentResolver
        val out = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull() ?: resolver.openOutputStream(uri, "w")
        (out ?: error("Couldn't open the file")).use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }

    private fun writeInFolder(tree: Uri, name: String, mime: String, content: String) {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(tree)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeDocId)
        var target: Uri? = null
        resolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                if (c.getString(1) == name) { target = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)); break }
            }
        }
        val uri = target ?: DocumentsContract.createDocument(
            resolver, DocumentsContract.buildDocumentUriUsingTree(tree, treeDocId), mime, name,
        ) ?: error("Could not create $name")
        overwrite(uri, content)
    }

    companion object {
        private const val SOON = "backup-soon"
        private const val DAILY = "backup-daily"
        const val SAMSUNG_NOTES = "com.samsung.android.app.notes"

        /** Opens the share sheet with the list text, aimed at Samsung Notes when installed. */
        fun sendToSamsungNotes(context: Context, text: String) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "ToonShelf list")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            try {
                context.startActivity(Intent(send).setPackage(SAMSUNG_NOTES).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                context.startActivity(Intent.createChooser(send, "Send list").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as ToonShelfApp
        return if (app.container.autoBackup.backupNow().isSuccess) Result.success() else Result.retry()
    }
}
