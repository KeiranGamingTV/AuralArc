package com.keiranhaas.auralarc.storage

import android.content.Context

object PlaybackSpeedPreferences {

    private const val PREFS_NAME =
        "auralarc_playback_speed_preferences"

    const val MIN_SPEED =
        0.5f

    const val MAX_SPEED =
        2.0f

    private fun prefs(
        context: Context
    ) =
        context.applicationContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

    fun getSpeed(
        context: Context
    ): Float =
        prefs(
            context
        ).getFloat(
            "speed",
            1f
        ).coerceIn(
            MIN_SPEED,
            MAX_SPEED
        )

    fun setSpeed(
        context: Context,
        value: Float
    ) {
        prefs(
            context
        ).edit()
            .putFloat(
                "speed",
                value.coerceIn(
                    MIN_SPEED,
                    MAX_SPEED
                )
            )
            .apply()
    }
}