package dev.alaev.rezkatv.rezka

import android.view.KeyEvent
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class PanelsTest {

    @Test
    fun readsLeftAsStepBack() {
        val back = -1
        assertThat("«влево» ведёт к сезонам", horizontalStep(KeyEvent.KEYCODE_DPAD_LEFT), equalTo(back))
    }

    @Test
    fun readsRightAsStepForward() {
        val forward = 1
        assertThat("«вправо» ведёт к сериям", horizontalStep(KeyEvent.KEYCODE_DPAD_RIGHT), equalTo(forward))
    }

    @Test
    fun leavesVerticalKeysToTheList() {
        val none = 0
        assertThat("«вниз» листает список", horizontalStep(KeyEvent.KEYCODE_DPAD_DOWN), equalTo(none))
    }
}
