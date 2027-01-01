package dev.alaev.rezkatv.rezka

class ChatApi(private val client: RezkaClient, private val channelId: String) {

    fun ticket(): ChatTicket {
        val page = client.livePage(channelId)
        val event = LiveChatParser.event(page)
        val csrf = LiveSessionParser.csrf(page)
        return try {
            LiveChatParser.ticket(client.liveChatTicket(channelId, event, csrf))
        } catch (e: HttpStatusException) {
            if (!LiveChatParser.needsPolicy(e)) throw e
            client.livePost(channelId, listOf("action" to "chat_policy3171", "csrf" to csrf))
            LiveChatParser.ticket(client.liveChatTicket(channelId, event, csrf))
        }
    }
}
