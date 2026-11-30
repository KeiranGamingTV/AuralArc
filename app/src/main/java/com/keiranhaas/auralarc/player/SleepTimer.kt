package com.keiranhaas.auralarc.player

import android.os.SystemClock
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object SleepTimer {

    val remainingMs =
        mutableLongStateOf(0L)

    private val scope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.Main.immediate
        )

    private var job: Job? =
        null

    val isActive: Boolean
        get() = remainingMs.longValue > 0L

    fun start(
        minutes: Int
    ) {
        cancel()

        val end =
            SystemClock.elapsedRealtime() +
                    minutes.coerceAtLeast(1) * 60_000L

        remainingMs.longValue =
            end - SystemClock.elapsedRealtime()

        job =
            scope.launch {
                while (true) {
                    val left =
                        end - SystemClock.elapsedRealtime()

                    if (left <= 0L) {
                        break
                    }

                    remainingMs.longValue =
                        left

                    delay(
                        minOf(
                            1_000L,
                            left
                        )
                    )
                }

                remainingMs.longValue =
                    0L

                job =
                    null

                PlayerManager.pause()
            }
    }

    fun cancel() {
        job?.cancel()

        job =
            null

        remainingMs.longValue =
            0L
    }
}