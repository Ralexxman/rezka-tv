package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class LiveQualityTest {

    private fun segment() = requireNotNull(javaClass.getResource("/rezka/live_media_live.m3u8"))
        .readText().lines().first { it.contains(".ts?") }

    @Test
    fun offersOnlyServedQualities() {
        val expected = listOf(1080, 720, 480, 360, 240)
        val actual = LiveQuality.choices(listOf(240, 360, 480, 720, 1080, 1440, 2160), segment())
        assertThat("объявленные 1440p и 2160p канал не отдаёт", actual, equalTo(expected))
    }

    @Test
    fun offersDeclaredQualitiesWhenSiteIsSilent() {
        val expected = listOf(720, 480)
        val actual = LiveQuality.choices(listOf(480, 720), "17438.ts?sha256=00")
        assertThat("без списка в ссылке остаются объявленные качества", actual, equalTo(expected))
    }

    @Test
    fun namesWideScreenFrameByItsWidth() {
        val expected = 1080
        val actual = LiveQuality.of(1920, 1032)
        assertThat("обрезанный по высоте кадр остаётся 1080p", actual, equalTo(expected))
    }

    @Test
    fun roundsWidthToUsualQuality() {
        val expected = 480
        val actual = LiveQuality.of(854, 460)
        assertThat("ширина 854 означает 480p", actual, equalTo(expected))
    }

    @Test
    fun namesNarrowFrameByItsHeight() {
        val expected = 1080
        val actual = LiveQuality.of(1440, 1080)
        assertThat("кадр 4:3 называется по высоте", actual, equalTo(expected))
    }
}
