package dev.clipbridge.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.core.content.getSystemService
import dev.clipbridge.protocol.ClipMessage
import dev.clipbridge.protocol.ClipboardContent
import dev.clipbridge.protocol.ImageMessage

class AndroidClipboard(context: Context, private val images: ClipboardImages) {
    private val context = context.applicationContext
    private val manager = requireNotNull(this.context.getSystemService<ClipboardManager>())

    /** When this app last wrote the clipboard, in [SystemClock.elapsedRealtime] milliseconds. */
    @Volatile
    var lastWriteAt: Long = 0
        private set

    /**
     * The clipboard's text or image, or null when it is empty, of another kind, marked sensitive
     * (passwords), or not readable because this app is not in focus.
     *
     * The clipboard itself is read before the first suspension, so start this while the app has
     * focus; only the image bytes load afterwards.
     */
    suspend fun read(): ClipboardContent? {
        val clip = manager.primaryClip?.takeIf { it.itemCount > 0 } ?: return null
        if (clip.description.isSensitive()) return null
        val item = clip.getItemAt(0)
        val imageUri = item.uri?.takeIf { clip.description.hasMimeType(IMAGE_MIME_TYPES) }
        return if (imageUri != null) {
            images.read(imageUri)
        } else {
            item.coerceToText(context)?.toString()?.takeIf(String::isNotEmpty)?.let(::ClipMessage)
        }
    }

    suspend fun write(content: ClipboardContent) {
        val clip = when (content) {
            is ClipMessage -> ClipData.newPlainText(LABEL, content.text)
            is ImageMessage -> ClipData.newUri(context.contentResolver, LABEL, images.save(content) ?: return)
        }
        lastWriteAt = SystemClock.elapsedRealtime()
        manager.setPrimaryClip(clip)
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
        const val IMAGE_MIME_TYPES = "image/*"
    }
}
