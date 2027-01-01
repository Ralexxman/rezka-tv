package dev.alaev.rezkatv.rezka

object ChatRetry {

    private const val FIRST_MS = 1_000L
    private const val LONGEST_MS = 30_000L
    private const val LAST_DOUBLING = 5
    private const val LEAST_SHARE = 0.5

    fun delayMs(attempt: Int, spread: Double): Long {
        val base = (FIRST_MS shl attempt.coerceAtMost(LAST_DOUBLING)).coerceAtMost(LONGEST_MS)
        return (base * (LEAST_SHARE + spread)).toLong()
    }
}
