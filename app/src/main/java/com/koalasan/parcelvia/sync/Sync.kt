package com.koalasan.parcelvia.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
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
import com.koalasan.parcelvia.core.datastore.NotifMode
import com.koalasan.parcelvia.core.datastore.Personal
import com.koalasan.parcelvia.core.datastore.Settings
import com.koalasan.parcelvia.core.datastore.SettingsStore
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.data.Repository
import com.koalasan.parcelvia.providers.Carriers
import com.koalasan.parcelvia.ui.statusLabelRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object NotifChannels {
    const val STATUS = "status_changes"
    const val OUT = "out_for_delivery"
    const val DELIVERED = "delivered"
    const val ISSUES = "issues"
    const val REMINDERS = "reminders"
    const val SUMMARY = "daily_summary"
    const val UPDATES = "updates"
    fun ensure(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        listOf(STATUS to R.string.notif_channel, OUT to R.string.notif_channel_out,
            DELIVERED to R.string.notif_channel_delivered, ISSUES to R.string.notif_channel_issues,
            REMINDERS to R.string.notif_channel_reminders, SUMMARY to R.string.notif_channel_summary,
            UPDATES to R.string.notif_channel_updates).forEach { (id, nameRes) ->
            manager.createNotificationChannel(NotificationChannel(id,
                context.getString(nameRes), NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}

object Notifications {
    private fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

    fun isQuiet(settings: Settings): Boolean =
        settings.quietEnabled && Personal.isQuietHour(
            java.time.LocalTime.now().hour, settings.quietStart, settings.quietEnd)

    private fun actionIntent(context: Context, parcelId: Long, action: String): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action; putExtra("parcelId", parcelId)
        }
        return PendingIntent.getBroadcast(context,
            (parcelId * 10 + action.hashCode() % 10).toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun notifyParcel(context: Context, parcel: ParcelEntity, channel: String,
        title: String, body: String, notificationId: Int = parcel.id.toInt()) {
        if (!hasPermission(context)) return
        NotifChannels.ensure(context)
        val openIntent = PendingIntent.getActivity(context, parcel.id.toInt(),
            Intent(context, MainActivity::class.java).putExtra("parcelId", parcel.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val carrier = Carriers.byId(parcel.carrierId).name
        val status = context.getString(statusLabelRes(ParcelStatus.from(parcel.status)))
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_parcel)
            .setContentTitle(title)
            .setContentText("$carrier · $status")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$carrier · $status\n$body"))
            .setContentIntent(openIntent).setAutoCancel(true)
            .addAction(0, context.getString(R.string.notif_action_open), openIntent)
            .addAction(0, context.getString(R.string.action_mark_delivered),
                actionIntent(context, parcel.id, NotificationActionReceiver.ACTION_DELIVERED))
            .addAction(0, context.getString(R.string.action_archive),
                actionIntent(context, parcel.id, NotificationActionReceiver.ACTION_ARCHIVE))
            .addAction(0, context.getString(R.string.notif_action_snooze),
                actionIntent(context, parcel.id, NotificationActionReceiver.ACTION_SNOOZE))
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun notifyStatusChange(context: Context, parcel: ParcelEntity) {
        val status = ParcelStatus.from(parcel.status)
        val channel = when {
            status == ParcelStatus.OUT_FOR_DELIVERY || status == ParcelStatus.AVAILABLE_PICKUP -> NotifChannels.OUT
            status == ParcelStatus.DELIVERED -> NotifChannels.DELIVERED
            status.isIssue -> NotifChannels.ISSUES
            else -> NotifChannels.STATUS
        }
        notifyParcel(context, parcel, channel,
            context.getString(R.string.notif_title, parcel.name,
                context.getString(statusLabelRes(status))),
            parcel.statusMessage ?: parcel.trackingNumber)
    }

    fun notifySimple(context: Context, channel: String, id: Int, title: String, body: String) {
        if (!hasPermission(context)) return
        NotifChannels.ensure(context)
        val openIntent = PendingIntent.getActivity(context, id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_parcel)
            .setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openIntent).setAutoCancel(true).build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun notifyDailySummary(context: Context, active: Int, outForDelivery: Int,
        upcoming: Int = 0, issues: Int = 0) {
        notifySimple(context, NotifChannels.SUMMARY, 900001,
            context.getString(R.string.notif_daily_title),
            context.getString(R.string.notif_daily_body_full, active, outForDelivery, upcoming, issues))
    }

    fun notifyUpdateAvailable(context: Context, versionName: String) {
        notifySimple(context, NotifChannels.UPDATES, 900002,
            context.getString(R.string.update_available_title),
            context.getString(R.string.update_available_body, versionName))
    }

    fun notifyTest(context: Context) {
        notifySimple(context, NotifChannels.STATUS, 900003,
            context.getString(R.string.notif_test_title),
            context.getString(R.string.notif_test_body))
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_DELIVERED = "com.koalasan.parcelvia.ACTION_DELIVERED"
        const val ACTION_ARCHIVE = "com.koalasan.parcelvia.ACTION_ARCHIVE"
        const val ACTION_SNOOZE = "com.koalasan.parcelvia.ACTION_SNOOZE"
    }
    override fun onReceive(context: Context, intent: Intent) {
        val parcelId = intent.getLongExtra("parcelId", -1L)
        if (parcelId <= 0) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val repo = Repository(context.applicationContext)
                val parcel = repo.parcels.first().firstOrNull { it.id == parcelId }
                when (intent.action) {
                    ACTION_DELIVERED -> parcel?.let { repo.setManualStatus(it, ParcelStatus.DELIVERED) }
                    ACTION_ARCHIVE -> parcel?.let { repo.save(it.copy(archived = true), isNew = false) }
                    ACTION_SNOOZE -> {
                        val store = SettingsStore(context.applicationContext)
                        val settings = store.settings.first()
                        val map = Personal.parseReminders(settings.reminders).toMutableMap()
                        map[parcelId] = java.time.LocalDate.now().plusDays(1).toEpochDay()
                        store.update({ it.copy(reminders = Personal.encodeReminders(map)) }, settings)
                    }
                }
                NotificationManagerCompat.from(context).cancel(parcelId.toInt())
            }
            pending.finish()
        }
    }
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val store = SettingsStore(applicationContext)
        val settings = store.settings.first()
        val keys = store.apiKeys.first()
        return runCatching {
            val repo = Repository(applicationContext)
            val changed = repo.refreshAll(keys, settings.autoArchiveDays)
            if (settings.autoBackup) runCatching { repo.writeAutoBackup() }
            if (settings.notifications && !Notifications.isQuiet(settings)) {
                val allowed = changed.filter { parcel ->
                    val status = ParcelStatus.from(parcel.status)
                    when {
                        status == ParcelStatus.OUT_FOR_DELIVERY ||
                            status == ParcelStatus.AVAILABLE_PICKUP -> settings.notifOut
                        status == ParcelStatus.DELIVERED -> settings.notifDelivered
                        status.isIssue -> settings.notifIssues
                        else -> settings.notifStatus
                    }
                }
                when (settings.notifMode) {
                    NotifMode.ALL -> allowed.forEach {
                        Notifications.notifyStatusChange(applicationContext, it) }
                    NotifMode.OUT_ONLY -> allowed.filter {
                        ParcelStatus.from(it.status) in
                            listOf(ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.AVAILABLE_PICKUP)
                    }.forEach { Notifications.notifyStatusChange(applicationContext, it) }
                    NotifMode.DAILY -> Unit
                }
                val all = repo.parcels.first().filter { !it.archived }
                val now = System.currentTimeMillis()
                val today = java.time.LocalDate.now()
                if (settings.notifSummary && java.time.LocalTime.now().hour == settings.dailyHour) {
                    val upcoming = all.count { parcel ->
                        parcel.estimatedDelivery?.let { eta ->
                            val day = java.time.Instant.ofEpochMilli(eta)
                                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                            !day.isBefore(today) && day.isBefore(today.plusDays(3))
                        } == true
                    }
                    Notifications.notifyDailySummary(applicationContext,
                        all.count { !ParcelStatus.from(it.status).isFinal },
                        all.count { ParcelStatus.from(it.status) == ParcelStatus.OUT_FOR_DELIVERY },
                        upcoming, all.count { ParcelStatus.from(it.status).isIssue })
                }
                if (settings.notifEtaMorning && java.time.LocalTime.now().hour in 7..11) {
                    all.filter { parcel ->
                        parcel.estimatedDelivery?.let { eta ->
                            java.time.Instant.ofEpochMilli(eta)
                                .atZone(java.time.ZoneId.systemDefault()).toLocalDate() == today
                        } == true && !ParcelStatus.from(parcel.status).isFinal
                    }.forEach { parcel ->
                        Notifications.notifyParcel(applicationContext, parcel, NotifChannels.OUT,
                            applicationContext.getString(R.string.notif_eta_today, parcel.name),
                            parcel.trackingNumber, 800000 + parcel.id.toInt())
                    }
                }
                if (settings.staleDays > 0) {
                    val notified = settings.staleNotified.split(',')
                        .mapNotNull { it.trim().toLongOrNull() }.toMutableSet()
                    val stale = all.filter { parcel ->
                        !ParcelStatus.from(parcel.status).isFinal &&
                            now - parcel.updatedAt > settings.staleDays * 86_400_000L &&
                            parcel.id !in notified
                    }
                    stale.forEach { parcel ->
                        Notifications.notifyParcel(applicationContext, parcel, NotifChannels.STATUS,
                            applicationContext.getString(R.string.notif_stale, parcel.name, settings.staleDays),
                            parcel.trackingNumber, 700000 + parcel.id.toInt())
                        notified += parcel.id
                    }
                    if (stale.isNotEmpty()) {
                        store.update({ it.copy(staleNotified = notified.joinToString(",")) }, settings)
                    }
                }
                if (settings.notifReminders) {
                    val due = Personal.parseReminders(settings.reminders)
                        .filterValues { it == today.toEpochDay() }.keys
                    all.filter { it.id in due }.forEach { parcel ->
                        Notifications.notifyParcel(applicationContext, parcel, NotifChannels.REMINDERS,
                            applicationContext.getString(R.string.notif_reminder, parcel.name),
                            parcel.trackingNumber, 600000 + parcel.id.toInt())
                    }
                }
            }
            Result.success()
        }.getOrElse { if (runAttemptCount < 3) Result.retry() else Result.failure() }
    }
}

object SyncScheduler {
    private const val UNIQUE = "parcelvia-periodic-sync"
    fun schedule(context: Context, refreshHours: Int) {
        val wm = WorkManager.getInstance(context)
        if (refreshHours <= 0) { wm.cancelUniqueWork(UNIQUE); return }
        val request = PeriodicWorkRequestBuilder<SyncWorker>(refreshHours.toLong(), TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
