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

package com.hutao.launcher.ui.screens.content.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.movtery.cardgrid.model.CardLimits
import com.movtery.cardgrid.model.CardType
import com.hutao.launcher.BuildKeys
import com.hutao.launcher.R
import com.hutao.launcher.rust.BoostResult
import com.hutao.launcher.rust.GraphicsPreset
import com.hutao.launcher.rust.HardwareRecommendation
import com.hutao.launcher.rust.HuTaoOptimizer
import com.hutao.launcher.setting.LauncherSettings
import com.hutao.launcher.ui.components.BackgroundCard
import com.hutao.launcher.ui.screens.content.home.server.ServerCardContent
import com.hutao.launcher.ui.screens.content.home.version.VersionCardContent
import kotlinx.coroutines.launch

/** 系统卡片（不可变更），由启动器自行提供并绘制在网格之外 */
class SystemCard(val id: String, val content: @Composable () -> Unit)

/**
 * 用户卡片图标的圆角
 */
val CardIconShape = RoundedCornerShape(percent = 28)

/**
 * 主页卡片注册表
 */
object HomeCards {
    /** 版本卡片的类型 id */
    const val VERSION_CARD_TYPE_ID = "version_card"

    /** 服务器卡片的类型 id */
    const val SERVER_CARD_TYPE_ID = "server_card"

    private val versionCardType = CardType(
        typeId = VERSION_CARD_TYPE_ID,
        defaultSpan = IntOffset(10, 6),
        limits = CardLimits(
            minWidth = 10,
            minHeight = 4,
            maxHeight = 12
        ),
        content = { cardId ->
            VersionCardContent(cardId)
        }
    )

    /** 服务器卡片类型 */
    private val serverCardType = CardType(
        typeId = SERVER_CARD_TYPE_ID,
        defaultSpan = IntOffset(10, 6),
        limits = CardLimits(
            minWidth = 10,
            minHeight = 4,
            maxHeight = 12
        ),
        content = { cardId ->
            ServerCardContent(cardId)
        }
    )

    /** 版本卡片类型 */
    fun versionCardType(): CardType = versionCardType

    /** 服务器卡片类型 */
    fun serverCardType(): CardType = serverCardType

    /** 用户卡片类型注册表 */
    val userCardTypes: List<CardType> = listOf(versionCardType, serverCardType)

    /** 系统卡片（支持在设置或卡片右上角开关） */
    fun systemCards(
        showNoticeCard: Boolean = true,
        showBoostCard: Boolean = true
    ): List<SystemCard> = buildList {
        if (showNoticeCard) {
            add(debugWarningCard())
        }
        if (showBoostCard) {
            add(huTaoBoostCard())
        }
    }

    /**
     * HuTao Boost & Smart Optimizer: dọn RAM, tối ưu bộ nhớ JVM & chế độ Siêu mượt
     */
    @OptIn(ExperimentalLayoutApi::class)
    private fun huTaoBoostCard() = SystemCard(id = "system_hutao_boost") {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var rec by remember { mutableStateOf<HardwareRecommendation?>(null) }
        LaunchedEffect(Unit) {
            rec = withContext(Dispatchers.IO) {
                HuTaoOptimizer.getRecommendation(context)
            }
        }
        var boostResult by remember { mutableStateOf<BoostResult?>(null) }
        var presetApplied by remember { mutableStateOf(false) }
        var activeGraphicsPreset by remember { mutableStateOf<GraphicsPreset?>(null) }
        var isBoosting by remember { mutableStateOf(false) }
        var isApplyingPreset by remember { mutableStateOf(false) }
        val perfMode = LauncherSettings.launcherPerformanceMode.state

        val currentRec = rec
        val usedFraction = if (currentRec != null && currentRec.ramTotalMb > 0L) {
            ((currentRec.ramTotalMb - currentRec.ramAvailableMb).toFloat() / currentRec.ramTotalMb.toFloat()).coerceIn(0f, 1f)
        } else 0f

        BackgroundCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            modifier = Modifier.size(20.dp),
                            painter = painterResource(R.drawable.ic_build_filled),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.home_hutao_boost_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        modifier = Modifier.size(28.dp),
                        onClick = { LauncherSettings.launcherShowBoostCard.save(false) }
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.generic_close)
                        )
                    }
                }

                Text(
                    text = if (currentRec != null) {
                        "${currentRec.socLabel} · ${currentRec.gpuLabel} · ${stringResource(R.string.home_hutao_boost_renderer, currentRec.recommendedRendererName)}"
                    } else {
                        "SoC · GPU · ..."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.alpha(0.88f)
                )

                LinearProgressIndicator(
                    progress = { usedFraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    drawStopIndicator = {}
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.home_hutao_boost_ram_status,
                            currentRec?.ramAvailableMb ?: 0L,
                            currentRec?.ramTotalMb ?: 0L
                        ),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = stringResource(
                            R.string.home_hutao_boost_jvm_rec,
                            currentRec?.recommendedRamMb ?: 0
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                boostResult?.let { res ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            text = stringResource(
                                R.string.home_hutao_boost_freed_result,
                                res.freedMb,
                                res.availableAfterMb
                            ),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                if (presetApplied && currentRec != null) {
                    Text(
                        text = stringResource(
                            R.string.home_hutao_boost_applied,
                            currentRec.recommendedRamMb,
                            currentRec.recommendedRendererName
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                activeGraphicsPreset?.let { preset ->
                    val label = when (preset) {
                        GraphicsPreset.HD_QUALITY -> stringResource(R.string.home_hutao_boost_chip_hd)
                        GraphicsPreset.FPS_BOOST -> stringResource(R.string.home_hutao_boost_chip_fps)
                        GraphicsPreset.BALANCED -> currentRec?.recommendedRendererName ?: "Balanced"
                    }
                    Text(
                        text = stringResource(R.string.home_hutao_boost_graphics_applied, label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        enabled = !isBoosting && currentRec != null,
                        onClick = {
                            scope.launch {
                                isBoosting = true
                                val res = withContext(Dispatchers.IO) {
                                    HuTaoOptimizer.boostDeviceMemory(context)
                                }
                                boostResult = res
                                rec = withContext(Dispatchers.IO) {
                                    HuTaoOptimizer.getRecommendation(context)
                                }
                                isBoosting = false
                            }
                        },
                        contentPadding = ButtonDefaults.ContentPadding
                    ) {
                        Text(text = stringResource(R.string.home_hutao_boost_action_ram))
                    }

                    FilledTonalButton(
                        enabled = !isApplyingPreset && currentRec != null,
                        onClick = {
                            scope.launch {
                                isApplyingPreset = true
                                rec = withContext(Dispatchers.IO) {
                                    HuTaoOptimizer.applySmartPreset(context)
                                }
                                presetApplied = true
                                activeGraphicsPreset = null
                                isApplyingPreset = false
                            }
                        }
                    ) {
                        Text(text = stringResource(R.string.home_hutao_boost_action_auto))
                    }

                    FilterChip(
                        selected = activeGraphicsPreset == GraphicsPreset.HD_QUALITY,
                        onClick = {
                            if (!isApplyingPreset) {
                                scope.launch {
                                    isApplyingPreset = true
                                    HuTaoOptimizer.applyGraphicsPreset(context, GraphicsPreset.HD_QUALITY)
                                    activeGraphicsPreset = GraphicsPreset.HD_QUALITY
                                    presetApplied = false
                                    isApplyingPreset = false
                                }
                            }
                        },
                        label = {
                            Text(text = stringResource(R.string.home_hutao_boost_chip_hd))
                        }
                    )

                    FilterChip(
                        selected = activeGraphicsPreset == GraphicsPreset.FPS_BOOST,
                        onClick = {
                            if (!isApplyingPreset) {
                                scope.launch {
                                    isApplyingPreset = true
                                    HuTaoOptimizer.applyGraphicsPreset(context, GraphicsPreset.FPS_BOOST)
                                    activeGraphicsPreset = GraphicsPreset.FPS_BOOST
                                    presetApplied = false
                                    isApplyingPreset = false
                                }
                            }
                        },
                        label = {
                            Text(text = stringResource(R.string.home_hutao_boost_chip_fps))
                        }
                    )

                    FilterChip(
                        selected = perfMode,
                        onClick = {
                            LauncherSettings.launcherPerformanceMode.save(!perfMode)
                        },
                        label = {
                            Text(text = stringResource(R.string.home_hutao_boost_chip_smooth))
                        }
                    )
                }
            }
        }
    }

    /**
     * 主界面版本提示卡片，支持一键关闭及设置内重新开启
     */
    private fun debugWarningCard() = SystemCard(id = "system_debug_warning") {
        BackgroundCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.generic_warning),
                        style = MaterialTheme.typography.titleMedium
                    )
                    IconButton(
                        modifier = Modifier.size(28.dp),
                        onClick = { LauncherSettings.launcherShowNoticeCard.save(false) }
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.generic_close)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.launcher_version_debug_warning, BuildKeys.LAUNCHER_NAME),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    modifier = Modifier
                        .alpha(0.8f)
                        .align(Alignment.End),
                    text = stringResource(R.string.launcher_version_debug_warning_cant_close),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
