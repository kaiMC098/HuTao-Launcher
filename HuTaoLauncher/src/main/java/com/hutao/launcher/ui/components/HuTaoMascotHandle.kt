/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hutao.launcher.R
import com.hutao.launcher.setting.LauncherSettings
import kotlin.math.abs

@Composable
fun HuTaoDraggableMascot(
    position: Offset,
    onPositionChanged: (Offset) -> Unit,
    opened: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSavePos: () -> Unit = {},
    alpha: Float = 1f,
    mascotSize: Dp = 36.dp
) {
    var isDragging by remember { mutableStateOf(false) }
    val dragVelocityState = remember { mutableFloatStateOf(0f) }
    var facingLeft by remember { mutableStateOf(false) }
    var tapCount by remember { mutableIntStateOf(0) }

    FloatingBall(
        modifier = modifier,
        position = position,
        onPositionChanged = onPositionChanged,
        onSavePos = onSavePos,
        onClick = {
            tapCount++
            onClick()
        },
        onDragStateChanged = { draggingNow, delta ->
            if (isDragging != draggingNow) {
                isDragging = draggingNow
            }
            if (draggingNow) {
                dragVelocityState.floatValue = delta.x
                if (abs(delta.x) > 1.2f) {
                    val nextLeft = delta.x < 0f
                    if (facingLeft != nextLeft) facingLeft = nextLeft
                }
            } else if (dragVelocityState.floatValue != 0f) {
                dragVelocityState.floatValue = 0f
            }
        },
        alpha = alpha,
        color = Color.Transparent,
        contentColor = Color.White,
        shape = RoundedCornerShape(18.dp)
    ) {
        HuTaoMascotSprite(
            mascotSize = mascotSize,
            isDragging = isDragging,
            dragVelocityX = { dragVelocityState.floatValue },
            facingLeft = facingLeft,
            opened = opened,
            tapCount = tapCount
        )
    }
}

@Composable
fun HuTaoMascotSprite(
    mascotSize: Dp = 32.dp,
    isDragging: Boolean = false,
    dragVelocityX: () -> Float = { 0f },
    facingLeft: Boolean = false,
    opened: Boolean = false,
    tapCount: Int = 0
) {
    val perfMode = LauncherSettings.launcherPerformanceMode.state
    val floatYState = if (perfMode) {
        null
    } else {
        val infinite = rememberInfiniteTransition(label = "hutao_mascot_idle")
        infinite.animateFloat(
            initialValue = -1.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "floatY"
        )
    }

    val glowBrush = remember(opened, isDragging) {
        Brush.radialGradient(
            colors = listOf(
                Color(if (opened) 0xFFFF6E52 else 0xFFD94A38).copy(alpha = if (opened || isDragging) 0.34f else 0.16f),
                Color.Transparent
            )
        )
    }

    val facingScaleXState = animateFloatAsState(
        targetValue = if (facingLeft) -1f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "facingScaleX"
    )
    val dragLiftScaleState = animateFloatAsState(
        targetValue = if (isDragging) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "dragLiftScale"
    )

    val tapBounce = remember { Animatable(1f) }
    val tapRingScale = remember { Animatable(0.65f) }
    val tapRingAlpha = remember { Animatable(0f) }

    LaunchedEffect(tapCount) {
        if (tapCount > 0 && !perfMode) {
            tapBounce.snapTo(0.86f)
            tapBounce.animateTo(
                1.0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    LaunchedEffect(tapCount) {
        if (tapCount > 0 && !perfMode) {
            tapRingScale.snapTo(0.65f)
            tapRingAlpha.snapTo(0.85f)
            tapRingScale.animateTo(1.45f, animationSpec = tween(260, easing = FastOutSlowInEasing))
            tapRingAlpha.snapTo(0f)
        }
    }

    Box(
        modifier = Modifier
            .padding(2.dp)
            .size(mascotSize + 4.dp),
        contentAlignment = Alignment.Center
    ) {
        // Subtle soft Pyro glow only (read scale inside draw/layer phase -> zero recomposition)
        Box(
            modifier = Modifier
                .size(mascotSize + 2.dp)
                .graphicsLayer {
                    val lift = dragLiftScaleState.value
                    scaleX = lift
                    scaleY = lift
                }
                .background(
                    brush = glowBrush,
                    shape = CircleShape
                )
        )

        // Tap Pyro sparkle ring (always in tree; zero node attach/detach recompose)
        Box(
            modifier = Modifier
                .size(mascotSize)
                .graphicsLayer {
                    val alphaVal = tapRingAlpha.value
                    val ringScale = tapRingScale.value
                    scaleX = ringScale
                    scaleY = ringScale
                    alpha = alphaVal * (1f - (ringScale - 0.65f) / 0.80f).coerceIn(0f, 1f)
                }
                .border(2.dp, Color(0xFFFFD54F), CircleShape)
        )

        // Crisp close-up chibi Hu Tao sticker (all transforms resolved in graphicsLayer render phase)
        Image(
            modifier = Modifier
                .size(mascotSize)
                .graphicsLayer {
                    val lift = dragLiftScaleState.value
                    val bounce = tapBounce.value
                    translationY = (floatYState?.value ?: 0f).dp.toPx()
                    rotationZ = if (isDragging) (dragVelocityX() * 0.7f).coerceIn(-14f, 14f) else 0f
                    scaleX = facingScaleXState.value * lift * bounce
                    scaleY = lift * bounce
                },
            painter = painterResource(R.drawable.hutao_mascot),
            contentDescription = "HuTao Mascot",
            contentScale = ContentScale.Fit
        )
    }
}
