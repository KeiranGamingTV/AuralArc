package com.keiranhaas.auralarc.ui.theme

import androidx.compose.ui.graphics.Color

enum class AuralArcColorTheme(
    val label: String,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val surface: Color,
    val surfaceBright: Color,
    val surfaceSoft: Color,
    val surfaceLowest: Color,
    val surfaceLow: Color,
    val accent: Color,
    val accentBright: Color,
    val accentDark: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val divider: Color
) {
    PURPLE(
        label = "Purple",
        backgroundTop = Color(0xFF140B24),
        backgroundBottom = Color(0xFF05020A),
        surface = Color(0xFF171024),
        surfaceBright = Color(0xFF211433),
        surfaceSoft = Color(0xFF2C1A45),
        surfaceLowest = Color(0xFF0B0612),
        surfaceLow = Color(0xFF120B1D),
        accent = Color(0xFF9B5CFF),
        accentBright = Color(0xFFC08BFF),
        accentDark = Color(0xFF5A2EA6),
        textPrimary = Color(0xFFF8F2FF),
        textSecondary = Color(0xFFCDBDEB),
        textMuted = Color(0xFF9B8BB8),
        divider = Color(0xFF35224F)
    ),

    OCEAN(
        label = "Ocean",
        backgroundTop = Color(0xFF0B1626),
        backgroundBottom = Color(0xFF020609),
        surface = Color(0xFF0F1A2B),
        surfaceBright = Color(0xFF15253D),
        surfaceSoft = Color(0xFF1E3556),
        surfaceLowest = Color(0xFF060D18),
        surfaceLow = Color(0xFF0A1322),
        accent = Color(0xFF3D8BFF),
        accentBright = Color(0xFF8DBBFF),
        accentDark = Color(0xFF1F4FA3),
        textPrimary = Color(0xFFF2F7FF),
        textSecondary = Color(0xFFBDD0EB),
        textMuted = Color(0xFF8B9FB8),
        divider = Color(0xFF223A55)
    ),

    FOREST(
        label = "Forest",
        backgroundTop = Color(0xFF0A1C14),
        backgroundBottom = Color(0xFF020805),
        surface = Color(0xFF0E1A14),
        surfaceBright = Color(0xFF14281E),
        surfaceSoft = Color(0xFF1C3A2B),
        surfaceLowest = Color(0xFF050F0A),
        surfaceLow = Color(0xFF09150F),
        accent = Color(0xFF34D17F),
        accentBright = Color(0xFF7BE8AE),
        accentDark = Color(0xFF1B7A4A),
        textPrimary = Color(0xFFF2FFF7),
        textSecondary = Color(0xFFBDEBD0),
        textMuted = Color(0xFF8BB8A0),
        divider = Color(0xFF21402F)
    ),

    SUNSET(
        label = "Sunset",
        backgroundTop = Color(0xFF24120A),
        backgroundBottom = Color(0xFF0A0402),
        surface = Color(0xFF1F140E),
        surfaceBright = Color(0xFF301E14),
        surfaceSoft = Color(0xFF442B1C),
        surfaceLowest = Color(0xFF120A05),
        surfaceLow = Color(0xFF1B110B),
        accent = Color(0xFFFF8A3D),
        accentBright = Color(0xFFFFB27A),
        accentDark = Color(0xFFA8480F),
        textPrimary = Color(0xFFFFF6F0),
        textSecondary = Color(0xFFEBCDBD),
        textMuted = Color(0xFFB89B8B),
        divider = Color(0xFF4F3322)
    ),

    ROSE(
        label = "Rose",
        backgroundTop = Color(0xFF24091A),
        backgroundBottom = Color(0xFF0A0207),
        surface = Color(0xFF241019),
        surfaceBright = Color(0xFF331526),
        surfaceSoft = Color(0xFF481F37),
        surfaceLowest = Color(0xFF12060C),
        surfaceLow = Color(0xFF1C0A14),
        accent = Color(0xFFFF5C9E),
        accentBright = Color(0xFFFF8FBF),
        accentDark = Color(0xFFA62E65),
        textPrimary = Color(0xFFFFF2F7),
        textSecondary = Color(0xFFEBBDD2),
        textMuted = Color(0xFFB88BA1),
        divider = Color(0xFF4F2238)
    )
}