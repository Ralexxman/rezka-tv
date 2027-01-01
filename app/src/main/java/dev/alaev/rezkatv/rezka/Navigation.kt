package dev.alaev.rezkatv.rezka

import android.app.Activity
import android.content.Intent
import dev.alaev.rezkatv.RezkaActivity
import dev.alaev.rezkatv.rezka.login.LoginActivity
import dev.alaev.rezkatv.rezka.player.LivePlayerActivity
import dev.alaev.rezkatv.rezka.player.PlayerActivity

const val EXTRA_URL = "url"
const val EXTRA_TITLE = "title"
const val EXTRA_POSTER = "poster"

fun Activity.detailsIntent(card: Card): Intent =
    Intent(this, DetailsActivity::class.java)
        .putExtra(EXTRA_URL, card.url)
        .putExtra(EXTRA_TITLE, card.title)
        .putExtra(EXTRA_POSTER, card.poster)

fun Activity.openDetails(card: Card) = startActivity(detailsIntent(card))

fun Activity.openTitles(card: Card) = startActivity(
    Intent(this, TitlesActivity::class.java)
        .putExtra(EXTRA_URL, card.url)
        .putExtra(EXTRA_TITLE, card.title),
)

fun Activity.openSearch(query: String? = null) =
    startActivity(Intent(this, SearchActivity::class.java).putExtra(SearchActivity.EXTRA_QUERY, query))

fun Activity.playFromCard(card: Card) =
    startActivities(arrayOf(detailsIntent(card), PlayerActivity.intent(this, card.url, card.title, card.poster)))

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Activity.openLive(channel: LiveChannel, replayAtMs: Long?) =
    startActivity(LivePlayerActivity.intent(this, channel, replayAtMs))

fun Activity.playOnSite(url: String) = startActivity(RezkaActivity.playerIntent(this, url))

fun Activity.openLogin() = startActivity(Intent(this, LoginActivity::class.java))

fun Activity.openSite(url: String? = null) = startActivity(RezkaActivity.siteIntent(this, url))
