package dev.alaev.rezkatv.rezka

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

object LiveSessionParser {

    private val CSRF = Regex("""data-csrf="([^"]+)"""")

    fun csrf(html: String): String =
        CSRF.find(html)?.groupValues?.get(1) ?: throw IOException("live: no csrf on channel page")

    fun session(json: String): LiveSession = try {
        val answer = JSONObject(json)
        LiveSession(answer.getString("session_id"), answer.getString("hls_url"))
    } catch (e: JSONException) {
        throw IOException("live: unreadable session answer", e)
    }

    fun refusal(failure: HttpStatusException): IOException = try {
        LiveRefusedException(JSONObject(failure.body).getString("message"))
    } catch (_: JSONException) {
        failure
    }
}
