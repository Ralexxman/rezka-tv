package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class LiveRenewalTest {

    private fun session() = LiveSession("id", "https://new.cdn.test/hls/200/newSig/tv-1/master.m3u8", 600_000, 900_000)

    @Test
    fun renewsAtTimeGivenBySite() {
        val expected = 600_000L
        val actual = LiveRenewal.delayMs(session(), failed = false)
        assertThat("срок обновления берётся из ответа сайта", actual, equalTo(expected))
    }

    @Test
    fun retriesSoonAfterFailure() {
        val expected = 15_000L
        val actual = LiveRenewal.delayMs(session(), failed = true)
        assertThat("после сбоя обновление повторяется раньше", actual, equalTo(expected))
    }

    @Test
    fun limitsTooFrequentRenewal() {
        val expected = 15_000L
        val actual = LiveRenewal.delayMs(session().copy(refreshAfterMs = 0), failed = false)
        assertThat("нулевой срок не превращается в поток запросов", actual, equalTo(expected))
    }

    @Test
    fun keepsSessionBeforeExpiry() {
        val expected = false
        val actual = LiveRenewal.isExpired(session(), 899_999)
        assertThat("до истечения сеанс обновляется, а не создаётся", actual, equalTo(expected))
    }

    @Test
    fun expiresSessionAtItsLifetime() {
        val expected = true
        val actual = LiveRenewal.isExpired(session(), 900_000)
        assertThat("по истечении нужен новый сеанс", actual, equalTo(expected))
    }

    @Test
    fun treatsClientErrorAsLostSession() {
        val expected = true
        val actual = LiveRenewal.isGone(403)
        assertThat("отказ сайта означает, что сеанса больше нет", actual, equalTo(expected))
    }

    @Test
    fun treatsServerErrorAsTemporary() {
        val expected = false
        val actual = LiveRenewal.isGone(502)
        assertThat("сбой сервера не отменяет сеанс", actual, equalTo(expected))
    }

    @Test
    fun putsNewSignatureIntoSegmentLink() {
        val expected = "https://new.cdn.test/hls/200/newSig/tv-1/240p/5.ts?sha256=aa"
        val actual = LiveRenewal.sign("https://old.cdn.test/hls/100/oldSig/tv-1/240p/5.ts?sha256=aa", session())
        assertThat("меняется только подписанное начало адреса", actual, equalTo(expected))
    }

    @Test
    fun leavesForeignLinkUntouched() {
        val expected = "https://other.test/video.ts"
        val actual = LiveRenewal.sign("https://other.test/video.ts", session())
        assertThat("чужой адрес не подписывается", actual, equalTo(expected))
    }
}
