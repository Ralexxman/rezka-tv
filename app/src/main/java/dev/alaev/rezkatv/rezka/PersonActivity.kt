package dev.alaev.rezkatv.rezka

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import androidx.leanback.widget.VerticalGridView
import dev.alaev.rezkatv.R
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PersonActivity : Activity() {

    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_person)
        val url = requireNotNull(intent.getStringExtra(EXTRA_URL))
        findViewById<TextView>(R.id.person_name).text = intent.getStringExtra(EXTRA_TITLE)
        val client = RezkaClient.get(this)
        val loader = Loader(this, findViewById(R.id.person_status))
        val titles = CardAdapter(onClick = { openDetails(it) })
        val grid = findViewById<VerticalGridView>(R.id.person_titles)
        grid.setNumColumns(COLUMNS)
        grid.pinFocusToStart(grid.paddingTop)
        val spacing = resources.getDimensionPixelSize(R.dimen.card_spacing)
        grid.horizontalSpacing = spacing + spacing / 2
        grid.verticalSpacing = spacing + spacing / 2
        grid.adapter = titles

        client.cachedPage(url)?.let { show(titles, loader, it.value) }
        scope.launch {
            loader.load { client.page(url) }?.let { show(titles, loader, it) }
            if (titles.itemCount == 0) loader.showStatus(R.string.nothing_found)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun show(titles: CardAdapter, loader: Loader, page: Page) {
        if (titles.replace(page.cards) && page.cards.isNotEmpty()) {
            loader.hideStatus()
            findViewById<VerticalGridView>(R.id.person_titles).requestFocus()
        }
    }

    private companion object {
        const val COLUMNS = 6
    }
}
