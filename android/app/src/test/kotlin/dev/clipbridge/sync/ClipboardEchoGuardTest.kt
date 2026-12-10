package dev.clipbridge.sync

import dev.clipbridge.protocol.MessageCodec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardEchoGuardTest {
    private val guard = ClipboardEchoGuard()

    @Test
    fun `sends new text once`() {
        assertTrue(guard.shouldSend("a"))
        assertFalse(guard.shouldSend("a"))
        assertTrue(guard.shouldSend("b"))
    }

    @Test
    fun `does not echo received text`() {
        guard.markReceived("from pc")

        assertFalse(guard.shouldSend("from pc"))
    }

    @Test
    fun `sends text again after something else was received`() {
        assertTrue(guard.shouldSend("a"))
        guard.markReceived("b")

        assertTrue(guard.shouldSend("a"))
    }

    @Test
    fun `skips empty and oversized text`() {
        assertFalse(guard.shouldSend(""))
        assertFalse(guard.shouldSend("x".repeat(MessageCodec.MAX_TEXT_BYTES + 1)))
    }
}
