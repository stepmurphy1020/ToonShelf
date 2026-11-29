package com.splishsplash.toonshelf.backup

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.splishsplash.toonshelf.ToonShelfApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * A weekly backup that needs no setup: a dated file in the phone's Downloads/ToonShelf folder,
 * keeping the last [KEEP]. On by default; a phone wipe still loses it, which is what the
 * Drive file and backup folder are for.
 */
object WeeklyBackup {
    const val KEEP = 4
    private const val WORK = "weekly-downloads-backup"
    private const val DIR = "Download/ToonShelf/"
    private const val PREFIX = "ToonShelf-backup-"

    private fun prefs(context: Context) = context.getSharedPreferences("backup", Context.MODE_PRIVATE)
    /** Android 10 and newer can write to Downloads without asking for storage access. */
    val supported get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    fun enabled(context: Context) = supported && prefs(context).getBoolean("weekly", true)
    fun last(context: Context) = prefs(context).getLong("weekly.last", 0L)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("weekly", on).apply()
        if (on) schedule(context) else WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    fun schedule(context: Context) {
        if (!enabled(context)) return
        val req = PeriodicWorkRequestBuilder<WeeklyBackupWorker>(7, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** "ToonShelf-backup-2026-11-28.json" */
    fun fileName(day: Date = Date()) = PREFIX + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(day) + ".json"

    /** Of the backup files (newest first by name), the ones past the newest [keep]. */
    fun toPrune(names: List<String>, keep: Int = KEEP): List<String> =
        names.filter { it.startsWith(PREFIX) && it.endsWith(".json") }.sortedDescending().drop(keep)

    /** Writes today's file (replacing one from earlier today) and clears out old ones. Returns the file name. */
    suspend fun write(context: Context, json: String): kotlin.Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            check(supported) { "Needs Android 10 or newer" }
            val r = context.contentResolver
            val uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val name = fileName()
            // Files this app wrote earlier (Android only shows an app its own files here).
            val mine = mutableListOf<Pair<Long, String>>()
            r.query(uri, arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME),
                "${MediaStore.Downloads.RELATIVE_PATH} = ?", arrayOf(DIR), null)?.use { c ->
                while (c.moveToNext()) mine += c.getLong(0) to c.getString(1)
            }
            mine.filter { it.second == name }.forEach { r.delete(android.content.ContentUris.withAppendedId(uri, it.first), null, null) }
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, DIR)
            }
            val item = r.insert(uri, values) ?: error("Couldn't make the file")
            r.openOutputStream(item)!!.use { it.write(json.toByteArray()) }
            val old = toPrune(mine.map { it.second }.filter { it != name } + name)
            mine.filter { it.second in old }.forEach { r.delete(android.content.ContentUris.withAppendedId(uri, it.first), null, null) }
            prefs(context).edit().putLong("weekly.last", System.currentTimeMillis()).apply()
            name
        }
    }
}

class WeeklyBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as ToonShelfApp
        if (!WeeklyBackup.enabled(app)) return Result.success()
        return if (WeeklyBackup.write(app, app.container.fullBackupJson()).isSuccess) Result.success() else Result.retry()
    }
}
