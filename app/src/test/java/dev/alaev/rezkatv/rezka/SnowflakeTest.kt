package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.closeTo
import org.hamcrest.Matchers.everyItem
import org.hamcrest.Matchers.greaterThan
import org.junit.jupiter.api.Test
import kotlin.random.Random

class SnowflakeTest {

    private val flakes = List(100) { Snowflake(Random(it)) }

    @Test
    fun fallsDown() {
        val falls = flakes.map { it.y(0.01f, HEIGHT) - it.y(0f, HEIGHT) }
        assertThat("за мгновение каждая снежинка опускается", falls, everyItem(greaterThan(0f)))
    }

    @Test
    fun returnsToTopAfterLeavingScreen() {
        val middle = (HEIGHT / 2).toDouble()
        val heights = flakes.flatMap { flake -> (0..600).map { flake.y(it.toFloat(), HEIGHT).toDouble() } }
        assertThat("за десять минут снег не уходит с экрана", heights, everyItem(closeTo(middle, middle + MAX_RADIUS)))
    }

    private companion object {
        const val HEIGHT = 540f
        const val MAX_RADIUS = 11.0
    }
}
