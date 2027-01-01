package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.empty
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.nullValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RezkaParserTest {

    private fun fixture(name: String) =
        requireNotNull(javaClass.getResource("/rezka/$name")) { "missing fixture $name" }.readText()

    @Test
    fun listingCardsAndNextPage() {
        val page = RezkaParser.cards(fixture("listing.html"), "https://rezka.test/new/")

        assertEquals(2, page.cards.size)
        val film = page.cards[0]
        assertEquals("100", film.id)
        assertEquals("https://rezka.test/films/action/100-test-film-2023.html", film.url)
        assertEquals("Тестовый фильм", film.title)
        assertEquals("https://static.test/i/100.jpg", film.poster)
        assertEquals("2023, Малайзия, Боевики", film.subtitle)
        assertNull(film.badge)

        val series = page.cards[1]
        assertEquals("https://rezka.test/i/200.jpg", series.poster)
        assertEquals("1 сезон, 4 серия", series.badge)

        assertEquals("https://rezka.test/new/page/2/?filter=last", page.nextUrl)
    }

    @Test
    fun lastPageHasNoNext() {
        val html = fixture("listing.html").replace("b-navigation__next", "b-navigation__nope")
        assertNull(RezkaParser.cards(html, "https://rezka.test/new/").nextUrl)
    }

    @Test
    fun continueWatchingSkipsHeaderRow() {
        val page = RezkaParser.continueWatching(fixture("continue.html"), "https://rezka.test/continue/")

        assertEquals(2, page.cards.size)
        val show = page.cards[0]
        assertEquals("300", show.id)
        assertEquals("https://rezka.test/series/action/300-test-show-2019-latest.html", show.url)
        assertEquals("Тестовое шоу", show.title)
        assertEquals("https://static.test/i/300.jpg", show.poster)
        assertEquals("2019-2026, проект завершен", show.subtitle)
        assertEquals("2 сезон 7 серия (Студия (18+))", show.badge)

        val film = page.cards[1]
        assertEquals("400", film.id)
        assertEquals("2008", film.subtitle)
        assertEquals("Дубляж", film.badge)
    }

    @Test
    fun seriesDetails() {
        val url = "https://rezka.test/series/action/300-test-show-2019-latest.html#continue"
        val details = RezkaParser.details(fixture("series.html"), url)

        assertEquals("300", details.id)
        assertEquals("https://rezka.test/series/action/300-test-show-2019-latest.html", details.url)
        assertEquals("Тестовое шоу", details.title)
        assertEquals("The Test Show", details.originalTitle)
        assertEquals("https://static.test/i/300-big.jpg", details.poster)
        assertEquals("Короткое описание для теста.", details.description)
        assertEquals("2019 · США · Боевики, Драмы · 60 мин.", details.meta)
        assertEquals("IMDb 8.5 · КП 8.21", details.ratings)
        assertEquals(listOf(Translator("355", "Студия (18+)"), Translator("232", "TVShows")), details.translators)
        assertEquals(listOf(1, 2), details.seasons)
        assertEquals(Episode(2, 7, "Серия 7"), details.episodes.last())
        assertEquals(Position("355", 2, 7), details.position)
        assertTrue(details.isSeries)
    }

    @Test
    fun filmDetailsWithSingleTranslator() {
        val details = RezkaParser.details(fixture("film.html"), "https://rezka.test/films/fiction/400-test-trip-2008.html")

        assertFalse(details.isSeries)
        assertEquals(listOf(Translator("56", "Дубляж")), details.translators)
        assertEquals(Position("56", 0, 0), details.position)
        assertEquals("2008 · США", details.meta)
        assertNull(details.ratings)
        assertNull(details.originalTitle)
        assertEquals("https://rezka.test/i/400-big.jpg", details.poster)
    }

    @Test
    fun usesPageImageWhenPosterHasNoLinkToOriginal() {
        val expected = "https://rezka.test/i/400-cover.jpg"
        val html = """<div class="b-sidecover"><img src="/i/400-cover.jpg" alt="" /></div>"""

        val details = RezkaParser.details(html, "https://rezka.test/films/fiction/400-test-trip-2008.html")

        assertThat("постер без ссылки на оригинал", details.poster, equalTo(expected))
    }

    @Test
    fun filmTranslatorsFlagsAndFavsToken() {
        val details = RezkaParser.details(fixture("film_translators.html"), "https://rezka.test/films/x/500-test.html")

        assertEquals("Тестовый фильм с озвучками", details.title)
        assertEquals(
            listOf(
                Translator("56", "Дубляж"),
                Translator("77", "Режиссёрская версия", camrip = true, ads = true, director = true),
            ),
            details.translators,
        )
        assertEquals("11111111-2222-3333-4444-555555555555", details.favs)
        assertEquals("https://rezka.test/i/500-big.jpg", details.poster)
        assertFalse(details.isSeries)
    }

    @Test
    fun currentEpisodeFromPlayerInit() {
        val details = RezkaParser.details(fixture("series.html"), "https://rezka.test/series/action/300-x.html")
        assertEquals(Episode(2, 7, "Серия 7"), details.currentEpisode)
        assertEquals("S2:E7", details.currentEpisode?.code)
    }

    @Test
    fun episodesFromTranslatorResponseFragment() {
        val fragment = """<ul id="simple-episodes-list-1" class="b-simple_episodes__list clearfix">""" +
            """<li class="b-simple_episode__item active" data-id="300" data-season_id="1" data-episode_id="1">Серия 1</li>""" +
            """<li class="b-simple_episode__item" data-id="300" data-season_id="1" data-episode_id="2">Серия 2</li></ul>""" +
            """<ul id="simple-episodes-list-2"><li class="b-simple_episode__item" data-season_id="2" data-episode_id="1">Серия 1</li>""" +
            """<li class="b-simple_episode__item" data-season_id="x" data-episode_id="2">битая</li></ul>"""

        assertEquals(
            listOf(Episode(1, 1, "Серия 1"), Episode(1, 2, "Серия 2"), Episode(2, 1, "Серия 1")),
            RezkaParser.episodes(fragment),
        )
    }

    @Test
    fun continueWatchingKeepsOnlyFirstRows() {
        val page = RezkaParser.continueWatching(fixture("continue.html"), "https://rezka.test/continue/", limit = 1)
        assertEquals(listOf("300"), page.cards.map { it.id })
    }

    @Test
    fun seasonAndEpisodeFromBadge() {
        assertEquals(2 to 7, RezkaParser.seasonEpisode("2 сезон 7 серия (Студия (18+))"))
        assertEquals(1 to 4, RezkaParser.seasonEpisode("1 сезон, 4 серия"))
        assertNull(RezkaParser.seasonEpisode("Дубляж"))
        assertNull(RezkaParser.seasonEpisode(null))
    }

    @Test
    fun loginPageDetection() {
        assertTrue(RezkaParser.isLoginPage("<form id=\"loginForm\" action=\"/ajax/login/\">"))
        assertFalse(RezkaParser.isLoginPage(fixture("listing.html")))
    }

    @Test
    fun playLinks() {
        val url = "https://rezka.test/series/a/300-x.html#continue"
        assertEquals("https://rezka.test/series/a/300-x.html#t:355-s:2-e:7", PlayLink.build(url, "355", 2, 7))
        assertEquals("https://rezka.test/series/a/300-x.html#t:56", PlayLink.build(url, "56"))
    }

    private fun details(name: String) = RezkaParser.details(fixture(name), "https://rezka.test/films/x/500-test.html")

    @Test
    fun readsFoldersAndMarksTheOnesHoldingTitle() {
        val expected = listOf(
            BookmarkFolder("7", "Смотреть позже", holds = true),
            BookmarkFolder("9", "Любимое", holds = false),
        )
        val folders = details("film_translators.html").folders
        assertThat("разделы закладок с отметкой, где лежит фильм", folders, equalTo(expected))
    }

    @Test
    fun findsNoFoldersOnAnonymousPage() {
        val folders = details("film.html").folders
        assertThat("без входа разделов закладок нет", folders, empty())
    }

    @Test
    fun readsActorsWithPhotoAndPersonLinkButNotDirector() {
        val cast = RezkaParser.details(fixture("series.html"), "https://rezka.test/series/action/300-x.html").cast
        val shown = cast.map { listOf(it.title, it.url, it.poster, it.subtitle) }
        val expected = listOf(
            listOf("Тестовый Актёр", "https://rezka.test/person/5119-actor/", "https://static.test/5119.jpg", "Актер"),
            listOf("Тестовая Актриса", "https://rezka.test/person/1481-actress/", "", "Актриса"),
        )
        assertThat("актёры по порядку, без фото — пустая ссылка, режиссёра нет", shown, equalTo(expected))
    }

    @Test
    fun readsRankedListsBeforeCollections() {
        val shown = details("film.html").lists.map { listOf(it.title, it.subtitle, it.url) }
        val expected = listOf(
            listOf("Лучшие драмы 2008 года", "1 место", "https://rezka.test/films/best/drama/2008/"),
            listOf("Лучшие зарубежные фильмы 2008 года", "40 место", "https://rezka.test/films/best/foreign/2008/"),
            listOf("Тестовая вселенная", "", "https://rezka.test/collections/798-test/"),
            listOf("Тестовые комиксы", "", "https://rezka.test/collections/799-test/"),
        )
        assertThat("сначала списки с местом, потом подборки без места", shown, equalTo(expected))
    }

    @Test
    fun readsFranchiseFromFirstPartWithoutLinkForCurrent() {
        val shown = details("film.html").franchise.map { listOf(it.title, it.subtitle, it.url) }
        val expected = listOf(
            listOf("Тестовое начало", "2001", "https://rezka.test/films/fiction/401-test-start-2001.html"),
            listOf("Тестовое путешествие", "2008", ""),
            listOf("Тестовое возвращение", "2012", "https://rezka.test/films/fiction/402-test-return-2012.html"),
        )
        assertThat("части от первой к последней, у текущей нет ссылки", shown, equalTo(expected))
    }

    @Test
    fun listsEveryPersonTitleOnceIncludingHiddenOnes() {
        val page = RezkaParser.cards(fixture("person.html"), "https://rezka.test/person/5119-test-actor/")
        val titles = page.cards.map { it.id + " " + it.title }
        val expected = listOf("100 Тестовый фильм", "300 Тестовое шоу")
        assertThat("фильмы актёра, скрытые тоже, без повторов", titles, equalTo(expected))
    }

    @Test
    fun continuesBookmarksWithNextFolder() {
        val expected = "https://rezka.test/favorites/9/"
        val page = RezkaParser.cards(fixture("favorites.html"), "https://rezka.test/favorites/")
        assertThat("после папки закладок идёт следующая", page.nextUrl, equalTo(expected))
    }

    @Test
    fun finishesFolderPagesBeforeNextFolder() {
        val expected = "https://rezka.test/favorites/7/page/2/"
        val more = """<a href="$expected"><span class="b-navigation__next"></span></a></body>"""
        val html = fixture("favorites.html").replace("</body>", more)
        val page = RezkaParser.cards(html, "https://rezka.test/favorites/")
        assertThat("сначала страницы текущей папки", page.nextUrl, equalTo(expected))
    }

    @Test
    fun endsBookmarksAfterLastFolder() {
        val expected = nullValue()
        val last = "link\" href=\"https://rezka.test/favorites/9/"
        val html = fixture("favorites.html")
            .replace("link active", "link")
            .replace(last, last.replace("link\"", "link active\""))
        val page = RezkaParser.cards(html, "https://rezka.test/favorites/9/")
        assertThat("за последней папкой ничего нет", page.nextUrl, expected)
    }

    @Test
    fun parsesTwoChannelsFromLiveList() {
        val ru = "Один дома 2: Затерянный в Нью-Йорке (1992)"
        val ua = "Все, что я хочу на Рождество (1991)"
        val ruName = "HDrezka Christmas TV RU (на русском)"
        val uaName = "HDrezka Christmas TV UA (українською)"
        val ruNext = "Операция «С новым годом» (1996)"
        val c1 = LiveChannel("tv-94827b74b8b54d85", ruName, "live", ru, ruNext)
        val c2 = LiveChannel("tv-70b88736b5d134c1", uaName, "live", ua, ru)
        val channels = RezkaParser.liveChannels(fixture("live_list.html"))
        val expected = listOf(c1, c2)
        assertThat("каналы прямого эфира с названием, текущим и следующим фильмом", channels, equalTo(expected))
    }

    @Test
    fun returnsEmptyListWhenLiveHasNoChannels() {
        val html = fixture("live_list.html").substringBefore("<a class=\"b-live__item_link\"")
        val channels = RezkaParser.liveChannels(html)
        assertThat("пустой список каналов прямого эфира", channels, empty())
    }

    @Test
    fun parsesThreeProgramKindsFromLiveChannel() {
        val programs = RezkaParser.liveSchedule(fixture("live_channel.html"))
        val picked = listOf(programs[0], programs[3], programs[5])
        val expected = listOf(
            LiveProgram("435474", "Зима в Простоквашино (1984)", 1798710453092L, 1798711397692L),
            LiveProgram("439882", "Один дома 2: Затерянный в Нью-Йорке (1992)", 1798813698340L, 1798820899764L),
            LiveProgram("439884", "Четыре Рождества (2008)", 1798826798784L, 1798832111157L),
        )
        assertThat("разбор прошедших, текущего и будущих показов расписания", picked, equalTo(expected))
    }

    @Test
    fun returnsEmptyScheduleWhenGuideHasNoPrograms() {
        val html = fixture("live_channel.html").substringBefore("b-live__program")
        val programs = RezkaParser.liveSchedule(html)
        assertThat("пустое расписание без кнопок программ", programs, empty())
    }
}
