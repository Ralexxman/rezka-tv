package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.nullValue
import org.json.JSONObject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException

class LiveChatParserTest {

    private fun page() =
        requireNotNull(javaClass.getResource("/rezka/live_channel.html")) { "missing channel fixture" }.readText()

    @Test
    fun readsChatEventFromChannelPage() {
        val event = LiveChatParser.event(page())
        val expected = "17-0-0000000000000"
        assertThat("номер чата берётся со страницы канала", event, equalTo(expected))
    }

    @Test
    fun readsAddressAndKeyFromTicket() {
        val ticket = LiveChatParser.ticket("""{"event":"1","url":"wss://chat.test/ws","token":"fake"}""")
        val expected = ChatTicket("wss://chat.test/ws", "fake")
        assertThat("билет содержит адрес и ключ", ticket, equalTo(expected))
    }

    @Test
    fun reportsUnreadableTicketAsNetworkFailure() {
        val failure = assertThrows<IOException> { LiveChatParser.ticket("<html>") }
        val expected = "chat: unreadable ticket"
        assertThat("непонятный билет не роняет приложение", failure.message, equalTo(expected))
    }

    @Test
    fun rejectsUnencryptedChatAddress() {
        val json = """{"url":"ws://chat.test/ws","token":"fake"}"""
        val failure = assertThrows<IOException> { LiveChatParser.ticket(json) }
        val expected = "chat: insecure address"
        assertThat("ключ не уходит без шифрования", failure.message, equalTo(expected))
    }

    @Test
    fun unpacksBatchOfEvents() {
        val events = LiveChatParser.events("""{"type":"batch","events":[{"type":"renew"},{"type":"state"}]}""")
        val expected = listOf("renew", "state")
        val types = events.map { it.getString("type") }
        assertThat("пачка разобрана по событиям", types, equalTo(expected))
    }

    @Test
    fun asksForPolicyWhenSiteRequiresIt() {
        val failure = HttpStatusException(503, "ticket/", """{"error":"POLICY_UNAVAILABLE"}""")
        val needed = LiveChatParser.needsPolicy(failure)
        val expected = true
        assertThat("сайт просит сначала правила чата", needed, equalTo(expected))
    }

    @Test
    fun turnsRefusalIntoCloseEvent() {
        val event = JSONObject(requireNotNull(LiveChatParser.closing(4003, "BANNED")))
        val expected = "BANNED"
        val code = event.getString("code")
        assertThat("причина отказа дошла до чата", code, equalTo(expected))
    }

    @Test
    fun treatsOrdinaryCloseAsBrokenConnection() {
        val event = LiveChatParser.closing(1006, "lost")
        assertThat("обычный обрыв не завершает чат", event, nullValue())
    }
}
