package dev.alaev.rezkatv.rezka

object LiveRenewal {

    private const val RETRY_MS = 15_000L
    private val CLIENT_ERRORS = 400..499
    private val SIGNED_PREFIX = Regex("""^https?://[^/]+/hls/[^/]+/[^/]+(?=/)""")

    fun delayMs(session: LiveSession, failed: Boolean): Long =
        if (failed) RETRY_MS else session.refreshAfterMs.coerceAtLeast(RETRY_MS)

    fun isExpired(session: LiveSession, ageMs: Long): Boolean = ageMs >= session.lifetimeMs

    fun isGone(status: Int): Boolean = status in CLIENT_ERRORS

    fun sign(url: String, session: LiveSession): String {
        val prefix = SIGNED_PREFIX.find(session.url)?.value ?: return url
        return SIGNED_PREFIX.replace(url) { prefix }
    }
}
