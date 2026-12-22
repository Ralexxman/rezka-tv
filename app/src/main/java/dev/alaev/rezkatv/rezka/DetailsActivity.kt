package dev.alaev.rezkatv.rezka

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.leanback.widget.HorizontalGridView
import dev.alaev.rezkatv.R
import dev.alaev.rezkatv.rezka.player.PlayerActivity
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DetailsActivity : Activity() {

    private val scope = MainScope()
    private lateinit var client: RezkaClient
    private lateinit var resume: ResumeStore
    private lateinit var loader: Loader
    private lateinit var url: String
    private lateinit var episodesPanel: EpisodesPanel
    private lateinit var choicePanel: ChoicePanel

    private lateinit var description: TextView
    private lateinit var playButton: TextView
    private lateinit var nextButton: TextView
    private lateinit var episodesButton: TextView
    private lateinit var translatorButton: TextView
    private lateinit var watchedButton: TextView
    private lateinit var bookmarkButton: TextView
    private lateinit var watched: WatchedStore
    private lateinit var lists: ChipRow
    private lateinit var franchise: ChipRow
    private val cast = CardAdapter(onClick = { openTitles(it) })

    private var details: Details? = null
    private var translator: Translator? = null
    private var episodes: List<Episode> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_details)
        url = requireNotNull(intent.getStringExtra(EXTRA_URL))
        client = RezkaClient.get(this)
        resume = ResumeStore(this)
        loader = Loader(this, null)
        episodesPanel = EpisodesPanel(findViewById(R.id.episodes_panel))
        choicePanel = ChoicePanel(findViewById(R.id.choice_panel))

        description = findViewById(R.id.description)
        playButton = findViewById(R.id.play)
        nextButton = findViewById(R.id.next)
        episodesButton = findViewById(R.id.episodes)
        translatorButton = findViewById(R.id.translator)
        watchedButton = findViewById(R.id.watched)
        bookmarkButton = findViewById(R.id.bookmark)
        watched = WatchedStore.get(this)

        findViewById<TextView>(R.id.title).text = intent.getStringExtra(EXTRA_TITLE)
        Images.art(findViewById(R.id.art), "", intent.getStringExtra(EXTRA_POSTER))
        description.setText(R.string.loading)

        playButton.setOnClickListener { playPrimary() }
        nextButton.setOnClickListener { primary().next?.let { play(it, fromStart = true) } }
        episodesButton.setOnClickListener { showEpisodes() }
        translatorButton.setOnClickListener { showTranslators() }
        watchedButton.setOnClickListener { details?.let { watched.toggle(it.id) }; updateButtons() }
        bookmarkButton.setOnClickListener { chooseBookmarkFolder() }
        findViewById<View>(R.id.site).setOnClickListener { openSite(url) }
        findViewById<HorizontalGridView>(R.id.cast).apply {
            horizontalSpacing = resources.getDimensionPixelSize(R.dimen.card_spacing)
            pinFocusToStart(paddingStart)
            adapter = cast
        }
        franchise = ChipRow(findViewById(R.id.franchise_label), findViewById(R.id.franchise)) { openDetails(it) }
        lists = ChipRow(findViewById(R.id.lists_label), findViewById(R.id.lists)) { openTitles(it) }

        client.cachedDetails(url)?.let { bind(it.value) }
        load()
    }

    override fun onRestart() {
        super.onRestart()
        load()
        updateButtons()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            choicePanel.isShowing -> choicePanel.hide()
            episodesPanel.isShowing -> episodesPanel.hide()
            else -> finishAfterTransition()
        }
    }

    private fun load() {
        scope.launch {
            val fresh = loader.load { client.details(url) }
            if (fresh != null) bind(fresh) else if (details == null) description.setText(R.string.load_failed)
        }
    }

    private fun bind(d: Details) {
        val sameTitle = details?.id == d.id
        details = d
        findViewById<TextView>(R.id.title).text = d.title
        setText(R.id.original_title, d.originalTitle)
        setText(R.id.meta, d.meta)
        setText(R.id.ratings, d.ratings)
        description.text = d.description
        cast.replace(d.cast)
        val castVisibility = if (d.cast.isEmpty()) View.GONE else View.VISIBLE
        findViewById<View>(R.id.cast_label).visibility = castVisibility
        findViewById<View>(R.id.cast).visibility = castVisibility
        franchise.show(d.franchise)
        lists.show(d.lists)
        if (d.poster.isNotEmpty()) Images.art(findViewById<ImageView>(R.id.art), d.poster, intent.getStringExtra(EXTRA_POSTER))

        val chosen = translator?.takeIf { sameTitle && d.translators.contains(it) }
        if (chosen == null || chosen.id == d.position?.translatorId) {
            translator = d.translators.find { it.id == d.position?.translatorId } ?: d.translators.firstOrNull()
            episodes = d.episodes
        }
        updateButtons()
    }

    private class Primary(val episode: Episode?, val label: String, val next: Episode?)

    private fun primary(): Primary {
        val d = details ?: return Primary(null, getString(R.string.play), null)
        if (!d.isSeries) {
            val entry = resume.get(d.id, 0, 0)?.takeIf { !it.finished && it.positionMs > 0 }
            return Primary(null, entry?.let { remaining(getString(R.string.resume), it) } ?: getString(R.string.play), null)
        }
        val current = d.currentEpisode?.let { EpisodeNav.find(episodes, it.season, it.episode) } ?: episodes.firstOrNull()
            ?: return Primary(null, getString(R.string.play), null)
        val entry = resume.get(d.id, current.season, current.episode)
        val next = EpisodeNav.next(episodes, current.season, current.episode)
        return when {
            entry?.finished == true && next != null -> Primary(next, getString(R.string.play_episode, next.code), null)
            current == episodes.first() && entry == null -> Primary(current, getString(R.string.play_episode, current.code), null)
            entry != null && entry.positionMs > 0 ->
                Primary(current, remaining(getString(R.string.resume_episode, current.code), entry), next)
            else -> Primary(current, getString(R.string.resume_episode, current.code), next)
        }
    }

    private fun updateButtons() {
        val d = details ?: return
        val primary = primary()
        playButton.text = primary.label
        nextButton.text = primary.next?.let { getString(R.string.next_episode_button, it.code) }
        nextButton.visibility = if (primary.next != null) View.VISIBLE else View.GONE
        episodesButton.visibility = if (d.isSeries) View.VISIBLE else View.GONE
        translatorButton.text = getString(R.string.translator_button, translator?.name.orEmpty())
        translatorButton.visibility = if (d.translators.size > 1) View.VISIBLE else View.GONE
        watchedButton.setText(if (watched.isWatched(d.id)) R.string.unmark_watched else R.string.mark_watched)
        watchedButton.visibility = if (d.isSeries) View.GONE else View.VISIBLE
        bookmarkButton.setText(if (d.bookmarked) R.string.in_bookmarks else R.string.to_bookmarks)
        bookmarkButton.visibility = if (client.isLoggedIn) View.VISIBLE else View.GONE
    }

    private fun chooseBookmarkFolder() {
        val d = details ?: return
        when (d.folders.size) {
            0 -> scope.launch {
                loader.load { client.addBookmarkFolder(d, getString(R.string.nav_favorites)) }
                    ?.let { toggleBookmark(d.copy(folders = listOf(it)), it) }
                    ?: bookmarkFailed()
            }

            1 -> toggleBookmark(d, d.folders.single())

            else -> choicePanel.show(
                getString(R.string.bookmark_folders),
                d.folders.map { if (it.holds) it.name + "  ✓" else it.name },
                d.folders.indexOfFirst { it.holds },
            ) { toggleBookmark(d, d.folders[it]) }
        }
    }

    private fun toggleBookmark(d: Details, folder: BookmarkFolder) {
        scope.launch {
            loader.load { client.toggleBookmark(d, folder.id) } ?: return@launch bookmarkFailed()
            if (details?.id != d.id) return@launch
            details = d.copy(folders = d.folders.map { if (it.id == folder.id) it.copy(holds = !it.holds) else it })
            updateButtons()
        }
    }

    private fun bookmarkFailed() = Toast.makeText(this, R.string.bookmark_failed, Toast.LENGTH_SHORT).show()

    private fun remaining(label: String, entry: ResumeStore.Entry): String {
        val minutes = (entry.remainingMs / 60_000).toInt().coerceAtLeast(1)
        return label + "  ·  " + getString(R.string.remaining_min, minutes)
    }

    private fun playPrimary() {
        val d = details ?: return
        if (d.isSeries && episodes.isEmpty()) return
        val target = primary().episode
        if (target == d.currentEpisode && translator?.id == d.position?.translatorId) {
            startActivity(PlayerActivity.intent(this, d.url, d.title, d.poster))
        } else {
            play(target, fromStart = false)
        }
    }

    private fun play(episode: Episode?, fromStart: Boolean) {
        val d = details ?: return
        val t = translator ?: return
        startActivity(
            PlayerActivity.intent(this, d.url, d.title, d.poster, t.id, episode?.season ?: 0, episode?.episode ?: 0, fromStart),
        )
    }

    private fun showEpisodes() {
        val d = details ?: return
        val current = d.currentEpisode
        episodesPanel.show(d.title, episodes, current, label = { e ->
            when {
                e == current -> "▶  " + e.name
                resume.get(d.id, e.season, e.episode)?.finished == true -> e.name + "  ✓"
                else -> e.name
            }
        }) { play(it, fromStart = false) }
    }

    private fun showTranslators() {
        val d = details ?: return
        val index = d.translators.indexOf(translator)
        choicePanel.show(getString(R.string.translators), d.translators.map { it.name }, index) { i ->
            val chosen = d.translators[i]
            translator = chosen
            if (d.isSeries && chosen.id != d.position?.translatorId) {
                scope.launch {
                    loader.load { client.translatorEpisodes(d, chosen) }?.takeIf { it.isNotEmpty() }?.let {
                        if (translator == chosen) {
                            episodes = it
                            updateButtons()
                        }
                    }
                }
            } else {
                episodes = d.episodes
            }
            updateButtons()
        }
    }

    private fun setText(id: Int, text: String?) {
        val view = findViewById<TextView>(id)
        view.text = text
        view.visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
    }
}
