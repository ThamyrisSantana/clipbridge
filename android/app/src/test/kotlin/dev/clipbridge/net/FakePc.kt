package dev.clipbridge.net

import dev.clipbridge.pairing.PairingInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import okio.ByteString
import java.io.Closeable

/** A local TLS server with a self-signed certificate, standing in for the PC. */
class FakePc : Closeable {
    // The name deliberately does not match the address the phone dials.
    val certificate: HeldCertificate = HeldCertificate.Builder().addSubjectAlternativeName("pc.invalid").build()
    val server = MockWebServer().apply {
        useHttps(HandshakeCertificates.Builder().heldCertificate(certificate).build().sslSocketFactory())
        start()
    }

    fun pairing(fingerprint: String = PinnedTls.fingerprint(certificate.certificate)) =
        PairingInfo("0123456789abcdef", "Test PC", server.port, fingerprint, TOKEN, listOf(server.hostName))

    /** Accepts the next WebSocket upgrade; the returned peer is the PC's end of it. */
    fun acceptNextConnection(): PhonePeer = PhonePeer().also {
        server.enqueue(MockResponse.Builder().webSocketUpgrade(it).build())
    }

    override fun close() = server.close()

    class PhonePeer : WebSocketListener() {
        val opened = CompletableDeferred<WebSocket>()
        val texts = Channel<String>(Channel.UNLIMITED)
        val binaries = Channel<ByteString>(Channel.UNLIMITED)

        override fun onOpen(webSocket: WebSocket, response: Response) {
            opened.complete(webSocket)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            texts.trySend(text)
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            binaries.trySend(bytes)
        }
    }

    companion object {
        const val TOKEN = "test-token"
    }
}
