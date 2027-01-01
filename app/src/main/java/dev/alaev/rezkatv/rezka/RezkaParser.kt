package dev.alaev.rezkatv.rezka

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

object RezkaParser {

    private val PLAYER_INIT = Regex("""initCDN(?:Series|Movies)Events\((\d+),\s*(\d+),\s*(\d+),\s*(\d+)""")
    private val FAVS = Regex("""id="ctrl_favs" value="([^"]*)"""")
    private val TITLE_ID = Regex("""/(\d+)-[^/]*\.html""")
    private val YEAR = Regex("""\b(19|20)\d{2}\b""")
    private val SEASON_EPISODE = Regex("""(\d+)\s*сезон\D+(\d+)\s*серия""")

    fun isLoginPage(html: String) = html.contains("id=\"loginForm\"")

    fun titleId(url: String) = TITLE_ID.find(url)?.groupValues?.get(1).orEmpty()

    fun seasonEpisode(badge: String?): Pair<Int, Int>? =
        badge?.let { SEASON_EPISODE.find(it) }?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() }

    fun cards(html: String, baseUrl: String): Page {
        val doc = Jsoup.parseBodyFragment(slice(html, "<div class=\"b-content__inline_items\"", null), baseUrl)
        val cards = doc.select(".b-content__inline_item").mapNotNull { item ->
            val link = item.selectFirst(".b-content__inline_item-link a") ?: return@mapNotNull null
            Card(
                id = item.attr("data-id"),
                url = item.absUrl("data-url").ifEmpty { link.absUrl("href") },
                title = link.text(),
                poster = item.selectFirst(".b-content__inline_item-cover img")?.absUrl("src").orEmpty(),
                subtitle = item.selectFirst(".b-content__inline_item-link div")?.text().orEmpty(),
                badge = item.selectFirst(".b-content__inline_item-cover .info")?.text()?.ifBlank { null },
            )
        }.distinctBy { it.id }
        val next = doc.selectFirst(".b-navigation__next")?.parent()?.takeIf { it.tagName() == "a" }?.absUrl("href")
        return Page(cards, next?.ifEmpty { null } ?: nextFolder(html, baseUrl))
    }

    private fun nextFolder(html: String, baseUrl: String): String? {
        if (!html.contains(FOLDERS)) return null
        val folders = Jsoup.parseBodyFragment(slice(html, FOLDERS, "class=\"b-content__inline_items"), baseUrl)
        return folders.selectFirst("$FOLDER:has(.active) + $FOLDER a")?.absUrl("href")
    }

    fun continueWatching(html: String, baseUrl: String, limit: Int = CONTINUE_LIMIT): Page {
        val start = html.indexOf("id=\"videosave-")
        val end = nthIndexOf(html, "id=\"videosave-", limit + 1)
        val part = if (start < 0) "" else html.substring(maxOf(0, start - 64), if (end > 0) end else html.length)
        val doc = Jsoup.parseBodyFragment(part, baseUrl)
        val cards = doc.select(".b-videosaves__list_item[id^=videosave-]").mapNotNull { row ->
            val link = row.selectFirst(".td.title a") ?: return@mapNotNull null
            val url = link.absUrl("href")
            Card(
                id = titleId(url),
                url = url,
                title = link.text(),
                poster = link.absUrl("data-cover_url"),
                subtitle = row.selectFirst(".td.title small")?.text()?.removeSurrounding("(", ")").orEmpty(),
                badge = row.selectFirst(".td.info")?.ownText()?.trim()?.ifBlank { null },
            )
        }
        return Page(cards, null)
    }

    fun details(html: String, url: String): Details {
        val doc = Jsoup.parseBodyFragment(slice(html, "<div class=\"b-post\"", "class=\"b-sidelist"), url)
        val info = infoTable(doc)
        val init = PLAYER_INIT.find(html)?.groupValues

        val translators = doc.select("#translators-list .b-translator__item").map(::translator).ifEmpty {
            listOfNotNull(init?.let { Translator(it[2], info["В переводе"] ?: "Оригинал") })
        }

        val ratings = listOfNotNull(
            doc.selectFirst(".b-post__info_rates.imdb .bold")?.text()?.let { "IMDb $it" },
            doc.selectFirst(".b-post__info_rates.kp .bold")?.text()?.let { "КП $it" },
        ).joinToString(" · ").ifEmpty { null }

        val year = info["Дата выхода"]?.let { YEAR.find(it)?.value }
        val meta = listOfNotNull(year, info["Страна"], info["Жанр"], info["Время"])
            .filter { it.isNotBlank() }
            .joinToString(" · ")

        return Details(
            id = init?.get(1) ?: titleId(url),
            url = url.substringBefore('#'),
            title = doc.selectFirst(".b-post__title h1")?.text().orEmpty(),
            originalTitle = doc.selectFirst(".b-post__origtitle")?.text()?.ifBlank { null },
            poster = originalPoster(doc) ?: doc.selectFirst(".b-sidecover img")?.absUrl("src").orEmpty(),
            description = doc.selectFirst(".b-post__description_text")?.text().orEmpty(),
            meta = meta,
            ratings = ratings,
            translators = translators,
            episodes = episodes(doc),
            position = init?.let { Position(it[2], it[3].toInt(), it[4].toInt()) },
            favs = FAVS.find(html)?.groupValues?.get(1)?.ifEmpty { null },
            folders = doc.select("#user-favorites-list .user-fav-check").map(::folder),
            cast = doc.select(".person-name-item[itemprop=actor]").mapNotNull(::actor),
            lists = listOf("best", "collections").flatMap { doc.select(".b-post__info a[href*=/$it/]") }.map(::list),
            franchise = doc.select(".b-post__partcontent_item").map(::part).reversed(),
        )
    }

    fun episodes(fragment: String): List<Episode> = episodes(Jsoup.parseBodyFragment(fragment))

    fun liveChannels(html: String): List<LiveChannel> =
        Jsoup.parseBodyFragment(slice(html, "<div class=\"b-live", null))
            .select("a.b-live__item_link").mapNotNull { item ->
                val id = item.attr("data-live-channel").trim().ifEmpty { return@mapNotNull null }
                val name = item.liveText("data-sync-name", ".b-live__item_channel")
                val title = item.liveText("data-live-title", ".b-live__item_name")
                val state = item.attr("data-live-state").trim()
                LiveChannel(id, name, state, title, item.attr("data-live-next-title").trim())
            }

    fun liveSchedule(html: String): List<LiveProgram> =
        Jsoup.parseBodyFragment(slice(html, "<div class=\"b-live__guide_list", "</aside>"))
            .select("button.b-live__program").mapNotNull { item ->
                val id = item.attr("data-live-program-id").trim().ifEmpty { return@mapNotNull null }
                val startMs = item.attr("data-start-ms").toLongOrNull() ?: return@mapNotNull null
                val endMs = item.attr("data-end-ms").toLongOrNull() ?: return@mapNotNull null
                val title = item.selectFirst(".b-live__program_title")?.text()?.trim().orEmpty()
                if (title.isEmpty() || endMs <= startMs) return@mapNotNull null
                LiveProgram(id, title, startMs, endMs)
            }

    private fun Element.liveText(attr: String, css: String) =
        attr(attr).ifBlank { selectFirst(css)?.text().orEmpty() }.trim()

    private fun episodes(doc: Element): List<Episode> =
        doc.select(".b-simple_episode__item").mapNotNull {
            val season = it.attr("data-season_id").toIntOrNull() ?: return@mapNotNull null
            val episode = it.attr("data-episode_id").toIntOrNull() ?: return@mapNotNull null
            Episode(season, episode, it.text())
        }

    private fun originalPoster(doc: Element): String? =
        doc.selectFirst(".b-sidecover a")?.absUrl("href")?.ifEmpty { null }

    private fun actor(item: Element): Card? {
        val link = item.selectFirst("a") ?: return null
        val name = link.text()
        val photo = item.attr("data-photo").takeIf { it.startsWith("http") }.orEmpty()
        return Card(item.attr("data-id"), link.absUrl("href"), name, photo, item.attr("data-job"), name)
    }

    private fun list(link: Element): Card {
        val place = (link.nextSibling() as? TextNode)?.text().orEmpty().substringAfter("(", "").substringBefore(")")
        val url = link.absUrl("href")
        return Card(url, url, link.text(), "", place, null)
    }

    private fun part(item: Element): Card {
        val url = item.absUrl("data-url")
        return Card(url, url, item.select(".title").text(), "", item.select(".year").text().removeSuffix(" год"), null)
    }

    private fun folder(check: Element) = BookmarkFolder(
        id = check.attr("value"),
        name = check.parent()?.selectFirst("label")?.ownText()?.trim().orEmpty(),
        holds = check.hasAttr("checked"),
    )

    private fun translator(item: Element) = Translator(
        id = item.attr("data-translator_id"),
        name = item.attr("title").ifEmpty { item.text() }.trim(),
        camrip = item.attr("data-camrip") == "1",
        ads = item.attr("data-ads") == "1",
        director = item.attr("data-director") == "1",
    )

    private fun infoTable(doc: Document): Map<String, String> =
        doc.select(".b-post__info tr").mapNotNull { row ->
            val cells = row.select("td")
            if (cells.size < 2) return@mapNotNull null
            cells[0].text().removeSuffix(":").trim() to cells[1].text().trim()
        }.toMap()

    private fun slice(html: String, startMarker: String, endMarker: String?): String {
        val start = html.indexOf(startMarker).coerceAtLeast(0)
        val end = endMarker?.let { html.indexOf(it, start) }?.takeIf { it > 0 } ?: html.length
        return html.substring(start, end)
    }

    private fun nthIndexOf(text: String, needle: String, n: Int): Int {
        var index = -1
        repeat(n) {
            index = text.indexOf(needle, index + 1)
            if (index < 0) return -1
        }
        return index
    }

    const val CONTINUE_LIMIT = 60
    private const val FOLDERS = "<div class=\"b-favorites_content__cats_list "
    private const val FOLDER = ".b-favorites_content__cats_list_item"
}
