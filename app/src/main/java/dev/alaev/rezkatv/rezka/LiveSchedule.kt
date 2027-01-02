package dev.alaev.rezkatv.rezka

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object LiveSchedule {

    enum class Kind { PAST, NOW, FUTURE }

    enum class Action { LIVE, REPLAY, NONE }

    private const val DVR_WINDOW_MS = 86_400_000L
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

    fun kind(program: LiveProgram, nowMs: Long): Kind = when {
        nowMs < program.startMs -> Kind.FUTURE
        nowMs < program.endMs -> Kind.NOW
        else -> Kind.PAST
    }

    fun currentIndex(programs: List<LiveProgram>, nowMs: Long): Int =
        programs.indexOfFirst { kind(it, nowMs) == Kind.NOW }

    fun progress(program: LiveProgram, nowMs: Long): Float {
        val span = program.endMs - program.startMs
        return when {
            span <= 0L || nowMs <= program.startMs -> 0f
            nowMs >= program.endMs -> 1f
            else -> (nowMs - program.startMs).toFloat() / span
        }
    }

    fun action(program: LiveProgram, nowMs: Long): Action = when (kind(program, nowMs)) {
        Kind.NOW -> Action.LIVE
        Kind.PAST -> if (program.startMs > nowMs - DVR_WINDOW_MS) Action.REPLAY else Action.NONE
        Kind.FUTURE -> Action.NONE
    }

    fun nextRefreshAtMs(programs: List<LiveProgram>, nowMs: Long): Long? =
        programs.firstOrNull { kind(it, nowMs) == Kind.NOW }?.endMs
            ?: programs.firstOrNull { it.startMs > nowMs }?.startMs

    fun formatTimeRange(program: LiveProgram, zone: ZoneId = ZoneId.systemDefault()): String {
        val fmt = TIME_FORMAT.withZone(zone)
        val start = fmt.format(Instant.ofEpochMilli(program.startMs))
        val end = fmt.format(Instant.ofEpochMilli(program.endMs))
        return "$start – $end"
    }
}
