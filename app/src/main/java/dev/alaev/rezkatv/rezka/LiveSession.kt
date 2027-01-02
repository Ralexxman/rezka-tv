package dev.alaev.rezkatv.rezka

data class LiveSession(val id: String, val url: String, val refreshAfterMs: Long, val lifetimeMs: Long)
