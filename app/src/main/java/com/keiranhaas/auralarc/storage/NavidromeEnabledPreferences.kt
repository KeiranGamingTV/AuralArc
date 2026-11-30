package com.keiranhaas.auralarc.storage

import android.content.Context

object NavidromeEnabledPreferences {

    private const val PREFS_NAME =
        "auralarc_navidrome_enabled_preferences"

    private fun prefs(
        context: Context
    ) =
        context.applicationContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

    fun isEnabled(
        context: Context
    ): Boolean =
        prefs(
            context
        ).getBoolean(
            "enabled",
            true
        )

    fun setEnabled(
        context: Context,
        value: Boolean
    ) {
        prefs(
            context
        ).edit()
            .putBoolean(
                "enabled",
                value
            )
            .apply()
    }
}