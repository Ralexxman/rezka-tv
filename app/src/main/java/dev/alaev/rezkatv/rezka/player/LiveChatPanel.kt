package dev.alaev.rezkatv.rezka.player

import android.app.Activity
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.View
import android.widget.TextView
import dev.alaev.rezkatv.R
import dev.alaev.rezkatv.rezka.ChatLog
import dev.alaev.rezkatv.rezka.ChatMessage
import dev.alaev.rezkatv.rezka.LiveChat
import dev.alaev.rezkatv.rezka.Settings
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class LiveChatPanel(activity: Activity, private val settings: Settings) {

    private val strip: View = activity.findViewById(R.id.live_chat)
    private val pin: TextView = activity.findViewById(R.id.live_chat_pin)
    private val messages: TextView = activity.findViewById(R.id.live_chat_messages)
    private val isOn = MutableStateFlow(settings.liveChat)

    init {
        activity.findViewById<View>(R.id.live_chat_button).setOnClickListener { toggle() }
    }

    suspend fun follow(positionMs: () -> Long?, chat: ((ChatLog) -> Unit) -> LiveChat) = isOn.collectLatest { on ->
        if (on) show(positionMs, chat)
    }

    private suspend fun show(positionMs: () -> Long?, chat: ((ChatLog) -> Unit) -> LiveChat) = coroutineScope {
        var log = ChatLog()
        messages.text = ""
        strip.visibility = View.VISIBLE
        try {
            launch { chat { log = it }.run() }
            var shown = emptyList<ChatMessage>()
            while (true) {
                val next = positionMs()?.let(log::visible).orEmpty()
                if (next != shown) messages.text = styled(next)
                shown = next
                showPin(log.pin)
                messages.bringPointIntoView(messages.length())
                delay(TICK_MS)
            }
        } finally {
            strip.visibility = View.GONE
        }
    }

    private fun showPin(text: String) {
        if (!pin.text.contentEquals(text)) pin.text = text
        pin.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun toggle() {
        settings.setLiveChat(!isOn.value)
        isOn.value = !isOn.value
    }

    private fun styled(messages: List<ChatMessage>): CharSequence {
        val text = SpannableStringBuilder()
        for (message in messages) {
            if (text.isNotEmpty()) text.append("\n")
            text.append(message.name, StyleSpan(Typeface.BOLD), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.append("  ").append(message.text)
        }
        return text
    }

    private companion object {
        const val TICK_MS = 500L
    }
}
