package dev.clipbridge.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reconnects after a reboot or an app update; the service stops itself when nothing is paired. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in HANDLED_ACTIONS) SyncService.start(context)
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)
    }
}
