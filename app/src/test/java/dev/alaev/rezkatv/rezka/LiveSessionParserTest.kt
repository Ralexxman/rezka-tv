package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.instanceOf
import org.hamcrest.Matchers.sameInstance
import org.junit.jupiter.api.Test
import java.io.IOException

class LiveSessionParserTest {

    private fun fixture(name: String) =
        requireNotNull(javaClass.getResource("/rezka/$name")) { "missing fixture $name" }.readText()

    @Test
    fun readsCsrfFromChannelPage() {
        val expected = "0123456789abcdef0123456789abcdef"
        val csrf = LiveSessionParser.csrf(fixture("live_channel.html"))
        assertThat("ключ запроса берётся со страницы канала", csrf, equalTo(expected))
    }

    @Test
    fun readsSessionFromAnswer() {
        val expected = LiveSession(
            "FakeLiveSessionId00000000000000000000000001",
            "https://live.cdn.test/hls/1798815825/FakeSigLiveCreate00001/tv-94827b74b8b54d85/master.m3u8",
            refreshAfterMs = 600_000,
            lifetimeMs = 900_000,
        )
        val session = LiveSessionParser.session(fixture("live_create_live.json"))
        assertThat("сеанс содержит номер и ссылку на поток", session, equalTo(expected))
    }

    @Test
    fun readsNewLinkFromRefreshAnswer() {
        val expected = "https://live.cdn.test/hls/1798815826/FakeSigLiveRefresh0002/tv-94827b74b8b54d85/master.m3u8"
        val session = LiveSessionParser.session(fixture("live_refresh_live.json"))
        assertThat("обновление приносит новую ссылку", session.url, equalTo(expected))
    }

    @Test
    fun showsSiteMessageOnRefusal() {
        val expected = "Выберите канал из списка."
        val failure = HttpStatusException(400, "live/", fixture("live_create_error.json"))
        val refusal = LiveSessionParser.refusal(failure)
        assertThat("отказ несёт сообщение сайта", refusal.message, equalTo(expected))
    }

    @Test
    fun keepsHttpFailureWithoutSiteMessage() {
        val expected = HttpStatusException(502, "live/", "<html>Bad Gateway</html>")
        val refusal = LiveSessionParser.refusal(expected)
        assertThat("ошибка без сообщения сайта остаётся прежней", refusal, sameInstance(expected))
    }

    @Test
    fun reportsUnreadableSessionAnswerAsNetworkFailure() {
        val expected = IOException::class.java
        val failure = runCatching { LiveSessionParser.session("<html>") }.exceptionOrNull()
        assertThat("ответ не в JSON считается сбоем сети, а не ошибкой приложения", failure, instanceOf(expected))
    }
}
