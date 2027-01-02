package dev.alaev.rezkatv.rezka

import org.json.JSONObject
import java.io.IOException

object LiveSessionParser {

    private val CSRF = Regex("""data-csrf="([^"]+)"""")

    fun csrf(html: String): String =
        CSRF.find(html)?.groupValues?.get(1) ?: throw IOException("live: no csrf on channel page")

    fun session(json: String): LiveSession {
        val answer = JSONObject(json)
        return LiveSession(answer.getString("session_id"), answer.getString("hls_url"))
    }
}
