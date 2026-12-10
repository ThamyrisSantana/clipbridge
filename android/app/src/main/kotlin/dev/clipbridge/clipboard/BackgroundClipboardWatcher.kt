package dev.clipbridge.clipboard

import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import dev.clipbridge.protocol.ClipboardContent
import dev.clipbridge.send.SendActivity
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Notices copies made in other apps. Since Android 10 only the focused app may read the clipboard,
 * so the listener below fires only on the few systems that still allow background reads. Elsewhere
 * Android logs a denial for this app on every copy; with [AutoSyncStatus.isActive] the watcher
 * reads that log line and opens [SendActivity], which reads the clipboard the moment it has focus.
 */
class BackgroundClipboardWatcher(
    context: Context,
    private val clipboard: AndroidClipboard,
    private val onCopied: (ClipboardContent) -> Unit,
) {
    private val context = context.applicationContext

    @Volatile
    private var lastHandledAt = 0L

    /** Watches until cancelled. */
    suspend fun watch(): Unit = coroutineScope {
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            // Undispatched, so the clipboard is read at once, while the change is current.
            launch(start = CoroutineStart.UNDISPATCHED) { clipboard.read()?.let(onCopied) }
        }
        clipboard.addListener(listener)
        try {
            if (AutoSyncStatus.of(context).isActive) watchDenials() else awaitCancellation()
        } finally {
            clipboard.removeListener(listener)
        }
    }

    private suspend fun watchDenials() = coroutineScope {
        val logcat = ProcessBuilder("logcat", "-T", "1", "-s", "$CLIPBOARD_TAG:E").redirectErrorStream(true).start()
        // Reading blocks; destroying the process on cancellation is what ends the read.
        val reader = launch(Dispatchers.IO) {
            logcat.inputStream.bufferedReader().forEachLine { line ->
                if (DENIAL in line && context.packageName in line) onDenied()
            }
        }
        try {
            reader.join()
        } finally {
            logcat.destroy()
        }
    }

    private fun onDenied() {
        val now = SystemClock.elapsedRealtime()
        // One copy can log several denials, and writing text from the PC logs one as well.
        if (now - lastHandledAt < DEBOUNCE_MS || now - clipboard.lastWriteAt < DEBOUNCE_MS) return
        lastHandledAt = now
        context.startActivity(SendActivity.backgroundIntent(context))
    }

    private companion object {
        const val CLIPBOARD_TAG = "ClipboardService"
        const val DENIAL = "Denying clipboard access to"
        const val DEBOUNCE_MS = 1_000L
    }
}
