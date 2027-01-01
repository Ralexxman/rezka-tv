package dev.alaev.rezkatv.rezka

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

object LiveSessionParser {

    private const val SECOND_MS = 1_000L
    private val CSRF = Regex("""data-csrf="([^"]+)"""")

    fun csrf(html: String): String =
        CSRF.find(html)?.groupValues?.get(1) ?: throw IOException("live: no csrf on channel page")

    fun session(json: String): LiveSession = try {
        val answer = JSONObject(json)
        LiveSession(
            id = answer.getString("session_id"),
            url = answer.getString("hls_url"),
            refreshAfterMs = answer.getLong("refresh_after_seconds") * SECOND_MS,
            lifetimeMs = (answer.getLong("expires_at") - answer.getLong("server_time")) * SECOND_MS,
        )
    } catch (e: JSONException) {
        throw IOException("live: unreadable session answer", e)
    }

    fun refusal(failure: HttpStatusException): IOException = try {
        LiveRefusedException(JSONObject(failure.body).getString("message"))
    } catch (_: JSONException) {
        failure
    }
}
