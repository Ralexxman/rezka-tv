package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class ChatRetryTest {

    @Test
    fun doublesDelayAfterEachFailure() {
        val expected = listOf(1_000L, 2_000L, 4_000L)
        val delays = List(3) { ChatRetry.delayMs(it, 0.5) }
        assertThat("пауза растёт вдвое", delays, equalTo(expected))
    }

    @Test
    fun keepsDelayWithinHalfMinute() {
        val expected = 30_000L
        val delay = ChatRetry.delayMs(1_000, 0.5)
        assertThat("пауза не растёт бесконечно", delay, equalTo(expected))
    }
}
