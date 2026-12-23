package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.closeTo
import org.hamcrest.Matchers.everyItem
import org.hamcrest.Matchers.greaterThan
import org.junit.jupiter.api.Test
import kotlin.random.Random

class SnowflakeTest {

    @Test
    fun movesDownwardsWithTime() {
        val flake = Snowflake(Random(7))
        val start = flake.y(0f, 540f)
        val later = flake.y(1f, 540f)
        assertThat("снежинка опускается", later, greaterThan(start))
    }

    @Test
    fun returnsToTopAfterLeavingScreen() {
        val flake = Snowflake(Random(7))
        val heights = (0..600).map { flake.y(it.toFloat(), 540f).toDouble() }
        val middle = 270.0
        val reach = middle + flake.radius
        assertThat("за десять минут снежинка не покидает экран", heights, everyItem(closeTo(middle, reach)))
    }
}
