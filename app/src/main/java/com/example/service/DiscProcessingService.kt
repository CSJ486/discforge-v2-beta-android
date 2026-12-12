package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object DiscNotificationHelper {
    const val PROGRESS_CHANNEL_ID = "discforge_progress_channel"
    const val COMPLETION_CHANNEL_ID = "discforge_completion_channel"
    const val SILENT_COMPLETION_CHANNEL_ID = "discforge_completion_silent_channel"

    const val PROGRESS_NOTIFICATION_ID = 4801

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val progressChannel = NotificationChannel(
            PROGRESS_CHANNEL_ID,
            "Background CD Processing",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Ongoing progress while DiscForge builds, rips, or converts optical discs so you can safely switch to other apps."
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val completionChannel = NotificationChannel(
            COMPLETION_CHANNEL_ID,
            "CD Task Completed (Default Sound)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts with the default notification sound once a CD/DVD or audio job completes."
            setSound(defaultSoundUri, audioAttrs)
            enableVibration(true)
        }

        val silentCompletionChannel = NotificationChannel(
            SILENT_COMPLETION_CHANNEL_ID,
            "CD Task Completed (Silent)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Silent completion notifications when sound is turned off in DiscForge."
            setSound(null, null)
            enableVibration(false)
        }

        nm.createNotificationChannel(progressChannel)
        nm.createNotificationChannel(completionChannel)
        nm.createNotificationChannel(silentCompletionChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!runtimeGranted) return false
        return runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
            .getOrDefault(true)
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val mutability = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getActivity(context, requestCode, intent, mutability)
    }

    fun buildProgressNotification(
        context: Context,
        title: String,
        detail: String,
        percent: Int
    ): Notification {
        ensureChannels(context)
        val clamped = percent.coerceIn(0, 100)
        val contentLine = if (detail.isNotBlank()) {
            "$detail • You can switch apps"
        } else {
            "CD processing in background • You can switch apps"
        }

        return NotificationCompat.Builder(context, PROGRESS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_disc_notification)
            .setContentTitle(title)
            .setContentText(contentLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentLine))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(100, clamped, clamped == 0)
            .setContentIntent(openAppPendingIntent(context, PROGRESS_NOTIFICATION_ID))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .build()
    }

    fun postProgressNotification(
        context: Context,
        title: String,
        detail: String,
        percent: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val notification = buildProgressNotification(context, title, detail, percent)
        runCatching {
            NotificationManagerCompat.from(context).notify(PROGRESS_NOTIFICATION_ID, notification)
        }
    }

    fun cancelProgressNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(PROGRESS_NOTIFICATION_ID)
        }
    }

    fun postCompletionNotification(
        context: Context,
        taskKey: String,
        title: String,
        body: String,
        isSuccess: Boolean,
        playDefaultSound: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val channelId = if (playDefaultSound) COMPLETION_CHANNEL_ID else SILENT_COMPLETION_CHANNEL_ID
        val notifId = 5000 + (taskKey.hashCode() and 0x0FFF)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_disc_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context, notifId))
            .setPriority(
                if (playDefaultSound) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            )
            .setCategory(
                if (isSuccess) NotificationCompat.CATEGORY_STATUS else NotificationCompat.CATEGORY_ERROR
            )

        if (playDefaultSound) {
            val defaultSound = runCatching {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }.getOrNull()
            if (defaultSound != null) {
                builder.setSound(defaultSound)
            } else {
                builder.setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
            }
        } else {
            builder.setSilent(true)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }
}

class DiscProcessingService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                DiscNotificationHelper.cancelProgressNotification(this)
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Processing Optical Disc"
                val detail = intent?.getStringExtra(EXTRA_DETAIL) ?: "Writing sectors in background"
                val percent = intent?.getIntExtra(EXTRA_PERCENT, 0) ?: 0

                val notification = DiscNotificationHelper.buildProgressNotification(
                    context = this,
                    title = title,
                    detail = detail,
                    percent = percent
                )

                val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else {
                    0
                }
                ServiceCompat.startForeground(
                    this,
                    DiscNotificationHelper.PROGRESS_NOTIFICATION_ID,
                    notification,
                    fgType
                )
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            DiscNotificationHelper.cancelProgressNotification(this)
        }
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START_OR_UPDATE = "com.example.service.ACTION_START_OR_UPDATE"
        private const val ACTION_STOP = "com.example.service.ACTION_STOP"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_DETAIL = "extra_detail"
        private const val EXTRA_PERCENT = "extra_percent"

        fun startOrUpdate(context: Context, title: String, detail: String, percent: Int) {
            val intent = Intent(context, DiscProcessingService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_DETAIL, detail)
                putExtra(EXTRA_PERCENT, percent)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, DiscProcessingService::class.java))
            }
            DiscNotificationHelper.cancelProgressNotification(context)
        }
    }
}
