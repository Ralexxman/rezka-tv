package dev.alaev.rezkatv.rezka.player

import android.app.Activity
import android.text.format.DateUtils
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import dev.alaev.rezkatv.R
import dev.alaev.rezkatv.rezka.LiveProgram
import dev.alaev.rezkatv.rezka.LiveSchedule
import kotlinx.coroutines.delay

class LiveOverlay(private val activity: Activity, channel: String, onAction: () -> Unit) {

    init {
        activity.setContentView(R.layout.activity_live_player)
    }

    private val controls: View = activity.findViewById(R.id.live_controls)
    private val panel: View = activity.findViewById(R.id.live_panel)
    private val strip: View = activity.findViewById(R.id.live_chat)
    private val loading: View = activity.findViewById(R.id.loading)
    private val error: TextView = activity.findViewById(R.id.error)
    private val title: TextView = activity.findViewById(R.id.live_title)
    private val state: TextView = activity.findViewById(R.id.live_state)
    private val progress: ProgressBar = activity.findViewById(R.id.live_progress)
    private val action: TextView = activity.findViewById(R.id.live_action)
    private val chat: View = activity.findViewById(R.id.live_chat_button)
    private val buttons = listOf(action, activity.findViewById(R.id.live_quality), chat)
    private val hide = Runnable {
        leaveButtons()
        controls.animate().alpha(0f)
        liftChat(0)
    }
    private var programs: List<LiveProgram> = emptyList()
    private var timeMs = 0L
    private var isReplay = false
    private var isPaused = false

    val isLoading get() = loading.visibility == View.VISIBLE

    val isFailed get() = error.visibility == View.VISIBLE

    val isButtonFocused get() = buttons.any { it.isFocused }

    val program get() = programs.getOrNull(LiveSchedule.currentIndex(programs, timeMs))

    init {
        activity.findViewById<TextView>(R.id.live_channel).text = channel
        activity.findViewById<TextView>(R.id.loading_title).text = channel
        action.setOnClickListener { onAction() }
    }

    fun showMode(replay: Boolean) {
        isReplay = replay
        chat.visibility = if (replay) View.GONE else View.VISIBLE
        val icon = if (replay) R.drawable.ic_live else R.drawable.ic_skip_prev
        action.setText(if (replay) R.string.live_go_live else R.string.live_from_start)
        action.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
    }

    fun showLoading() {
        leaveButtons()
        error.visibility = View.GONE
        loading.visibility = View.VISIBLE
    }

    fun showVideo() {
        loading.visibility = View.GONE
    }

    fun showError(text: String) {
        leaveButtons()
        loading.visibility = View.GONE
        error.text = text
        error.visibility = View.VISIBLE
    }

    suspend fun follow(known: List<LiveProgram>, clock: () -> Long, reload: suspend () -> List<LiveProgram>) {
        programs = known
        while (true) {
            showTime(clock())
            val isOver = LiveSchedule.nextRefreshAtMs(programs, timeMs) == null
            delay(if (isOver) RELOAD_DELAY_MS else TICK_MS)
            if (isOver) programs = reload()
        }
    }

    fun showTime(now: Long) {
        timeMs = now
        val current = program
        title.text = current?.title.orEmpty()
        state.text = stateText(current)
        progress.progress = current?.let { (LiveSchedule.progress(it, now) * progress.max).toInt() } ?: 0
        action.visibility = if (isReplay || current != null) View.VISIBLE else View.GONE
    }

    fun showControls(paused: Boolean) {
        isPaused = paused
        showTime(timeMs)
        controls.removeCallbacks(hide)
        controls.animate().alpha(1f)
        liftChat(controls.height - panel.top)
        if (!paused) controls.postDelayed(hide, HIDE_DELAY_MS)
    }

    fun focusButtons() {
        if (isButtonFocused) return
        buttons.forEach { it.isFocusable = true }
        buttons.any { it.requestFocus() }
    }

    fun leaveButtons() = buttons.forEach { it.isFocusable = false }

    private fun liftChat(height: Int) =
        strip.setPadding(strip.paddingLeft, strip.paddingTop, strip.paddingRight, strip.paddingTop + height)

    private fun stateText(current: LiveProgram?): String {
        val mode = if (isReplay) R.string.live_replay else R.string.nav_live
        val label = activity.getString(if (isPaused) R.string.live_paused else mode)
        if (!isReplay || current == null) return label
        return activity.getString(
            R.string.live_position,
            label,
            DateUtils.formatElapsedTime((timeMs - current.startMs) / DateUtils.SECOND_IN_MILLIS),
            DateUtils.formatElapsedTime((current.endMs - current.startMs) / DateUtils.SECOND_IN_MILLIS),
        )
    }

    private companion object {
        const val TICK_MS = 1_000L
        const val RELOAD_DELAY_MS = 30_000L
        const val HIDE_DELAY_MS = 5_000L
    }
}
