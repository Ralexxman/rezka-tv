package dev.alaev.rezkatv.rezka.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.media3.common.util.UnstableApi
import dev.alaev.rezkatv.R
import dev.alaev.rezkatv.rezka.LiveApi
import dev.alaev.rezkatv.rezka.LiveChannel
import dev.alaev.rezkatv.rezka.LiveFeed
import dev.alaev.rezkatv.rezka.LiveRefusedException
import dev.alaev.rezkatv.rezka.RezkaClient
import dev.alaev.rezkatv.rezka.Settings
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.IOException

@UnstableApi
class LivePlayerActivity : Activity() {

    private val scope = MainScope()
    private lateinit var api: LiveApi
    private lateinit var overlay: LiveOverlay
    private var playback: LivePlayback? = null
    private var feed: LiveFeed? = null
    private var job: Job? = null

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
        when (LiveKeys.command(keyCode, overlay.isFailed, playback?.isPlaying)) {
            LiveKeys.Command.RETRY -> start()
            LiveKeys.Command.PAUSE -> playback?.pause()
            LiveKeys.Command.RESUME_LIVE -> playback?.resume()
            LiveKeys.Command.SHOW_CONTROLS -> overlay.showControls(paused = playback?.isPlaying == false)
            LiveKeys.Command.NONE -> Unit
        }
    }

    private fun start() {
        release()
        overlay.showLoading()
        val opened = LiveFeed(api).also { feed = it }
        job = scope.launch {
            try {
                opened.open()
                playback = LivePlayback(findViewById(R.id.live_video), opened, overlay, scope)
                launch { overlay.followTitle(opened.programs, opened::reloadPrograms) }
                opened.keepAlive()
            } catch (e: IOException) {
                Log.w(TAG, "live start failed", e)
                overlay.showError(errorText(e))
            }
        }
    }

    private fun release() {
        job?.cancel()
        playback?.release()
        playback = null
        feed?.close()
        feed = null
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
