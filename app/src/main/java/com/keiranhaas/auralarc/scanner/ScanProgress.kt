package com.keiranhaas.auralarc.scanner

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

object ScanProgress {

    val total =
        MutableStateFlow(0)

    val done =
        MutableStateFlow(0)

    fun reset() {
        total.value =
            0

        done.value =
            0
    }

    fun expect(
        count: Int
    ) {
        total.update {
            it + count
        }
    }

    fun advance() {
        done.update {
            it + 1
        }
    }
}