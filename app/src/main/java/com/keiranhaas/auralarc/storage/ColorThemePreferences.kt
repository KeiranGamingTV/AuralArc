package com.keiranhaas.auralarc.storage

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.keiranhaas.auralarc.ui.theme.AuralArcColorTheme

object ColorThemePreferences {

    private const val PREFS_NAME =
        "auralarc_color_theme_preferences"

    private const val KEY_THEME =
        "theme"

    private val _theme =
        mutableStateOf(
            AuralArcColorTheme.PURPLE
        )

    @Volatile
    private var initialized =
        false

    val current: AuralArcColorTheme
        get() = _theme.value

    fun initialize(
        context: Context
    ) {
        if (
            initialized
        ) {
            return
        }

        synchronized(
            this
        ) {
            if (
                initialized
            ) {
                return
            }

            val saved =
                context.applicationContext
                    .getSharedPreferences(
                        PREFS_NAME,
                        Context.MODE_PRIVATE
                    )
                    .getString(
                        KEY_THEME,
                        null
                    )

            _theme.value =
                AuralArcColorTheme.entries.firstOrNull {
                    it.name == saved
                } ?: AuralArcColorTheme.PURPLE

            initialized =
                true
        }
    }

    fun setTheme(
        context: Context,
        theme: AuralArcColorTheme
    ) {
        _theme.value =
            theme

        initialized =
            true

        context.applicationContext
            .getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            )
            .edit()
            .putString(
                KEY_THEME,
                theme.name
            )
            .apply()
    }
}