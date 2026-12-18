package com.kuki.agent.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import com.kuki.agent.MainActivity
import com.kuki.agent.R
import com.kuki.agent.control.AikoAccessibilityService
import com.kuki.agent.core.Engine

const val ACTION_STOP = "com.kuki.agent.ACTION_STOP"
const val EXTRA_START_LISTENING = "start_listening"
const val EXTRA_SOURCE = "source"

class StopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Engine.requestStop()
    }
}

class ActingService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val name = intent?.getStringExtra("assistant_name") ?: "Aiko"
        val notification = buildNotification(this, name)
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (e: Exception) {
            // Notification permission / FGS restrictions: acting continues,
            // Setup flags the missing guaranteed Stop.
            try {
                val nm = getSystemService(NotificationManager::class.java)
                nm.notify(NOTIF_ID, notification)
            } catch (e2: Exception) {}
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.cancel(NOTIF_ID)
        } catch (e: Exception) {}
        super.onDestroy()
    }

    companion object {
        const val NOTIF_ID = 4201
        const val CHANNEL_ID = "aiko_acting"

        fun buildNotification(context: Context, assistantName: String): Notification {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(NotificationChannel(
                    CHANNEL_ID, "Aiko acting", NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Shown while Aiko is working, with a Stop button." })
            }
            val openIntent = PendingIntent.getActivity(
                context, 1,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val stopIntent = PendingIntent.getBroadcast(
                context, 2,
                Intent(context, StopReceiver::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_mic)
                .setContentTitle("$assistantName is working")
                .setContentText("Tap Stop to halt the remaining steps.")
                .setContentIntent(openIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(Notification.Action.Builder(null, "Stop", stopIntent).build())
                .build()
        }

        fun start(context: Context, assistantName: String) {
            val intent = Intent(context, ActingService::class.java)
                .putExtra("assistant_name", assistantName)
            try {
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
                else context.startService(intent)
            } catch (e: Exception) {
                // Fall back to a plain notification so Stop still exists.
                try {
                    val nm = context.getSystemService(NotificationManager::class.java)
                    nm.notify(NOTIF_ID, buildNotification(context, assistantName))
                } catch (e2: Exception) {}
            }
        }

        fun stop(context: Context) {
            try { context.stopService(Intent(context, ActingService::class.java)) }
            catch (e: Exception) {}
            try {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm.cancel(NOTIF_ID)
            } catch (e: Exception) {}
        }
    }
}

class AikoTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_START_LISTENING, true)
            putExtra(EXTRA_SOURCE, "tile")
        }
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(
                this, 3, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.state = if (AikoAccessibilityService.isRunning())
            Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Aiko"
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = if (AikoAccessibilityService.isRunning())
                "Ready" else "Controls off"
        }
        tile.updateTile()
    }
}

class AikoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_aiko)
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_START_LISTENING, true)
                putExtra(EXTRA_SOURCE, "widget")
            }
            val pending = PendingIntent.getActivity(
                context, 4, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, AikoWidgetProvider::class.java))
            AikoWidgetProvider().onUpdate(context, manager, ids)
        }
    }
}
