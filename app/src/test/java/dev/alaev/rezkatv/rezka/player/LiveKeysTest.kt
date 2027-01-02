package dev.alaev.rezkatv.rezka.player

import android.view.KeyEvent
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class LiveKeysTest {

    @Test
    fun pausesPlayingBroadcastOnOk() {
        val expected = LiveKeys.Command.PAUSE
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_CENTER, failed = false, playing = true, replay = false)
        assertThat("OK во время эфира ставит паузу", command, equalTo(expected))
    }

    @Test
    fun resumesFromLiveMomentAfterPause() {
        val expected = LiveKeys.Command.RESUME
        val key = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        val command = LiveKeys.command(key, failed = false, playing = false, replay = false)
        assertThat("после паузы эфир продолжается с текущего момента", command, equalTo(expected))
    }

    @Test
    fun showsControlsInsteadOfSeekingOnArrows() {
        val expected = LiveKeys.Command.SHOW_CONTROLS
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_LEFT, failed = false, playing = true, replay = false)
        assertThat("стрелка в прямом эфире не перематывает", command, equalTo(expected))
    }

    @Test
    fun retriesFailedBroadcastOnOk() {
        val expected = LiveKeys.Command.RETRY
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_CENTER, failed = true, playing = null, replay = false)
        assertThat("OK после ошибки запускает эфир заново", command, equalTo(expected))
    }

    @Test
    fun ignoresOkWhileBroadcastIsOpening() {
        val expected = LiveKeys.Command.NONE
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_CENTER, failed = false, playing = null, replay = false)
        assertThat("пока эфир открывается, OK ничего не делает", command, equalTo(expected))
    }

    @Test
    fun leavesBackKeyToTheSystem() {
        val expected = false
        val handled = LiveKeys.handles(KeyEvent.KEYCODE_BACK)
        assertThat("«Назад» закрывает плеер обычным образом", handled, equalTo(expected))
    }

    @Test
    fun seeksBackInRecordingOnLeft() {
        val expected = LiveKeys.Command.SEEK_BACK
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_LEFT, failed = false, playing = true, replay = true)
        assertThat("в записи стрелка влево перематывает назад", command, equalTo(expected))
    }

    @Test
    fun seeksForwardInRecordingOnFastForward() {
        val expected = LiveKeys.Command.SEEK_FORWARD
        val key = KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
        val command = LiveKeys.command(key, failed = false, playing = false, replay = true)
        assertThat("в записи кнопка перемотки работает и на паузе", command, equalTo(expected))
    }

    @Test
    fun movesToActionButtonOnDown() {
        val expected = LiveKeys.Command.FOCUS_ACTION
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_DOWN, failed = false, playing = true, replay = false)
        assertThat("стрелка вниз переводит на кнопку панели", command, equalTo(expected))
    }

    @Test
    fun movesBetweenButtonsInsteadOfSeeking() {
        val expected = true
        val actual = LiveKeys.worksOnButton(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertThat("на кнопках вправо переводит фокус", actual, equalTo(expected))
    }

    @Test
    fun leavesButtonsWithUpKey() {
        val expected = false
        val actual = LiveKeys.worksOnButton(KeyEvent.KEYCODE_DPAD_UP)
        assertThat("вверх возвращает управление плееру", actual, equalTo(expected))
    }
}
