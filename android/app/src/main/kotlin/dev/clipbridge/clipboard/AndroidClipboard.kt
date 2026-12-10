package dev.clipbridge.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.core.content.getSystemService

class AndroidClipboard(context: Context) {
    private val context = context.applicationContext
    private val manager = requireNotNull(this.context.getSystemService<ClipboardManager>())

    /** When this app last wrote the clipboard, in [SystemClock.elapsedRealtime] milliseconds. */
    @Volatile
    var lastWriteAt: Long = 0
        private set

    /**
     * The clipboard's text, or null when it is empty, not text, marked sensitive (passwords), or
     * not readable because this app is not in focus.
     */
    fun readText(): String? {
        val clip = manager.primaryClip?.takeIf { it.itemCount > 0 } ?: return null
        if (clip.description.isSensitive()) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf(String::isNotEmpty)
    }

    fun write(text: String) {
        lastWriteAt = SystemClock.elapsedRealtime()
        manager.setPrimaryClip(ClipData.newPlainText(LABEL, text))
    }

    fun addListener(listener: ClipboardManager.OnPrimaryClipChangedListener) =
        manager.addPrimaryClipChangedListener(listener)

    fun removeListener(listener: ClipboardManager.OnPrimaryClipChangedListener) =
        manager.removePrimaryClipChangedListener(listener)

    private fun ClipDescription.isSensitive(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true

    private companion object {
        const val LABEL = "ClipBridge"
    }
}
