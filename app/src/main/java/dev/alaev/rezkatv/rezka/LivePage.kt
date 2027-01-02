package dev.alaev.rezkatv.rezka

import android.app.Activity
import android.view.View
import android.widget.TextView
import androidx.leanback.widget.HorizontalGridView
import dev.alaev.rezkatv.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class LivePage(
    private val activity: Activity,
    private val client: RezkaClient,
    private val scope: CoroutineScope,
    private val loader: Loader,
) {
    private val page: View = activity.findViewById(R.id.live_page)
    private val list: HorizontalGridView = activity.findViewById(R.id.live_channels)
    private val info: TextView = activity.findViewById(R.id.live_info)
    private val status: TextView = activity.findViewById(R.id.live_status)
    private val retry: TextView = activity.findViewById(R.id.live_retry)

    private var channels: List<LiveChannel> = emptyList()
    private var selected = 0
    private var loadJob: Job? = null
    private var focusOnLoad = false

    val isVisible get() = page.visibility == View.VISIBLE

    init {
        list.pinFocusToStart(list.paddingStart)
        retry.setOnClickListener { load(refocus = true) }
    }

    fun show() {
        page.visibility = View.VISIBLE
        if (loadJob?.isActive != true) load()
    }

    fun hide() {
        page.visibility = View.GONE
        focusOnLoad = false
        loadJob?.cancel()
    }

    fun focus() {
        val target = list.takeIf { channels.isNotEmpty() } ?: retry.takeIf { it.visibility == View.VISIBLE }
        focusOnLoad = target == null
        target?.requestFocus()
    }

    private fun load(refocus: Boolean = false) {
        if (refocus) focusOnLoad = true
        loadJob?.cancel()
        if (channels.isEmpty()) showState(R.string.loading)
        loadJob = scope.launch {
            val loaded = loader.quietly { client.liveChannels() }
            when {
                loaded == null -> if (channels.isEmpty()) showState(R.string.load_failed, R.string.live_retry)
                loaded.isEmpty() -> showState(R.string.live_empty, R.string.live_refresh)
                else -> showChannels(loaded)
            }
            if (focusOnLoad && isVisible) focus()
        }
    }

    private fun showState(message: Int, button: Int = 0) {
        channels = emptyList()
        list.adapter = null
        list.visibility = View.GONE
        info.text = ""
        status.setText(message)
        status.visibility = View.VISIBLE
        retry.visibility = if (button != 0) View.VISIBLE else View.GONE
        if (button != 0) retry.setText(button)
    }

    private fun showChannels(loaded: List<LiveChannel>) {
        status.visibility = View.GONE
        retry.visibility = View.GONE
        list.visibility = View.VISIBLE
        if (loaded == channels) return
        val hadFocus = list.hasFocus()
        selected = loaded.indexOfFirst { it.id == channels.getOrNull(selected)?.id }.coerceAtLeast(0)
        channels = loaded
        list.adapter = ChipAdapter(loaded.map { it.name }, selected, R.layout.item_chip, ::showChannel, ::selectChannel)
        list.selectedPosition = selected
        showChannel(selected)
        if (hadFocus) list.requestFocus()
    }

    private fun selectChannel(position: Int) {
        if (position !in channels.indices) return
        selected = position
        (list.adapter as? ChipAdapter)?.activate(position)
        showChannel(position)
    }

    private fun showChannel(position: Int) {
        val c = channels.getOrNull(position) ?: return
        val now = c.title.takeIf { it.isNotEmpty() }?.let { activity.getString(R.string.live_now, it) }
        val next = c.nextTitle.takeIf { it.isNotEmpty() }?.let { activity.getString(R.string.live_next, it) }
        info.text = listOfNotNull(now, next).ifEmpty { listOf(c.name) }.joinToString("  ·  ")
    }
}
