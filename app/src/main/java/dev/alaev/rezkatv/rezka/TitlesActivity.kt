package dev.alaev.rezkatv.rezka

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import androidx.leanback.widget.VerticalGridView
import dev.alaev.rezkatv.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class TitlesActivity : Activity() {

    private val scope = MainScope()
    private var nextUrl: String? = null
    private var moreJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_titles)
        val url = requireNotNull(intent.getStringExtra(EXTRA_URL))
        findViewById<TextView>(R.id.titles_heading).text = intent.getStringExtra(EXTRA_TITLE)
        val client = RezkaClient.get(this)
        val loader = Loader(this, findViewById(R.id.titles_status))
        val titles = CardAdapter(onClick = { openDetails(it) })
        val grid = findViewById<VerticalGridView>(R.id.titles_grid)
        grid.setNumColumns(COLUMNS)
        grid.pinFocusToStart(grid.paddingTop)
        val spacing = resources.getDimensionPixelSize(R.dimen.card_spacing)
        grid.horizontalSpacing = spacing + spacing / 2
        grid.verticalSpacing = spacing + spacing / 2
        grid.adapter = titles

        client.cachedPage(url)?.let { show(titles, loader, it.value) }
        val firstPage = scope.launch {
            loader.load { client.page(url) }?.let {
                show(titles, loader, it)
                nextUrl = it.nextUrl
            }
            if (titles.itemCount == 0) loader.showStatus(R.string.nothing_found)
        }
        titles.onNearEnd = { loadMore(client, loader, titles, firstPage) }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun show(titles: CardAdapter, loader: Loader, page: Page) {
        if (titles.replace(page.cards) && page.cards.isNotEmpty()) {
            loader.hideStatus()
            findViewById<VerticalGridView>(R.id.titles_grid).requestFocus()
        }
    }

    private fun loadMore(client: RezkaClient, loader: Loader, titles: CardAdapter, firstPage: Job) {
        if (moreJob?.isActive == true) return
        moreJob = scope.launch {
            firstPage.join()
            val next = nextUrl ?: return@launch
            val more = loader.quietly { client.page(next) } ?: return@launch
            nextUrl = more.nextUrl
            titles.append(more.cards)
        }
    }

    private companion object {
        const val COLUMNS = 6
    }
}
