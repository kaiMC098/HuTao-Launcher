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

package com.hutao.launcher.setting

import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.PaletteStyle
import com.hutao.launcher.BuildKeys
import com.hutao.launcher.setting.enums.ActionMenuSide
import com.hutao.launcher.setting.enums.AppLanguage
import com.hutao.launcher.setting.enums.BackgroundBlur
import com.hutao.launcher.setting.enums.DarkMode
import com.hutao.launcher.setting.enums.MirrorSourceType
import com.hutao.launcher.ui.theme.ColorThemeType

object LauncherSettings : SettingsRegistry() {
    /**
     * 颜色主题色
     * Android 12+ 默认动态主题色
     */
    /**
     * 启动器主题颜色配置（默认 HuTao Pyro Flame）
     */
    val launcherColorTheme = enumSetting(
        "launcherColorTheme",
        ColorThemeType.EMBERMIRE
    )

    /**
     * 自定义颜色主题色
     */
    val launcherCustomColor = intSetting("launcherCustomColor", Color.Blue.toArgb())

    /**
     * 自定义颜色配色风格
     */
    val launcherCustomPaletteStyle = enumSetting("launcherCustomPaletteStyle", PaletteStyle.TonalSpot)

    /**
     * 启动器UI深色主题（默认开启深色模式，适配 HuTao 往生堂暗夜主题）
     */
    val launcherDarkMode = enumSetting("launcherDarkMode", DarkMode.Enable)

    /**
     * 启动器语言
     */
    val launcherLanguage = enumSetting("launcherLanguage", AppLanguage.FOLLOW_SYSTEM)

    /**
     * 启动器部分屏幕全屏
     */
    val launcherFullScreen = boolSetting("launcherFullScreen", true)

    /**
     * 持续型节日彩蛋效果
     */
    val launcherFestivalEffects = boolSetting("launcherFestivalEffects", true)

    /**
     * 是否在主界面显示版本提示卡片
     */
    val launcherShowNoticeCard = boolSetting("launcherShowNoticeCard", true)

    /**
     * 是否在主界面显示 HuTao Boost 性能优化卡片
     */
    val launcherShowBoostCard = boolSetting("launcherShowBoostCard", true)

    /**
     * 流畅性能模式（关闭粒子/模糊与列表错峰动画，提升低中端设备流畅度）
     */
    val launcherPerformanceMode = boolSetting("launcherPerformanceMode", false)

    /**
     * 可选：自定义 CurseForge API Key（留空将自动通过 MCIM 代理搜索）
     */
    val curseForgeApiKey = stringSetting("curseForgeApiKey", "")

    /**
     * 可选：自定义 Microsoft Azure OAuth Client ID（留空将自动使用内置 WebView 登录）
     */
    val oauthClientId = stringSetting("oauthClientId", "")

    /**
     * 启用页面切换动画
     */
    val launcherSwapAnimEnabled = boolSetting("launcherSwapAnimEnabled", true)

    /**
     * 动画速度
     */
    val launcherAnimateSpeedLevel = intSetting("launcherAnimateSpeedLevel", 10, 1..30)

    /**
     * 主界面操作菜单的停泊侧
     */
    val launcherActionMenuSide = enumSetting("launcherActionMenuSide", ActionMenuSide.END)

    /**
     * 启动器任务菜单是否展开
     */
    val launcherTaskMenuExpanded = boolSetting("launcherTaskMenuExpanded", true)

    /**
     * 启动器背景元素不透明度
     */
    val launcherBackgroundOpacity = intSetting("launcherBackgroundOpacity", 80, 20..100)

    /**
     * 启动器视频背景音量
     */
    val videoBackgroundVolume = intSetting("videoBackgroundVolume", 0, 0..100)

    /**
     * 启动器背景模糊效果
     */
    val backgroundBlur = intSetting("backgroundBlur", 0, 0..40)

    /**
     * 启动器背景模糊效果类型
     */
    val backgroundBlurType = enumSetting("backgroundBlurType", BackgroundBlur.Background)

    /**
     * 启动器日志保留天数
     */
    val launcherLogRetentionDays = intSetting("launcherLogRetentionDays", 7, 1..14)

    /**
     * 游戏内容下载源
     */
    val gameDownloadSource = enumSetting(
        "gameDownloadSource",
        MirrorSourceType.AUTO,
        MirrorSourceType.LEGACY_NAMES
    )

    /**
     * 资源平台下载源
     */
    val addonPlatformSource = enumSetting(
        //历史遗留键名，保留原值以兼容旧版本数据
        "assetPlatformSource",
        MirrorSourceType.AUTO,
        MirrorSourceType.LEGACY_NAMES
    )
}

fun effectiveCurseForgeApiKey(): String =
    runCatching { LauncherSettings.curseForgeApiKey.getValue().trim() }.getOrDefault("")
        .ifBlank { BuildKeys.CURSEFORGE_API.trim() }

fun effectiveOAuthClientId(): String =
    runCatching { LauncherSettings.oauthClientId.getValue().trim() }.getOrDefault("")
        .ifBlank { BuildKeys.OAUTH_CLIENT_ID.trim() }
