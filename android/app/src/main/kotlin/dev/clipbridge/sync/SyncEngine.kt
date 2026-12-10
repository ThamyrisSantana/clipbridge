package dev.clipbridge.sync

import androidx.annotation.MainThread
import dev.clipbridge.clipboard.AndroidClipboard
import dev.clipbridge.net.PcLocator
import dev.clipbridge.net.PinnedTls
import dev.clipbridge.net.SocketEvent
import dev.clipbridge.net.pcSocketEvents
import dev.clipbridge.pairing.PairingInfo
import dev.clipbridge.protocol.ClipMessage
import dev.clipbridge.protocol.ClipboardContent
import dev.clipbridge.protocol.HelloMessage
import dev.clipbridge.protocol.ImageMessage
import dev.clipbridge.protocol.MessageCodec
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.WebSocket
import okio.ByteString.Companion.toByteString
import java.time.Duration
import kotlin.time.Duration.Companion.seconds

sealed interface ConnectionState {
    data object Disconnected : ConnectionState

    data class Connecting(val pcName: String) : ConnectionState

    data class Connected(val pcName: String) : ConnectionState

    /** The PC no longer accepts this phone's token; only pairing again helps. */
    data object Rejected : ConnectionState
}

enum class SendResult { SENT, QUEUED, ALREADY_SYNCED }

/**
 * Keeps the connection to the paired PC and moves clipboard text and images both ways. Confined to the main
 * thread: OkHttp's callbacks reach it through a flow collected there.
 */
class SyncEngine(
    private val clipboard: AndroidClipboard,
    private val locator: PcLocator,
    private val deviceName: String,
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(Duration.ofSeconds(5))
        .readTimeout(Duration.ZERO)
        .pingInterval(Duration.ofSeconds(15))
        .build()
    private val echoGuard = ClipboardEchoGuard()
    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    private var socket: WebSocket? = null

    /** What the user sent while the PC was away; goes out as soon as it is back. */
    private var pending: ClipboardContent? = null

    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    /**
     * Connects to the PC and reconnects with backoff until cancelled. Returns only when the PC
     * rejects the token.
     */
    @MainThread
    suspend fun maintainConnection(pairing: PairingInfo) {
        val client = PinnedTls.pinnedTo(httpClient, pairing.fingerprint)
        var backoff = MIN_BACKOFF
        try {
            while (true) {
                _state.value = ConnectionState.Connecting(pairing.name)
                // mDNS first, since the PC's address may have changed since pairing.
                val hosts = (listOfNotNull(locator.find(pairing.deviceId)) + pairing.hosts).distinct()
                val end = hosts.firstNotNullOfOrNull { host ->
                    runSession(client, pairing, host).takeUnless { it == SessionEnd.UNREACHABLE }
                } ?: SessionEnd.UNREACHABLE
                backoff = when (end) {
                    SessionEnd.REJECTED -> {
                        _state.value = ConnectionState.Rejected
                        return
                    }
                    SessionEnd.CLOSED -> MIN_BACKOFF
                    SessionEnd.UNREACHABLE -> (backoff * 2).coerceAtMost(MAX_BACKOFF)
                }
                _state.value = ConnectionState.Disconnected
                delay(backoff)
            }
        } finally {
            socket = null
            if (_state.value != ConnectionState.Rejected) _state.value = ConnectionState.Disconnected
        }
    }

    /** Sends local clipboard content to the PC, or holds it until the PC connects. */
    @MainThread
    fun sendLocal(content: ClipboardContent): SendResult {
        if (socket == null) {
            pending = content
            return SendResult.QUEUED
        }
        return if (sendNow(content)) SendResult.SENT else SendResult.ALREADY_SYNCED
    }

    private suspend fun runSession(client: OkHttpClient, pairing: PairingInfo, host: String): SessionEnd {
        var end = SessionEnd.UNREACHABLE
        client.pcSocketEvents(host, pairing.port, pairing.token).collect { event ->
            when (event) {
                is SocketEvent.Opened -> {
                    end = SessionEnd.CLOSED
                    onOpened(event.socket, pairing.name)
                }
                is SocketEvent.TextFrame -> (MessageCodec.decode(event.text) as? ClipMessage)?.let { onReceived(it) }
                is SocketEvent.BinaryFrame -> MessageCodec.decodeImage(event.bytes)?.let { onReceived(it) }
                SocketEvent.Rejected -> end = SessionEnd.REJECTED
            }
        }
        socket = null
        return end
    }

    private fun onOpened(openedSocket: WebSocket, pcName: String) {
        socket = openedSocket
        _state.value = ConnectionState.Connected(pcName)
        openedSocket.send(MessageCodec.encode(HelloMessage(deviceName)))
        pending?.let {
            pending = null
            sendNow(it)
        }
    }

    private suspend fun onReceived(content: ClipboardContent) {
        echoGuard.markReceived(content)
        clipboard.write(content)
    }

    private fun sendNow(content: ClipboardContent): Boolean {
        val openSocket = socket ?: return false
        if (!echoGuard.shouldSend(content)) return false
        when (content) {
            is ClipMessage -> openSocket.send(MessageCodec.encode(content))
            is ImageMessage -> openSocket.send(content.bytes.toByteString())
        }
        return true
    }

    private enum class SessionEnd { UNREACHABLE, CLOSED, REJECTED }

    private companion object {
        val MIN_BACKOFF = 1.seconds
        val MAX_BACKOFF = 30.seconds
    }
}
