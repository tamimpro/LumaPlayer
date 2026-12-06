package com.example.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Luma Player v3.2 Smooth Motion System:
 * Fluid 150–240ms transitions, silky folder/settings depth glides, cascading list reveals,
 * and responsive zero-bounce spring feedback on every interactive control.
 */
object LumaMotion {
    const val FAST_MS = 155
    const val STANDARD_MS = 210
    const val EMPHASIZED_MS = 240
    const val THEME_CROSSFADE_MS = 200

    val snappySpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessHigh
    )

    val tactileSpring = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = 620f
    )

    val snappyOffsetSpring = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun screenEnter(): EnterTransition =
        fadeIn(tween(STANDARD_MS, easing = FastOutSlowInEasing)) +
            slideInHorizontally(
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                initialOffsetX = { (it * 0.09f).toInt() }
            ) +
            scaleIn(
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                initialScale = 0.97f
            )

    fun screenExit(): ExitTransition =
        fadeOut(tween(FAST_MS, easing = FastOutSlowInEasing)) +
            slideOutHorizontally(
                animationSpec = tween(FAST_MS, easing = FastOutSlowInEasing),
                targetOffsetX = { -(it * 0.05f).toInt() }
            ) +
            scaleOut(
                animationSpec = tween(FAST_MS, easing = FastOutSlowInEasing),
                targetScale = 0.98f
            )

    fun screenPopEnter(): EnterTransition =
        fadeIn(tween(STANDARD_MS, easing = FastOutSlowInEasing)) +
            slideInHorizontally(
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                initialOffsetX = { -(it * 0.06f).toInt() }
            ) +
            scaleIn(
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                initialScale = 0.975f
            )

    fun screenPopExit(): ExitTransition =
        fadeOut(tween(FAST_MS, easing = FastOutSlowInEasing)) +
            slideOutHorizontally(
                animationSpec = tween(FAST_MS, easing = FastOutSlowInEasing),
                targetOffsetX = { (it * 0.09f).toInt() }
            ) +
            scaleOut(
                animationSpec = tween(FAST_MS, easing = FastOutSlowInEasing),
                targetScale = 0.96f
            )

    /** Smooth zoom-in & glide when opening a folder, playlist, or smart collection. */
    fun folderEnter(): EnterTransition =
        fadeIn(tween(EMPHASIZED_MS, easing = FastOutSlowInEasing)) +
            scaleIn(
                animationSpec = tween(EMPHASIZED_MS, easing = FastOutSlowInEasing),
                initialScale = 0.925f
            ) +
            slideInVertically(
                animationSpec = tween(EMPHASIZED_MS, easing = FastOutSlowInEasing),
                initialOffsetY = { (it * 0.045f).toInt() }
            )

    fun folderExit(): ExitTransition =
        fadeOut(tween(FAST_MS, easing = FastOutSlowInEasing)) +
            scaleOut(
                animationSpec = tween(FAST_MS, easing = FastOutSlowInEasing),
                targetScale = 0.965f
            )

    fun folderPopEnter(): EnterTransition =
        fadeIn(tween(STANDARD_MS, easing = FastOutSlowInEasing)) +
            scaleIn(
                animationSpec = tween(STANDARD_MS, easing = FastOutSlowInEasing),
                initialScale = 0.965f
            )

    fun folderPopExit(): ExitTransition =
        fadeOut(tween(175, easing = FastOutSlowInEasing)) +
            scaleOut(
                animationSpec = tween(175, easing = FastOutSlowInEasing),
                targetScale = 0.93f
            ) +
            slideOutVertically(
                animationSpec = tween(175, easing = FastOutSlowInEasing),
                targetOffsetY = { (it * 0.04f).toInt() }
            )

    /** Elevated modal-glide entrance for Settings menu. */
    fun settingsEnter(): EnterTransition =
        fadeIn(tween(EMPHASIZED_MS, easing = FastOutSlowInEasing)) +
            slideInVertically(
                animationSpec = tween(EMPHASIZED_MS, easing = FastOutSlowInEasing),
                initialOffsetY = { (it * 0.075f).toInt() }
            ) +
            scaleIn(
                animationSpec = tween(EMPHASIZED_MS, easing = FastOutSlowInEasing),
                initialScale = 0.96f
            )

    fun settingsPopExit(): ExitTransition =
        fadeOut(tween(170, easing = FastOutSlowInEasing)) +
            slideOutVertically(
                animationSpec = tween(170, easing = FastOutSlowInEasing),
                targetOffsetY = { (it * 0.075f).toInt() }
            ) +
            scaleOut(
                animationSpec = tween(170, easing = FastOutSlowInEasing),
                targetScale = 0.96f
            )

    fun tabEnter(): EnterTransition =
        fadeIn(tween(180, easing = FastOutSlowInEasing)) +
            scaleIn(
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                initialScale = 0.985f
            )

    fun tabExit(): ExitTransition =
        fadeOut(tween(130, easing = FastOutSlowInEasing))

    fun hudTopEnter(): EnterTransition =
        fadeIn(tween(160, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(170, easing = FastOutSlowInEasing)) { -it / 2 }

    fun hudTopExit(): ExitTransition =
        fadeOut(tween(140, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(150, easing = FastOutSlowInEasing)) { -it / 2 }

    fun hudBottomEnter(): EnterTransition =
        fadeIn(tween(160, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(170, easing = FastOutSlowInEasing)) { it / 2 }

    fun hudBottomExit(): ExitTransition =
        fadeOut(tween(140, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(150, easing = FastOutSlowInEasing)) { it / 2 }

    fun hudCenterEnter(): EnterTransition =
        fadeIn(tween(150, easing = FastOutSlowInEasing)) +
            scaleIn(tween(170, easing = FastOutSlowInEasing), initialScale = 0.90f)

    fun hudCenterExit(): ExitTransition =
        fadeOut(tween(130, easing = FastOutSlowInEasing)) +
            scaleOut(tween(140, easing = FastOutSlowInEasing), targetScale = 0.92f)

    fun accordionEnter(): EnterTransition =
        fadeIn(tween(175, easing = FastOutSlowInEasing)) +
            expandVertically(tween(210, easing = FastOutSlowInEasing))

    fun accordionExit(): ExitTransition =
        fadeOut(tween(130, easing = FastOutSlowInEasing)) +
            shrinkVertically(tween(175, easing = FastOutSlowInEasing))
}

/**
 * Responsive spring press compression + gentle opacity tactile cue on any clickable element.
 * Never blocks clicks, long-presses, or LazyColumn scrolling.
 */
fun Modifier.lumaPressScale(
    pressedScale: Float = 0.965f,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = LumaMotion.tactileSpring,
        label = "lumaPressScale"
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "lumaPressAlpha"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = pressAlpha
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
        }
}

/**
 * Silky one-shot cascading entrance for folders, video rows, and settings cards.
 * Stagger is capped at 8 visible rows so rapid scrolling stays completely instantaneous.
 */
fun Modifier.lumaStaggeredEntrance(
    index: Int,
    stepDelayMs: Int = 24
): Modifier = composed {
    val progress = remember { Animatable(0f) }
    val offsetPx = with(LocalDensity.current) { 16.dp.toPx() }
    LaunchedEffect(Unit) {
        val delayMs = (index.coerceIn(0, 7) * stepDelayMs).toLong()
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
        )
    }
    val value = progress.value
    this.graphicsLayer {
        alpha = value
        translationY = (1f - value) * offsetPx
        val s = 0.97f + (0.03f * value)
        scaleX = s
        scaleY = s
    }
}
