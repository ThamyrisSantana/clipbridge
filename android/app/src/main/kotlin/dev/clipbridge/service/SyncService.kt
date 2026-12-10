package dev.clipbridge.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import dev.clipbridge.R
import dev.clipbridge.container
import dev.clipbridge.send.SendActivity
import dev.clipbridge.sync.ConnectionState
import dev.clipbridge.ui.MainActivity
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps the process, the connection to the PC and the clipboard watcher alive while a PC is
 * paired. Stops itself when there is no pairing or the PC rejects it.
 */
class SyncService : LifecycleService() {
    override fun onCreate() {
        super.onCreate()
        createChannel()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(ConnectionState.Disconnected),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )

        lifecycleScope.launch {
            container.engine.state.collect { state ->
                getSystemService<NotificationManager>()?.notify(NOTIFICATION_ID, notification(state))
            }
        }
        lifecycleScope.launch {
            container.pairingStore.pairing.collectLatest { pairing ->
                if (pairing != null) {
                    coroutineScope {
                        val watching = launch { container.clipboardWatcher.watch() }
                        container.engine.maintainConnection(pairing)
                        watching.cancel()
                    }
                }
                stopSelf()
            }
        }
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
        getSystemService<NotificationManager>()?.createNotificationChannel(channel)
    }

    private fun notification(state: ConnectionState): Notification {
        val text = when (state) {
            is ConnectionState.Connected -> getString(R.string.status_connected, state.pcName)
            is ConnectionState.Connecting -> getString(R.string.status_connecting, state.pcName)
            ConnectionState.Disconnected -> getString(R.string.status_disconnected)
            ConnectionState.Rejected -> getString(R.string.status_rejected)
        }
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val sendClipboard = PendingIntent.getActivity(
            this, 1, SendActivity.clipboardIntent(this), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_paste)
            .setContentTitle(text)
            .setContentIntent(openApp)
            .addAction(R.drawable.ic_paste, getString(R.string.action_send_clipboard), sendClipboard)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "sync"
        private const val NOTIFICATION_ID = 1

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, SyncService::class.java))
        }
    }
}
