package dev.clipbridge.sync

import dev.clipbridge.protocol.MessageCodec

/**
 * Decides which local clipboard changes are sent to the PC. Writing received text to the clipboard
 * fires a local change too; remembering the last synced text keeps it from bouncing back.
 *
 * Not thread-safe: [SyncEngine] uses it on the main thread only.
 */
class ClipboardEchoGuard {
    private var lastSynced: String? = null

    /** Returns true, and remembers the text, when a local change should go to the PC. */
    fun shouldSend(text: String): Boolean {
        if (text.isEmpty() || text.encodeToByteArray().size > MessageCodec.MAX_TEXT_BYTES || text == lastSynced) {
            return false
        }
        lastSynced = text
        return true
    }

    /** Records text that came from the PC, so its echo is not sent back. */
    fun markReceived(text: String) {
        lastSynced = text
    }
}
