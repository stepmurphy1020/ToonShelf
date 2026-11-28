package com.splishsplash.toonshelf

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.splishsplash.toonshelf.online.ReleaseCheck
import java.util.concurrent.TimeUnit

/** ToonShelf's two notifications: new chapters/episodes, and card price alerts. */
object Notifier {
    const val RELEASES = "releases"
    const val PRICES = "prices"

    fun canNotify(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    private fun channels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(RELEASES, "New chapters and episodes", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(PRICES, "Card price alerts", NotificationManager.IMPORTANCE_DEFAULT))
    }

    /** One notification listing [lines] (the first few, then "and N more"). */
    @android.annotation.SuppressLint("MissingPermission")
    fun show(context: Context, channel: String, id: Int, title: String, lines: List<String>) {
        if (lines.isEmpty() || !canNotify(context)) return
        channels(context)
        val open = PendingIntent.getActivity(
            context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val style = NotificationCompat.InboxStyle().also { s ->
            lines.take(6).forEach(s::addLine)
            if (lines.size > 6) s.setSummaryText("and ${lines.size - 6} more")
        }
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(lines.first() + if (lines.size > 1) " (+${lines.size - 1})" else "")
            .setStyle(style)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
    }
}

/** Daily: checks for new chapters and episodes, updates the "new" badges and, if switched on, notifies. */
class ReleaseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as ToonShelfApp).container
        return runCatching {
            val shelf = c.repository.getAll()
            val (chapters, episodes) = ReleaseCheck.fetch(shelf)
            val out = ReleaseCheck.apply(shelf, chapters, episodes, System.currentTimeMillis())
            c.repository.saveReleases(out.updated)
            if (c.prefs.releaseAlerts.value) {
                Notifier.show(applicationContext, Notifier.RELEASES, 1001, if (out.news.size == 1) "New on your shelf" else "${out.news.size} new on your shelf", out.news)
            }
        }.fold({ Result.success() }, { Result.retry() })
    }

    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<ReleaseWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("release-check", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        /** Runs a check now (from Settings). */
        fun runNow(context: Context) {
            WorkManager.getInstance(context).enqueue(
                androidx.work.OneTimeWorkRequestBuilder<ReleaseWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
            )
        }
    }
}
