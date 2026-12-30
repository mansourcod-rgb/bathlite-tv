package com.bathlite.tv.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import com.bathlite.tv.model.Channel

@OptIn(UnstableApi::class)
class PlayerManager(
    private val context: Context,
    private val listener: Listener
) {

    interface Listener {
        fun onPlaybackStateChanged(isBuffering: Boolean, isPlaying: Boolean, isReady: Boolean)
        fun onReconnecting(attempt: Int, maxAttempts: Int)
        fun onPlaybackError(message: String)
        fun onTelemetryUpdated(resolutionLabel: String, bandwidthLabel: String, bufferSeconds: Long)
        fun onTracksChanged()
    }

    var player: ExoPlayer? = null
        private set

    private var trackSelector: DefaultTrackSelector? = null
    private var bandwidthMeter: DefaultBandwidthMeter? = null

    private var currentChannel: Channel? = null
    private var currentMode: StreamMode = StreamMode.ULTRA_LOW
    private var currentBufferProfile: BufferProfile = BufferProfile.STABLE
    private var isMuted: Boolean = false

    private val handler = Handler(Looper.getMainLooper())
    private var retryAttempt = 0
    private val maxRetryAttempts = 5
    private val retryDelaysMs = longArrayOf(1_500L, 3_000L, 5_000L, 8_000L, 12_000L)

    private var retryRunnable: Runnable? = null

    private val telemetryRunnable = object : Runnable {
        override fun run() {
            emitTelemetry()
            handler.postDelayed(this, 1_500L)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val p = player ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    listener.onPlaybackStateChanged(
                        isBuffering = true,
                        isPlaying = false,
                        isReady = false
                    )
                }

                Player.STATE_READY -> {
                    retryAttempt = 0
                    cancelRetry()
                    listener.onPlaybackStateChanged(
                        isBuffering = false,
                        isPlaying = p.isPlaying,
                        isReady = true
                    )
                    emitTelemetry()
                }

                Player.STATE_ENDED -> {
                    // For live TV streams that unexpectedly terminate, attempt smooth reconnect
                    scheduleReconnect()
                }

                Player.STATE_IDLE -> {
                    listener.onPlaybackStateChanged(
                        isBuffering = false,
                        isPlaying = false,
                        isReady = false
                    )
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val p = player ?: return
            if (p.playbackState == Player.STATE_READY) {
                listener.onPlaybackStateChanged(
                    isBuffering = false,
                    isPlaying = isPlaying,
                    isReady = true
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            listener.onTracksChanged()
            emitTelemetry()
        }

        override fun onPlayerError(error: PlaybackException) {
            if (currentChannel == null) return
            if (retryAttempt < maxRetryAttempts) {
                scheduleReconnect()
            } else {
                val friendly = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "انقطع الاتصال بالشبكة أو البث بطيء جداً"
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                        "البث غير متاح حالياً من المصدر"
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                        "صيغة هذا الرابط غير مدعومة"
                    else -> "تعذّر تشغيل هذه القناة حالياً"
                }
                listener.onPlaybackError(friendly)
            }
        }
    }

    fun buildPlayer(mode: StreamMode, bufferProfile: BufferProfile) {
        currentMode = mode
        currentBufferProfile = bufferProfile

        releaseInternal()

        val adaptiveFactory = AdaptiveTrackSelection.Factory(
            /* minDurationForQualityIncreaseMs = */ 12_000,
            /* maxDurationForQualityDecreaseMs = */ 4_000,
            /* minDurationToRetainAfterDiscardMs = */ 20_000,
            /* bandwidthFraction = */ 0.65f
        )

        val selector = DefaultTrackSelector(context, adaptiveFactory)
        trackSelector = selector

        val bwMeter = DefaultBandwidthMeter.Builder(context)
            .setInitialBitrateEstimate(450_000L) // Conservative start for weak networks
            .build()
        bandwidthMeter = bwMeter

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                bufferProfile.minBufferMs,
                bufferProfile.maxBufferMs,
                bufferProfile.bufferForPlaybackMs,
                bufferProfile.bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("BathLite/1.0 (Android; LowBandwidthTV)")
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)

        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        val audioAttrs = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val exo = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .setBandwidthMeter(bwMeter)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))
            )
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        exo.volume = if (isMuted) 0f else 1f
        exo.addListener(playerListener)
        player = exo

        applyStreamMode(mode)
        handler.removeCallbacks(telemetryRunnable)
        handler.post(telemetryRunnable)

        currentChannel?.let { playChannel(it, resetRetries = false) }
    }

    fun playChannel(channel: Channel, resetRetries: Boolean = true) {
        currentChannel = channel
        if (resetRetries) {
            retryAttempt = 0
            cancelRetry()
        }

        val p = player ?: run {
            buildPlayer(currentMode, currentBufferProfile)
            return
        }

        val userAgent = channel.httpUserAgent?.takeIf { it.isNotBlank() }
            ?: "BathLite/1.1 (Android; LowBandwidthTV)"
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)

        channel.httpReferrer?.takeIf { it.isNotBlank() }?.let { ref ->
            httpFactory.setDefaultRequestProperties(mapOf("Referer" to ref))
        }

        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val uri = Uri.parse(channel.url)
        val mediaItem = MediaItem.fromUri(uri)

        val isHls = channel.url.contains(".m3u8", ignoreCase = true)
        val isDash = channel.url.contains(".mpd", ignoreCase = true)
        val mediaSource = when {
            isHls -> HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))
                .createMediaSource(mediaItem)
            isDash -> DashMediaSource.Factory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))
                .createMediaSource(mediaItem)
            else -> DefaultMediaSourceFactory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))
                .createMediaSource(mediaItem)
        }

        // Clear any manual per-channel override when switching channels
        trackSelector?.let { selector ->
            selector.parameters = selector.buildUponParameters()
                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                .build()
        }

        p.setMediaSource(mediaSource)
        p.prepare()
        p.playWhenReady = true
    }

    fun applyStreamMode(mode: StreamMode) {
        currentMode = mode
        val selector = trackSelector ?: return
        val builder = selector.buildUponParameters()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)

        if (mode.audioOnly) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            if (mode == StreamMode.AUTO) {
                builder.clearVideoSizeConstraints()
                    .setMaxVideoBitrate(Int.MAX_VALUE)
            } else {
                builder.setMaxVideoSize(mode.maxWidth, mode.maxHeight)
                    .setMaxVideoBitrate(mode.maxBitrateBps)
            }
        }

        selector.parameters = builder.build()
        emitTelemetry()
    }

    fun getAvailableVideoQualities(): List<VideoQualityOption> {
        val p = player ?: return emptyList()
        val options = mutableListOf<VideoQualityOption>()
        val groups = p.currentTracks.groups
        for (gIndex in 0 until groups.size) {
            val group = groups[gIndex]
            if (group.type != C.TRACK_TYPE_VIDEO) continue
            for (tIndex in 0 until group.length) {
                if (!group.isTrackSupported(tIndex)) continue
                val format = group.getTrackFormat(tIndex)
                val height = format.height
                val width = format.width
                val bitrate = format.bitrate
                if (height <= 0 && bitrate <= 0) continue
                val brText = if (bitrate > 0) " • ${formatBitrate(bitrate)}" else ""
                val resText = if (height > 0) "${height}p" else "فيديو"
                options.add(
                    VideoQualityOption(
                        label = "$resText$brText",
                        groupIndex = gIndex,
                        trackIndex = tIndex,
                        width = width,
                        height = height,
                        bitrate = bitrate
                    )
                )
            }
        }
        return options
            .distinctBy { "${it.height}_${it.bitrate / 50_000}" }
            .sortedWith(compareBy({ it.height }, { it.bitrate }))
    }

    fun selectManualQuality(option: VideoQualityOption) {
        val p = player ?: return
        val selector = trackSelector ?: return
        val group = p.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        selector.parameters = selector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        emitTelemetry()
    }

    fun togglePlayPause(): Boolean {
        val p = player ?: return false
        return if (p.isPlaying) {
            p.pause()
            false
        } else {
            if (p.playbackState == Player.STATE_IDLE || p.playbackState == Player.STATE_ENDED) {
                reloadCurrentChannel()
            } else {
                p.play()
            }
            true
        }
    }

    fun toggleMute(): Boolean {
        isMuted = !isMuted
        player?.volume = if (isMuted) 0f else 1f
        return isMuted
    }

    fun reloadCurrentChannel() {
        currentChannel?.let { playChannel(it, resetRetries = true) }
    }

    fun resumeOnNetworkRestored() {
        val p = player ?: return
        if (currentChannel != null &&
            (p.playbackState == Player.STATE_IDLE || p.playerError != null)
        ) {
            reloadCurrentChannel()
        }
    }

    fun pausePlayback() {
        player?.pause()
    }

    fun release() {
        cancelRetry()
        handler.removeCallbacks(telemetryRunnable)
        releaseInternal()
    }

    private fun releaseInternal() {
        player?.removeListener(playerListener)
        player?.release()
        player = null
        trackSelector = null
        bandwidthMeter = null
    }

    private fun scheduleReconnect() {
        cancelRetry()
        val ch = currentChannel ?: return
        retryAttempt++
        if (retryAttempt > maxRetryAttempts) {
            listener.onPlaybackError("تعذّر إعادة الاتصال بعد عدة محاولات")
            return
        }
        val delay = retryDelaysMs[(retryAttempt - 1).coerceAtMost(retryDelaysMs.lastIndex)]
        listener.onReconnecting(retryAttempt, maxRetryAttempts)
        retryRunnable = Runnable {
            playChannel(ch, resetRetries = false)
        }
        handler.postDelayed(retryRunnable!!, delay)
    }

    private fun cancelRetry() {
        retryRunnable?.let { handler.removeCallbacks(it) }
        retryRunnable = null
    }

    private fun emitTelemetry() {
        val p = player ?: return
        val resLabel = if (currentMode.audioOnly) {
            "صوت"
        } else {
            val h = p.videoSize.height
            if (h > 0) "${h}p" else when (currentMode) {
                StreamMode.ULTRA_LOW -> "≤360p"
                StreamMode.LOW -> "≤480p"
                StreamMode.AUTO -> "ABR"
                StreamMode.AUDIO_ONLY -> "صوت"
            }
        }
        val estBps = bandwidthMeter?.bitrateEstimate ?: 0L
        val bwLabel = if (estBps > 0) formatBitrate(estBps.toInt()) else "--"
        val bufferedAheadMs = (p.bufferedPosition - p.currentPosition).coerceAtLeast(0L)
        listener.onTelemetryUpdated(resLabel, bwLabel, bufferedAheadMs / 1000L)
    }

    private fun formatBitrate(bps: Int): String {
        return if (bps >= 1_000_000) {
            String.format(java.util.Locale.US, "%.1fM", bps / 1_000_000.0)
        } else {
            "${bps / 1000}k"
        }
    }
}
