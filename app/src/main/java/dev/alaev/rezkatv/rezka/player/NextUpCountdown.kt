package dev.alaev.rezkatv.rezka.player

object NextUpCountdown {

    const val SHOW_BEFORE_END_MS = 20_000L

    private const val FULL = 1000
    private const val SECOND_MS = 1000L

    fun seconds(remainingMs: Long): Int = ((remainingMs.coerceAtLeast(0) + SECOND_MS - 1) / SECOND_MS).toInt()

    fun progress(remainingMs: Long): Int = (FULL - remainingMs * FULL / SHOW_BEFORE_END_MS).toInt().coerceIn(0, FULL)
}
