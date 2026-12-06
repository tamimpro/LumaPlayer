package com.example.player

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.smoothstreaming.SsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.LumaApplication
import com.example.data.model.DecoderMode
import com.example.data.model.PlaybackQueueItem
import com.example.data.model.PlaybackRequest
import com.example.data.model.SeekPrecisionMode
import com.example.data.model.StreamProtocol
import com.example.data.model.UserAgentProfile
import com.example.data.model.VideoDiagnostics
import com.example.data.preferences.UserSettings
import com.example.util.LumaCrashGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class LumaPlaybackService : MediaSessionService() {

    private data class EngineBuildKey(
        val minBufferSec: Int,
        val maxBufferSec: Int,
        val backBufferSec: Int,
        val decoderMode: DecoderMode
    )

    private data class HttpClientKey(
        val timeoutSec: Int,
        val forceIdentityEncoding: Boolean
    )

    private val serviceScope = CoroutineScope(
        SupervisorJob() +
            Dispatchers.Main.immediate +
            LumaCrashGuard.coroutineExceptionHandler("LumaPlaybackService")
    )

    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var bandwidthMeter: DefaultBandwidthMeter? = null
    private var currentQueue: List<PlaybackQueueItem> = emptyList()
    private var latestSettings: UserSettings = UserSettings()
    private var activeEngineKey: EngineBuildKey? = null
    private var activeHttpKey: HttpClientKey? = null
    private var cachedOkHttpClient: OkHttpClient? = null
    private var totalDroppedFrames: Int = 0

    // Background audio-only video suspension flag (prevents GPU/surface stalls when backgrounded)
    private var videoRenderingSuspended: Boolean = false

    // Anti-stall & auto-recovery state
    private var sessionForceSoftwareDecoder: Boolean = false
    private var bypassCacheForActiveItem: Boolean = false
    private var autoRecoveryAttempts: Int = 0
    private var recoveryJob: Job? = null
    private var watchdogJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as LumaApplication

        // Ensure Media3 manages foreground notification smoothly during background audio sessions
        LumaCrashGuard.safelyRun("setMediaNotificationProvider") {
            setMediaNotificationProvider(DefaultMediaNotificationProvider(this))
        }

        bandwidthMeter = DefaultBandwidthMeter.Builder(this)
            .setResetOnNetworkTypeChange(true)
            .build()

        // Build initial engine with defaults immediately so service startup is instant
        rebuildPlayerEngine(latestSettings)
        startAntiStallWatchdog()

        serviceScope.launch {
            app.preferencesRepository.settingsFlow.collect { settings ->
                val prev = latestSettings
                latestSettings = settings
                PlayerSessionHolder.subtitleSyncController.setSyncOffsetMs(settings.subtitleSyncOffsetMs)
                applyLiveSettingsToPlayer(settings)

                // If core engine parameters changed while idle (nothing playing), rebuild proactively
                val desiredKey = engineKeyFor(settings)
                val player = exoPlayer
                val isIdle = player == null ||
                    (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) &&
                    currentQueue.isEmpty()
                if (desiredKey != activeEngineKey && isIdle) {
                    rebuildPlayerEngine(settings)
                } else if (prev.preferredAudioLanguage != settings.preferredAudioLanguage ||
                    prev.preferredSubtitleLanguage != settings.preferredSubtitleLanguage ||
                    prev.maxStreamHeightPx != settings.maxStreamHeightPx ||
                    prev.enableTunneling != settings.enableTunneling
                ) {
                    applyTrackSelectorPreferences(settings, clearVideoOverride = false)
                }
            }
        }

        loadPendingRequestIfAny()
    }

    private fun effectiveDecoderMode(settings: UserSettings): DecoderMode {
        return if (sessionForceSoftwareDecoder) DecoderMode.PREFER_SOFTWARE else settings.decoderMode
    }

    private fun engineKeyFor(settings: UserSettings): EngineBuildKey = EngineBuildKey(
        minBufferSec = settings.minBufferSeconds,
        maxBufferSec = settings.maxBufferSeconds,
        backBufferSec = settings.backBufferSeconds,
        decoderMode = effectiveDecoderMode(settings)
    )

    private fun rebuildPlayerEngine(settings: UserSettings) {
        val oldPlayer = exoPlayer
        oldPlayer?.removeListener(playerListener)
        oldPlayer?.removeAnalyticsListener(analyticsListener)

        val selector = DefaultTrackSelector(this)
        trackSelector = selector
        applyTrackSelectorPreferences(settings, clearVideoOverride = true)

        val mode = effectiveDecoderMode(settings)
        val renderersFactory = buildRenderersFactory(mode)

        val minMs = (settings.minBufferSeconds * 1000).coerceIn(5_000, 60_000)
        val maxMs = (settings.maxBufferSeconds * 1000).coerceIn(maxOf(minMs + 5_000, 15_000), 180_000)
        val backMs = (settings.backBufferSeconds * 1000).coerceIn(0, 120_000)

        // Balanced buffer hysteresis: fast 1.5s start + 3.5s rebuffer headroom prevents play/pause stutter loops
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ minMs,
                /* maxBufferMs = */ maxMs,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_500
            )
            .setBackBuffer(
                /* backBufferDurationMs = */ backMs,
                /* retainBackBufferFromKeyframe = */ true
            )
            .setTargetBufferBytes(C.LENGTH_UNSET)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val meter = bandwidthMeter ?: DefaultBandwidthMeter.Builder(this)
            .setResetOnNetworkTypeChange(true)
            .build()
            .also { bandwidthMeter = it }

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .setBandwidthMeter(meter)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(settings.pauseOnHeadphonesUnplugged)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT)
            .build()

        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)
        exoPlayer = player
        activeEngineKey = engineKeyFor(settings)

        applyLiveSettingsToPlayer(settings)

        // Update or create MediaSession cleanly
        val sessionIntent = Intent(this, PlayerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            1001,
            sessionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val existingSession = mediaSession
        if (existingSession != null) {
            existingSession.player = player
        } else {
            mediaSession = MediaSession.Builder(this, player)
                .setSessionActivity(pendingIntent)
                .build()
        }

        LumaCrashGuard.safelyRun("releaseOldPlayer") { oldPlayer?.release() }
        PlayerSessionHolder.registerPlayer(this, player)
    }

    /**
     * Universal Codec Pipeline:
     * With org.jellyfin.media3:media3-ffmpeg-decoder on the classpath, EXTENSION_RENDERER_MODE_ON
     * automatically enables FFmpeg software audio decoding for AC3, E-AC3 (Dolby Digital+), DTS,
     * DTS-HD, TrueHD, MLP, FLAC, ALAC, Opus, Vorbis, WMA, MP2, MP3, AAC, and PCM whenever device
     * hardware lacks a codec — eliminating silent movies and unsupported audio track errors.
     */
    private fun buildRenderersFactory(decoderMode: DecoderMode): DefaultRenderersFactory {
        val factory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setEnableAudioTrackPlaybackParams(true)

        return when (decoderMode) {
            DecoderMode.AUTO_HW_FALLBACK -> factory
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            DecoderMode.PREFER_HARDWARE -> factory
                // Still keep extension fallback ON for unsupported audio formats (DTS/AC3/TrueHD)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            DecoderMode.PREFER_SOFTWARE -> factory
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                .setMediaCodecSelector(
                    MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                        val infos = runCatching {
                            MediaCodecUtil.getDecoderInfos(
                                mimeType,
                                requiresSecureDecoder,
                                requiresTunnelingDecoder
                            )
                        }.getOrDefault(emptyList())
                        // Prioritize software decoders first while preserving hardware fallback
                        infos.sortedByDescending { info ->
                            info.softwareOnly ||
                                info.name.contains("google", ignoreCase = true) ||
                                info.name.contains("c2.android", ignoreCase = true) ||
                                info.name.contains("sw", ignoreCase = true)
                        }
                    }
                )
        }
    }

    private fun getOrBuildOkHttpClient(settings: UserSettings): OkHttpClient {
        val key = HttpClientKey(
            timeoutSec = settings.networkTimeoutSeconds,
            forceIdentityEncoding = settings.forceIdentityEncoding
        )
        val existing = cachedOkHttpClient
        if (existing != null && activeHttpKey == key) {
            return existing
        }
        val timeout = settings.networkTimeoutSeconds.toLong().coerceIn(10L, 60L)
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
        val builder = OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
            .pingInterval(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(timeout, TimeUnit.SECONDS)
            .readTimeout(timeout, TimeUnit.SECONDS)
            .writeTimeout(timeout, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)

        if (settings.forceIdentityEncoding) {
            // Prevents OkHttp BridgeInterceptor from injecting Accept-Encoding: gzip, which causes
            // many video hosts to omit Content-Length / Accept-Ranges and restart seeks from 00:00!
            builder.addInterceptor { chain ->
                val req = chain.request()
                val updated = req.newBuilder()
                    .header("Accept-Encoding", "identity")
                    .build()
                chain.proceed(updated)
            }
        }

        return builder.build().also {
            cachedOkHttpClient = it
            activeHttpKey = key
        }
    }

    private fun buildResilientLoadErrorPolicy(): LoadErrorHandlingPolicy {
        return object : DefaultLoadErrorHandlingPolicy(6) {
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                val exception = loadErrorInfo.exception
                if (exception is HttpDataSource.InvalidResponseCodeException) {
                    val code = exception.responseCode
                    // Fail fast on genuine 401/403/404/410 instead of hanging for 30s
                    if (code in setOf(400, 401, 403, 404, 410)) {
                        return C.TIME_UNSET
                    }
                }
                if (exception is IOException) {
                    val attempt = loadErrorInfo.errorCount.coerceAtLeast(1)
                    return minOf(1_000L * attempt * attempt, 5_000L)
                }
                return super.getRetryDelayMsFor(loadErrorInfo)
            }

            override fun getMinimumLoadableRetryCount(dataType: Int): Int = 6
        }
    }

    /**
     * Suspends video track decoding when playing audio in the background so Surface detachment
     * never stalls MediaCodec, eliminates audio stutter, and dramatically saves battery.
     */
    fun setVideoRenderingSuspended(suspended: Boolean) {
        if (videoRenderingSuspended == suspended) return
        videoRenderingSuspended = suspended
        LumaCrashGuard.safelyRun("setVideoRenderingSuspended") {
            if (exoPlayer == null) return@safelyRun
            val selector = trackSelector ?: return@safelyRun
            selector.setParameters(
                selector.buildUponParameters()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, suspended)
            )
        }
    }

    /**
     * Safely cancels background audio playback without triggering Android 12+ foreground service
     * timeout crashes or leaving video tracks disabled.
     */
    fun cancelBackgroundPlay(pausePlayer: Boolean) {
        PlayerSessionHolder.setBackgroundPlayActive(false)
        setVideoRenderingSuspended(false)
        if (pausePlayer) {
            persistCurrentProgress()
            LumaCrashGuard.safelyRun("pauseOnCancelBg") {
                exoPlayer?.pause()
            }
            LumaCrashGuard.safelyRun("stopForegroundOnCancelBg") {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        // Shield against Android 12–16 ForegroundServiceStartNotAllowedException / SecurityException
        // when canceling or dismissing background playback notifications rapidly
        LumaCrashGuard.safelyRun("onUpdateNotification") {
            super.onUpdateNotification(session, startInForegroundRequired)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_BACKGROUND) {
            cancelBackgroundPlay(pausePlayer = true)
            return START_NOT_STICKY
        }
        loadPendingRequestIfAny()
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = exoPlayer
        val keepPlayingInBackground = player != null &&
            LumaCrashGuard.safely("checkBgOnTaskRemoved", false) {
                player.playWhenReady &&
                    player.playbackState != Player.STATE_ENDED &&
                    PlayerSessionHolder.backgroundPlayActive.value
            }
        if (!keepPlayingInBackground) {
            persistCurrentProgress()
            PlayerSessionHolder.setBackgroundPlayActive(false)
            setVideoRenderingSuspended(false)
            LumaCrashGuard.safelyRun("stopOnTaskRemoved") {
                player?.pause()
                player?.stop()
            }
            LumaCrashGuard.safelyRun("stopFgOnTaskRemoved") {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            }
            LumaCrashGuard.safelyRun("stopSelfOnTaskRemoved") {
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        watchdogJob?.cancel()
        recoveryJob?.cancel()
        persistCurrentProgress()
        // Unregister BEFORE releasing ExoPlayer so ViewModel/SurfaceView never touch a released instance
        PlayerSessionHolder.unregisterPlayer(this)
        val playerToRelease = exoPlayer
        exoPlayer = null
        trackSelector = null
        LumaCrashGuard.safelyRun("detachListeners") {
            playerToRelease?.removeListener(playerListener)
            playerToRelease?.removeAnalyticsListener(analyticsListener)
        }
        LumaCrashGuard.safelyRun("stopFgOnDestroy") {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        LumaCrashGuard.safelyRun("releaseSession") { mediaSession?.release() }
        mediaSession = null
        LumaCrashGuard.safelyRun("releasePlayer") { playerToRelease?.release() }
        serviceScope.cancel()
        super.onDestroy()
    }

    fun loadPendingRequestIfAny() {
        val request = PlayerSessionHolder.pendingRequest ?: return
        PlayerSessionHolder.pendingRequest = null
        loadRequest(request)
    }

    fun loadRequest(request: PlaybackRequest) {
        if (request.queue.isEmpty()) return

        recoveryJob?.cancel()
        autoRecoveryAttempts = 0
        bypassCacheForActiveItem = false
        sessionForceSoftwareDecoder = false
        videoRenderingSuspended = false

        // Rebuild ExoPlayer cleanly if Advanced buffer/decoder settings changed since last playback
        if (engineKeyFor(latestSettings) != activeEngineKey || exoPlayer == null) {
            rebuildPlayerEngine(latestSettings)
        }
        val player = exoPlayer ?: return

        persistCurrentProgress()
        totalDroppedFrames = 0
        PlayerSessionHolder.subtitleSyncController.clear()
        PlayerSessionHolder.setPlaybackError(null)
        PlayerSessionHolder.updateDiagnostics {
            VideoDiagnostics(
                displayHdrCapabilities = it.displayHdrCapabilities,
                displayRefreshRateHz = it.displayRefreshRateHz
            )
        }

        // Respect autoLoadSiblingSubtitles preference for local videos
        val effectiveQueue = if (latestSettings.autoLoadSiblingSubtitles) {
            request.queue
        } else {
            request.queue.map { item -> if (!item.isStream) item.copy(subtitleUri = null) else item }
        }

        currentQueue = effectiveQueue
        val startIndex = request.startIndex.coerceIn(0, effectiveQueue.lastIndex)
        val activeItem = effectiveQueue[startIndex]
        PlayerSessionHolder.updateCurrentItem(activeItem)
        // Session-scoped opt-in: OFF by default unless explicitly launched for background audio
        PlayerSessionHolder.setBackgroundPlayActive(request.startInBackground)
        applySeekParameters(player, activeItem, latestSettings.seekPrecisionMode)

        val mergedHeaders = activeItem.headers
        val mediaSources = effectiveQueue.map { item ->
            buildMediaSourceForItem(item, item.headers.ifEmpty { mergedHeaders })
        }

        // Apply preferred audio/subtitle languages, adaptive ABR, resolution cap, and reset overrides
        applyTrackSelectorPreferences(latestSettings, clearVideoOverride = true)
        if (request.startInBackground) {
            setVideoRenderingSuspended(true)
        }

        val resumePos = if (latestSettings.autoResume && activeItem.resumePositionMs > 2_000L) {
            activeItem.resumePositionMs
        } else {
            0L
        }

        LumaCrashGuard.safelyRun("loadRequestPrepare") {
            player.setMediaSources(mediaSources, startIndex, resumePos)
            player.prepare()
            player.playWhenReady = true
        }
    }

    fun attachExternalSubtitle(subtitleUri: Uri) {
        val player = exoPlayer ?: return
        val index = player.currentMediaItemIndex
        val item = currentQueue.getOrNull(index) ?: return
        val currentPos = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady

        val updatedItem = item.copy(subtitleUri = subtitleUri.toString())
        val updatedQueue = currentQueue.toMutableList().apply {
            this[index] = updatedItem
        }
        currentQueue = updatedQueue
        PlayerSessionHolder.updateCurrentItem(updatedItem)

        val mediaSources = updatedQueue.map { qItem ->
            buildMediaSourceForItem(qItem, qItem.headers)
        }
        LumaCrashGuard.safelyRun("attachExternalSubtitle") {
            player.setMediaSources(mediaSources, index, currentPos)
            player.prepare()
            player.playWhenReady = wasPlaying
        }
    }

    fun retryCurrentPlayback() {
        recoveryJob?.cancel()
        autoRecoveryAttempts = 0
        val player = exoPlayer ?: return
        PlayerSessionHolder.setPlaybackError(null)
        val pos = player.currentPosition.coerceAtLeast(0L)
        reloadActiveQueueAt(pos, bypassCache = bypassCacheForActiveItem, rebuildForSoftware = false)
    }

    fun retryWithSoftwareDecoder() {
        recoveryJob?.cancel()
        autoRecoveryAttempts = 0
        sessionForceSoftwareDecoder = true
        bypassCacheForActiveItem = true
        PlayerSessionHolder.setPlaybackError(null)
        val pos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
        reloadActiveQueueAt(pos, bypassCache = true, rebuildForSoftware = true)
    }

    private fun reloadActiveQueueAt(
        positionMs: Long,
        bypassCache: Boolean,
        rebuildForSoftware: Boolean
    ) {
        if (bypassCache) {
            bypassCacheForActiveItem = true
        }
        val prevIdx = exoPlayer?.currentMediaItemIndex?.coerceIn(0, (currentQueue.size - 1).coerceAtLeast(0)) ?: 0
        val prevSpeed = exoPlayer?.playbackParameters?.speed ?: 1.0f

        if (rebuildForSoftware) {
            sessionForceSoftwareDecoder = true
            rebuildPlayerEngine(latestSettings)
        }
        val player = exoPlayer ?: return

        LumaCrashGuard.safelyRun("reloadActiveQueueAt") {
            if (currentQueue.isNotEmpty()) {
                val idx = prevIdx.coerceIn(0, currentQueue.lastIndex)
                val sources = currentQueue.map { buildMediaSourceForItem(it, it.headers) }
                applyTrackSelectorPreferences(latestSettings, clearVideoOverride = false)
                if (videoRenderingSuspended) {
                    setVideoRenderingSuspended(true)
                }
                player.setMediaSources(sources, idx, positionMs.coerceAtLeast(0L))
                player.setPlaybackSpeed(prevSpeed)
                player.prepare()
                player.playWhenReady = true
            } else {
                player.seekTo(positionMs.coerceAtLeast(0L))
                player.prepare()
                player.playWhenReady = true
            }
        }
    }

    /**
     * Continuous Anti-Stuck Watchdog:
     * 1. Detects buffering stalls where neither playback position nor bufferedPosition progresses
     *    for 12s on network streams (or 8s on local files) and automatically reconnects / bypasses cache.
     * 2. Detects frozen MediaCodec frame deadlocks where player reports PLAYING+READY but position
     *    freezes completely for 6s and automatically recovers with software decoder fallback.
     */
    private fun startAntiStallWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = serviceScope.launch {
            var lastCheckedPos = -1L
            var lastCheckedBuf = -1L
            var lastMediaId: String? = null
            var bufferingStallSeconds = 0
            var frozenPlaySeconds = 0
            var smoothPlaySeconds = 0

            while (isActive) {
                delay(2_000L)
                val player = exoPlayer ?: continue
                val item = currentQueue.getOrNull(player.currentMediaItemIndex)
                val mediaId = item?.uri
                if (mediaId != lastMediaId) {
                    lastMediaId = mediaId
                    lastCheckedPos = -1L
                    lastCheckedBuf = -1L
                    bufferingStallSeconds = 0
                    frozenPlaySeconds = 0
                    smoothPlaySeconds = 0
                }

                val state = player.playbackState
                val pos = player.currentPosition.coerceAtLeast(0L)
                val buf = player.bufferedPosition.coerceAtLeast(0L)
                val playWhenReady = player.playWhenReady
                val hasError = PlayerSessionHolder.playbackError.value != null

                if (!playWhenReady || hasError || state == Player.STATE_IDLE || state == Player.STATE_ENDED) {
                    bufferingStallSeconds = 0
                    frozenPlaySeconds = 0
                    lastCheckedPos = pos
                    lastCheckedBuf = buf
                    continue
                }

                if (state == Player.STATE_BUFFERING) {
                    frozenPlaySeconds = 0
                    val progressed = (buf > lastCheckedBuf + 250L) || (pos > lastCheckedPos + 250L)
                    if (progressed) {
                        bufferingStallSeconds = 0
                    } else {
                        bufferingStallSeconds += 2
                    }
                    val stallThresholdSec = if (item?.isStream == true) 12 else 8
                    if (bufferingStallSeconds >= stallThresholdSec && autoRecoveryAttempts < MAX_AUTO_RECOVERIES) {
                        bufferingStallSeconds = 0
                        triggerEscalatingRecovery(
                            reason = "Stream buffer stalled",
                            targetPositionMs = pos,
                            forceSoftwareImmediately = false
                        )
                    }
                } else if (state == Player.STATE_READY && player.isPlaying) {
                    bufferingStallSeconds = 0
                    if (lastCheckedPos >= 0L && pos == lastCheckedPos) {
                        frozenPlaySeconds += 2
                        if (frozenPlaySeconds >= 6 && autoRecoveryAttempts < MAX_AUTO_RECOVERIES) {
                            frozenPlaySeconds = 0
                            triggerEscalatingRecovery(
                                reason = "Video frame stalled",
                                targetPositionMs = pos,
                                forceSoftwareImmediately = true
                            )
                        }
                    } else {
                        frozenPlaySeconds = 0
                        smoothPlaySeconds += 2
                        // Once playback runs smoothly for 6s, reset auto-recovery budget for future hiccups
                        if (smoothPlaySeconds >= 6 && autoRecoveryAttempts > 0) {
                            autoRecoveryAttempts = 0
                        }
                    }
                }

                lastCheckedPos = pos
                lastCheckedBuf = buf
            }
        }
    }

    private fun triggerEscalatingRecovery(
        reason: String,
        targetPositionMs: Long,
        forceSoftwareImmediately: Boolean,
        resetPositionToZero: Boolean = false
    ) {
        if (recoveryJob?.isActive == true) return
        autoRecoveryAttempts += 1
        val attempt = autoRecoveryAttempts
        Log.w(TAG, "Auto-recovery #$attempt ($reason) at ${targetPositionMs}ms")

        PlayerSessionHolder.updateDiagnostics {
            it.copy(recoveryCount = it.recoveryCount + 1)
        }

        val safePos = if (resetPositionToZero) 0L else targetPositionMs.coerceAtLeast(0L)
        val shouldBypassCache = attempt >= 2
        val shouldForceSw = forceSoftwareImmediately || attempt >= 3

        recoveryJob = serviceScope.launch {
            PlayerSessionHolder.setPlaybackError(null)
            delay(if (attempt == 1) 450L else 1_100L)
            reloadActiveQueueAt(
                positionMs = safePos,
                bypassCache = shouldBypassCache,
                rebuildForSoftware = shouldForceSw
            )
        }
    }

    fun getTrackSelector(): DefaultTrackSelector? = trackSelector

    fun persistCurrentProgress() {
        val player = exoPlayer ?: return
        val item = currentQueue.getOrNull(player.currentMediaItemIndex)
            ?: PlayerSessionHolder.currentItem.value
            ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        // Avoid overwriting saved resume progress if playback never got past initial buffering
        if (pos < 1_500L && player.playbackState != Player.STATE_ENDED) return
        val app = application as LumaApplication
        serviceScope.launch(Dispatchers.IO) {
            LumaCrashGuard.safelyRun("persistCurrentProgress") {
                app.libraryRepository.savePlaybackProgress(
                    uri = item.uri,
                    title = item.title,
                    positionMs = pos,
                    durationMs = dur,
                    isStream = item.isStream
                )
            }
        }
    }

    private fun resolveUserAgent(customHeaderUa: String?): String {
        val fallback = UserAgentProfile.CHROME_MOBILE.userAgentValue
        if (!customHeaderUa.isNullOrBlank()) {
            return LumaCrashGuard.sanitizeUserAgent(customHeaderUa, fallback)
        }
        val raw = when (latestSettings.userAgentProfile) {
            UserAgentProfile.CUSTOM -> latestSettings.customUserAgent.trim().ifBlank { fallback }
            else -> latestSettings.userAgentProfile.userAgentValue
        }
        return LumaCrashGuard.sanitizeUserAgent(raw, fallback)
    }

    private fun resolveEffectiveProtocol(item: PlaybackQueueItem): StreamProtocol {
        if (item.protocol != StreamProtocol.AUTO) return item.protocol
        val lower = item.uri.trim().lowercase()
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        return when {
            lower.startsWith("rtsp://") -> StreamProtocol.RTSP
            pathOnly.endsWith(".m3u8") || lower.contains(".m3u8") -> StreamProtocol.HLS
            pathOnly.endsWith(".mpd") || lower.contains(".mpd") -> StreamProtocol.DASH
            pathOnly.endsWith(".ism") || pathOnly.endsWith(".isml") || lower.contains(".ism/manifest") ->
                StreamProtocol.SMOOTH_STREAMING
            else -> StreamProtocol.PROGRESSIVE
        }
    }

    private fun buildMediaSourceForItem(
        item: PlaybackQueueItem,
        headers: Map<String, String>
    ): MediaSource {
        val protocol = resolveEffectiveProtocol(item)
        val parsedUri = LumaCrashGuard.safeParseMediaUri(item.uri)

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(parsedUri)
            .setMediaId(item.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setDisplayTitle(item.title)
                    .build()
            )

        when (protocol) {
            StreamProtocol.HLS -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            StreamProtocol.DASH -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            StreamProtocol.SMOOTH_STREAMING -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_SS)
            StreamProtocol.RTSP -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_RTSP)
            StreamProtocol.PROGRESSIVE, StreamProtocol.AUTO -> Unit
        }

        if (!item.subtitleUri.isNullOrBlank()) {
            val subUri = LumaCrashGuard.safeParseMediaUri(item.subtitleUri)
            val subMime = guessSubtitleMime(item.subtitleUri)
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(subMime)
                .setLabel("External Subtitle")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            mediaItemBuilder.setSubtitleConfigurations(listOf(subConfig))
        }

        val mediaItem = mediaItemBuilder.build()

        // Dedicated RTSP source with TCP transport (prevents UDP packet loss & firewall freezes)
        if (protocol == StreamProtocol.RTSP) {
            val timeoutMs = (latestSettings.networkTimeoutSeconds.toLong().coerceIn(10L, 60L)) * 1_000L
            return RtspMediaSource.Factory()
                .setForceUseRtpTcp(true)
                .setTimeoutMs(timeoutMs)
                .setUserAgent(resolveUserAgent(null))
                .createMediaSource(mediaItem)
        }

        val client = getOrBuildOkHttpClient(latestSettings)
        val cleanHeaders = LumaCrashGuard.sanitizeHttpHeaders(headers)

        if (latestSettings.forceIdentityEncoding &&
            cleanHeaders.keys.none { it.equals("Accept-Encoding", ignoreCase = true) }
        ) {
            cleanHeaders["Accept-Encoding"] = "identity"
        }

        val customUa = cleanHeaders.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
        val resolvedUa = resolveUserAgent(customUa)

        val httpFactory = OkHttpDataSource.Factory(client).apply {
            setUserAgent(resolvedUa)
            bandwidthMeter?.let { setTransferListener(it) }
            if (cleanHeaders.isNotEmpty()) {
                setDefaultRequestProperties(cleanHeaders)
            }
        }

        // Only wrap progressive HTTP files with LRU disk cache (skip adaptive HLS/DASH manifests
        // so parallel audio+video segment fetches never contend on disk cache locks or stall!)
        val useDiskCache = item.isStream &&
            protocol == StreamProtocol.PROGRESSIVE &&
            latestSettings.streamCacheSizeMb > 0 &&
            !bypassCacheForActiveItem

        val upstreamFactory: DataSource.Factory = if (useDiskCache) {
            val cache = LumaStreamCache.getOrCreateCache(this, latestSettings.streamCacheSizeMb)
            if (cache != null) {
                val writeSinkFactory = CacheDataSink.Factory()
                    .setCache(cache)
                    .setFragmentSize(2L * 1024L * 1024L)
                CacheDataSource.Factory()
                    .setCache(cache)
                    .setUpstreamDataSourceFactory(httpFactory)
                    .setCacheWriteDataSinkFactory(writeSinkFactory)
                    .setFlags(
                        CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR or
                            CacheDataSource.FLAG_IGNORE_CACHE_FOR_UNSET_LENGTH_REQUESTS
                    )
            } else {
                httpFactory
            }
        } else {
            httpFactory
        }

        val dataSourceFactory = DefaultDataSource.Factory(this, upstreamFactory)
        val loadErrorPolicy = buildResilientLoadErrorPolicy()

        // Universal Extractors: CBR seek indexing + tolerant MPEG-TS keyframe/access-unit probing
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(latestSettings.enableCbrSeeking)
            .setConstantBitrateSeekingAlwaysEnabled(latestSettings.enableCbrSeeking)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )
            .setTsExtractorTimestampSearchBytes(600 * 1024)

        // When external subtitle is attached, DefaultMediaSourceFactory merges subtitle track seamlessly
        if (!item.subtitleUri.isNullOrBlank()) {
            return DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .createMediaSource(mediaItem)
        }

        return when (protocol) {
            StreamProtocol.HLS -> HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .createMediaSource(mediaItem)
            StreamProtocol.DASH -> DashMediaSource.Factory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .createMediaSource(mediaItem)
            StreamProtocol.SMOOTH_STREAMING -> SsMediaSource.Factory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .createMediaSource(mediaItem)
            else -> ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .createMediaSource(mediaItem)
        }
    }

    private fun guessSubtitleMime(uriStr: String): String {
        val lower = uriStr.lowercase()
        return when {
            lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            lower.endsWith(".ass") || lower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            lower.endsWith(".ttml") || lower.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    private fun applyLiveSettingsToPlayer(settings: UserSettings) {
        val player = exoPlayer ?: return
        LumaCrashGuard.safelyRun("applyLiveSettings") {
            applyFrameRateStrategy(settings.matchDisplayFrameRate)
            player.skipSilenceEnabled = settings.skipSilenceEnabled
            player.setHandleAudioBecomingNoisy(settings.pauseOnHeadphonesUnplugged)
            val activeItem = PlayerSessionHolder.currentItem.value
            if (activeItem != null) {
                applySeekParameters(player, activeItem, settings.seekPrecisionMode)
            }
        }
    }

    private fun applyTrackSelectorPreferences(
        settings: UserSettings,
        clearVideoOverride: Boolean
    ) {
        val selector = trackSelector ?: return
        val builder = selector.buildUponParameters()
            // Maximum format & mixed-codec compatibility across online and local files
            .setAllowVideoMixedMimeTypeAdaptiveness(true)
            .setAllowVideoNonSeamlessAdaptiveness(true)
            .setAllowVideoMixedDecoderSupportAdaptiveness(true)
            .setAllowAudioMixedMimeTypeAdaptiveness(true)
            .setAllowAudioMixedSampleRateAdaptiveness(true)
            .setAllowAudioMixedChannelCountAdaptiveness(true)
            .setAllowAudioMixedDecoderSupportAdaptiveness(true)
            // Never reject a playable video/audio track due to strict profile metadata mismatch
            .setExceedVideoConstraintsIfNecessary(true)
            .setExceedAudioConstraintsIfNecessary(true)
            .setExceedRendererCapabilitiesIfNecessary(true)
            .setTunnelingEnabled(settings.enableTunneling)
            // CRITICAL: Keep forceHighestSupportedBitrate = false so adaptive streams smoothly
            // match real-time bandwidth instead of forcing 4K bitrate and stalling!
            .setForceHighestSupportedBitrate(false)

        if (clearVideoOverride) {
            builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        }

        if (settings.maxStreamHeightPx > 0) {
            builder
                .setMaxVideoSize(Int.MAX_VALUE, settings.maxStreamHeightPx)
                .setMaxVideoBitrate(Int.MAX_VALUE)
                .setMaxVideoFrameRate(240)
        } else {
            builder
                .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                .setMaxVideoBitrate(Int.MAX_VALUE)
                .setMaxVideoFrameRate(240)
        }

        if (settings.preferredAudioLanguage.isNotBlank()) {
            builder.setPreferredAudioLanguages(settings.preferredAudioLanguage)
        } else {
            builder.setPreferredAudioLanguage(null)
        }

        if (settings.preferredSubtitleLanguage.isNotBlank()) {
            builder.setPreferredTextLanguages(settings.preferredSubtitleLanguage)
        } else {
            builder.setPreferredTextLanguage(null)
        }

        selector.setParameters(builder)
    }

    private fun applyFrameRateStrategy(enabled: Boolean) {
        val player = exoPlayer ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            player.videoChangeFrameRateStrategy = if (enabled) {
                C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
            } else {
                C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
            }
        }
    }

    private fun applySeekParameters(
        player: ExoPlayer,
        item: PlaybackQueueItem,
        mode: SeekPrecisionMode
    ) {
        val params = when (mode) {
            SeekPrecisionMode.CLOSEST_SYNC -> SeekParameters.CLOSEST_SYNC
            SeekPrecisionMode.PREVIOUS_SYNC -> SeekParameters.PREVIOUS_SYNC
            SeekPrecisionMode.EXACT -> if (item.isStream) SeekParameters.EXACT else SeekParameters.DEFAULT
        }
        player.setSeekParameters(params)
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            persistCurrentProgress()
            autoRecoveryAttempts = 0
            bypassCacheForActiveItem = false
            val player = exoPlayer ?: return
            val idx = player.currentMediaItemIndex
            currentQueue.getOrNull(idx)?.let { item ->
                PlayerSessionHolder.updateCurrentItem(item)
                applySeekParameters(player, item, latestSettings.seekPrecisionMode)
            }
            PlayerSessionHolder.subtitleSyncController.clear()
            PlayerSessionHolder.notifyTracksChanged()
        }

        override fun onTracksChanged(tracks: Tracks) {
            PlayerSessionHolder.notifyTracksChanged()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                PlayerSessionHolder.setBackgroundPlayActive(false)
                setVideoRenderingSuspended(false)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                persistCurrentProgress()
            }
        }

        override fun onCues(cueGroup: CueGroup) {
            val pos = exoPlayer?.currentPosition ?: 0L
            PlayerSessionHolder.subtitleSyncController.onCuesReceived(pos, cueGroup.cues)
        }

        override fun onPlayerError(error: PlaybackException) {
            val player = exoPlayer
            val pos = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
            val code = error.errorCode

            // 1. Live window drift: recover immediately without showing any error
            if (code == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && player != null) {
                LumaCrashGuard.safelyRun("recoverBehindLiveWindow") {
                    player.seekToDefaultPosition()
                    player.prepare()
                    player.playWhenReady = true
                }
                return
            }

            // 2. Decoder / AudioTrack failure: automatically fall back to software + FFmpeg decoder
            val isDecoderOrAudioFailure = code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                code == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                code == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                code == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
                code == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                code == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED

            if (isDecoderOrAudioFailure && !sessionForceSoftwareDecoder && autoRecoveryAttempts < MAX_AUTO_RECOVERIES) {
                triggerEscalatingRecovery(
                    reason = "Decoder fallback (${error.errorCodeName})",
                    targetPositionMs = pos,
                    forceSoftwareImmediately = true
                )
                return
            }

            // 3. Transient network / read-range errors: auto-retry up to 3 times with backoff & cache bypass
            val isRecoverableIo = code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                code == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                code == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
                code == PlaybackException.ERROR_CODE_TIMEOUT ||
                (code == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                    (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode !in setOf(401, 403, 404, 410))

            if (isRecoverableIo && autoRecoveryAttempts < MAX_AUTO_RECOVERIES) {
                val resetToStart = code == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
                triggerEscalatingRecovery(
                    reason = "Network recovery (${error.errorCodeName})",
                    targetPositionMs = pos,
                    forceSoftwareImmediately = false,
                    resetPositionToZero = resetToStart
                )
                return
            }

            // 4. Exhausted auto-recovery: present clean actionable error message
            val detail = error.cause?.localizedMessage?.takeIf { it.isNotBlank() }
                ?: error.localizedMessage
                ?: error.errorCodeName
            PlayerSessionHolder.setPlaybackError("Playback error (${error.errorCodeName}): $detail")
        }
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onAudioSessionIdChanged(
            eventTime: AnalyticsListener.EventTime,
            audioSessionId: Int
        ) {
            val app = application as LumaApplication
            serviceScope.launch {
                val settings = app.preferencesRepository.settingsFlow.first()
                PlayerSessionHolder.audioFxController.attachToSession(
                    audioSessionId = audioSessionId,
                    initialEqEnabled = settings.eqEnabled,
                    initialPreset = settings.eqPreset,
                    initialBands = settings.eqBandLevelsMillibels,
                    initialBoostPercent = settings.audioBoostPercent
                )
            }
        }

        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            val isHw = !decoderName.contains("google", ignoreCase = true) &&
                !decoderName.contains("c2.android", ignoreCase = true) &&
                !decoderName.contains("sw", ignoreCase = true) &&
                !decoderName.contains("ffmpeg", ignoreCase = true)
            PlayerSessionHolder.updateDiagnostics {
                it.copy(
                    videoDecoderName = decoderName,
                    isHardwareAccelerated = isHw
                )
            }
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            PlayerSessionHolder.updateDiagnostics {
                it.copy(audioDecoderName = decoderName)
            }
        }

        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?
        ) {
            val hdrLabel = detectHdrLabel(format)
            val colorSpace = describeColorInfo(format.colorInfo)
            val codecName = simplifyCodec(format.sampleMimeType, format.codecs)
            PlayerSessionHolder.updateDiagnostics {
                it.copy(
                    width = format.width.takeIf { w -> w > 0 } ?: it.width,
                    height = format.height.takeIf { h -> h > 0 } ?: it.height,
                    frameRate = format.frameRate.takeIf { fps -> fps > 0f } ?: it.frameRate,
                    videoCodec = codecName,
                    hdrFormat = hdrLabel,
                    colorSpace = colorSpace,
                    videoBitrateBps = format.bitrate.takeIf { br -> br > 0 } ?: it.videoBitrateBps
                )
            }
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?
        ) {
            val codecName = simplifyCodec(format.sampleMimeType, format.codecs)
            PlayerSessionHolder.updateDiagnostics {
                it.copy(
                    audioCodec = codecName,
                    audioChannels = format.channelCount.takeIf { c -> c > 0 } ?: it.audioChannels,
                    audioSampleRateHz = format.sampleRate.takeIf { r -> r > 0 } ?: it.audioSampleRateHz
                )
            }
        }

        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long
        ) {
            totalDroppedFrames += droppedFrames
            PlayerSessionHolder.updateDiagnostics {
                it.copy(droppedFrames = totalDroppedFrames)
            }
        }
    }

    companion object {
        private const val TAG = "LumaPlaybackService"
        private const val MAX_AUTO_RECOVERIES = 3
        const val ACTION_STOP_BACKGROUND = "com.example.luma.ACTION_STOP_BACKGROUND"

        fun detectHdrLabel(format: Format): String {
            val mime = format.sampleMimeType.orEmpty().lowercase()
            val codecs = format.codecs.orEmpty().lowercase()
            if (mime == MimeTypes.VIDEO_DOLBY_VISION || codecs.startsWith("dvhe") || codecs.startsWith("dvh1") || codecs.startsWith("dav1")) {
                return "Dolby Vision"
            }
            val colorInfo = format.colorInfo ?: return "SDR"
            return when (colorInfo.colorTransfer) {
                C.COLOR_TRANSFER_ST2084 -> {
                    if (colorInfo.hdrStaticInfo != null) "HDR10+" else "HDR10"
                }
                C.COLOR_TRANSFER_HLG -> "HLG HDR"
                else -> "SDR"
            }
        }

        private fun describeColorInfo(colorInfo: ColorInfo?): String {
            if (colorInfo == null) return "BT.709 (8-bit SDR)"
            val space = when (colorInfo.colorSpace) {
                C.COLOR_SPACE_BT2020 -> "BT.2020"
                C.COLOR_SPACE_BT709 -> "BT.709"
                C.COLOR_SPACE_BT601 -> "BT.601"
                else -> "Standard"
            }
            val transfer = when (colorInfo.colorTransfer) {
                C.COLOR_TRANSFER_ST2084 -> "PQ (ST2084)"
                C.COLOR_TRANSFER_HLG -> "HLG"
                C.COLOR_TRANSFER_SDR -> "SDR"
                else -> "Linear"
            }
            val bits = if (colorInfo.lumaBitdepth > 0) "${colorInfo.lumaBitdepth}-bit" else "8-bit"
            return "$space · $transfer · $bits"
        }

        fun simplifyCodec(mimeType: String?, codecs: String?): String {
            val mime = mimeType.orEmpty().lowercase()
            val c = codecs.orEmpty().lowercase()
            return when {
                mime.contains("dolby-vision") -> "Dolby Vision"
                mime.contains("av01") || c.startsWith("av01") -> "AV1"
                mime.contains("hevc") || mime.contains("h265") || c.startsWith("hvc") || c.startsWith("hev") -> "HEVC (H.265)"
                mime.contains("avc") || mime.contains("h264") || c.startsWith("avc") -> "H.264 (AVC)"
                mime.contains("x-vnd.on2.vp9") || mime.contains("vp9") -> "VP9"
                mime.contains("x-vnd.on2.vp8") || mime.contains("vp8") -> "VP8"
                mime.contains("mpeg2") -> "MPEG-2"
                mime.contains("mp4v") -> "MPEG-4"
                mime.contains("3gpp") || mime.contains("h263") -> "H.263"
                mime.contains("vc1") || mime.contains("wmv") -> "VC-1 / WMV"
                mime.contains("mp4a") -> "AAC"
                mime.contains("eac3") -> "E-AC3 (Dolby Digital+)"
                mime.contains("ac4") -> "Dolby AC-4"
                mime.contains("ac3") -> "AC3 (Dolby Digital)"
                mime.contains("truehd") -> "Dolby TrueHD"
                mime.contains("mlp") -> "MLP Lossless"
                mime.contains("dts-hd") || mime.contains("dtshd") -> "DTS-HD"
                mime.contains("dts") -> "DTS"
                mime.contains("flac") -> "FLAC Lossless"
                mime.contains("alac") -> "ALAC Lossless"
                mime.contains("opus") -> "Opus"
                mime.contains("vorbis") -> "Vorbis"
                mime.contains("wma") -> "WMA"
                mime.contains("mpeg-l2") -> "MP2"
                mime.contains("audio/mpeg") -> "MP3"
                mime.contains("raw") || mime.contains("pcm") -> "PCM"
                mime.contains("amr") -> "AMR"
                !codecs.isNullOrBlank() -> codecs.uppercase()
                mime.isNotBlank() -> mime.substringAfter('/').uppercase()
                else -> "—"
            }
        }
    }
}
