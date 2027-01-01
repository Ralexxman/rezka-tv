package dev.alaev.rezkatv.rezka

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

object LiveChatParser {

    private val EVENT = Regex("""data-event="([^"]+)"""")

    fun event(html: String): String =
        EVENT.find(html)?.groupValues?.get(1) ?: throw IOException("chat: no event on channel page")

    fun ticket(json: String): ChatTicket = try {
        val answer = JSONObject(json)
        ChatTicket(secure(answer.getString("url")), answer.getString("token"))
    } catch (e: JSONException) {
        throw IOException("chat: unreadable ticket", e)
    }

    private fun secure(url: String): String =
        if (url.startsWith("wss://")) url else throw IOException("chat: insecure address")

    fun message(text: String): JSONObject = try {
        JSONObject(text)
    } catch (e: JSONException) {
        throw IOException("chat: unreadable event", e)
    }

    fun events(text: String): List<JSONObject> {
        val event = message(text)
        val nested = event.optJSONArray("events") ?: return listOf(event)
        return (0 until nested.length()).mapNotNull(nested::optJSONObject)
    }

    fun closing(code: Int, reason: String): String? = if (code != POLICY_CLOSE || reason.isEmpty()) {
        null
    } else {
        JSONObject().put("type", "close").put("code", reason).toString()
    }

    fun needsPolicy(failure: HttpStatusException): Boolean =
        failure.status == UNAVAILABLE && failure.body.contains("POLICY_UNAVAILABLE")

    private const val POLICY_CLOSE = 4003
    private const val UNAVAILABLE = 503
}
