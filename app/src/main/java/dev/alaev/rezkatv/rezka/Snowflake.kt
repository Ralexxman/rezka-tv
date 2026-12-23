package dev.alaev.rezkatv.rezka

import kotlin.math.sin
import kotlin.random.Random

class Snowflake(random: Random) {

    private val nearness = random.nextFloat().let { it * it }
    private val startX = random.nextFloat()
    private val startY = random.nextFloat()
    private val phase = random.nextFloat() * FULL_TURN
    private val spin = random.nextFloat() * 2 * MAX_SPIN - MAX_SPIN

    val radius = between(1.2f, 11f)
    val alpha = between(0.35f, 0.85f)
    val isCrystal = radius > CRYSTAL_RADIUS
    private val speed = between(16f, 46f)
    private val sway = between(5f, 22f)

    fun x(seconds: Float, width: Float) = startX * width + sway * sin(phase + seconds * SWAY_SPEED)

    fun y(seconds: Float, height: Float): Float {
        val path = height + 2 * radius
        return (startY * path + speed * seconds) % path - radius
    }

    fun rotation(seconds: Float) = phase * DEGREES_IN_RADIAN + spin * seconds

    private fun between(far: Float, near: Float) = far + (near - far) * nearness

    private companion object {
        const val FULL_TURN = 6.2832f
        const val DEGREES_IN_RADIAN = 57.2958f
        const val MAX_SPIN = 24f
        const val SWAY_SPEED = 0.6f
        const val CRYSTAL_RADIUS = 3.5f
    }
}
