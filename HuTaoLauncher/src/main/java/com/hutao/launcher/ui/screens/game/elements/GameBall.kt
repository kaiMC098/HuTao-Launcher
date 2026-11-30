/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.hutao.launcher.ui.screens.game.elements

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.expandIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.hutao.launcher.setting.enums.FpsDisplayMode
import com.hutao.launcher.ui.components.FloatingBall
import com.hutao.launcher.ui.components.HuTaoMascotSprite
import com.hutao.launcher.ui.screens.content.elements.MemoryPreview
import kotlin.math.abs

@Composable
fun DraggableGameBall(
    position: Offset,
    onPositionChanged: (Offset) -> Unit,
    onSavePos: () -> Unit,
    gameFps: () -> Int?,
    fpsDisplayMode: FpsDisplayMode,
    fpsHistory: () -> List<Int>,
    fpsMax: () -> Int,
    fpsMin: () -> Int,
    showMemory: Boolean,
    opened: Boolean,
    alpha: Float = 1f,
    onClick: () -> Unit = {}
) {
    var isDragging by remember { mutableStateOf(false) }
    val dragVelocityState = remember { mutableFloatStateOf(0f) }
    var facingLeft by remember { mutableStateOf(false) }
    var tapCount by remember { mutableIntStateOf(0) }

    val pillShape = if (showMemory || fpsDisplayMode == FpsDisplayMode.CHART) {
        MaterialTheme.shapes.medium
    } else {
        CircleShape
    }

    FloatingBall(
        modifier = Modifier.focusProperties {
            canFocus = false
        },
        position = position,
        onPositionChanged = onPositionChanged,
        onSavePos = onSavePos,
        shape = pillShape,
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
                if (abs(delta.x) > 1.5f) {
                    val nextFacing = delta.x < 0f
                    if (facingLeft != nextFacing) {
                        facingLeft = nextFacing
                    }
                }
            } else {
                dragVelocityState.floatValue = 0f
            }
        },
        alpha = alpha
    ) {
        GameBallContent(
            gameFps = gameFps,
            fpsDisplayMode = fpsDisplayMode,
            fpsHistory = fpsHistory,
            fpsMax = fpsMax,
            fpsMin = fpsMin,
            showMemory = showMemory,
            opened = opened,
            isDragging = isDragging,
            dragVelocityX = { dragVelocityState.floatValue },
            facingLeft = facingLeft,
            tapCount = tapCount
        )
    }
}

@Composable
private fun GameBallContent(
    gameFps: () -> Int?,
    fpsDisplayMode: FpsDisplayMode,
    fpsHistory: () -> List<Int>,
    fpsMax: () -> Int,
    fpsMin: () -> Int,
    showMemory: Boolean,
    opened: Boolean,
    isDragging: Boolean,
    dragVelocityX: () -> Float,
    facingLeft: Boolean,
    tapCount: Int
) {
    val showFps by remember { derivedStateOf { gameFps() != null } }
    val showIcon = !(showMemory || (showFps && fpsDisplayMode == FpsDisplayMode.CHART))

    Row(
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AnimatedVisibility(visible = showIcon) {
            HuTaoMascotSprite(
                mascotSize = 28.dp,
                isDragging = isDragging,
                dragVelocityX = dragVelocityX,
                facingLeft = facingLeft,
                opened = opened,
                tapCount = tapCount
            )
        }

        if (showFps || showMemory) {
            Column(
                modifier = Modifier.widthIn(min = 0.dp)
            ) {
                CustomAnimatedVisibility(visible = showFps) {
                    if (fpsDisplayMode == FpsDisplayMode.CHART) {
                        FpsChart(
                            modifier = Modifier.padding(end = 2.dp),
                            history = fpsHistory(),
                            fpsMax = fpsMax(),
                            fpsMin = fpsMin()
                        )
                    } else {
                        FpsBadgeText(gameFps = gameFps)
                    }
                }
                if (showFps && showMemory) {
                    Spacer(Modifier.height(4.dp))
                }
                CustomAnimatedVisibility(visible = showMemory) {
                    MemoryPreview(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 168.dp)
                            .fillMaxWidth()
                            .padding(end = 2.dp),
                        mainColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        textStyle = MaterialTheme.typography.labelSmall,
                        usedText = { usedMemory, totalMemory ->
                            "${usedMemory.toInt()}MB/${totalMemory.toInt()}MB"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FpsBadgeText(
    gameFps: () -> Int?
) {
    val fps = gameFps() ?: 0
    val style = MaterialTheme.typography.labelMedium
    val tnumStyle = remember(style) { style.copy(fontFeatureSettings = "tnum") }
    Text(
        modifier = Modifier.padding(end = 4.dp),
        text = "FPS: $fps",
        style = tnumStyle,
        maxLines = 1
    )
}

@Composable
private fun ColumnScope.CustomAnimatedVisibility(
    visible: Boolean,
    content: @Composable (AnimatedVisibilityScope.() -> Unit)
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandIn(expandFrom = Alignment.CenterStart) + fadeIn(),
        exit = shrinkOut(shrinkTowards = Alignment.CenterStart) + fadeOut(),
        content = content
    )
}