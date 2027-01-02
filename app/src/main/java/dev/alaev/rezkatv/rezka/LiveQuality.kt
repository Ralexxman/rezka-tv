package dev.alaev.rezkatv.rezka

import kotlin.math.roundToInt

object LiveQuality {

    private const val LINES_PER_COLUMN = 9.0 / 16
    private val SERVED = Regex("[?&]available=([0-9,]+)")

    fun of(width: Int, height: Int): Int = maxOf(height, (width * LINES_PER_COLUMN).roundToInt())

    fun choices(declared: List<Int>, segmentUrl: String): List<Int> {
        val served = SERVED.find(segmentUrl)?.groupValues?.last()?.split(',')?.mapNotNull { it.toIntOrNull() }
        val real = if (served == null) declared else declared.filter { it in served }
        return real.distinct().sortedDescending()
    }
}
