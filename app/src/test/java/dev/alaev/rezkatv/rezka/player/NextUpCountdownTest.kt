package dev.alaev.rezkatv.rezka.player

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class NextUpCountdownTest {

    @Test
    fun countsDownTheTimeLeftInTheVideo() {
        val expected = 10
        val actual = NextUpCountdown.seconds(10_000)
        assertThat("за 10 с до конца отсчёт показывает 10 с, а не ноль", actual, equalTo(expected))
    }

    @Test
    fun roundsPartialSecondUp() {
        val expected = 1
        val actual = NextUpCountdown.seconds(400)
        assertThat("пока видео идёт, отсчёт не показывает ноль", actual, equalTo(expected))
    }

    @Test
    fun startsWithEmptyBarWhenCardAppears() {
        val expected = 0
        val actual = NextUpCountdown.progress(NextUpCountdown.SHOW_BEFORE_END_MS)
        assertThat("карточка появляется с пустой полосой", actual, equalTo(expected))
    }

    @Test
    fun fillsBarExactlyAtTheEndOfVideo() {
        val expected = 1000
        val actual = NextUpCountdown.progress(0)
        assertThat("полоса заполняется к концу видео", actual, equalTo(expected))
    }

    @Test
    fun keepsBarEmptyDuringHysteresisAboveTheThreshold() {
        val expected = 0
        val actual = NextUpCountdown.progress(NextUpCountdown.SHOW_BEFORE_END_MS + 3_000)
        assertThat("полоса не уходит в минус", actual, equalTo(expected))
    }
}
