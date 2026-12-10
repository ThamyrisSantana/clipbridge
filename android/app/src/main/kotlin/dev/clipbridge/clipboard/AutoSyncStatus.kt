package dev.clipbridge.clipboard

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * What automatic phone → PC sync needs (see [BackgroundClipboardWatcher]): reading the system log,
 * granted once over ADB, and drawing over other apps, which lets the app open a window from the
 * background.
 */
data class AutoSyncStatus(val canReadLogs: Boolean, val canDrawOverlays: Boolean) {
    val isActive: Boolean get() = canReadLogs && canDrawOverlays

    companion object {
        fun of(context: Context) = AutoSyncStatus(
            canReadLogs = context.checkSelfPermission(Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED,
            canDrawOverlays = Settings.canDrawOverlays(context),
        )

        fun adbGrantCommand(context: Context) =
            "adb shell pm grant ${context.packageName} ${Manifest.permission.READ_LOGS}"
    }
}
