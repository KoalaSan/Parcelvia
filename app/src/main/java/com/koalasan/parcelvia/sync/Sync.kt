package com.koalasan.parcelvia.sync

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
import androidx.work.*
import com.koalasan.parcelvia.MainActivity
import com.koalasan.parcelvia.R
import com.koalasan.parcelvia.core.datastore.SettingsStore
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.data.Repository
import com.koalasan.parcelvia.ui.statusLabelRes
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object Notifications {
    private const val CHANNEL = "status_changes"
    fun notifyStatusChange(context: Context, parcel: ParcelEntity) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,
            context.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val status = context.getString(statusLabelRes(ParcelStatus.from(parcel.status)))
        val intent = PendingIntent.getActivity(context, parcel.id.toInt(),
            Intent(context, MainActivity::class.java).putExtra("parcelId", parcel.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_parcel)
            .setContentTitle(context.getString(R.string.notif_title, parcel.name, status))
            .setContentText(parcel.statusMessage ?: parcel.trackingNumber)
            .setContentIntent(intent).setAutoCancel(true).build()
        NotificationManagerCompat.from(context).notify(parcel.id.toInt(), notification)
    }
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val store = SettingsStore(applicationContext)
        val settings = store.settings.first()
        val keys = store.apiKeys.first()
        return runCatching {
            val changed = Repository(applicationContext).refreshAll(keys, settings.autoArchiveDays)
            if (settings.notifications) changed.forEach { Notifications.notifyStatusChange(applicationContext, it) }
            Result.success()
        }.getOrElse { if (runAttemptCount < 3) Result.retry() else Result.failure() }
    }
}

object SyncScheduler {
    private const val UNIQUE = "parcelvia-periodic-sync"
    fun schedule(context: Context, refreshHours: Int) {
        val wm = WorkManager.getInstance(context)
        if (refreshHours <= 0) { wm.cancelUniqueWork(UNIQUE); return }
        // No CONNECTED network constraint: it requires ACCESS_NETWORK_STATE and throws
        // SecurityException without it. Failures simply retry with backoff.
        val request = PeriodicWorkRequestBuilder<SyncWorker>(refreshHours.toLong(), TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
