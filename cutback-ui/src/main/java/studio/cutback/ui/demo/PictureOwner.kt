package studio.cutback.ui.demo

import android.content.Context
import android.net.Uri
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.DecoderCounters
import kotlinx.coroutines.flow.MutableStateFlow
import studio.cutback.ui.PlayStatus
import studio.cutback.ui.StreamInfo

/** What the format says, and nothing more. HDR10+ is not told apart from HDR10 here, so it is reported as HDR10. */
@OptIn(UnstableApi::class)
fun streamInfo(video: Format?, size: VideoSize?, audio: Format?): StreamInfo {
    val c = video?.colorInfo
    val dolby = video?.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION
    return StreamInfo(
        width = size?.width?.takeIf { it > 0 } ?: video?.width?.takeIf { it > 0 },
        height = size?.height?.takeIf { it > 0 } ?: video?.height?.takeIf { it > 0 },
        fps = video?.frameRate?.takeIf { it > 0 },
        audioChannels = audio?.channelCount?.takeIf { it > 0 },
        hdr = when {
            dolby -> StreamInfo.Hdr.DOLBY_VISION
            c?.colorTransfer == C.COLOR_TRANSFER_ST2084 -> StreamInfo.Hdr.HDR10
            c?.colorTransfer == C.COLOR_TRANSFER_HLG -> StreamInfo.Hdr.HLG
            else -> null
        },
    )
}

/** The only player in the demo for ordinary viewing. Live TV and movies share it, so sound can never double. */
@OptIn(UnstableApi::class)
class PictureOwner(context: Context, focus: Boolean = true) {
    data class State(val status: PlayStatus = PlayStatus.IDLE, val info: StreamInfo? = null, val error: String? = null, val tracks: List<String> = emptyList(), val track: Int = 0)

    val state = MutableStateFlow(State())
    /** Test aid: stop on the first real decoded frame, for screenshots on machines too slow to play video. */
    var holdFirstFrame = false
    var starts = 0; private set
    var dropped = 0; private set
    val player: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), focus)
        setHandleAudioBecomingNoisy(true)
    }

    init {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(s: Int) = refresh()
            override fun onIsPlayingChanged(p: Boolean) = refresh()
            override fun onRenderedFirstFrame() { android.util.Log.i("CUTBACK", "first frame ${player.videoFormat}"); if (holdFirstFrame) player.pause(); refresh() }
            override fun onVideoSizeChanged(v: VideoSize) = refresh()
            override fun onTracksChanged(t: Tracks) = refresh()
            override fun onPlayerError(e: PlaybackException) { state.value = State(PlayStatus.ERROR, error = plain(e)) }
        })
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onDroppedVideoFrames(t: AnalyticsListener.EventTime, n: Int, ms: Long) { dropped += n; android.util.Log.i("CUTBACK", "dropped total=$dropped") }
            override fun onVideoDisabled(t: AnalyticsListener.EventTime, c: DecoderCounters) { android.util.Log.i("CUTBACK", "rendered=${c.renderedOutputBufferCount} dropped=${c.droppedBufferCount}") }
        })
    }

    private fun plain(e: PlaybackException) = when (e.errorCode) {
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "The stream wasn't found."
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "The connection dropped."
        in 4000..4999 -> "This box can't play this kind of video."
        else -> "The stream stopped (${e.errorCodeName})."
    }

    private fun audioGroups() = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }

    private fun refresh() {
        if (player.playerError != null) return
        val st = when (player.playbackState) { Player.STATE_BUFFERING -> PlayStatus.BUFFERING; Player.STATE_READY -> PlayStatus.PLAYING; else -> PlayStatus.IDLE }
        val g = audioGroups()
        state.value = State(
            st, if (st == PlayStatus.PLAYING) streamInfo(player.videoFormat, player.videoSize, player.audioFormat) else null, null,
            g.mapIndexed { i, a -> val f = a.getTrackFormat(0); listOfNotNull(f.label ?: f.language?.takeIf { it != "und" }?.uppercase() ?: "Track ${i + 1}", StreamInfo(audioChannels = f.channelCount).audio).joinToString("  •  ") },
            maxOf(0, g.indexOfFirst { it.isSelected }),
        )
    }

    fun play(uri: Uri, loop: Boolean, at: Long = 0) {
        starts++
        android.util.Log.i("CUTBACK", "start #$starts $uri")
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setMediaItem(MediaItem.fromUri(uri), at)
        player.prepare()
        player.playWhenReady = true
        refresh()
    }

    fun pickAudio(i: Int) { audioGroups().getOrNull(i)?.let { player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setOverrideForType(TrackSelectionOverride(it.mediaTrackGroup, 0)).build() } }
    fun retry() { player.prepare(); player.play() }
    fun stop() { player.stop(); player.clearMediaItems(); state.value = State() }
    fun release() = player.release()

    @Composable
    fun Surface(modifier: Modifier) = AndroidView({ SurfaceView(it).also { v -> player.setVideoSurfaceView(v) } }, modifier, onRelease = { player.clearVideoSurfaceView(it) })
}
