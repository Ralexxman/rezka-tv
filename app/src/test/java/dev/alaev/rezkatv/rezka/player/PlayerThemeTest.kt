package dev.alaev.rezkatv.rezka.player

import dev.alaev.rezkatv.R
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class PlayerThemeTest {

    @Test
    fun dressesPlayerUpWhenModeIsOn() {
        val theme = PlayerTheme.of(newYear = true)
        assertThat("в новогоднем режиме плеер праздничный", theme, equalTo(R.style.Theme_RezkaTv_Player_NewYear))
    }

    @Test
    fun keepsUsualPlayerWhenModeIsOff() {
        val theme = PlayerTheme.of(newYear = false)
        assertThat("без новогоднего режима плеер обычный", theme, equalTo(R.style.Theme_RezkaTv_Player))
    }
}
