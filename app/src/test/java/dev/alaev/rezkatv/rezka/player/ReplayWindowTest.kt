package dev.alaev.rezkatv.rezka.player

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Test

class ReplayWindowTest {

    @Test
    fun findsFilmStartByShowTime() {
        val expected = 600_000L
        val actual = ReplayWindow(startMs = 1_000_000, durationMs = 3_600_000).positionOf(1_600_000)
        assertThat("место в записи — время показа минус начало записи", actual, equalTo(expected))
    }

    @Test
    fun rejectsFilmOlderThanRecording() {
        val actual = ReplayWindow(startMs = 1_000_000, durationMs = 3_600_000).positionOf(999_999)
        assertThat("фильм раньше начала записи недоступен", actual, nullValue())
    }

    @Test
    fun rejectsFilmNotRecordedYet() {
        val actual = ReplayWindow(startMs = 1_000_000, durationMs = 3_600_000).positionOf(4_600_000)
        assertThat("того, что ещё не записано, в записи нет", actual, nullValue())
    }

    @Test
    fun keepsSeekingAwayFromDisappearingStart() {
        val expected = 1_030_000L
        val actual = ReplayWindow(startMs = 1_000_000, durationMs = 3_600_000).clamp(0)
        assertThat("перемотка назад не уходит за начало записи", actual, equalTo(expected))
    }

    @Test
    fun keepsSeekingBehindLiveMoment() {
        val expected = 4_570_000L
        val actual = ReplayWindow(startMs = 1_000_000, durationMs = 3_600_000).clamp(9_000_000)
        assertThat("перемотка вперёд не обгоняет эфир", actual, equalTo(expected))
    }
}
