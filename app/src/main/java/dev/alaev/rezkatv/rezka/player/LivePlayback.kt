package dev.alaev.rezkatv.rezka.player

import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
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
) : Player.Listener {

    private val player = LiveExoPlayer.create(view.context, feed::sign)
    private var recovery: Job? = null

    val isPlaying get() = player.playWhenReady

    init {
        view.player = player
        player.addListener(this)
        player.playWhenReady = true
        load()
    }

    fun pause() = player.pause()

    fun resume() {
        player.seekToDefaultPosition()
        player.play()
    }

    fun release() {
        recovery?.cancel()
        view.player = null
        player.release()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState != Player.STATE_READY || !overlay.isLoading) return
        overlay.showVideo()
        overlay.showControls(!isPlaying)
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = overlay.showControls(!playWhenReady)

    override fun onPlayerError(error: PlaybackException) {
        Log.w(TAG, "live playback interrupted", error)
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

    private companion object {
        const val TAG = "RezkaTv"
        const val RECOVERY_DELAY_MS = 5_000L
        val NETWORK_ERRORS = 2_000..2_999
    }
}
