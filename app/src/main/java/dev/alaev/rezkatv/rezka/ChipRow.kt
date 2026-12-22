package dev.alaev.rezkatv.rezka

import android.view.View
import androidx.leanback.widget.HorizontalGridView
import dev.alaev.rezkatv.R

class ChipRow(private val label: View, private val grid: HorizontalGridView, private val onClick: (Card) -> Unit) {
    private var cards: List<Card> = emptyList()

    init {
        grid.pinFocusToStart(grid.paddingStart)
    }

    fun show(all: List<Card>) {
        val visibility = if (all.isEmpty()) View.GONE else View.VISIBLE
        label.visibility = visibility
        grid.visibility = visibility
        if (all == cards) return
        cards = all
        grid.adapter = ChipAdapter(all.map { it.caption }, layout = R.layout.item_chip) { onClick(all[it]) }
    }
}
