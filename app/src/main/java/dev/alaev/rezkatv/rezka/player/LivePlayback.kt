package dev.alaev.rezkatv.rezka.player

import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import dev.alaev.rezkatv.R
import dev.alaev.rezkatv.rezka.LiveFeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@UnstableApi
class LivePlayback(
    private val view: PlayerView,
    private val feed: LiveFeed,
    private val overlay: LiveOverlay,
    private val scope: CoroutineScope,
    replayAtMs: Long?,
) : Player.Listener {

    val player = LiveExoPlayer.create(view.context, feed::sign)
    private val isReplay = replayAtMs != null
    private var targetMs = replayAtMs
    private var recovery: Job? = null
    private var seeking: Job? = null

    private val window: ReplayWindow?
        get() {
            if (player.currentTimeline.isEmpty) return null
            val current = player.currentTimeline.getWindow(player.currentMediaItemIndex, Timeline.Window())
            if (current.windowStartTimeMs == C.TIME_UNSET || current.durationMs == C.TIME_UNSET) return null
            return ReplayWindow(current.windowStartTimeMs, current.durationMs)
        }

    val isPlaying get() = player.playWhenReady

    val timeMs: Long
        get() = targetMs
            ?: window?.takeIf { isReplay }?.let { it.startMs + player.currentPosition }
            ?: System.currentTimeMillis()

    val videoTimeMs: Long? get() = window?.let { it.startMs + player.currentPosition }

    init {
        view.player = player
        player.addListener(this)
        if (!isReplay) {
            val frozenStart = FrozenStart(player)
            player.addListener(frozenStart)
            player.setVideoFrameMetadataListener(frozenStart)
        }
        player.playWhenReady = true
        load()
    }

    fun pause() = player.pause()

    fun resume() {
        if (!isReplay) player.seekToDefaultPosition()
        player.play()
    }

    fun seekBy(deltaMs: Long) {
        targetMs = window?.clamp(timeMs + deltaMs) ?: return
        overlay.showTime(timeMs)
        overlay.showControls(!isPlaying)
        seeking?.cancel()
        seeking = scope.launch {
            delay(SEEK_DELAY_MS)
            jump()
        }
    }

    fun release() {
        recovery?.cancel()
        seeking?.cancel()
        view.player = null
        player.release()
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        if (seeking?.isActive != true) jump()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState != Player.STATE_READY || targetMs != null || !overlay.isLoading) return
        overlay.showVideo()
        overlay.showControls(!isPlaying)
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = overlay.showControls(!playWhenReady)

    override fun onPlayerError(error: PlaybackException) {
        Log.w(TAG, "live playback interrupted", error)
        if (isReplay) targetMs = timeMs
        when (error.errorCode) {
            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> load()
            in NETWORK_ERRORS -> recover()
            else -> overlay.showError(view.context.getString(R.string.player_error))
        }
    }

    private fun load() {
        val item = MediaItem.Builder().setUri(feed.url).setMimeType(MimeTypes.APPLICATION_M3U8).build()
        player.setMediaItem(item)
        player.prepare()
    }

    private fun recover() {
        overlay.showLoading()
        recovery?.cancel()
        recovery = scope.launch {
            delay(RECOVERY_DELAY_MS)
            feed.renew()
            load()
        }
    }

    private fun jump() {
        val target = targetMs ?: return
        val position = (window ?: return).positionOf(target)
        if (position == null) {
            player.stop()
            val reason = view.context.getString(R.string.live_unavailable)
            overlay.showError(view.context.getString(R.string.live_refused, reason))
        } else {
            targetMs = null
            player.seekTo(position)
        }
    }

    private companion object {
        const val TAG = "RezkaTv"
        const val SEEK_DELAY_MS = 400L
        const val RECOVERY_DELAY_MS = 5_000L
        val NETWORK_ERRORS = 2_000..2_999
    }
}
