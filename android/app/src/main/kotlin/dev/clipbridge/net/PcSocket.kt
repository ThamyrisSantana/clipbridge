package dev.clipbridge.net

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.net.HttpURLConnection

sealed interface SocketEvent {
    data class Opened(val socket: WebSocket) : SocketEvent

    class TextFrame(val text: String) : SocketEvent

    class BinaryFrame(val bytes: ByteArray) : SocketEvent

    /** The PC refused the token: it was paired again, with another phone or a new code. */
    data object Rejected : SocketEvent
}

/** One WebSocket connection to the PC as a flow of events; the flow completes when the connection ends. */
fun OkHttpClient.pcSocketEvents(host: String, port: Int, token: String): Flow<SocketEvent> = callbackFlow {
    val request = Request.Builder()
        .url("wss://$host:$port$PATH")
        .header("Authorization", "Bearer $token")
        .build()
    val socket = newWebSocket(
        request,
        object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                trySend(SocketEvent.Opened(webSocket))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                trySend(SocketEvent.TextFrame(text))
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                trySend(SocketEvent.BinaryFrame(bytes.toByteArray()))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(NORMAL_CLOSURE, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                channel.close()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (response?.code == HttpURLConnection.HTTP_UNAUTHORIZED) trySend(SocketEvent.Rejected)
                channel.close()
            }
        },
    )
    awaitClose { socket.cancel() }
}

private const val PATH = "/v1/ws"
private const val NORMAL_CLOSURE = 1000
