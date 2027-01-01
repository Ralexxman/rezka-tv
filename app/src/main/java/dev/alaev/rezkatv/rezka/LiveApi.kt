package dev.alaev.rezkatv.rezka

import org.json.JSONObject

class LiveApi(private val client: RezkaClient, private val channelId: String, private val mode: LiveMode) {

    fun open(): LiveBroadcast {
        val page = client.livePage(channelId)
        val csrf = LiveSessionParser.csrf(page)
        return LiveBroadcast(csrf, start(csrf), RezkaParser.liveSchedule(page))
    }

    fun programs(): List<LiveProgram> = client.liveSchedule(channelId)

    fun refresh(broadcast: LiveBroadcast, number: Int): LiveBroadcast {
        val params = arrayOf("session_id" to broadcast.session.id, "telemetry" to telemetry(number))
        return broadcast.copy(session = LiveSessionParser.session(send("play_refresh", broadcast.csrf, *params)))
    }

    fun close(broadcast: LiveBroadcast) {
        send("play_stop", broadcast.csrf, "session_id" to broadcast.session.id)
    }

    private fun start(csrf: String): LiveSession = try {
        LiveSessionParser.session(send("play_create", csrf, "mode" to mode.id))
    } catch (e: HttpStatusException) {
        throw LiveSessionParser.refusal(e)
    }

    private fun send(action: String, csrf: String, vararg extra: Pair<String, String>) =
        client.livePost(channelId, listOf("action" to action, "channel" to channelId, "csrf" to csrf, *extra))

    private fun telemetry(number: Int) = JSONObject(TELEMETRY.associateWith { 0 } + ("seq" to number)).toString()

    private companion object {
        val TELEMETRY =
            listOf("http_bytes", "p2p_download_bytes", "p2p_upload_bytes", "play_seconds", "stall_ms", "errors")
    }
}
