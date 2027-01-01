package dev.alaev.rezkatv.rezka.player

import android.view.KeyEvent
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class LiveKeysTest {

    @Test
    fun pausesPlayingBroadcastOnOk() {
        val expected = LiveKeys.Command.PAUSE
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_CENTER, failed = false, playing = true)
        assertThat("OK во время эфира ставит паузу", command, equalTo(expected))
    }

    @Test
    fun resumesFromLiveMomentAfterPause() {
        val expected = LiveKeys.Command.RESUME_LIVE
        val command = LiveKeys.command(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, failed = false, playing = false)
        assertThat("после паузы эфир продолжается с текущего момента", command, equalTo(expected))
    }

    @Test
    fun showsControlsInsteadOfSeekingOnArrows() {
        val expected = LiveKeys.Command.SHOW_CONTROLS
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_LEFT, failed = false, playing = true)
        assertThat("стрелка в прямом эфире не перематывает", command, equalTo(expected))
    }

    @Test
    fun retriesFailedBroadcastOnOk() {
        val expected = LiveKeys.Command.RETRY
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_CENTER, failed = true, playing = null)
        assertThat("OK после ошибки запускает эфир заново", command, equalTo(expected))
    }

    @Test
    fun ignoresOkWhileBroadcastIsOpening() {
        val expected = LiveKeys.Command.NONE
        val command = LiveKeys.command(KeyEvent.KEYCODE_DPAD_CENTER, failed = false, playing = null)
        assertThat("пока эфир открывается, OK ничего не делает", command, equalTo(expected))
    }

    @Test
    fun leavesBackKeyToTheSystem() {
        val expected = false
        val handled = LiveKeys.handles(KeyEvent.KEYCODE_BACK)
        assertThat("«Назад» закрывает плеер обычным образом", handled, equalTo(expected))
    }
}
