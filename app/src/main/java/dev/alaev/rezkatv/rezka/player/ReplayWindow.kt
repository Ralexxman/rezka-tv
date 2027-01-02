package dev.alaev.rezkatv.rezka.player

data class ReplayWindow(val startMs: Long, val durationMs: Long) {

    fun positionOf(timeMs: Long): Long? = (timeMs - startMs).takeIf { it in 0 until durationMs }

    fun clamp(timeMs: Long): Long {
        val first = startMs + EDGE_MS
        return timeMs.coerceIn(first, (startMs + durationMs - EDGE_MS).coerceAtLeast(first))
    }

    private companion object {
        const val EDGE_MS = 30_000L
    }
}
