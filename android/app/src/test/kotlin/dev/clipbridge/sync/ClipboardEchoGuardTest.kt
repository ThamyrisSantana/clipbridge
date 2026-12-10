package dev.clipbridge.sync

import dev.clipbridge.protocol.ClipMessage
import dev.clipbridge.protocol.ImageMessage
import dev.clipbridge.protocol.MessageCodec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardEchoGuardTest {
    private val guard = ClipboardEchoGuard()

    @Test
    fun `sends new text once`() {
        assertTrue(guard.shouldSend(ClipMessage("a")))
        assertFalse(guard.shouldSend(ClipMessage("a")))
        assertTrue(guard.shouldSend(ClipMessage("b")))
    }

    @Test
    fun `does not echo received text`() {
        guard.markReceived(ClipMessage("from pc"))

        assertFalse(guard.shouldSend(ClipMessage("from pc")))
    }

    @Test
    fun `sends text again after something else was received`() {
        assertTrue(guard.shouldSend(ClipMessage("a")))
        guard.markReceived(ClipMessage("b"))

        assertTrue(guard.shouldSend(ClipMessage("a")))
    }

    @Test
    fun `skips empty and oversized text`() {
        assertFalse(guard.shouldSend(ClipMessage("")))
        assertFalse(guard.shouldSend(ClipMessage("x".repeat(MessageCodec.MAX_TEXT_BYTES + 1))))
    }

    @Test
    fun `does not echo a received image read back as a new array`() {
        guard.markReceived(ImageMessage(jpeg(1)))

        assertFalse(guard.shouldSend(ImageMessage(jpeg(1))))
        assertTrue(guard.shouldSend(ImageMessage(jpeg(2))))
    }

    @Test
    fun `skips unsupported and oversized images`() {
        assertFalse(guard.shouldSend(ImageMessage("GIF89a".encodeToByteArray())))
        assertFalse(guard.shouldSend(ImageMessage(jpeg(0).copyOf(MessageCodec.MAX_IMAGE_BYTES + 1))))
    }

    private fun jpeg(content: Int) = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), content.toByte())
}
