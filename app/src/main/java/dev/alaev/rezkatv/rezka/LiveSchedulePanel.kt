package dev.alaev.rezkatv.rezka

import android.view.View
import androidx.leanback.widget.VerticalGridView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LiveSchedulePanel(
    private val list: VerticalGridView,
    private val scope: CoroutineScope,
    private val load: suspend (String) -> List<LiveProgram>?,
    private val onFirstLoad: (List<LiveProgram>?) -> Unit,
    private val onOpen: (Long?) -> Unit,
) {
    private val adapter = LiveScheduleAdapter { program ->
        when (LiveSchedule.action(program, System.currentTimeMillis())) {
            LiveSchedule.Action.LIVE -> onOpen(null)
            LiveSchedule.Action.REPLAY -> onOpen(program.startMs)
            LiveSchedule.Action.NONE -> Unit
        }
    }
    private var programs: List<LiveProgram> = emptyList()
    private var channelId: String? = null
    private var job: Job? = null

    val isLoaded get() = programs.isNotEmpty()

    init {
        list.itemAnimator = null
        list.adapter = adapter
    }

    fun open(id: String) {
        if (id != channelId) clear()
        channelId = id
        job?.cancel()
        job = scope.launch {
            while (isActive) {
                update(load(id))
                awaitRefresh()
            }
        }
    }

    fun stop() {
        job?.cancel()
    }

    fun clear() {
        stop()
        channelId = null
        programs = emptyList()
        list.visibility = View.GONE
    }

    fun focus() {
        list.requestFocus()
    }

    private fun update(loaded: List<LiveProgram>?) {
        val first = !isLoaded
        if (!loaded.isNullOrEmpty()) {
            val now = System.currentTimeMillis()
            programs = loaded
            adapter.submit(loaded, now)
            if (first) {
                list.selectedPosition = LiveSchedule.currentIndex(loaded, now).coerceAtLeast(0)
                list.visibility = View.VISIBLE
            }
        }
        if (first) onFirstLoad(loaded)
    }

    private suspend fun awaitRefresh() {
        var now = System.currentTimeMillis()
        val refreshAt = LiveSchedule.nextRefreshAtMs(programs, now) ?: (now + EMPTY_REFRESH_MS)
        while (now < refreshAt) {
            delay(minOf(TICK_MS, refreshAt - now))
            now = System.currentTimeMillis()
            adapter.updateTime(now)
        }
    }

    private companion object {
        const val TICK_MS = 15_000L
        const val EMPTY_REFRESH_MS = 60_000L
    }
}
