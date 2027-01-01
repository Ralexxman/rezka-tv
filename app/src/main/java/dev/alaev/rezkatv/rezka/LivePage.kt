package dev.alaev.rezkatv.rezka

import android.app.Activity
import android.view.View
import android.widget.TextView
import androidx.leanback.widget.HorizontalGridView
import dev.alaev.rezkatv.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LivePage(
    activity: Activity,
    private val client: RezkaClient,
    private val scope: CoroutineScope,
    private val loader: Loader,
) {
    private val page: View = activity.findViewById(R.id.live_page)
    private val list: HorizontalGridView = activity.findViewById(R.id.live_channels)
    private val status: TextView = activity.findViewById(R.id.live_status)
    private val retry: TextView = activity.findViewById(R.id.live_retry)

    private var channels: List<LiveChannel> = emptyList()
    private var selected = 0
    private val schedule = LiveSchedulePanel(
        activity.findViewById(R.id.live_schedule),
        scope,
        { id -> loader.quietly { client.liveSchedule(id) } },
        ::onScheduleLoaded,
        { replayAtMs -> activity.openLive(channels[selected], replayAtMs) },
    )

    private var loadJob: Job? = null
    private var selectJob: Job? = null
    private var focusOnLoad = false

    val isVisible get() = page.visibility == View.VISIBLE

    init {
        list.pinFocusToStart(list.paddingStart)
        list.itemAnimator = null
        retry.setOnClickListener {
            focusOnLoad = true
            if (channels.isEmpty()) load() else openSchedule()
        }
    }

    fun show() {
        page.visibility = View.VISIBLE
        if (loadJob?.isActive != true) load()
    }

    fun pause() {
        loadJob?.cancel()
        selectJob?.cancel()
        schedule.stop()
    }

    fun hide() {
        pause()
        page.visibility = View.GONE
        focusOnLoad = false
        schedule.clear()
    }

    fun focus() {
        focusOnLoad = !schedule.isLoaded && retry.visibility != View.VISIBLE
        when {
            schedule.isLoaded -> schedule.focus()
            !focusOnLoad -> retry.requestFocus()
        }
    }

    private fun load() {
        if (channels.isEmpty()) showState(R.string.loading)
        loadJob = scope.launch {
            val loaded = loader.quietly { client.liveChannels() }
            when {
                loaded == null && channels.isNotEmpty() -> openSchedule()

                loaded == null -> showState(R.string.load_failed, R.string.live_retry)

                loaded.isEmpty() -> {
                    channels = emptyList()
                    list.adapter = null
                    list.visibility = View.GONE
                    schedule.clear()
                    showState(R.string.live_empty, R.string.live_refresh)
                }

                else -> showChannels(loaded)
            }
        }
    }

    private fun showState(message: Int, button: Int = 0) {
        status.setText(message)
        status.visibility = View.VISIBLE
        retry.visibility = if (button != 0) View.VISIBLE else View.GONE
        if (button != 0) retry.setText(button)
        if (focusOnLoad && button != 0) focus()
    }

    private fun showChannels(loaded: List<LiveChannel>) {
        list.visibility = View.VISIBLE
        if (loaded.map { it.id to it.name } != channels.map { it.id to it.name }) {
            val hadFocus = list.hasFocus()
            selected = loaded.indexOfFirst { it.id == channels.getOrNull(selected)?.id }.coerceAtLeast(0)
            val names = loaded.map { it.name }
            list.adapter = ChipAdapter(names, selected, R.layout.item_chip, ::onChannelFocused, ::onChannelClicked)
            list.selectedPosition = selected
            if (hadFocus) list.requestFocus()
        }
        channels = loaded
        openSchedule()
    }

    private fun onChannelFocused(position: Int) {
        selectJob?.cancel()
        if (position == selected) return
        focusOnLoad = false
        selectJob = scope.launch {
            delay(SELECT_DELAY_MS)
            openSchedule(position)
        }
    }

    private fun onChannelClicked(position: Int) {
        selectJob?.cancel()
        if (position != selected) openSchedule(position)
        focus()
    }

    private fun openSchedule(position: Int = selected) {
        if (position !in channels.indices) return
        selected = position
        (list.adapter as? ChipAdapter)?.activate(position)
        schedule.open(channels[position].id)
        if (!schedule.isLoaded) showState(R.string.loading)
    }

    private fun onScheduleLoaded(programs: List<LiveProgram>?) {
        when {
            programs == null -> showState(R.string.load_failed, R.string.live_retry)

            programs.isEmpty() -> showState(R.string.live_schedule_empty, R.string.live_refresh)

            else -> {
                val hadFocus = retry.hasFocus()
                status.visibility = View.GONE
                retry.visibility = View.GONE
                if (focusOnLoad || hadFocus) focus()
            }
        }
    }

    private companion object {
        const val SELECT_DELAY_MS = 150L
    }
}
