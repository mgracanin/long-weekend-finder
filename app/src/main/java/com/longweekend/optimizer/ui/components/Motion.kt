package com.longweekend.optimizer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

// Read progress only from a layer or draw block. A new target cancels any in-flight motion.
@Composable
internal fun <T> arrivalProgress(target: T, duration: Int, animateInitial: Boolean = false): State<Float> {
    val progress = remember { Animatable(if (animateInitial) 0f else 1f) }
    val previous = remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (previous.value != target) {
            previous.value = target
            progress.snapTo(0f)
        }
        if (progress.value < 1f) progress.animateTo(1f, tween(duration, easing = FastOutSlowInEasing))
    }
    return progress.asState()
}

@Composable
internal fun bookmarkMotion(id: String, saved: Boolean): Modifier = key(id) {
    val progress = arrivalProgress(saved, 160)
    Modifier.graphicsLayer {
        scaleX = .84f + .16f * progress.value
        scaleY = scaleX
    }
}
