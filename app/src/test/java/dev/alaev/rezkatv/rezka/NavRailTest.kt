package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasItem
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.Test

class NavRailTest {

    @Test
    fun hidesNewYearFilmsWhenModeIsOff() {
        val sections = Section.visible(newYear = false)
        assertThat("без режима новогодних фильмов в меню нет", sections, not(hasItem(Section.NEW_YEAR)))
    }

    @Test
    fun showsAllSectionsWhenModeIsOn() {
        val sections = Section.visible(newYear = true)
        val expected = Section.entries.toList()
        assertThat("в новогоднем режиме в меню есть все разделы", sections, equalTo(expected))
    }
}
