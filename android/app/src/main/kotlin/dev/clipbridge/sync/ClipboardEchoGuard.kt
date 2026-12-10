package dev.clipbridge.sync

import dev.clipbridge.protocol.ClipboardContent

/**
 * Decides which local clipboard changes are sent to the PC. Writing received content to the
 * clipboard fires a local change too; remembering the last synced content keeps it from bouncing back.
 *
 * Not thread-safe: [SyncEngine] uses it on the main thread only.
 */
class ClipboardEchoGuard {
    private var lastSynced: String? = null

    /** Returns true, and remembers the content, when a local change should go to the PC. */
    fun shouldSend(content: ClipboardContent): Boolean {
        if (!content.isSyncable()) return false
        val fingerprint = content.fingerprint()
        if (fingerprint == lastSynced) return false
        lastSynced = fingerprint
        return true
    }

    /** Records content that came from the PC, so its echo is not sent back. */
    fun markReceived(content: ClipboardContent) {
        lastSynced = content.fingerprint()
    }
}
