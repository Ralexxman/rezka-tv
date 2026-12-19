package dev.alaev.rezkatv.rezka

import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import androidx.leanback.widget.VerticalGridView
import dev.alaev.rezkatv.R

class ChoicePanel(private val root: View) {

    private val title: TextView = root.findViewById(R.id.choice_title)
    private val list: VerticalGridView = root.findViewById(R.id.choice_list)
    private var restoreFocus: View? = null

    val isShowing get() = root.visibility == View.VISIBLE

    init {
        list.itemAnimator = null
        list.onHorizontalKey { }
    }

    fun show(titleText: String, items: List<String>, selected: Int, onPick: (Int) -> Unit) {
        restoreFocus = root.rootView.findFocus()
        title.text = titleText
        list.adapter = ChipAdapter(items, selected) { i ->
            hide()
            onPick(i)
        }
        list.selectedPosition = selected.coerceAtLeast(0)
        root.visibility = View.VISIBLE
        list.requestFocus()
    }

    fun hide() {
        if (!isShowing) return
        root.visibility = View.GONE
        restoreFocus?.takeIf { it.isAttachedToWindow }?.requestFocus()
        restoreFocus = null
    }
}

class EpisodesPanel(private val root: View) {

    private val title: TextView = root.findViewById(R.id.episodes_title)
    private val seasonList: VerticalGridView = root.findViewById(R.id.season_list)
    private val episodeList: VerticalGridView = root.findViewById(R.id.episode_list)
    private var restoreFocus: View? = null

    val isShowing get() = root.visibility == View.VISIBLE

    init {
        seasonList.itemAnimator = null
        episodeList.itemAnimator = null
        seasonList.onHorizontalKey { if (it > 0) episodeList.requestFocus() }
        episodeList.onHorizontalKey { if (it < 0) seasonList.requestFocus() }
    }

    fun show(
        titleText: String,
        episodes: List<Episode>,
        current: Episode?,
        label: (Episode) -> String,
        onPick: (Episode) -> Unit,
    ) {
        restoreFocus = root.rootView.findFocus()
        title.text = titleText
        val seasons = episodes.map { it.season }.distinct()
        val context = root.context
        var shownSeason = -1
        var seasonAdapter: ChipAdapter? = null

        fun showSeason(season: Int) {
            if (season == shownSeason) return
            shownSeason = season
            seasonAdapter?.activate(seasons.indexOf(season))
            val inSeason = episodes.filter { it.season == season }
            val currentIndex = inSeason.indexOfFirst { it == current }
            episodeList.adapter = ChipAdapter(inSeason.map(label), currentIndex) { i ->
                hide()
                onPick(inSeason[i])
            }
            episodeList.selectedPosition = currentIndex.coerceAtLeast(0)
        }

        val startSeason = current?.season?.takeIf { it in seasons } ?: seasons.firstOrNull() ?: return
        val seasonIndex = seasons.indexOf(startSeason)
        seasonAdapter = ChipAdapter(
            seasons.map { context.getString(R.string.season_n, it) },
            seasonIndex,
            onFocus = { i -> showSeason(seasons[i]) },
            onClick = { episodeList.requestFocus() },
        )
        seasonList.adapter = seasonAdapter
        seasonList.selectedPosition = seasonIndex
        showSeason(startSeason)
        seasonList.visibility = if (seasons.size > 1) View.VISIBLE else View.GONE
        root.visibility = View.VISIBLE
        episodeList.requestFocus()
    }

    fun hide() {
        if (!isShowing) return
        root.visibility = View.GONE
        restoreFocus?.takeIf { it.isAttachedToWindow }?.requestFocus()
        restoreFocus = null
    }
}

private fun VerticalGridView.onHorizontalKey(move: (Int) -> Unit) = setOnKeyInterceptListener { event ->
    val step = horizontalStep(event.keyCode)
    if (step != 0 && event.action == KeyEvent.ACTION_DOWN) move(step)
    step != 0
}

internal fun horizontalStep(keyCode: Int) = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_LEFT -> -1
    KeyEvent.KEYCODE_DPAD_RIGHT -> 1
    else -> 0
}
