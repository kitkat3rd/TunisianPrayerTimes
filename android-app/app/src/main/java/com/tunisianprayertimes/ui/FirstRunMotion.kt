package com.tunisianprayertimes.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

@Composable
internal fun firstRunMotionEnabled() =
    rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor != 0f

private val TimeSaver = Saver<Animatable<Float, AnimationVector1D>, Float>(
    save = { it.value },
    restore = { Animatable(it) },
)

/** Resume at the same frame after rotation or a trip to system settings. */
@Composable
internal fun rememberFirstRunTime(
    durationMs: Int,
    motionEnabled: Boolean,
    vararg replayKeys: Any,
): State<Float> {
    val time = rememberSaveable(durationMs, motionEnabled, *replayKeys, saver = TimeSaver) {
        Animatable(if (motionEnabled) 0f else durationMs.toFloat())
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(time, lifecycle) {
        if (!motionEnabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val remaining = durationMs - time.value.toInt()
            if (remaining > 0) time.animateTo(durationMs.toFloat(), tween(remaining, easing = LinearEasing))
        }
    }
    return time.asState()
}

internal fun Float.progressFrom(startMs: Int, durationMs: Int) = ((this - startMs) / durationMs).coerceIn(0f, 1f)

/** Give immediate feedback on a mode change without layering two interactive previews. */
@Composable
internal fun Modifier.previewEntrance(selection: Any, request: Int): Modifier {
    val motion = firstRunMotionEnabled()
    if (!motion) return this
    val time = rememberFirstRunTime(225, motion, selection, request)
    return graphicsLayer {
        val progress = LinearOutSlowInEasing.transform(time.value / 225f)
        alpha = 0.7f + 0.3f * progress
        scaleX = 0.974f + 0.026f * progress
        scaleY = scaleX
        translationY = 4.dp.toPx() * (1f - progress)
    }
}

@Composable
internal fun Modifier.firstRunEntrance(): Modifier {
    if (!firstRunMotionEnabled()) return this
    val time = rememberFirstRunTime(320, motionEnabled = true)
    return graphicsLayer {
        val progress = LinearOutSlowInEasing.transform(time.value / 320f)
        alpha = 0.35f + 0.65f * progress
        translationY = 12.dp.toPx() * (1f - progress)
    }
}
