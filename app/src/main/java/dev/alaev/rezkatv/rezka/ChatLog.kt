package dev.alaev.rezkatv.rezka

import org.json.JSONArray
import org.json.JSONObject

data class ChatLog(
    val messages: List<ChatMessage> = emptyList(),
    val pin: String = "",
    private val limit: Int = DEFAULT_LIMIT,
) {

    fun with(event: JSONObject): ChatLog = when (event.optString("type")) {
        "welcome" -> welcomed(event)
        "batch" -> objects(event.optJSONArray("events")).fold(this) { log, nested -> log.with(nested) }
        "message" -> added(event)
        "delete" -> copy(messages = messages.filter { it.id != event.optString("id") })
        "pin" -> copy(pin = text(event, "text"))
        "state" -> limited(event)
        else -> this
    }

    fun visible(positionMs: Long): List<ChatMessage> = messages.filter { it.mediaMs <= positionMs }.takeLast(SHOWN)

    private fun welcomed(event: JSONObject): ChatLog {
        val empty = ChatLog(pin = text(event, "pin")).limited(event.optJSONObject("state"))
        return objects(event.optJSONArray("messages")).fold(empty) { log, message -> log.added(message) }
    }

    private fun added(event: JSONObject): ChatLog {
        val id = event.optString("id")
        if (id.isEmpty() || messages.any { it.id == id }) return this
        val name = if (event.optBoolean("site_admin")) ADMIN_NAME else event.optString("name")
        val message = ChatMessage(id, name, event.optString("text"), event.optLong("media_ms"))
        return copy(messages = (messages + message).takeLast(limit))
    }

    private fun limited(state: JSONObject?): ChatLog {
        val sent = state?.optInt("history_limit") ?: 0
        return if (sent in 1..MAX_LIMIT) copy(messages = messages.takeLast(sent), limit = sent) else this
    }

    private fun text(event: JSONObject, key: String): String = if (event.isNull(key)) "" else event.optString(key)

    private fun objects(array: JSONArray?): List<JSONObject> =
        if (array == null) emptyList() else (0 until array.length()).mapNotNull(array::optJSONObject)

    private companion object {
        const val ADMIN_NAME = "Администрация"
        const val DEFAULT_LIMIT = 100
        const val MAX_LIMIT = 200
        const val SHOWN = 30
    }
}
