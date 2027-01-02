package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.empty
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize
import org.json.JSONObject
import org.junit.jupiter.api.Test

class ChatLogTest {

    private fun events(): List<JSONObject> =
        requireNotNull(javaClass.getResource("/rezka/live_chat.jsonl")) { "missing chat fixture" }
            .readText().lines().filter { it.isNotBlank() }.map(::JSONObject)

    private fun event(type: String) = events().first { it.getString("type") == type }

    private fun message(id: String, mediaMs: Long = 0) =
        JSONObject().put("type", "message").put("id", id).put("text", id).put("media_ms", mediaMs)

    private fun history() = ChatLog().with(event("welcome"))

    private fun ids(log: ChatLog) = log.messages.map { it.id }

    @Test
    fun showsHistoryOnWelcome() {
        val expected = ChatMessage("000000000000000000000002", "test_viewer_2", "С праздником! 🎅", 1_798_732_922_026)
        val second = history().messages[1]
        assertThat("история приходит с приветствием", second, equalTo(expected))
    }

    @Test
    fun replacesMessagesOnRepeatedWelcome() {
        val once = history()
        val log = once.with(message("old")).with(event("welcome"))
        assertThat("новое приветствие заменяет старую историю", log, equalTo(once))
    }

    @Test
    fun appendsNewMessage() {
        val log = history().with(event("message"))
        val expected = "000000000000000000000006"
        assertThat("новое сообщение встаёт последним", ids(log).last(), equalTo(expected))
    }

    @Test
    fun namesSiteAdministration() {
        val log = ChatLog().with(message("a").put("name", "someone").put("site_admin", true))
        val expected = "Администрация"
        assertThat("сообщение сайта подписано администрацией", log.messages.single().name, equalTo(expected))
    }

    @Test
    fun ignoresRepeatedMessage() {
        val log = ChatLog().with(message("a")).with(message("a"))
        val expected = "a"
        assertThat("повтор сообщения не показывается", ids(log), contains(expected))
    }

    @Test
    fun removesDeletedMessage() {
        val log = ChatLog().with(message("000000000000000000000001")).with(event("delete"))
        assertThat("удалённое сообщение исчезает", log.messages, empty())
    }

    @Test
    fun appliesEveryEventOfBatch() {
        val log = ChatLog().with(message("000000000000000000000002")).with(event("batch"))
        val expected = "000000000000000000000007"
        assertThat("пакет добавляет и удаляет сообщения", ids(log), contains(expected))
    }

    @Test
    fun keepsAsManyMessagesAsChatAllows() {
        val state = JSONObject().put("type", "state").put("history_limit", 2)
        val log = listOf("a", "b", "c").fold(ChatLog().with(state)) { log, id -> log.with(message(id)) }
        val expected = listOf("b", "c")
        assertThat("старые сообщения сверх предела уходят", ids(log), equalTo(expected))
    }

    @Test
    fun keepsDefaultLimitWhenSentOneIsInvalid() {
        val state = JSONObject().put("type", "state").put("history_limit", 100_000)
        val log = (1..150).fold(ChatLog().with(state)) { log, id -> log.with(message("$id")) }
        val expected = 100
        assertThat("неверный предел не принимается", log.messages, hasSize(expected))
    }

    @Test
    fun skipsUnknownEvent() {
        val before = history()
        val log = before.with(JSONObject().put("type", "fireworks"))
        assertThat("незнакомое событие ничего не меняет", log, equalTo(before))
    }

    @Test
    fun holdsMessageUntilVideoReachesIt() {
        val log = ChatLog().with(message("a", mediaMs = 10)).with(message("b", mediaMs = 20))
        val shown = log.visible(15).map { it.id }
        val expected = "a"
        assertThat("сообщение ждёт своего места в эфире", shown, contains(expected))
    }

    @Test
    fun showsOnlyLatestMessages() {
        val log = (1..40).fold(ChatLog()) { log, id -> log.with(message("$id", mediaMs = 10)) }
        val shown = log.visible(10).map { it.id }
        val expected = (11..40).map { "$it" }
        assertThat("на экране только последние сообщения", shown, equalTo(expected))
    }

    @Test
    fun hidesMessageDeletedBeforeItsTime() {
        val id = "000000000000000000000001"
        val log = ChatLog().with(message(id, mediaMs = 20)).with(event("delete"))
        val shown = log.visible(30)
        assertThat("удалённое заранее сообщение не появится", shown, empty())
    }

    private fun pin(text: Any) = JSONObject().put("type", "pin").put("text", text)

    @Test
    fun keepsPinnedMessageApart() {
        val log = history().with(pin("С Новым годом!"))
        val expected = "С Новым годом!"
        assertThat("закреплённое сообщение хранится отдельно", log.pin, equalTo(expected))
    }

    @Test
    fun takesPinnedMessageFromWelcome() {
        val log = ChatLog().with(event("welcome").put("pin", "Правила"))
        val expected = "Правила"
        assertThat("закреплённое сообщение приходит с приветствием", log.pin, equalTo(expected))
    }

    @Test
    fun removesPinnedMessageOnNull() {
        val log = ChatLog().with(pin("Правила")).with(pin(JSONObject.NULL))
        val expected = ""
        assertThat("закреплённое сообщение снято", log.pin, equalTo(expected))
    }

    @Test
    fun keepsPinnedMessageWhenLimitChanges() {
        val log = ChatLog().with(pin("Правила")).with(event("state"))
        val expected = "Правила"
        assertThat("смена предела не снимает закреплённое", log.pin, equalTo(expected))
    }
}
