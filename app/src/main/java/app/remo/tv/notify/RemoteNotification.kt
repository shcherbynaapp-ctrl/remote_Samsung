package app.remo.tv.notify

import app.remo.tv.util.tr

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.remo.tv.MainActivity
import app.remo.tv.R
import app.remo.tv.RemoApp
import app.remo.tv.net.Keys
import app.remo.tv.net.LinkState

/** Mini remote in the notification shade and on the lock screen. */
object RemoteNotification {
    private const val CHANNEL = "remote"
    private const val ID = 7

    fun show(context: Context, tvName: String?) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, tr("Мини-пульт"), NotificationManager.IMPORTANCE_LOW).apply {
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setShowBadge(false)
                },
            )
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun action(key: String, title: String, req: Int) = NotificationCompat.Action(
            0, title,
            PendingIntent.getBroadcast(
                context, req, Intent(context, RemoteActionReceiver::class.java).putExtra("key", key),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_remote)
            .setContentTitle(tvName ?: "Remo")
            .setContentText(tr("Пульт телевизора"))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(action(Keys.VOLDOWN, tr("Громк. −"), 1))
            .addAction(action(Keys.MUTE, tr("Без звука"), 2))
            .addAction(action(Keys.VOLUP, tr("Громк. +"), 3))
            .setStyle(androidx.media.app.NotificationCompat.MediaStyle().setShowActionsInCompactView(0, 1, 2))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(ID, n) }
    }

    fun hide(context: Context) = NotificationManagerCompat.from(context).cancel(ID)
}

class RemoteActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra("key") ?: return
        val app = context.applicationContext as RemoApp
        val conn = app.connection
        if (conn.link.value.state == LinkState.CONNECTED || conn.link.value.isIr) {
            conn.send(key)
            return
        }
        // Process was cold: reconnect to the last TV, then send.
        val pending = goAsync()
        Thread {
            try {
                if (conn.link.value.device == null) {
                    app.devices.get(app.settings.value.lastDeviceId)?.let { conn.connect(it) }
                }
                val deadline = System.currentTimeMillis() + 4000
                while (System.currentTimeMillis() < deadline && conn.link.value.state != LinkState.CONNECTED) Thread.sleep(100)
                conn.send(key)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
