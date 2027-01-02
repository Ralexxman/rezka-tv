package dev.alaev.rezkatv.rezka.player

import android.media.MediaFormat
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.video.VideoFrameMetadataListener

@UnstableApi
class FrozenStart(private val player: ExoPlayer) :
    Player.Listener,
    VideoFrameMetadataListener {

    @Volatile
    private var frameUs = 0L

    override fun onVideoFrameAboutToBeRendered(
        presentationTimeUs: Long,
        releaseTimeNs: Long,
        format: Format,
        mediaFormat: MediaFormat?,
    ) {
        frameUs = presentationTimeUs
    }

    override fun onRenderedFirstFrame() {
        if (player.currentTimeline.isEmpty) return
        val period = player.currentTimeline.getPeriod(player.currentPeriodIndex, Timeline.Period())
        val frameMs = frameUs / MICROS_IN_MILLI + period.positionInWindowMs
        SeekMath.movingFrom(player.currentPosition, frameMs)?.let(player::seekTo)
    }

    private companion object {
        const val MICROS_IN_MILLI = 1_000
    }
}
