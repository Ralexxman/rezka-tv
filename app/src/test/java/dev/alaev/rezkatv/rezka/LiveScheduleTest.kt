package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test
import java.time.ZoneId

class LiveScheduleTest {

    private fun samplePrograms() = listOf(
        LiveProgram("1", "Первый", 1_000L, 2_000L),
        LiveProgram("2", "Второй", 2_000L, 6_000L),
        LiveProgram("3", "Третий", 6_000L, 9_000L),
    )

    @Test
    fun computesProgressFractionWithinShow() {
        val expected = 0.25f
        val fraction = LiveSchedule.progress(samplePrograms()[1], 3_000L)
        assertThat("доля прошедшего времени внутри текущего показа", fraction, equalTo(expected))
    }

    @Test
    fun clampsProgressOutsideShowBounds() {
        val expected = listOf(0f, 1f)
        val p = samplePrograms()[1]
        val bounds = listOf(LiveSchedule.progress(p, 1_500L), LiveSchedule.progress(p, 7_000L))
        assertThat("доля прошедшего ограничена от 0 до 1", bounds, equalTo(expected))
    }

    @Test
    fun classifiesProgramsByTimeAtGivenMoment() {
        val expected = listOf(LiveSchedule.Kind.PAST, LiveSchedule.Kind.NOW, LiveSchedule.Kind.FUTURE)
        val kinds = samplePrograms().map { LiveSchedule.kind(it, 3_000L) }
        assertThat("вид показа вычисляется по времени", kinds, equalTo(expected))
    }

    @Test
    fun returnsLiveActionForCurrentProgram() {
        val expected = LiveSchedule.Action.LIVE
        val action = LiveSchedule.action(samplePrograms()[1], 3_000L)
        assertThat("OK на текущем фильме запускает прямой эфир", action, equalTo(expected))
    }

    @Test
    fun returnsReplayActionForRecentPastProgram() {
        val expected = LiveSchedule.Action.REPLAY
        val nowMs = 86_400_000L
        val past = LiveProgram("2", "Недавний", 1L, 5_000L)
        val action = LiveSchedule.action(past, nowMs)
        assertThat("OK на прошедшем фильме младше 24 часов включает запись", action, equalTo(expected))
    }

    @Test
    fun returnsNoneActionForExpiredPastProgram() {
        val expected = LiveSchedule.Action.NONE
        val nowMs = 86_401_000L
        val expired = LiveProgram("1", "Старый", 1_000L, 5_000L)
        val action = LiveSchedule.action(expired, nowMs)
        assertThat("фильм старше 24 часов недоступен для просмотра", action, equalTo(expected))
    }

    @Test
    fun returnsNoneActionForFutureProgram() {
        val expected = LiveSchedule.Action.NONE
        val action = LiveSchedule.action(samplePrograms()[2], 3_000L)
        assertThat("OK на будущем фильме ничего не делает", action, equalTo(expected))
    }

    @Test
    fun formatsTimeRangeInGivenZone() {
        val expected = "14:00 – 16:00"
        val program = LiveProgram("1", "Фильм", 1_798_812_000_000L, 1_798_819_200_000L)
        val text = LiveSchedule.formatTimeRange(program, ZoneId.of("UTC"))
        assertThat("время показа форматируется по переданному часовому поясу", text, equalTo(expected))
    }
}
