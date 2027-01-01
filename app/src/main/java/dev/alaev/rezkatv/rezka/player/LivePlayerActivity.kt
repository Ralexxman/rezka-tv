package dev.alaev.rezkatv.rezka.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.media3.common.util.UnstableApi
import dev.alaev.rezkatv.R
import dev.alaev.rezkatv.rezka.ChatApi
import dev.alaev.rezkatv.rezka.ChatLog
import dev.alaev.rezkatv.rezka.ChatWebSocket
import dev.alaev.rezkatv.rezka.LiveApi
import dev.alaev.rezkatv.rezka.LiveChannel
import dev.alaev.rezkatv.rezka.LiveChat
import dev.alaev.rezkatv.rezka.LiveFeed
import dev.alaev.rezkatv.rezka.LiveMode
import dev.alaev.rezkatv.rezka.LiveRefusedException
import dev.alaev.rezkatv.rezka.RezkaClient
import dev.alaev.rezkatv.rezka.Settings
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@UnstableApi
class LivePlayerActivity : Activity() {

    private val scope = MainScope()
    private lateinit var overlay: LiveOverlay
    private lateinit var quality: LiveQualityMenu
    private lateinit var chatPanel: LiveChatPanel
    private var playback: LivePlayback? = null
    private var feed: LiveFeed? = null
    private var job: Job? = null
    private var replayAtMs: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(PlayerTheme.of(Settings(this).newYear))
        super.onCreate(savedInstanceState)
        if (intent.hasExtra(EXTRA_REPLAY_AT)) replayAtMs = intent.getLongExtra(EXTRA_REPLAY_AT, 0L)
        overlay = LiveOverlay(this, intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty(), ::switchMode)
        quality = LiveQualityMenu(this)
        chatPanel = LiveChatPanel(this, Settings(this))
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
        val usesButton = overlay.isButtonFocused && LiveKeys.worksOnButton(event.keyCode)
        val choosing = quality.isShowing
        if (ours && usesButton && !choosing) overlay.showControls(paused = playback?.isPlaying == false)
        if (choosing || !ours || usesButton) {
            return (choosing && quality.closes(event)) || super.dispatchKeyEvent(event)
        }
        if (event.repeatCount == 0 || LiveKeys.repeats(event.keyCode)) onControlKey(event)
        return true
    }

    private fun onControlKey(event: KeyEvent) {
        val stepMs = SEEK_STEP_MS * (1 + SeekMath.extraSteps(event.repeatCount))
        if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) overlay.leaveButtons()
        when (LiveKeys.command(event.keyCode, overlay.isFailed, playback?.isPlaying, replayAtMs != null)) {
            LiveKeys.Command.RETRY -> start()

            LiveKeys.Command.PAUSE -> playback?.pause()

            LiveKeys.Command.RESUME -> playback?.resume()

            LiveKeys.Command.SEEK_BACK -> playback?.seekBy(-stepMs)

            LiveKeys.Command.SEEK_FORWARD -> playback?.seekBy(stepMs)

            LiveKeys.Command.FOCUS_ACTION -> {
                overlay.showControls(paused = playback?.isPlaying == false)
                overlay.focusButtons()
            }

            LiveKeys.Command.SHOW_CONTROLS -> overlay.showControls(paused = playback?.isPlaying == false)

            LiveKeys.Command.NONE -> Unit
        }
    }

    private fun switchMode() {
        val next = if (replayAtMs == null) overlay.program?.startMs ?: return else null
        release()
        replayAtMs = next
        start()
    }

    private fun start() {
        release()
        overlay.showMode(replay = replayAtMs != null)
        overlay.showLoading()
        val mode = if (replayAtMs == null) LiveMode.LIVE else LiveMode.DVR
        val channelId = requireNotNull(intent.getStringExtra(EXTRA_CHANNEL_ID))
        val api = LiveApi(RezkaClient.get(this), channelId, mode)
        val opened = LiveFeed(api).also { feed = it }
        job = scope.launch {
            try {
                opened.open()
                val started = LivePlayback(findViewById(R.id.live_video), opened, overlay, scope, replayAtMs)
                playback = started
                quality.attach(started.player)
                launch { overlay.follow(opened.programs, started::timeMs, opened::reloadPrograms) }
                if (mode == LiveMode.LIVE) launch { chatPanel.follow(started::videoTimeMs) { chat(channelId, it) } }
                opened.keepAlive()
            } catch (e: IOException) {
                Log.w(TAG, "live start failed", e)
                overlay.showError(errorText(e))
            }
        }
    }

    private fun chat(channelId: String, onChange: (ChatLog) -> Unit): LiveChat {
        val client = RezkaClient.get(this)
        val api = ChatApi(client, channelId)
        return LiveChat(
            ticket = { withContext(RezkaClient.io) { api.ticket() } },
            connect = { url -> ChatWebSocket.connect(url, client.baseUrl.trimEnd('/')) },
            onChange = onChange,
        )
    }

    private fun release() {
        job?.cancel()
        if (replayAtMs != null) replayAtMs = playback?.timeMs ?: replayAtMs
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
        private const val EXTRA_REPLAY_AT = "replay_at"
        private const val SEEK_STEP_MS = 10_000L

        fun intent(context: Context, channel: LiveChannel, replayAtMs: Long?): Intent {
            val intent = Intent(context, LivePlayerActivity::class.java)
                .putExtra(EXTRA_CHANNEL_ID, channel.id)
                .putExtra(EXTRA_CHANNEL_NAME, channel.name)
            return if (replayAtMs == null) intent else intent.putExtra(EXTRA_REPLAY_AT, replayAtMs)
        }
    }
}
