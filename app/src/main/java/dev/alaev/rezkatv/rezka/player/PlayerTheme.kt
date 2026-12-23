package dev.alaev.rezkatv.rezka.player

import dev.alaev.rezkatv.R

object PlayerTheme {

    fun of(newYear: Boolean): Int = if (newYear) R.style.Theme_RezkaTv_Player_NewYear else R.style.Theme_RezkaTv_Player
}
