package com.keiranhaas.auralarc.audio

import android.util.Log

object NativeAudioEngine {

    private const val TAG = "NativeAudioEngine"

    val isAvailable: Boolean =
        try {
            System.loadLibrary(
                "auralarc_audio"
            )

            true
        } catch (error: Throwable) {
            Log.e(
                TAG,
                "Native audio engine failed to load",
                error
            )

            false
        }

    private external fun nativeVersion(): String

    private external fun nativeAbi(): String

    fun version(): String {
        return if (
            isAvailable
        ) {
            nativeVersion()
        } else {
            "unavailable"
        }
    }

    fun abi(): String {
        return if (
            isAvailable
        ) {
            nativeAbi()
        } else {
            "unavailable"
        }
    }
}