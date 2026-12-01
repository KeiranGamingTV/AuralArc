package com.keiranhaas.auralarc.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.keiranhaas.auralarc.storage.PowerSavingPreferences
import com.keiranhaas.auralarc.storage.ColorThemePreferences

object AuralArcStyle {

    /*
     * ------------------------------------------------------------------------
     * Core colors
     * ------------------------------------------------------------------------
     */

    private val powerSavingBlack: Boolean
        get() = PowerSavingPreferences.isEnabled()

    private val theme: AuralArcColorTheme
        get() = if (powerSavingBlack) {
            AuralArcColorTheme.PURPLE
        } else {
            ColorThemePreferences.current
        }

    val BackgroundTop: Color
        get() = if (powerSavingBlack) {
            Color.Black
        } else {
            theme.backgroundTop
        }

    val BackgroundBottom: Color
        get() = if (powerSavingBlack) {
            Color.Black
        } else {
            theme.backgroundBottom
        }

    val Surface: Color
        get() = if (powerSavingBlack) {
            Color(0xFF050505)
        } else {
            theme.surface
        }

    val SurfaceBright: Color
        get() = if (powerSavingBlack) {
            Color(0xFF101010)
        } else {
            theme.surfaceBright
        }

    val SurfaceSoft: Color
        get() = if (powerSavingBlack) {
            Color(0xFF181818)
        } else {
            theme.surfaceSoft
        }

    val Purple: Color
        get() = theme.accent

    val PurpleBright: Color
        get() = theme.accentBright

    val PurpleDark: Color
        get() = theme.accentDark

    val TextPrimary: Color
        get() = theme.textPrimary

    val TextSecondary: Color
        get() = theme.textSecondary

    val TextMuted: Color
        get() = theme.textMuted

    val Divider: Color
        get() = theme.divider

    val Error =
        Color(0xFFFF6B8A)

    /*
     * ------------------------------------------------------------------------
     * Material 3 semantic surfaces
     * ------------------------------------------------------------------------
     *
     * These are intentionally separate from the original AuralArc colors.
     * This gives Material 3 components predictable semantic colors while
     * keeping the existing visual identity.
     */

    val SurfaceContainerLowest: Color
        get() = if (powerSavingBlack) {
            Color.Black
        } else {
            theme.surfaceLowest
        }

    val SurfaceContainerLow: Color
        get() = if (powerSavingBlack) {
            Color(0xFF050505)
        } else {
            theme.surfaceLow
        }

    val SurfaceContainer: Color
        get() = Surface

    val SurfaceContainerHigh: Color
        get() = SurfaceBright

    val SurfaceContainerHighest: Color
        get() = SurfaceSoft

    /*
     * ------------------------------------------------------------------------
     * Component shapes
     * ------------------------------------------------------------------------
     */

    val ExtraSmallShape =
        RoundedCornerShape(8.dp)

    val SmallShape =
        RoundedCornerShape(14.dp)

    val CardShape =
        RoundedCornerShape(22.dp)

    val LargeShape =
        RoundedCornerShape(28.dp)

    val ArtworkShape =
        RoundedCornerShape(18.dp)

    /*
     * ------------------------------------------------------------------------
     * Common dimensions
     * ------------------------------------------------------------------------
     */

    val CardPadding =
        16.dp

    /*
     * ------------------------------------------------------------------------
     * Backgrounds
     * ------------------------------------------------------------------------
     */

    fun appBackgroundBrush(): Brush {
        if (PowerSavingPreferences.isEnabled()) {
            return Brush.verticalGradient(
                colors = listOf(
                    Color.Black,
                    Color.Black
                )
            )
        }

        return Brush.verticalGradient(
            colors = listOf(
                BackgroundTop,
                BackgroundBottom
            )
        )
    }
}