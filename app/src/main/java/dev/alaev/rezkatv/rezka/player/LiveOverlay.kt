package dev.alaev.rezkatv.rezka.player

import android.app.Activity
import android.view.View
import android.widget.TextView
import dev.alaev.rezkatv.R
import dev.alaev.rezkatv.rezka.LiveProgram
import dev.alaev.rezkatv.rezka.LiveSchedule
import kotlinx.coroutines.delay

class LiveOverlay(activity: Activity, channel: String) {

    init {
        activity.setContentView(R.layout.activity_live_player)
    }

    private val controls: View = activity.findViewById(R.id.live_controls)
    private val loading: View = activity.findViewById(R.id.loading)
    private val error: TextView = activity.findViewById(R.id.error)
    private val title: TextView = activity.findViewById(R.id.live_title)
    private val state: TextView = activity.findViewById(R.id.live_state)
    private val hide = Runnable { controls.animate().alpha(0f) }

    val isFailed get() = error.visibility == View.VISIBLE

    init {
        activity.findViewById<TextView>(R.id.live_channel).text = channel
        activity.findViewById<TextView>(R.id.loading_title).text = channel
    }

    fun showLoading() {
        error.visibility = View.GONE
        loading.visibility = View.VISIBLE
    }

    fun showVideo() {
        loading.visibility = View.GONE
    }

    fun showError(text: String) {
        loading.visibility = View.GONE
        error.text = text
        error.visibility = View.VISIBLE
    }

    suspend fun followTitle(programs: List<LiveProgram>) {
        while (true) {
            val now = System.currentTimeMillis()
            title.text = programs.getOrNull(LiveSchedule.currentIndex(programs, now))?.title.orEmpty()
            delay((LiveSchedule.nextRefreshAtMs(programs, now) ?: return) - now)
        }
    }

    fun showControls(paused: Boolean) {
        state.setText(if (paused) R.string.live_paused else R.string.nav_live)
        controls.removeCallbacks(hide)
        controls.animate().alpha(1f)
        if (!paused) controls.postDelayed(hide, HIDE_DELAY_MS)
    }

    private companion object {
        const val HIDE_DELAY_MS = 5_000L
    }
}
