package com.example.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.provider.Settings
import android.view.SurfaceView
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import com.example.data.model.AspectRatioMode
import com.example.data.model.FormatUtils
import com.example.data.model.SubtitleEdgeStyle
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.BoostAmber
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LumaMonoStyle
import com.example.ui.theme.LumaMotion
import com.example.ui.theme.TimelineBufferIce
import com.example.ui.theme.TimelineIceCyan
import com.example.ui.theme.TimelineRailShadow
import com.example.ui.theme.TimelineTrackBg
import com.example.ui.theme.WarmBorder
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarmObsidianContainer
import com.example.ui.theme.WarmObsidianHigh
import com.example.ui.theme.WarmObsidianLow
import com.example.ui.theme.WarmStoneSecondary
import com.example.ui.theme.lumaPressScale
import com.example.util.LumaCrashGuard
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureKind { NONE, BRIGHTNESS, VOLUME, SEEK, ZOOM }

private data class SubtitleStyleKey(
    val scale: Float,
    val colorArgb: Int,
    val bgOpacity: Float,
    val edgeStyle: SubtitleEdgeStyle,
    val bottomPadding: Float
)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    isInPipMode: Boolean,
    onNavigateBack: () -> Unit,
    onEnterPip: () -> Unit,
    onEnterBackgroundAudio: () -> Unit,
    onCancelBackgroundAudio: () -> Unit,
    onPickExternalSubtitle: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val coroutineScope = rememberCoroutineScope()

    val player by viewModel.playerFlow.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val audioFxState by viewModel.audioFxState.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val backgroundPlayActive by viewModel.backgroundPlayActive.collectAsStateWithLifecycle()
    val playbackError by viewModel.playbackError.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var hudInteractionNonce by remember { mutableIntStateOf(0) }
    var lockButtonVisible by remember { mutableStateOf(false) }

    // Live gesture HUD overlays
    var activeGesture by remember { mutableStateOf(GestureKind.NONE) }
    var brightnessLevel by remember { mutableFloatStateOf(readCurrentBrightness(activity)) }
    var volumeLevel by remember { mutableFloatStateOf(readCurrentVolumeFraction(audioManager)) }
    var scrubPreviewMs by remember { mutableLongStateOf(0L) }
    var scrubDeltaMs by remember { mutableLongStateOf(0L) }
    var doubleTapFeedback by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    var doubleTapSeq by remember { mutableIntStateOf(0) }
    var isSliderDragging by remember { mutableStateOf(false) }
    var sliderDragPositionMs by remember { mutableLongStateOf(0L) }

    // Live system clock & battery pill (refreshes cleanly every 20s only when enabled)
    var clockAndBatteryText by remember { mutableStateOf("") }
    LaunchedEffect(settings.showHudClockAndBattery) {
        if (!settings.showHudClockAndBattery) {
            clockAndBatteryText = ""
            return@LaunchedEffect
        }
        val timeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            val timeStr = timeFormatter.format(Date())
            val batteryPct = readBatteryPercent(context)
            clockAndBatteryText = if (batteryPct in 0..100) "$timeStr · $batteryPct%" else timeStr
            delay(20_000L)
        }
    }

    // Auto-hide HUD using user's configured hudAutoHideSeconds, resetting cleanly on any HUD button tap
    LaunchedEffect(
        controlsVisible,
        hudInteractionNonce,
        uiState.isPlaying,
        uiState.activeSheet,
        isSliderDragging,
        activeGesture,
        settings.hudAutoHideSeconds
    ) {
        if (controlsVisible &&
            uiState.isPlaying &&
            uiState.activeSheet == ActivePlayerSheet.NONE &&
            !isSliderDragging &&
            activeGesture == GestureKind.NONE
        ) {
            delay(settings.hudAutoHideSeconds.coerceIn(2, 10) * 1_000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(lockButtonVisible) {
        if (lockButtonVisible) {
            delay(2_800L)
            lockButtonVisible = false
        }
    }

    LaunchedEffect(doubleTapSeq) {
        if (doubleTapFeedback != null) {
            delay(750L)
            doubleTapFeedback = null
        }
    }

    fun bumpHudInteraction() {
        hudInteractionNonce += 1
    }

    val latestSettings by rememberUpdatedState(settings)
    val latestUiState by rememberUpdatedState(uiState)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .clipToBounds()
    ) {
        // 1. True HDR SurfaceView with 19.5:9 Aspect Ratio & Continuous Pinch-to-Zoom Container
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val containerRatio = containerW / containerH
            val sourceRatio = if (uiState.videoWidth > 0 && uiState.videoHeight > 0) {
                uiState.videoWidth.toFloat() / uiState.videoHeight.toFloat()
            } else {
                16f / 9f
            }

            val (targetW, targetH) = computeVideoViewportSize(
                mode = uiState.aspectRatioMode,
                containerW = containerW,
                containerH = containerH,
                containerRatio = containerRatio,
                sourceRatio = sourceRatio,
                videoW = uiState.videoWidth,
                videoH = uiState.videoHeight
            )

            val density = LocalDensity.current
            val widthDp = with(density) { targetW.toDp() }
            val heightDp = with(density) { targetH.toDp() }

            var surfaceViewRef by remember { mutableStateOf<SurfaceView?>(null) }

            DisposableEffect(player, surfaceViewRef) {
                val sv = surfaceViewRef
                if (player != null && sv != null) {
                    LumaCrashGuard.safelyRun("attachSurface") {
                        player?.setVideoSurfaceView(sv)
                    }
                }
                onDispose {
                    if (player != null && sv != null) {
                        LumaCrashGuard.safelyRun("clearSurface") {
                            player?.clearVideoSurfaceView(sv)
                        }
                    }
                }
            }

            val hasVideoFrame = uiState.videoWidth > 0 && uiState.videoHeight > 0
            val videoRevealScale by animateFloatAsState(
                targetValue = if (hasVideoFrame) 1f else 0.965f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                label = "videoRevealScale"
            )

            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).apply {
                        surfaceViewRef = this
                        LumaCrashGuard.safelyRun("factoryAttachSurface") {
                            player?.setVideoSurfaceView(this)
                        }
                    }
                },
                update = { sv ->
                    if (surfaceViewRef !== sv) {
                        surfaceViewRef = sv
                        LumaCrashGuard.safelyRun("updateAttachSurface") {
                            player?.setVideoSurfaceView(sv)
                        }
                    }
                },
                modifier = Modifier
                    .size(width = widthDp, height = heightDp)
                    .graphicsLayer {
                        val combinedScale = uiState.zoomScale * videoRevealScale
                        scaleX = combinedScale
                        scaleY = combinedScale
                    }
            )

            // Smooth cinema curtain that dissolves cleanly as soon as the video frame is ready
            AnimatedVisibility(
                visible = !hasVideoFrame,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(260, easing = FastOutSlowInEasing)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AmoledBlack)
                )
            }
        }

        // 2. Optimized Native SubtitleView — diffs style & cues to avoid redundant View invalidations
        val styleKey = remember(
            settings.subtitleTextScale,
            settings.subtitleTextColorArgb,
            settings.subtitleBgOpacity,
            settings.subtitleEdgeStyle,
            settings.subtitleBottomPaddingFraction
        ) {
            SubtitleStyleKey(
                scale = settings.subtitleTextScale,
                colorArgb = settings.subtitleTextColorArgb,
                bgOpacity = settings.subtitleBgOpacity,
                edgeStyle = settings.subtitleEdgeStyle,
                bottomPadding = settings.subtitleBottomPaddingFraction
            )
        }
        var lastAppliedStyle by remember { mutableStateOf<SubtitleStyleKey?>(null) }
        var lastAppliedCues by remember { mutableStateOf<List<Cue>?>(null) }

        AndroidView(
            factory = { ctx ->
                SubtitleView(ctx).apply {
                    SubtitleSyncController.applyStyle(this, settings)
                    lastAppliedStyle = styleKey
                }
            },
            update = { view ->
                if (lastAppliedStyle != styleKey) {
                    SubtitleSyncController.applyStyle(view, settings)
                    lastAppliedStyle = styleKey
                }
                if (lastAppliedCues != uiState.activeCues) {
                    view.setCues(uiState.activeCues)
                    lastAppliedCues = uiState.activeCues
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        )

        // 3. Unified Online & Offline Gesture Layer (Zero-Flicker Double-Tap + Chained Skip + Brightness/Volume/Seek/Zoom)
        if (!isInPipMode) {
            var lastTapTime by remember { mutableLongStateOf(0L) }
            var lastTapX by remember { mutableFloatStateOf(0f) }
            var chainedSideIsRight by remember { mutableStateOf<Boolean?>(null) }
            var chainedTotalSeconds by remember { mutableIntStateOf(0) }
            var chainedUntilMs by remember { mutableLongStateOf(0L) }
            var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }
            var pendingLongPressJob by remember { mutableStateOf<Job?>(null) }

            DisposableEffect(Unit) {
                onDispose {
                    pendingSingleTapJob?.cancel()
                    pendingSingleTapJob = null
                    pendingLongPressJob?.cancel()
                    pendingLongPressJob = null
                    viewModel.setTempHoldSpeed(false)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            // requireUnconsumed = true isolates HUD button & timeline touches cleanly
                            val firstDown = awaitFirstDown(requireUnconsumed = true)
                            val startX = firstDown.position.x
                            val viewWidth = size.width.toFloat().coerceAtLeast(1f)
                            val viewHeight = size.height.toFloat().coerceAtLeast(1f)
                            val touchSlop = viewConfiguration.touchSlop

                            var mode = GestureKind.NONE
                            var moved = false
                            var holdSpeedEngaged = false
                            var totalDx = 0f
                            var totalDy = 0f
                            val startBrightness = readCurrentBrightness(activity)
                            val startVolume = readCurrentVolumeFraction(audioManager)
                            val startPosition = latestUiState.positionMs
                            var currentZoom = latestUiState.zoomScale

                            // Minimal modern gesture: press & hold while playing for temporary 2x speed boost
                            pendingLongPressJob?.cancel()
                            if (!latestUiState.isLocked && latestUiState.isPlaying) {
                                pendingLongPressJob = coroutineScope.launch {
                                    delay(420L)
                                    holdSpeedEngaged = true
                                    moved = true
                                    pendingSingleTapJob?.cancel()
                                    viewModel.setTempHoldSpeed(true)
                                }
                            }

                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }

                                if (latestUiState.isLocked) {
                                    pendingLongPressJob?.cancel()
                                    event.changes.forEach { it.consume() }
                                    continue
                                }

                                if (holdSpeedEngaged) {
                                    event.changes.forEach { it.consume() }
                                    continue
                                }

                                // Two-finger pinch-to-zoom (works identically on online & offline videos)
                                if (pressedCount >= 2 && latestSettings.pinchZoomEnabled) {
                                    pendingLongPressJob?.cancel()
                                    val zoomDelta = event.calculateZoom()
                                    val centroidSize = event.calculateCentroidSize(useCurrent = true)
                                    if (centroidSize > 0f && abs(zoomDelta - 1f) > 0.005f) {
                                        mode = GestureKind.ZOOM
                                        moved = true
                                        pendingSingleTapJob?.cancel()
                                        currentZoom = (currentZoom * zoomDelta).coerceIn(0.5f, 4.0f)
                                        viewModel.updateZoomScale(currentZoom)
                                        activeGesture = GestureKind.ZOOM
                                        event.changes.forEach { it.consume() }
                                    }
                                    continue
                                }

                                val change = event.changes.firstOrNull() ?: continue
                                if (!change.pressed) continue

                                val dx = change.position.x - change.previousPosition.x
                                val dy = change.position.y - change.previousPosition.y
                                totalDx += dx
                                totalDy += dy

                                if (mode == GestureKind.NONE && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
                                    moved = true
                                    pendingLongPressJob?.cancel()
                                    pendingSingleTapJob?.cancel()
                                    mode = if (abs(totalDx) > abs(totalDy) * 1.15f) {
                                        if (latestSettings.seekGestureEnabled) GestureKind.SEEK else GestureKind.NONE
                                    } else {
                                        val isLeftSide = startX < viewWidth * 0.5f
                                        when {
                                            isLeftSide && latestSettings.brightnessGestureEnabled -> GestureKind.BRIGHTNESS
                                            !isLeftSide && latestSettings.volumeGestureEnabled -> GestureKind.VOLUME
                                            else -> GestureKind.NONE
                                        }
                                    }
                                    activeGesture = mode
                                }

                                val sens = latestSettings.gestureSensitivity
                                when (mode) {
                                    GestureKind.BRIGHTNESS -> {
                                        val delta = (-totalDy / (viewHeight * 0.65f)) * sens
                                        val nextB = (startBrightness + delta).coerceIn(0.01f, 1.0f)
                                        brightnessLevel = nextB
                                        applyWindowBrightness(activity, nextB)
                                        change.consume()
                                    }
                                    GestureKind.VOLUME -> {
                                        val delta = (-totalDy / (viewHeight * 0.65f)) * sens
                                        val nextV = (startVolume + delta).coerceIn(0f, 1f)
                                        volumeLevel = nextV
                                        applyMediaVolume(audioManager, nextV)
                                        change.consume()
                                    }
                                    GestureKind.SEEK -> {
                                        val maxSpanMs = minOf(latestUiState.durationMs.coerceAtLeast(60_000L), 180_000L)
                                        val deltaMs = ((totalDx / viewWidth) * maxSpanMs * sens).toLong()
                                        scrubDeltaMs = deltaMs
                                        val dur = latestUiState.durationMs.coerceAtLeast(0L)
                                        scrubPreviewMs = (startPosition + deltaMs).coerceIn(0L, if (dur > 0L) dur else Long.MAX_VALUE)
                                        change.consume()
                                    }
                                    else -> Unit
                                }
                            } while (event.changes.any { it.pressed })

                            pendingLongPressJob?.cancel()
                            if (holdSpeedEngaged) {
                                viewModel.setTempHoldSpeed(false)
                            }
                            if (mode == GestureKind.SEEK) {
                                viewModel.seekTo(scrubPreviewMs)
                            }
                            activeGesture = GestureKind.NONE

                            if (!moved) {
                                if (latestUiState.isLocked) {
                                    lockButtonVisible = !lockButtonVisible
                                } else {
                                    val now = System.currentTimeMillis()
                                    val isRightSide = startX >= viewWidth * 0.5f
                                    val leftEdge = if (latestSettings.doubleTapZoneWide) 0.44f else 0.35f
                                    val rightEdge = if (latestSettings.doubleTapZoneWide) 0.56f else 0.65f
                                    val inSkipZone = startX <= viewWidth * leftEdge || startX >= viewWidth * rightEdge
                                    val isContinuingChain = inSkipZone &&
                                        chainedSideIsRight == isRightSide &&
                                        now <= chainedUntilMs
                                    val isDoubleTap = inSkipZone &&
                                        (now - lastTapTime) < 280L &&
                                        abs(startX - lastTapX) < viewWidth * 0.35f

                                    if (isContinuingChain || isDoubleTap) {
                                        pendingSingleTapJob?.cancel()
                                        val skipSecs = latestSettings.doubleTapSkipSeconds
                                        val didSeek = viewModel.seekBy(
                                            if (isRightSide) skipSecs * 1000L else -skipSecs * 1000L
                                        )
                                        if (didSeek) {
                                            val nextTotal = if (isContinuingChain) chainedTotalSeconds + skipSecs else skipSecs
                                            chainedSideIsRight = isRightSide
                                            chainedTotalSeconds = nextTotal
                                            chainedUntilMs = now + 700L
                                            lastTapTime = now
                                            lastTapX = startX
                                            doubleTapFeedback = isRightSide to nextTotal
                                            doubleTapSeq += 1
                                        }
                                    } else {
                                        lastTapTime = now
                                        lastTapX = startX
                                        chainedSideIsRight = null
                                        chainedTotalSeconds = 0
                                        chainedUntilMs = 0L
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = coroutineScope.launch {
                                            delay(215L)
                                            controlsVisible = !controlsVisible
                                            if (controlsVisible) bumpHudInteraction()
                                        }
                                    }
                                }
                            }
                        }
                    }
            )
        }

        // 4. Buffering Spinner (High-Contrast Ice Cyan)
        AnimatedVisibility(
            visible = uiState.isBuffering && playbackError == null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            CircularProgressIndicator(
                color = TimelineIceCyan,
                strokeWidth = 3.dp,
                modifier = Modifier.size(48.dp)
            )
        }

        // 5. Gesture Feedback HUD Pills (Brightness / Volume / Seek / Zoom)
        AnimatedVisibility(
            visible = activeGesture != GestureKind.NONE && !isInPipMode,
            enter = fadeIn(tween(120)) + scaleIn(tween(140), initialScale = 0.92f),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WarmObsidianLow.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, WarmBorder)
            ) {
                when (activeGesture) {
                    GestureKind.BRIGHTNESS -> {
                        GestureMeterContent(
                            icon = Icons.Rounded.Brightness6,
                            label = "Brightness",
                            valueText = "${(brightnessLevel * 100).toInt()}%",
                            progress = brightnessLevel,
                            accent = CinemaAmber
                        )
                    }
                    GestureKind.VOLUME -> {
                        val boostTag = if (audioFxState.boostPercent > 0) " (+${audioFxState.boostPercent}%)" else ""
                        GestureMeterContent(
                            icon = Icons.Rounded.VolumeUp,
                            label = "Volume$boostTag",
                            valueText = "${(volumeLevel * 100).toInt()}%",
                            progress = volumeLevel,
                            accent = if (audioFxState.boostPercent > 0) BoostAmber else TimelineIceCyan
                        )
                    }
                    GestureKind.SEEK -> {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = FormatUtils.formatDuration(scrubPreviewMs),
                                style = MaterialTheme.typography.headlineMedium.copy(color = WarmIvory)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = FormatUtils.formatSignedDelta(scrubDeltaMs),
                                style = LumaMonoStyle.copy(color = TimelineIceCyan, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                    GestureKind.ZOOM -> {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${(uiState.zoomScale * 100).toInt()}%",
                                style = MaterialTheme.typography.headlineMedium.copy(color = CinemaAmber)
                            )
                            Text(
                                text = "Pinch Zoom",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmStoneSecondary
                            )
                        }
                    }
                    GestureKind.NONE -> Unit
                }
            }
        }

        // 6. Animated Double-Tap Directional Skip Arc + Chained Seconds Pill
        DoubleTapSkipArcOverlay(
            feedback = doubleTapFeedback,
            pulseKey = doubleTapSeq,
            modifier = Modifier.fillMaxSize()
        )

        // 7. Transient Status Toast Pill OR Hold-to-2x Speed Pill
        val activeTopPillText = when {
            uiState.isHoldSpeedBoosted -> "${String.format(Locale.US, "%.1fx", uiState.playbackSpeed)} Speed"
            else -> uiState.statusToast
        }
        AnimatedVisibility(
            visible = activeTopPillText != null && !isInPipMode,
            enter = fadeIn(tween(130)) + scaleIn(tween(140), initialScale = 0.94f),
            exit = fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 68.dp)
        ) {
            activeTopPillText?.let { pill ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xCC0D0E12),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isHoldSpeedBoosted) TimelineIceCyan.copy(alpha = 0.55f) else Color(0x33FFFFFF)
                    )
                ) {
                    Text(
                        text = pill,
                        style = LumaMonoStyle.copy(
                            color = if (uiState.isHoldSpeedBoosted) TimelineIceCyan else WarmIvory,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // 8. Screen Lock Floating Unlock Button
        AnimatedVisibility(
            visible = uiState.isLocked && lockButtonVisible && !isInPipMode,
            enter = fadeIn(tween(140)) + scaleIn(tween(150), initialScale = 0.92f),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(start = 24.dp)
        ) {
            Surface(
                onClick = { viewModel.toggleScreenLock() },
                shape = RoundedCornerShape(16.dp),
                color = WarmObsidianLow.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, CinemaAmber.copy(alpha = 0.55f)),
                modifier = Modifier
                    .lumaPressScale()
                    .testTag("player_unlock_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock screen", tint = CinemaAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unlock", style = MaterialTheme.typography.labelLarge, color = WarmIvory)
                }
            }
        }

        // 9. Minimal High-Visibility Cinema HUD (Crisp Frosted Glass · Hidden in PiP & Lock Mode)
        val showHud = controlsVisible && !uiState.isLocked && !isInPipMode
        if (!isInPipMode) {
            // 9A. Minimal High-Contrast Top Bar (Back + Title/Specs + 3 Crisp Glass Actions)
            AnimatedVisibility(
                visible = showHud,
                enter = LumaMotion.hudTopEnter(),
                exit = LumaMotion.hudTopExit(),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xE0000000), Color(0x8A000000), Color.Transparent)
                            )
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { bumpHudInteraction() }
                        )
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudCircleButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        onClick = onNavigateBack,
                        tag = "player_back_button"
                    )

                    // Title + quiet single-line inline specs (crisp readability on bright or dark video)
                    val subtitleLine = remember(
                        diagnostics.resolutionBadge,
                        diagnostics.hdrFormat,
                        diagnostics.frameRate,
                        diagnostics.videoBitrateBps,
                        diagnostics.bufferedPercent,
                        uiState.isStream,
                        uiState.durationMs,
                        uiState.abPointAMs,
                        uiState.abPointBMs,
                        uiState.sleepTimerRemainingMs,
                        settings.showHudNetworkStats,
                        settings.showHudClockAndBattery,
                        clockAndBatteryText
                    ) {
                        buildList {
                            if (uiState.isStream && uiState.durationMs == 0L) add("LIVE")
                            val res = diagnostics.resolutionBadge
                            if (res.isNotBlank()) add(res)
                            if (diagnostics.hdrFormat != "SDR") add(diagnostics.hdrFormat)
                            if (diagnostics.frameRate >= 48f) add("${diagnostics.frameRate.toInt()}fps")
                            if (settings.showHudNetworkStats && diagnostics.videoBitrateBps > 0) {
                                add("${FormatUtils.formatBitrate(diagnostics.videoBitrateBps)} · ${diagnostics.bufferedPercent}%")
                            }
                            if (uiState.abPointAMs != null && uiState.abPointBMs != null) add("A-B")
                            uiState.sleepTimerRemainingMs?.let { remainingMs ->
                                add("Sleep ${FormatUtils.formatDuration(remainingMs)}")
                            }
                            if (settings.showHudClockAndBattery && clockAndBatteryText.isNotBlank()) {
                                add(clockAndBatteryText)
                            }
                        }.joinToString(" · ")
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = uiState.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitleLine.isNotBlank()) {
                            Text(
                                text = subtitleLine,
                                style = LumaMonoStyle.copy(color = Color(0xDBFFFFFF)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // 1. Crisp Audio Track Pill (always easy to see & tap)
                    val langCode = uiState.activeAudioLanguageCode
                    val audioLabel = when {
                        uiState.audioDisabled -> "MUTE"
                        !langCode.isNullOrBlank() -> langCode
                        else -> "Audio"
                    }
                    Surface(
                        onClick = {
                            bumpHudInteraction()
                            viewModel.openSheet(ActivePlayerSheet.AUDIO_TRACKS)
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xA60C0E13),
                        border = BorderStroke(
                            1.dp,
                            when {
                                uiState.audioDisabled -> ErrorRed.copy(alpha = 0.7f)
                                uiState.audioTracks.size > 1 -> CinemaAmber.copy(alpha = 0.55f)
                                else -> Color(0x40FFFFFF)
                            }
                        ),
                        modifier = Modifier
                            .height(40.dp)
                            .lumaPressScale()
                            .testTag("player_audio_tracks_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Audiotrack,
                                contentDescription = "Select audio language",
                                tint = when {
                                    uiState.audioDisabled -> ErrorRed
                                    uiState.audioTracks.size > 1 -> CinemaAmber
                                    else -> Color.White
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = audioLabel,
                                style = LumaMonoStyle.copy(
                                    color = if (uiState.audioDisabled) ErrorRed else Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }

                    // 2. Crisp Subtitles & Quality Button
                    HudCircleButton(
                        icon = Icons.Rounded.ClosedCaption,
                        contentDescription = "Quality and subtitles",
                        tint = if (!uiState.subtitlesDisabled) TimelineIceCyan else Color.White,
                        highlighted = !uiState.subtitlesDisabled,
                        highlightBorder = TimelineIceCyan,
                        onClick = {
                            bumpHudInteraction()
                            viewModel.openSheet(ActivePlayerSheet.TRACKS)
                        },
                        tag = "player_tracks_button"
                    )

                    // 3. Crisp More / Tools Button (EQ, Boost, Sleep Timer, A-B Repeat, Diagnostics)
                    val fxActive = audioFxState.eqEnabled || audioFxState.boostPercent > 0
                    HudCircleButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "More playback tools",
                        tint = if (fxActive) CinemaAmber else Color.White,
                        highlighted = fxActive,
                        highlightBorder = CinemaAmber,
                        onClick = {
                            bumpHudInteraction()
                            viewModel.openSheet(ActivePlayerSheet.TOOLS)
                        },
                        tag = "player_tools_button"
                    )
                }
            }

            // 9B. Crisp Minimal Frosted-Glass Center Transport Controls
            AnimatedVisibility(
                visible = showHud,
                enter = LumaMotion.hudCenterEnter(),
                exit = LumaMotion.hudCenterExit(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (uiState.hasPrevious) {
                        Surface(
                            onClick = {
                                bumpHudInteraction()
                                viewModel.skipPrevious()
                            },
                            shape = CircleShape,
                            color = Color(0xA60C0E13),
                            border = BorderStroke(1.dp, Color(0x45FFFFFF)),
                            modifier = Modifier
                                .size(48.dp)
                                .lumaPressScale(0.92f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous video", tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            bumpHudInteraction()
                            viewModel.seekBy(-settings.doubleTapSkipSeconds * 1000L)
                        },
                        shape = CircleShape,
                        color = Color(0xA60C0E13),
                        border = BorderStroke(1.dp, Color(0x4DFFFFFF)),
                        modifier = Modifier
                            .size(54.dp)
                            .lumaPressScale(0.92f)
                            .testTag("player_rewind_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Skip back", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }

                    Surface(
                        onClick = {
                            bumpHudInteraction()
                            viewModel.togglePlayPause()
                        },
                        shape = CircleShape,
                        color = Color(0xC20C0E13),
                        border = BorderStroke(1.5.dp, Color(0x73FFFFFF)),
                        modifier = Modifier
                            .size(68.dp)
                            .lumaPressScale(0.92f)
                            .testTag("player_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AnimatedContent(
                                targetState = uiState.isPlaying,
                                transitionSpec = {
                                    (fadeIn(tween(120)) + scaleIn(tween(140), initialScale = 0.78f))
                                        .togetherWith(fadeOut(tween(100)) + scaleOut(tween(110), targetScale = 0.82f))
                                },
                                label = "playPauseIcon"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            bumpHudInteraction()
                            viewModel.seekBy(settings.doubleTapSkipSeconds * 1000L)
                        },
                        shape = CircleShape,
                        color = Color(0xA60C0E13),
                        border = BorderStroke(1.dp, Color(0x4DFFFFFF)),
                        modifier = Modifier
                            .size(54.dp)
                            .lumaPressScale(0.92f)
                            .testTag("player_forward_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Skip forward", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }

                    if (uiState.hasNext) {
                        Surface(
                            onClick = {
                                bumpHudInteraction()
                                viewModel.skipNext()
                            },
                            shape = CircleShape,
                            color = Color(0xA60C0E13),
                            border = BorderStroke(1.dp, Color(0x45FFFFFF)),
                            modifier = Modifier
                                .size(48.dp)
                                .lumaPressScale(0.92f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next video", tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                        }
                    }
                }
            }

            // 9C. Crisp Bottom Scrim, Ice Cyan Timeline & Minimal Floating Glass Control Dock
            AnimatedVisibility(
                visible = showHud,
                enter = LumaMotion.hudBottomEnter(),
                exit = LumaMotion.hudBottomExit(),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0x99000000), Color(0xEB000000))
                            )
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { bumpHudInteraction() }
                        )
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                        .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp)
                ) {
                    if (abs(uiState.zoomScale - 1.0f) > 0.05f) {
                        Surface(
                            onClick = {
                                bumpHudInteraction()
                                viewModel.resetZoom()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xBA0C0E13),
                            border = BorderStroke(1.dp, CinemaAmber.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 6.dp)
                                .lumaPressScale()
                        ) {
                            Text(
                                text = "Zoom ${(uiState.zoomScale * 100).toInt()}% · Reset",
                                style = LumaMonoStyle.copy(color = CinemaAmber),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    PlayerTimelineRow(
                        positionMs = if (isSliderDragging) sliderDragPositionMs else uiState.positionMs,
                        bufferedPositionMs = uiState.bufferedPositionMs,
                        durationMs = uiState.durationMs,
                        isStream = uiState.isStream,
                        abPointAMs = uiState.abPointAMs,
                        abPointBMs = uiState.abPointBMs,
                        isDragging = isSliderDragging,
                        onScrubStart = { pos ->
                            isSliderDragging = true
                            sliderDragPositionMs = pos
                        },
                        onScrubMove = { pos ->
                            isSliderDragging = true
                            sliderDragPositionMs = pos
                        },
                        onScrubCommit = { pos ->
                            isSliderDragging = false
                            bumpHudInteraction()
                            viewModel.seekTo(pos)
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Single sleek floating glass control dock — ultra minimal yet 100% visible & effortless to tap
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xB30E1016),
                        border = BorderStroke(1.dp, Color(0x3DFFFFFF)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HudDockAction(
                                icon = Icons.Rounded.Lock,
                                label = "Lock",
                                highlighted = false,
                                onClick = {
                                    bumpHudInteraction()
                                    viewModel.toggleScreenLock()
                                },
                                tag = "player_lock_button",
                                modifier = Modifier.weight(1f)
                            )
                            HudDockAction(
                                icon = Icons.Rounded.Speed,
                                label = String.format(Locale.US, "%.2gx", uiState.playbackSpeed),
                                highlighted = abs(uiState.playbackSpeed - 1.0f) > 0.02f,
                                onClick = {
                                    bumpHudInteraction()
                                    viewModel.openSheet(ActivePlayerSheet.SPEED)
                                },
                                tag = "player_speed_pill",
                                modifier = Modifier.weight(1f)
                            )
                            HudDockAction(
                                icon = Icons.Rounded.Headphones,
                                label = if (backgroundPlayActive) "BG On" else "BG",
                                highlighted = backgroundPlayActive,
                                onClick = {
                                    bumpHudInteraction()
                                    if (backgroundPlayActive) {
                                        onCancelBackgroundAudio()
                                    } else {
                                        onEnterBackgroundAudio()
                                    }
                                },
                                tag = "player_bg_audio_button",
                                modifier = Modifier.weight(1f)
                            )
                            HudDockAction(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                label = "PiP",
                                highlighted = false,
                                onClick = {
                                    bumpHudInteraction()
                                    onEnterPip()
                                },
                                tag = "player_pip_button",
                                modifier = Modifier.weight(1f)
                            )
                            HudDockAction(
                                icon = Icons.Rounded.AspectRatio,
                                label = uiState.aspectRatioMode.shortLabel,
                                highlighted = uiState.aspectRatioMode != AspectRatioMode.FIT,
                                onClick = {
                                    bumpHudInteraction()
                                    viewModel.cycleAspectRatio()
                                },
                                tag = "player_aspect_pill",
                                modifier = Modifier.weight(1f)
                            )
                            HudDockAction(
                                icon = Icons.Rounded.ScreenRotation,
                                label = "Rotate",
                                highlighted = false,
                                onClick = {
                                    bumpHudInteraction()
                                    viewModel.cycleOrientation()
                                },
                                tag = "player_rotate_button",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 10. Robust Playback Error Overlay with Instant Retry & Software Decoder Recovery
        if (playbackError != null && !isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD9000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = WarmObsidianContainer,
                    border = BorderStroke(1.dp, WarmBorder),
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(0.92f)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorRed,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Unable to Play Video", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            playbackError ?: "Unknown playback error",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmStoneSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.retryPlayback() },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = AmoledBlack),
                                modifier = Modifier.testTag("player_retry_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Retry")
                            }
                            Button(
                                onClick = { viewModel.retryWithSoftwareDecoder() },
                                colors = ButtonDefaults.buttonColors(containerColor = WarmObsidianHigh, contentColor = TimelineIceCyan),
                                modifier = Modifier.testTag("player_sw_fallback_button")
                            ) {
                                Text("SW Decoder")
                            }
                            Button(
                                onClick = onNavigateBack,
                                colors = ButtonDefaults.buttonColors(containerColor = WarmObsidianHigh, contentColor = WarmIvory)
                            ) {
                                Text("Back")
                            }
                        }
                    }
                }
            }
        }

        // 11. In-Player Modal Bottom Sheets
        if (!isInPipMode) {
            PlayerActiveModalSheet(
                uiState = uiState,
                settings = settings,
                audioFxState = audioFxState,
                diagnostics = diagnostics,
                backgroundPlayActive = backgroundPlayActive,
                viewModel = viewModel,
                onEnterBackgroundAudio = onEnterBackgroundAudio,
                onCancelBackgroundAudio = onCancelBackgroundAudio,
                onPickExternalSubtitle = onPickExternalSubtitle
            )
        }
    }
}

@Composable
private fun DoubleTapSkipArcOverlay(
    feedback: Pair<Boolean, Int>?,
    pulseKey: Int,
    modifier: Modifier = Modifier
) {
    val rippleProgress = remember { Animatable(0f) }
    LaunchedEffect(pulseKey) {
        if (feedback != null) {
            rippleProgress.snapTo(0.15f)
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
        }
    }

    AnimatedVisibility(
        visible = feedback != null,
        enter = fadeIn(tween(110)),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        feedback?.let { (isForward, seconds) ->
            Box(modifier = Modifier.fillMaxSize()) {
                // Expanding Ice Cyan directional arc on the left or right third
                Canvas(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.36f)
                        .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart)
                ) {
                    val p = rippleProgress.value
                    val centerX = if (isForward) size.width * 1.18f else -size.width * 0.18f
                    val centerY = size.height / 2f
                    val maxRadius = maxOf(size.width * 1.25f, size.height * 0.58f)
                    drawCircle(
                        color = TimelineIceCyan.copy(alpha = (0.18f * (1.1f - p * 0.35f)).coerceIn(0.05f, 0.2f)),
                        radius = maxRadius * p,
                        center = Offset(centerX, centerY)
                    )
                }

                // Crisp directional badge pill
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = WarmObsidianLow.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, TimelineIceCyan.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 30.dp)
                        .graphicsLayer {
                            val s = 0.94f + (rippleProgress.value * 0.06f)
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                            contentDescription = null,
                            tint = TimelineIceCyan,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${if (isForward) "+" else "-"}${seconds}s",
                            style = LumaMonoStyle.copy(
                                color = WarmIvory,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerTimelineRow(
    positionMs: Long,
    bufferedPositionMs: Long,
    durationMs: Long,
    isStream: Boolean,
    abPointAMs: Long?,
    abPointBMs: Long?,
    isDragging: Boolean,
    onScrubStart: (Long) -> Unit,
    onScrubMove: (Long) -> Unit,
    onScrubCommit: (Long) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = FormatUtils.formatDuration(positionMs),
            style = LumaMonoStyle.copy(color = Color.White, fontWeight = FontWeight.SemiBold)
        )
        CinemaTimelineBar(
            positionMs = positionMs,
            bufferedPositionMs = bufferedPositionMs,
            durationMs = durationMs,
            abPointAMs = abPointAMs,
            abPointBMs = abPointBMs,
            isDragging = isDragging,
            onScrubStart = onScrubStart,
            onScrubMove = onScrubMove,
            onScrubCommit = onScrubCommit,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .testTag("player_seek_slider")
        )
        Text(
            text = if (isStream && durationMs <= 0L) {
                "LIVE"
            } else {
                FormatUtils.formatDuration(durationMs)
            },
            style = LumaMonoStyle.copy(
                color = if (isStream && durationMs <= 0L) ErrorRed else Color(0xE0FFFFFF),
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

/**
 * High-contrast Ice Cyan Cinema Timeline Scrubber:
 * - Dark translucent contrast rail backdrop so it stays clearly visible over bright white scenes
 * - Crisp unplayed track + sky-ice buffered range for online HLS/DASH/HTTP streams
 * - Vivid Ice Cyan (#38E8FF) played progress bar with glowing white-centered thumb
 * - Warm Cinema Amber A-B repeat segment and pins
 * - Tap-to-seek and smooth drag scrubbing with floating timecode preview bubble
 */
@Composable
private fun CinemaTimelineBar(
    positionMs: Long,
    bufferedPositionMs: Long,
    durationMs: Long,
    abPointAMs: Long?,
    abPointBMs: Long?,
    isDragging: Boolean,
    onScrubStart: (Long) -> Unit,
    onScrubMove: (Long) -> Unit,
    onScrubCommit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val seekable = durationMs > 0L
    val playedFraction = if (seekable) (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) else 1f
    val bufferedFraction = if (seekable) (bufferedPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(playedFraction, 1f) else 1f

    val trackHeight by animateDpAsState(targetValue = if (isDragging) 5.5.dp else 3.5.dp, label = "timelineTrackHeight")
    val thumbCoreRadius by animateDpAsState(targetValue = if (isDragging) 8.dp else 5.5.dp, label = "timelineThumbCore")
    val thumbHaloRadius by animateDpAsState(targetValue = if (isDragging) 16.dp else 11.dp, label = "timelineThumbHalo")

    val latestDuration by rememberUpdatedState(durationMs)
    val latestOnStart by rememberUpdatedState(onScrubStart)
    val latestOnMove by rememberUpdatedState(onScrubMove)
    val latestOnCommit by rememberUpdatedState(onScrubCommit)

    BoxWithConstraints(
        modifier = modifier
            .height(48.dp)
            .semantics { contentDescription = "Video playback timeline" },
        contentAlignment = Alignment.Center
    ) {
        val barWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val density = LocalDensity.current

        if (isDragging && seekable) {
            val bubbleHalfPx = with(density) { 42.dp.toPx() }
            val thumbCenterX = (playedFraction * barWidthPx)
                .coerceIn(bubbleHalfPx, (barWidthPx - bubbleHalfPx).coerceAtLeast(bubbleHalfPx))
            val offsetX = (thumbCenterX - bubbleHalfPx).roundToInt()
            val offsetY = with(density) { (-38).dp.roundToPx() }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = WarmObsidianLow.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, TimelineIceCyan.copy(alpha = 0.75f)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(offsetX, offsetY) }
            ) {
                Text(
                    text = FormatUtils.formatDuration(positionMs),
                    style = LumaMonoStyle.copy(color = TimelineIceCyan, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(seekable) {
                    if (!seekable) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        down.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val dur = latestDuration.coerceAtLeast(1L)

                        fun xToMs(x: Float): Long {
                            val frac = (x / w).coerceIn(0f, 1f)
                            return (frac * dur).toLong()
                        }

                        var currentTarget = xToMs(down.position.x)
                        latestOnStart(currentTarget)

                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (change.pressed) {
                                currentTarget = xToMs(change.position.x)
                                latestOnMove(currentTarget)
                                change.consume()
                            }
                        } while (event.changes.any { it.pressed })

                        latestOnCommit(currentTarget)
                    }
                }
        ) {
            val centerY = size.height / 2f
            val hPad = with(density) { 8.dp.toPx() }
            val usableW = (size.width - hPad * 2f).coerceAtLeast(1f)
            val trackH = trackHeight.toPx()
            val shadowH = trackH + with(density) { 4.dp.toPx() }
            val radius = CornerRadius(trackH / 2f, trackH / 2f)

            // 1. Dark contrast rail backdrop
            drawRoundRect(
                color = TimelineRailShadow,
                topLeft = Offset(hPad - 2f, centerY - shadowH / 2f),
                size = Size(usableW + 4f, shadowH),
                cornerRadius = CornerRadius(shadowH / 2f, shadowH / 2f)
            )

            // 2. Unplayed rail
            drawRoundRect(
                color = TimelineTrackBg,
                topLeft = Offset(hPad, centerY - trackH / 2f),
                size = Size(usableW, trackH),
                cornerRadius = radius
            )

            // 3. Visible buffered track
            val bufferedW = (usableW * bufferedFraction).coerceAtLeast(0f)
            if (bufferedW > 0f) {
                drawRoundRect(
                    color = TimelineBufferIce,
                    topLeft = Offset(hPad, centerY - trackH / 2f),
                    size = Size(bufferedW, trackH),
                    cornerRadius = radius
                )
            }

            // 4. High-Contrast Ice Cyan played bar
            val playedW = (usableW * playedFraction).coerceAtLeast(0f)
            if (playedW > 0f) {
                drawRoundRect(
                    color = TimelineIceCyan,
                    topLeft = Offset(hPad, centerY - trackH / 2f),
                    size = Size(playedW, trackH),
                    cornerRadius = radius
                )
            }

            // 5. Warm Cinema Amber A-B Repeat segment & pin ticks
            if (seekable && abPointAMs != null) {
                val aFrac = (abPointAMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                val aX = hPad + usableW * aFrac
                val pinHalf = with(density) { 7.dp.toPx() }

                if (abPointBMs != null && abPointBMs > abPointAMs) {
                    val bFrac = (abPointBMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    val bX = hPad + usableW * bFrac
                    drawRoundRect(
                        color = CinemaAmber.copy(alpha = 0.85f),
                        topLeft = Offset(aX, centerY - trackH / 2f),
                        size = Size((bX - aX).coerceAtLeast(2f), trackH),
                        cornerRadius = radius
                    )
                    drawLine(
                        color = CinemaAmber,
                        start = Offset(bX, centerY - pinHalf),
                        end = Offset(bX, centerY + pinHalf),
                        strokeWidth = with(density) { 2.5.dp.toPx() },
                        cap = StrokeCap.Round
                    )
                }
                drawLine(
                    color = CinemaAmber,
                    start = Offset(aX, centerY - pinHalf),
                    end = Offset(aX, centerY + pinHalf),
                    strokeWidth = with(density) { 2.5.dp.toPx() },
                    cap = StrokeCap.Round
                )
            }

            // 6. Glowing Ice Cyan + Pure White Thumb
            if (seekable) {
                val thumbX = hPad + usableW * playedFraction
                drawCircle(
                    color = TimelineIceCyan.copy(alpha = if (isDragging) 0.42f else 0.28f),
                    radius = thumbHaloRadius.toPx(),
                    center = Offset(thumbX, centerY)
                )
                drawCircle(
                    color = TimelineIceCyan,
                    radius = thumbCoreRadius.toPx() + with(density) { 1.8.dp.toPx() },
                    center = Offset(thumbX, centerY)
                )
                drawCircle(
                    color = Color.White,
                    radius = thumbCoreRadius.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }
        }
    }
}

@Composable
private fun HudCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String,
    highlighted: Boolean = false,
    highlightBorder: Color = CinemaAmber
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0xA60C0E13),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) highlightBorder.copy(alpha = 0.65f) else Color(0x40FFFFFF)
        ),
        modifier = Modifier
            .size(40.dp)
            .lumaPressScale(0.92f)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun HudDockAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) CinemaAmber.copy(alpha = 0.22f) else Color.Transparent,
        modifier = modifier
            .height(48.dp)
            .lumaPressScale(0.94f)
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) CinemaAmber else Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (highlighted) CinemaAmber else Color(0xEBFFFFFF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GestureMeterContent(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    valueText: String,
    progress: Float,
    accent: Color
) {
    Column(
        modifier = Modifier
            .width(196.dp)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(28.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = WarmStoneSecondary)
        Text(valueText, style = MaterialTheme.typography.titleLarge, color = WarmIvory)
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = accent,
            trackColor = Color(0x33FFFFFF),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

private fun computeVideoViewportSize(
    mode: AspectRatioMode,
    containerW: Float,
    containerH: Float,
    containerRatio: Float,
    sourceRatio: Float,
    videoW: Int,
    videoH: Int
): Pair<Float, Float> {
    fun fitRatio(targetRatio: Float): Pair<Float, Float> {
        return if (containerRatio > targetRatio) {
            (containerH * targetRatio) to containerH
        } else {
            containerW to (containerW / targetRatio)
        }
    }

    fun fillRatio(targetRatio: Float): Pair<Float, Float> {
        return if (containerRatio > targetRatio) {
            containerW to (containerW / targetRatio)
        } else {
            (containerH * targetRatio) to containerH
        }
    }

    return when (mode) {
        AspectRatioMode.FIT -> fitRatio(sourceRatio)
        AspectRatioMode.FILL -> fillRatio(sourceRatio)
        AspectRatioMode.STRETCH -> containerW to containerH
        AspectRatioMode.RATIO_16_9 -> fitRatio(16f / 9f)
        AspectRatioMode.RATIO_21_9 -> fitRatio(21f / 9f)
        AspectRatioMode.RATIO_4_3 -> fitRatio(4f / 3f)
        AspectRatioMode.ORIGINAL -> {
            if (videoW > 0 && videoH > 0) {
                minOf(videoW.toFloat(), containerW) to minOf(videoH.toFloat(), containerH)
            } else {
                fitRatio(sourceRatio)
            }
        }
    }
}

private fun readBatteryPercent(context: Context): Int {
    return runCatching {
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = status?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = status?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) (level * 100) / scale else -1
    }.getOrDefault(-1)
}

private fun readCurrentBrightness(activity: Activity?): Float {
    val attr = activity?.window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    if (attr in 0.01f..1.0f) return attr
    val systemVal = runCatching {
        activity?.let {
            Settings.System.getInt(it.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }
    }.getOrNull()
    return (systemVal ?: 0.5f).coerceIn(0.05f, 1.0f)
}

private fun applyWindowBrightness(activity: Activity?, fraction: Float) {
    val window = activity?.window ?: return
    val params = window.attributes
    params.screenBrightness = fraction.coerceIn(0.01f, 1.0f)
    window.attributes = params
}

private fun readCurrentVolumeFraction(audioManager: AudioManager): Float {
    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    return cur.toFloat() / max.toFloat()
}

private fun applyMediaVolume(audioManager: AudioManager, fraction: Float) {
    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val target = (fraction.coerceIn(0f, 1f) * max).toInt()
    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
}
