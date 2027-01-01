package dev.alaev.rezkatv.rezka.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import dev.alaev.rezkatv.R
import dev.alaev.rezkatv.rezka.LiveApi
import dev.alaev.rezkatv.rezka.LiveBroadcast
import dev.alaev.rezkatv.rezka.LiveChannel
import dev.alaev.rezkatv.rezka.LiveRefusedException
import dev.alaev.rezkatv.rezka.RezkaClient
import dev.alaev.rezkatv.rezka.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@UnstableApi
class LivePlayerActivity : Activity() {

    private val scope = MainScope()
    private lateinit var api: LiveApi
    private lateinit var overlay: LiveOverlay
    private var player: ExoPlayer? = null
    private var broadcast: LiveBroadcast? = null
    private var job: Job? = null

    private val listener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            overlay.showVideo()
            overlay.showControls(paused = false)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = overlay.showControls(!playWhenReady)

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                player?.seekToDefaultPosition()
                player?.prepare()
            } else {
                Log.w(TAG, "live playback failed", error)
                overlay.showError(getString(R.string.player_error))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(PlayerTheme.of(Settings(this).newYear))
        super.onCreate(savedInstanceState)
        api = LiveApi(RezkaClient.get(this), requireNotNull(intent.getStringExtra(EXTRA_CHANNEL_ID)))
        overlay = LiveOverlay(this, intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty())
    }

    override fun onStart() {
        super.onStart()
        start()
    }

    override fun onStop() {
        release()
        super.onStop()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val ours = event.action == KeyEvent.ACTION_DOWN && LiveKeys.handles(event.keyCode)
        if (!ours) return super.dispatchKeyEvent(event)
        if (event.repeatCount == 0) onControlKey(event.keyCode)
        return true
    }

    private fun onControlKey(keyCode: Int) {
        when (LiveKeys.command(keyCode, overlay.isFailed, player?.playWhenReady)) {
            LiveKeys.Command.RETRY -> start()

            LiveKeys.Command.PAUSE -> player?.pause()

            LiveKeys.Command.RESUME_LIVE -> {
                player?.seekToDefaultPosition()
                player?.play()
            }

            LiveKeys.Command.SHOW_CONTROLS -> overlay.showControls(paused = player?.playWhenReady == false)

            LiveKeys.Command.NONE -> Unit
        }
    }

    private fun start() {
        release()
        overlay.showLoading()
        job = scope.launch {
            try {
                val opened = withContext(RezkaClient.io) { api.open().also { if (!isActive) close(it) } }
                broadcast = opened
                play(opened.session.url)
                overlay.followTitle(opened.programs)
            } catch (e: IOException) {
                Log.w(TAG, "live start failed", e)
                overlay.showError(errorText(e))
            }
        }
    }

    private fun play(url: String) {
        val item = MediaItem.Builder().setUri(url).setMimeType(MimeTypes.APPLICATION_M3U8).build()
        player = LiveExoPlayer.create(this).also {
            findViewById<PlayerView>(R.id.live_video).player = it
            it.addListener(listener)
            it.setMediaItem(item)
            it.prepare()
            it.play()
        }
    }

    private fun release() {
        job?.cancel()
        findViewById<PlayerView>(R.id.live_video).player = null
        player?.release()
        player = null
        broadcast?.let(::close)
        broadcast = null
    }

    private fun close(opened: LiveBroadcast) {
        val live = api
        CoroutineScope(RezkaClient.io).launch {
            try {
                live.close(opened)
            } catch (e: IOException) {
                Log.w(TAG, "live stop failed", e)
            }
        }
    }

    private fun errorText(e: IOException): String =
        if (e is LiveRefusedException) getString(R.string.live_refused, e.message) else getString(R.string.player_error)

    companion object {
        private const val TAG = "RezkaTv"
        private const val EXTRA_CHANNEL_ID = "channel_id"
        private const val EXTRA_CHANNEL_NAME = "channel_name"

        fun intent(context: Context, channel: LiveChannel): Intent = Intent(context, LivePlayerActivity::class.java)
            .putExtra(EXTRA_CHANNEL_ID, channel.id)
            .putExtra(EXTRA_CHANNEL_NAME, channel.name)
    }
}
