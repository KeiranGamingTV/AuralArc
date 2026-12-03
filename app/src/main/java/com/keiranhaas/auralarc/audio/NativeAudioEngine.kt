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

    private external fun nativeRunDecodeCheck(fd: Int): String

    private external fun nativeRunResamplerCheck(): String

    private external fun nativeOpen(fd: Int): Long

    private external fun nativeLastError(): String

    private external fun nativeInfo(handle: Long): LongArray

    private external fun nativeFormat(handle: Long): String

    private external fun nativeRead(handle: Long, out: FloatArray, frames: Int): Int

    private external fun nativeSeek(handle: Long, frame: Long): Boolean

    private external fun nativeClose(handle: Long)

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

    fun runDecodeCheck(fd: Int): String = nativeRunDecodeCheck(fd)

    fun runResamplerCheck(): String = nativeRunResamplerCheck()

    fun open(fd: Int): Long = nativeOpen(fd)

    fun lastError(): String = nativeLastError()

    fun info(handle: Long): LongArray = nativeInfo(handle)

    fun format(handle: Long): String = nativeFormat(handle)

    fun read(handle: Long, out: FloatArray, frames: Int): Int = nativeRead(handle, out, frames)

    fun seek(handle: Long, frame: Long): Boolean = nativeSeek(handle, frame)

    fun close(handle: Long) = nativeClose(handle)
}
