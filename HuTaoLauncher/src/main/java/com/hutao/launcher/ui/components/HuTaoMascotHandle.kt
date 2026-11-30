/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hutao.launcher.R
import com.hutao.launcher.rust.DeviceThermalState
import com.hutao.launcher.rust.ThermalLevel
import com.hutao.launcher.rust.rememberDeviceThermalState
import com.hutao.launcher.setting.LauncherSettings
import java.util.Locale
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
    mascotSize: Dp = 54.dp
) {
    val thermalAlertEnabled = LauncherSettings.launcherThermalAlert.state
    val thermalState by rememberDeviceThermalState(enabled = thermalAlertEnabled)

    var isDragging by remember { mutableStateOf(false) }
    var dragVelocityX by remember { mutableFloatStateOf(0f) }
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
            isDragging = draggingNow
            if (draggingNow) {
                dragVelocityX = delta.x
                if (abs(delta.x) > 1.2f) {
                    facingLeft = delta.x < 0f
                }
            } else {
                dragVelocityX = 0f
            }
        },
        alpha = alpha,
        color = Color.Transparent,
        contentColor = Color.White,
        shape = RoundedCornerShape(24.dp)
    ) {
        HuTaoMascotSprite(
            mascotSize = mascotSize,
            isDragging = isDragging,
            dragVelocityX = dragVelocityX,
            facingLeft = facingLeft,
            opened = opened,
            tapCount = tapCount,
            thermalState = thermalState,
            showThermalBadge = thermalAlertEnabled && thermalState.level >= ThermalLevel.WARM
        )
    }
}

@Composable
fun HuTaoMascotSprite(
    mascotSize: Dp = 44.dp,
    isDragging: Boolean = false,
    dragVelocityX: Float = 0f,
    facingLeft: Boolean = false,
    opened: Boolean = false,
    tapCount: Int = 0,
    thermalState: DeviceThermalState = DeviceThermalState(),
    showThermalBadge: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "hutao_mascot_idle")
    val floatY by infinite.animateFloat(
        initialValue = -2.8f,
        targetValue = 2.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )
    val heatPulse by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heatPulse"
    )

    val facingScaleX by animateFloatAsState(
        targetValue = if (facingLeft) -1f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "facingScaleX"
    )
    val leanRotation by animateFloatAsState(
        targetValue = if (isDragging) (dragVelocityX * 0.9f).coerceIn(-18f, 18f) else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "leanRotation"
    )
    val dragLiftScale by animateFloatAsState(
        targetValue = if (isDragging) 1.15f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "dragLiftScale"
    )

    val tapBounce = remember { Animatable(1f) }
    val tapRingScale = remember { Animatable(0.6f) }
    val tapRingAlpha = remember { Animatable(0f) }

    LaunchedEffect(tapCount) {
        if (tapCount > 0) {
            tapBounce.snapTo(0.84f)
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
        if (tapCount > 0) {
            tapRingScale.snapTo(0.7f)
            tapRingAlpha.snapTo(0.85f)
            tapRingScale.animateTo(1.55f, animationSpec = tween(380, easing = FastOutSlowInEasing))
            tapRingAlpha.snapTo(0f)
        }
    }

    val auraColor by animateColorAsState(
        targetValue = when (thermalState.level) {
            ThermalLevel.CRITICAL -> Color(0xFFFF2E1F)
            ThermalLevel.HOT -> Color(0xFFFF5722)
            ThermalLevel.WARM -> Color(0xFFFFA726)
            ThermalLevel.NORMAL -> if (opened) Color(0xFFFF6E52) else Color(0xFFF5B041)
        },
        label = "auraColor"
    )

    val isHot = thermalState.level >= ThermalLevel.HOT

    Column(
        modifier = Modifier.padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier.size(mascotSize + 10.dp),
            contentAlignment = Alignment.Center
        ) {
            // Pyro aura halo
            Box(
                modifier = Modifier
                    .size(mascotSize)
                    .graphicsLayer {
                        val pulse = if (isHot) heatPulse else 1.0f
                        scaleX = pulse * dragLiftScale
                        scaleY = pulse * dragLiftScale
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                auraColor.copy(alpha = if (isHot || opened) 0.55f else 0.30f),
                                auraColor.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
                    .border(
                        width = if (isHot || opened) 2.dp else 1.2.dp,
                        color = auraColor.copy(alpha = if (isHot) 0.90f else 0.55f),
                        shape = CircleShape
                    )
            )

            // Tap shockwave ring
            if (tapRingAlpha.value > 0.01f) {
                Box(
                    modifier = Modifier
                        .size(mascotSize)
                        .graphicsLayer {
                            scaleX = tapRingScale.value
                            scaleY = tapRingScale.value
                            alpha = tapRingAlpha.value * (1f - (tapRingScale.value - 0.7f) / 0.85f).coerceIn(0f, 1f)
                        }
                        .border(2.5.dp, Color(0xFFFFD54F), CircleShape)
                )
            }

            // Chibi Hu Tao sprite with float, direction flip, drag lean & tap bounce
            Image(
                modifier = Modifier
                    .size(mascotSize)
                    .graphicsLayer {
                        translationY = floatY.dp.toPx()
                        rotationZ = leanRotation
                        scaleX = facingScaleX * dragLiftScale * tapBounce.value
                        scaleY = dragLiftScale * tapBounce.value
                    },
                painter = painterResource(R.drawable.hutao_mascot),
                contentDescription = "HuTao Mascot",
                contentScale = ContentScale.Fit
            )
        }

        if (showThermalBadge && thermalState.temperatureC > 0f) {
            val badgeBg = when (thermalState.level) {
                ThermalLevel.CRITICAL -> Color(0xFFD32F2F)
                ThermalLevel.HOT -> Color(0xFFE64A19)
                else -> Color(0xFFF57C00)
            }
            Surface(
                color = badgeBg.copy(alpha = 0.94f),
                contentColor = Color.White,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, Color(0xFFFFE082).copy(alpha = 0.8f))
            ) {
                Text(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    text = String.format(Locale.US, "%.1f°C", thermalState.temperatureC),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ThermalWarningOverlay(
    modifier: Modifier = Modifier,
    enabled: Boolean = LauncherSettings.launcherThermalAlert.state
) {
    val thermalState by rememberDeviceThermalState(enabled = enabled)
    var dismissedLevel by remember { mutableStateOf<ThermalLevel?>(null) }

    LaunchedEffect(thermalState.level) {
        if (thermalState.level < ThermalLevel.HOT) {
            dismissedLevel = null
        } else if (dismissedLevel != null && thermalState.level > dismissedLevel!!) {
            // Escalated (e.g., HOT -> CRITICAL), surface warning again
            dismissedLevel = null
        }
    }

    val visible = enabled &&
        thermalState.level >= ThermalLevel.HOT &&
        dismissedLevel != thermalState.level

    AnimatedVisibility(
        modifier = modifier
            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
        visible = visible,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
    ) {
        val isCritical = thermalState.level == ThermalLevel.CRITICAL
        val borderBrush = Brush.horizontalGradient(
            colors = if (isCritical) {
                listOf(Color(0xFFFF3B1F), Color(0xFFFFB300), Color(0xFFFF3B1F))
            } else {
                listOf(Color(0xFFFF7043), Color(0xFFF5B041))
            }
        )

        Surface(
            modifier = Modifier.widthIn(max = 520.dp),
            color = Color(0xFF1D0D10).copy(alpha = 0.92f),
            contentColor = Color(0xFFFFF4F0),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, borderBrush),
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFFF5232).copy(alpha = 0.45f), Color.Transparent)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        modifier = Modifier.size(36.dp),
                        painter = painterResource(R.drawable.hutao_mascot),
                        contentDescription = null,
                        contentScale = ContentScale.Fit
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            modifier = Modifier.size(16.dp),
                            painter = painterResource(R.drawable.ic_warning_filled),
                            contentDescription = null,
                            tint = if (isCritical) Color(0xFFFF4D4D) else Color(0xFFFFB74D)
                        )
                        Text(
                            text = stringResource(
                                if (isCritical) R.string.thermal_warning_critical_title
                                else R.string.thermal_warning_hot_title
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCritical) Color(0xFFFF8A80) else Color(0xFFFFE082)
                        )
                        if (thermalState.temperatureC > 0f) {
                            Surface(
                                color = if (isCritical) Color(0xFFD32F2F) else Color(0xFFE65100),
                                contentColor = Color.White,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    text = String.format(Locale.US, "%.1f°C", thermalState.temperatureC),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.thermal_warning_tip),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE8D5D0)
                    )
                }

                IconButton(
                    modifier = Modifier.size(28.dp),
                    onClick = { dismissedLevel = thermalState.level }
                ) {
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.generic_close),
                        tint = Color(0xFFE8D5D0)
                    )
                }
            }
        }
    }
}
