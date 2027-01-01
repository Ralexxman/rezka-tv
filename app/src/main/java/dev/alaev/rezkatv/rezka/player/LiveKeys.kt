package dev.alaev.rezkatv.rezka.player

import android.view.KeyEvent

object LiveKeys {

    enum class Command { RETRY, PAUSE, RESUME_LIVE, SHOW_CONTROLS, NONE }

    private val TOGGLE = setOf(
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
    )
    private val ARROWS = setOf(
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
    )

    fun handles(keyCode: Int): Boolean = keyCode in TOGGLE || keyCode in ARROWS

    fun command(keyCode: Int, failed: Boolean, playing: Boolean?): Command = when {
        failed -> if (keyCode in TOGGLE) Command.RETRY else Command.NONE
        playing == null -> Command.NONE
        keyCode !in TOGGLE -> Command.SHOW_CONTROLS
        playing -> Command.PAUSE
        else -> Command.RESUME_LIVE
    }
}
