package com.cutedit.app.core.export

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.cutedit.app.MainActivity
import com.cutedit.app.R

/**
 * Keeps the process in the foreground while a long export runs. The encoder itself lives in the
 * export screen's ViewModel; this service makes sure Android does not treat the app as a disposable
 * background process halfway through encoding.
 */
class ExportForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val projectName = intent.getStringExtra(EXTRA_PROJECT_NAME).orEmpty()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(this, projectName, 0),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "cutedit_export"
        private const val NOTIFICATION_ID = 4102
        private const val ACTION_START = "com.cutedit.app.action.EXPORT_STARTED"
        private const val EXTRA_PROJECT_NAME = "project_name"

        fun start(context: Context, projectName: String) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ExportForegroundService::class.java)
                        .setAction(ACTION_START)
                        .putExtra(EXTRA_PROJECT_NAME, projectName),
                )
            }
        }

        /** Updates the same notification the foreground service owns. */
        fun update(context: Context, projectName: String, percent: Int) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            ensureChannel(context)
            runCatching {
                NotificationManagerCompat.from(context)
                    .notify(NOTIFICATION_ID, buildNotification(context, projectName, percent))
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, ExportForegroundService::class.java)) }
            runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Video exports",
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        description = "Progress while CutEdit renders a video"
                        setShowBadge(false)
                    },
                )
            }
        }

        @Suppress("MissingPermission")
        private fun buildNotification(
            context: Context,
            projectName: String,
            percent: Int,
        ): Notification {
            val progress = percent.coerceIn(0, 100)
            val openApp = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                0,
                openApp,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val title = projectName.trim().takeIf { it.isNotEmpty() } ?: "CutEdit project"
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_export)
                .setContentTitle("Exporting $title")
                .setContentText(if (progress >= 100) "Finishing the video…" else "$progress% complete")
                .setProgress(100, progress, progress >= 100)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentIntent(contentIntent)
                .build()
        }
    }
}
