/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * HuTao brand palette: Pyro Crimson, Amber Gold and the dark plum of the
 * Wangsheng Funeral Parlor. Applied as the default (Embermire) theme.
 */
object HuTaoBrandColors {
    /** Pyro flame */
    val Crimson = Color(0xFFE5483B)
    val CrimsonBright = Color(0xFFFF8A76)
    val CrimsonDeep = Color(0xFF7C1D12)
    val CrimsonMist = Color(0xFFFFDAD3)

    /** Amber accents (buttons, highlights) */
    val Amber = Color(0xFFF2B544)
    val AmberBright = Color(0xFFFFD98A)
    val AmberDeep = Color(0xFF5A4200)

    /** Wangsheng plum / night surfaces */
    val Plum = Color(0xFF2A1418)
    val PlumDeep = Color(0xFF140A0C)
    val PlumSurface = Color(0xFF1E1114)
    val PlumLight = Color(0xFF3A2227)

    /** Spirit tone for tertiary accents */
    val Spirit = Color(0xFFE7B8D6)
    val SpiritDeep = Color(0xFF7C4A66)

    /** Warm paper for light mode */
    val Paper = Color(0xFFFFF8F5)
}

val huTaoBrandDark = darkColorScheme(
    primary = HuTaoBrandColors.CrimsonBright,
    onPrimary = Color(0xFF5C0F06),
    primaryContainer = HuTaoBrandColors.CrimsonDeep,
    onPrimaryContainer = HuTaoBrandColors.CrimsonMist,
    inversePrimary = Color(0xFFB02A1D),
    secondary = HuTaoBrandColors.Amber,
    onSecondary = Color(0xFF3F2E00),
    secondaryContainer = HuTaoBrandColors.AmberDeep,
    onSecondaryContainer = HuTaoBrandColors.AmberBright,
    tertiary = HuTaoBrandColors.Spirit,
    onTertiary = Color(0xFF47213A),
    tertiaryContainer = Color(0xFF7C4A66),
    onTertiaryContainer = Color(0xFFFFD8EE),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = HuTaoBrandColors.PlumDeep,
    onBackground = Color(0xFFF6E3DF),
    surface = HuTaoBrandColors.PlumDeep,
    onSurface = Color(0xFFF6E3DF),
    surfaceVariant = HuTaoBrandColors.PlumLight,
    onSurfaceVariant = Color(0xFFDFC0B7),
    outline = Color(0xFFA68B83),
    outlineVariant = Color(0xFF4E2A2D),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFF6E3DF),
    inverseOnSurface = Color(0xFF3B2D2A),
    surfaceDim = Color(0xFF140A0C),
    surfaceBright = Color(0xFF422A2E),
    surfaceContainerLowest = Color(0xFF0B0607),
    surfaceContainerLow = Color(0xFF1A1012),
    surfaceContainer = Color(0xFF211417),
    surfaceContainerHigh = Color(0xFF2C1B1F),
    surfaceContainerHighest = Color(0xFF382328)
)

val huTaoBrandLight = lightColorScheme(
    primary = Color(0xFFB02A1D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD3),
    onPrimaryContainer = Color(0xFF3F0600),
    inversePrimary = Color(0xFFFF8A76),
    secondary = Color(0xFF7A5A00),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD98A),
    onSecondaryContainer = Color(0xFF261A00),
    tertiary = HuTaoBrandColors.SpiritDeep,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8EE),
    onTertiaryContainer = Color(0xFF2F0B24),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = HuTaoBrandColors.Paper,
    onBackground = Color(0xFF241916),
    surface = HuTaoBrandColors.Paper,
    onSurface = Color(0xFF241916),
    surfaceVariant = Color(0xFFF4DDD7),
    onSurfaceVariant = Color(0xFF58423B),
    outline = Color(0xFF8B716A),
    outlineVariant = Color(0xFFDFC0B7),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF3B2D2A),
    inverseOnSurface = Color(0xFFFFEDE8),
    surfaceDim = Color(0xFFEBD5D0),
    surfaceBright = Color(0xFFFFF8F5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF1ED),
    surfaceContainer = Color(0xFFFFE9E4),
    surfaceContainerHigh = Color(0xFFFAE3DD),
    surfaceContainerHighest = Color(0xFFF4DED8)
)
