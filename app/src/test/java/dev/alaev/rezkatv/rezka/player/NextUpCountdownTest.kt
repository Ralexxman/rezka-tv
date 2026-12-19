package dev.alaev.rezkatv.rezka.player

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class NextUpCountdownTest {

    @Test
    fun countsDownTheTimeLeftInTheVideo() {
        val actual = NextUpCountdown.seconds(10_000)
        assertThat("за 10 с до конца отсчёт показывает 10 с, а не ноль", actual, equalTo(10))
    }

    @Test
    fun roundsPartialSecondUp() {
        val actual = NextUpCountdown.seconds(400)
        assertThat("пока видео идёт, отсчёт не показывает ноль", actual, equalTo(1))
    }

    @Test
    fun startsWithEmptyBarWhenCardAppears() {
        val actual = NextUpCountdown.progress(NextUpCountdown.SHOW_BEFORE_END_MS)
        assertThat("карточка появляется с пустой полосой", actual, equalTo(0))
    }

    @Test
    fun fillsBarExactlyAtTheEndOfVideo() {
        val actual = NextUpCountdown.progress(0)
        assertThat("полоса заполняется к концу видео", actual, equalTo(1000))
    }

    @Test
    fun keepsBarEmptyDuringHysteresisAboveTheThreshold() {
        val actual = NextUpCountdown.progress(NextUpCountdown.SHOW_BEFORE_END_MS + 3_000)
        assertThat("полоса не уходит в минус", actual, equalTo(0))
    }
}
