package dev.alaev.rezkatv.rezka

import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.IOException
import kotlin.random.Random

class LiveChat(
    private val ticket: suspend () -> ChatTicket,
    private val connect: suspend (String) -> ChatSocket,
    private val pause: suspend (Long) -> Unit = ::delay,
    private val answerMs: Long = ANSWER_MS,
    private val onChange: (ChatLog) -> Unit,
) {

    private var log = ChatLog()
    private var attempt = 0
    private var isAnswerDue = true

    suspend fun run() {
        while (isInterrupted()) pause(ChatRetry.delayMs(attempt++, Random.nextDouble()))
    }

    private suspend fun isInterrupted(): Boolean = try {
        val pass = ticket()
        open(pass.url).use { listen(it, pass) }
    } catch (e: IOException) {
        Log.w(TAG, "chat interrupted", e)
        true
    }

    private suspend fun open(url: String): ChatSocket =
        withTimeoutOrNull(answerMs) { connect(url) } ?: throw IOException("chat: connection timed out")

    private suspend fun listen(socket: ChatSocket, pass: ChatTicket): Boolean {
        authorize(socket, pass)
        while (true) {
            val text = nextText(socket) ?: return true
            for (event in LiveChatParser.events(text)) {
                when (event.optString("type")) {
                    "welcome" -> attempt = 0
                    "renew" -> authorize(socket, ticket())
                    "close" -> return event.optString("code") == "REAUTH"
                }
                if (event.optString("type") in ANSWERS) isAnswerDue = false
                log = log.with(event)
            }
            onChange(log)
        }
    }

    private suspend fun nextText(socket: ChatSocket): String? =
        if (isAnswerDue) withTimeoutOrNull(answerMs) { socket.receive() } else socket.receive()

    private fun authorize(socket: ChatSocket, pass: ChatTicket) {
        isAnswerDue = true
        socket.send(JSONObject().put("type", "auth").put("token", pass.token).toString())
    }

    private companion object {
        const val TAG = "RezkaTv"
        const val ANSWER_MS = 15_000L
        val ANSWERS = setOf("welcome", "renewed")
    }
}
