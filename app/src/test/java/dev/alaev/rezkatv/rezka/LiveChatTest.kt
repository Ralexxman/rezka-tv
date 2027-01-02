package dev.alaev.rezkatv.rezka

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test
import java.io.IOException

class LiveChatTest {

    private class FakeSocket(vararg texts: String) : ChatSocket {
        private val incoming = ArrayDeque(texts.toList())
        val sent = mutableListOf<String>()
        override fun send(text: String) {
            sent += text
        }
        override suspend fun receive(): String? = incoming.removeFirstOrNull()
        override fun close() = incoming.clear()
    }

    private fun welcome(id: String) =
        """{"type":"welcome","state":{},"messages":[{"id":"$id","name":"n","text":"t","media_ms":1}]}"""

    private fun close(code: String) = """{"type":"close","code":"$code"}"""

    private fun shown(vararg sockets: FakeSocket): List<List<String>> {
        val queue = ArrayDeque(sockets.toList())
        val logs = mutableListOf<List<String>>()
        val chat = LiveChat(
            ticket = { ChatTicket("wss://chat.test", "fake") },
            connect = { queue.removeFirst() },
            pause = {},
            onChange = { log -> logs += log.messages.map { it.id } },
        )
        runBlocking { chat.run() }
        return logs
    }

    @Test
    fun showsHistoryAfterConnecting() {
        val logs = shown(FakeSocket(welcome("a"), close("ENDED")))
        val expected = listOf(listOf("a"))
        assertThat("видна история", logs, equalTo(expected))
    }

    @Test
    fun returnsAfterBrokenConnection() {
        val logs = shown(FakeSocket(welcome("a")), FakeSocket(welcome("b"), close("ENDED")))
        val expected = listOf(listOf("a"), listOf("b"))
        assertThat("чат подключился снова", logs, equalTo(expected))
    }

    @Test
    fun reconnectsWhenSiteAsksToSignInAgain() {
        val logs = shown(FakeSocket(close("REAUTH")), FakeSocket(welcome("b"), close("ENDED")))
        val expected = listOf(listOf("b"))
        assertThat("чат вошёл заново", logs, equalTo(expected))
    }

    @Test
    fun renewsTicketOverSameConnection() {
        val socket = FakeSocket(welcome("a"), """{"type":"renew"}""", close("ENDED"))
        shown(socket)
        val auth = """{"type":"auth","token":"fake"}"""
        val expected = listOf(auth, auth)
        assertThat("ключ отправлен повторно", socket.sent, equalTo(expected))
    }

    @Test
    fun retriesAfterRefusedTicket() {
        var requests = 0
        val chat = LiveChat(
            ticket = { if (requests++ == 0) throw IOException("fake") else ChatTicket("wss://chat.test", "fake") },
            connect = { FakeSocket(close("ENDED")) },
            pause = {},
            onChange = {},
        )
        runBlocking { chat.run() }
        val expected = 2
        assertThat("ключ запрошен ещё раз", requests, equalTo(expected))
    }

    @Test
    fun retriesAfterHungConnection() {
        var connections = 0
        val chat = LiveChat(
            ticket = { ChatTicket("wss://chat.test", "fake") },
            connect = { if (connections++ == 0) awaitCancellation() else FakeSocket(close("ENDED")) },
            pause = {},
            answerMs = 50,
            onChange = {},
        )
        runBlocking { withTimeoutOrNull(5_000) { chat.run() } }
        val expected = 2
        assertThat("зависшее подключение повторено", connections, equalTo(expected))
    }
}
