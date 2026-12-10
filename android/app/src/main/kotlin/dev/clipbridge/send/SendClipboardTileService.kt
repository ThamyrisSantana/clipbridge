package dev.clipbridge.send

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService

/** Quick Settings tile: one tap sends the clipboard to the PC. */
class SendClipboardTileService : TileService() {
    override fun onClick() {
        val intent = SendActivity.clipboardIntent(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") // The only variant before Android 14.
            startActivityAndCollapse(intent)
        }
    }
}
