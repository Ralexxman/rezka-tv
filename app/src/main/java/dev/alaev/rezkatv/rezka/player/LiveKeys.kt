package dev.alaev.rezkatv.rezka.player

import android.view.KeyEvent

object LiveKeys {

    enum class Command { RETRY, PAUSE, RESUME, SEEK_BACK, SEEK_FORWARD, FOCUS_ACTION, SHOW_CONTROLS, NONE }

    private val CONFIRM = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)
    private val TOGGLE = CONFIRM + KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
    private val BACKWARD = setOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND)
    private val FORWARD = setOf(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
    private val HORIZONTAL = setOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
    private val VERTICAL = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)

    fun handles(keyCode: Int): Boolean = keyCode in TOGGLE || keyCode in VERTICAL || repeats(keyCode)

    fun repeats(keyCode: Int): Boolean = keyCode in BACKWARD || keyCode in FORWARD

    fun worksOnButton(keyCode: Int): Boolean = keyCode in CONFIRM + HORIZONTAL

    fun command(keyCode: Int, failed: Boolean, playing: Boolean?, replay: Boolean): Command = when {
        failed -> if (keyCode in TOGGLE) Command.RETRY else Command.NONE
        playing == null -> Command.NONE
        keyCode in TOGGLE -> if (playing) Command.PAUSE else Command.RESUME
        keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> Command.FOCUS_ACTION
        replay && keyCode in BACKWARD -> Command.SEEK_BACK
        replay && keyCode in FORWARD -> Command.SEEK_FORWARD
        else -> Command.SHOW_CONTROLS
    }
}
