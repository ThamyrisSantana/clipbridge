package dev.clipbridge.sync

import dev.clipbridge.net.FakePc
import dev.clipbridge.net.PinnedTls
import dev.clipbridge.pairing.PairingInfo
import dev.clipbridge.protocol.ClipMessage
import dev.clipbridge.protocol.ClipboardContent
import dev.clipbridge.protocol.HelloMessage
import dev.clipbridge.protocol.ImageMessage
import dev.clipbridge.protocol.MessageCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import mockwebserver3.MockResponse
import okhttp3.tls.HeldCertificate
import okio.ByteString.Companion.toByteString
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

/** Runs the engine against a real TLS WebSocket server, the way it talks to the PC. */
class SyncEngineTest {
    private val pc = FakePc()
    private val written = Channel<ClipboardContent>(Channel.UNLIMITED)
    private val engine = SyncEngine(
        writeClipboard = { written.send(it) },
        findPc = { null },
        deviceName = PHONE,
    )

    @After
    fun tearDown() = pc.close()

    /** Runs [block] on one thread, as the engine runs on the main thread, with the engine connecting meanwhile. */
    private fun withEngine(pairing: PairingInfo = pc.pairing(), block: suspend CoroutineScope.() -> Unit) =
        runBlocking {
            val connection = launch { engine.maintainConnection(pairing) }
            try {
                withTimeout(TIMEOUT) { block() }
            } finally {
                connection.cancel()
            }
        }

    @Test
    fun `connects with the token and introduces the phone`() {
        val peer = pc.acceptNextConnection()

        withEngine {
            peer.opened.await()
            assertEquals(MessageCodec.encode(HelloMessage(PHONE)), peer.texts.receive())
            assertEquals(ConnectionState.Connected("Test PC"), engine.state.first { it is ConnectionState.Connected })
        }
        assertEquals("Bearer ${FakePc.TOKEN}", pc.server.takeRequest().headers["Authorization"])
    }

    @Test
    fun `sends what was copied while the PC was away once it connects`() {
        val peer = pc.acceptNextConnection()

        assertEquals(SendResult.QUEUED, engine.sendLocal(ClipMessage("offline copy")))

        withEngine {
            peer.texts.receive()
            assertEquals(MessageCodec.encode(ClipMessage("offline copy")), peer.texts.receive())
        }
    }

    @Test
    fun `sends images as binary frames`() {
        val peer = pc.acceptNextConnection()

        withEngine {
            peer.texts.receive()
            assertEquals(SendResult.SENT, engine.sendLocal(ImageMessage(PNG)))
            assertArrayEquals(PNG, peer.binaries.receive().toByteArray())
        }
    }

    @Test
    fun `writes content from the PC to the clipboard without sending it back`() {
        val peer = pc.acceptNextConnection()

        withEngine {
            val socket = peer.opened.await()
            peer.texts.receive()

            socket.send(MessageCodec.encode(ClipMessage("from the PC")))
            assertEquals(ClipMessage("from the PC"), written.receive())
            assertEquals(SendResult.ALREADY_SYNCED, engine.sendLocal(ClipMessage("from the PC")))

            socket.send(PNG.toByteString())
            assertArrayEquals(PNG, (written.receive() as ImageMessage).bytes)
            assertEquals(SendResult.ALREADY_SYNCED, engine.sendLocal(ImageMessage(PNG.copyOf())))
        }
    }

    @Test
    fun `reconnects after the PC closes the connection`() {
        val first = pc.acceptNextConnection()
        val second = pc.acceptNextConnection()

        withEngine {
            first.opened.await().close(1000, null)
            second.opened.await()
            assertEquals(MessageCodec.encode(HelloMessage(PHONE)), second.texts.receive())
        }
    }

    @Test
    fun `gives up for good when the PC rejects the token`() = runBlocking {
        pc.server.enqueue(MockResponse.Builder().code(401).build())

        withTimeout(TIMEOUT) { engine.maintainConnection(pc.pairing()) }

        assertEquals(ConnectionState.Rejected, engine.state.value)
    }

    @Test
    fun `never connects to a PC with another certificate`() {
        val peer = pc.acceptNextConnection()
        val impostorPin = PinnedTls.fingerprint(HeldCertificate.Builder().build().certificate)

        withEngine(pc.pairing(fingerprint = impostorPin)) {
            assertNull(withTimeoutOrNull(2.seconds) { peer.opened.await() })
            assertEquals(0, pc.server.requestCount)
        }
    }

    private companion object {
        const val PHONE = "Test phone"
        val TIMEOUT = 10.seconds
        val PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)
    }
}
