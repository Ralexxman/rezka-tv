package dev.alaev.rezkatv.rezka.player

import android.app.Activity
import android.view.KeyEvent
import android.view.View
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.hls.HlsManifest
import dev.alaev.rezkatv.R
import dev.alaev.rezkatv.rezka.ChoicePanel
import dev.alaev.rezkatv.rezka.LiveQuality

@UnstableApi
class LiveQualityMenu(private val activity: Activity) : Player.Listener {

    private val panel = ChoicePanel(activity.findViewById(R.id.choice_panel))
    private var player: Player? = null
    private var chosen: Int? = null

    val isShowing get() = panel.isShowing

    init {
        activity.findViewById<View>(R.id.live_quality).setOnClickListener { show() }
    }

    fun attach(next: Player) {
        player = next
        next.addListener(this)
    }

    fun closes(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return false
        if (event.action == KeyEvent.ACTION_UP) panel.hide()
        return true
    }

    override fun onTracksChanged(tracks: Tracks) = apply()

    override fun onTimelineChanged(timeline: Timeline, reason: Int) = apply()

    private fun show() {
        val current = player ?: return
        val choices = choices(current)
        val size = current.videoSize
        val playing = label(LiveQuality.of(size.width, size.height))
        val auto = if (size.width > 0) R.string.quality_auto_current else R.string.quality_auto
        val labels = listOf(activity.getString(auto, playing)) + choices.map(::label)
        panel.show(activity.getString(R.string.action_quality), labels, choices.indexOf(chosen) + 1) { i ->
            chosen = choices.getOrNull(i - 1)
            apply()
        }
    }

    private fun apply() {
        val current = player ?: return
        val video = video(current) ?: return
        val served = choices(current)
        val parameters = current.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        val fixed = chosen?.takeIf { it in served }
        if (fixed == null) limit(parameters, video, served) else fix(parameters, video, fixed)
        val next = parameters.build()
        if (next != current.trackSelectionParameters) current.trackSelectionParameters = next
    }

    private fun limit(parameters: TrackSelectionParameters.Builder, video: Tracks.Group, served: List<Int>) {
        val formats = (0 until video.length).map(video::getTrackFormat)
            .filter { LiveQuality.of(it.width, it.height) in served }
        if (formats.isEmpty()) return
        parameters.setMaxVideoSize(formats.maxOf { it.width }, formats.maxOf { it.height })
    }

    private fun fix(parameters: TrackSelectionParameters.Builder, video: Tracks.Group, quality: Int) {
        val index = qualities(video).indexOf(quality)
        parameters.setOverrideForType(TrackSelectionOverride(video.mediaTrackGroup, index))
    }

    private fun choices(current: Player): List<Int> {
        val video = video(current) ?: return emptyList()
        val supported = qualities(video).filterIndexed { i, _ -> video.isTrackSupported(i) }
        val positionUs = current.currentPosition * C.MICROS_PER_SECOND / C.MILLIS_PER_SECOND
        val segments = (current.currentManifest as? HlsManifest)?.mediaPlaylist?.segments.orEmpty()
        val segment = segments.lastOrNull { it.relativeStartTimeUs <= positionUs } ?: segments.firstOrNull()
        return LiveQuality.choices(supported, segment?.url.orEmpty())
    }
}

@UnstableApi
private fun video(player: Player): Tracks.Group? =
    player.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_VIDEO }

@UnstableApi
private fun qualities(video: Tracks.Group): List<Int> =
    (0 until video.length).map(video::getTrackFormat).map { LiveQuality.of(it.width, it.height) }

private fun label(quality: Int) = "${quality}p"
