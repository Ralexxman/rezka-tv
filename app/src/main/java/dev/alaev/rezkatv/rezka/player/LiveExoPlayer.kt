package dev.alaev.rezkatv.rezka.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import dev.alaev.rezkatv.rezka.RezkaClient

@UnstableApi
object LiveExoPlayer {

    private const val TIMEOUT_MS = 20_000
    private const val MIN_BUFFER_MS = 15_000
    private const val MAX_BUFFER_MS = 30_000
    private const val START_BUFFER_MS = 1_500
    private const val RESUME_BUFFER_MS = 3_000

    fun create(context: Context, sign: (String) -> String): ExoPlayer {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(RezkaClient.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(TIMEOUT_MS)
            .setReadTimeoutMs(TIMEOUT_MS)
        val signed = ResolvingDataSource.Factory(http) { it.withUri(Uri.parse(sign(it.uri.toString()))) }
        val buffers = DefaultLoadControl.Builder()
            .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, START_BUFFER_MS, RESUME_BUFFER_MS)
            .build()
        val audio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        return ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setMediaSourceFactory(HlsMediaSource.Factory(signed))
            .setLoadControl(buffers)
            .setAudioAttributes(audio, true)
            .build()
    }
}
