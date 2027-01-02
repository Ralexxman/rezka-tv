package dev.alaev.rezkatv.rezka

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import org.java_websocket.client.WebSocketClient
import org.java_websocket.exceptions.WebsocketNotConnectedException
import org.java_websocket.handshake.ServerHandshake
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException

class ChatWebSocket private constructor(address: URI, origin: String) : ChatSocket {

    private val incoming = Channel<String>(Channel.UNLIMITED)
    private val opened = CompletableDeferred<Unit>()

    private val client = object : WebSocketClient(
        address,
        mapOf("Origin" to origin, "User-Agent" to RezkaClient.USER_AGENT),
    ) {
        override fun onOpen(handshake: ServerHandshake) {
            opened.complete(Unit)
        }

        override fun onMessage(message: String) {
            incoming.trySend(message)
        }

        override fun onClose(code: Int, reason: String, remote: Boolean) {
            LiveChatParser.closing(code, reason)?.let(incoming::trySend)
            incoming.close()
            opened.completeExceptionally(IOException("chat: closed with $code"))
        }

        override fun onError(e: Exception) {
            opened.completeExceptionally(IOException("chat: connection failed", e))
        }
    }

    override fun send(text: String) = try {
        client.send(text)
    } catch (e: WebsocketNotConnectedException) {
        throw IOException("chat: connection lost", e)
    }

    override suspend fun receive(): String? = incoming.receiveCatching().getOrNull()

    override fun close() = client.close()

    companion object {

        suspend fun connect(url: String, origin: String): ChatSocket {
            val socket = ChatWebSocket(address(url), origin)
            var isOpen = false
            try {
                socket.client.connect()
                socket.opened.await()
                isOpen = true
            } finally {
                if (!isOpen) socket.close()
            }
            return socket
        }

        private fun address(url: String): URI = try {
            URI(url)
        } catch (e: URISyntaxException) {
            throw IOException("chat: bad address", e)
        }
    }
}
