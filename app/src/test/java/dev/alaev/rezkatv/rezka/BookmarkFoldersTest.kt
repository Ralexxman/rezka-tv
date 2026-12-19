package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.empty
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class BookmarkFoldersTest {

    private fun details(name: String) = RezkaParser.details(
        requireNotNull(javaClass.getResource("/rezka/$name")).readText(),
        "https://rezka.test/films/x/500-test.html",
    )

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
        assertThat("без входа разделов закладок нет", details("film.html").folders, empty())
    }
}
