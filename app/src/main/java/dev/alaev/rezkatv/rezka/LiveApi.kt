package dev.alaev.rezkatv.rezka

class LiveApi(private val client: RezkaClient, private val channelId: String) {

    fun open(): LiveBroadcast {
        val page = client.livePage(channelId)
        val csrf = LiveSessionParser.csrf(page)
        return LiveBroadcast(csrf, start(csrf), RezkaParser.liveSchedule(page))
    }

    fun close(broadcast: LiveBroadcast) {
        send("play_stop", broadcast.csrf, "session_id" to broadcast.session.id)
    }

    private fun start(csrf: String): LiveSession = try {
        LiveSessionParser.session(send("play_create", csrf, "mode" to "live"))
    } catch (e: HttpStatusException) {
        throw LiveSessionParser.refusal(e)
    }

    private fun send(action: String, csrf: String, extra: Pair<String, String>) =
        client.livePost(channelId, listOf("action" to action, "channel" to channelId, "csrf" to csrf, extra))
}
