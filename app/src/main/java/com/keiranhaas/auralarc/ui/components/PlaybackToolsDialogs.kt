package com.keiranhaas.auralarc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.keiranhaas.auralarc.player.PlayerManager
import com.keiranhaas.auralarc.player.SleepTimer
import com.keiranhaas.auralarc.storage.PlaybackSpeedPreferences
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SleepTimerDialog(
    onDismiss: () -> Unit
) {
    val remaining =
        SleepTimer.remainingMs.longValue

    var customMinutes by remember {
        mutableStateOf(
            ""
        )
    }

    val customValue =
        customMinutes.toIntOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Sleep Timer")
        },
        text = {
            Column {
                if (remaining > 0L) {
                    Text(
                        text = "Playback stops in " + formatRemaining(
                            remaining
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AuralArcStyle.PurpleBright
                    )

                    Spacer(
                        modifier = Modifier.height(
                            8.dp
                        )
                    )

                    OutlinedButton(
                        onClick = {
                            SleepTimer.cancel()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Turn off timer")
                    }

                    Spacer(
                        modifier = Modifier.height(
                            12.dp
                        )
                    )
                }

                listOf(
                    listOf(5, 10, 15),
                    listOf(30, 45, 60)
                ).forEach { rowValues ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                vertical = 3.dp
                            ),
                        horizontalArrangement =
                            Arrangement.spacedBy(
                                8.dp
                            )
                    ) {
                        rowValues.forEach { minutes ->
                            OutlinedButton(
                                onClick = {
                                    SleepTimer.start(
                                        minutes
                                    )

                                    onDismiss()
                                },
                                modifier = Modifier.weight(
                                    1f
                                )
                            ) {
                                Text("$minutes min")
                            }
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(
                        10.dp
                    )
                )

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customMinutes,
                        onValueChange = { text ->
                            customMinutes =
                                text.filter {
                                    it.isDigit()
                                }.take(3)
                        },
                        label = {
                            Text("Custom (minutes)")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),
                        modifier = Modifier.weight(
                            1f
                        )
                    )

                    Spacer(
                        modifier = Modifier.padding(
                            start = 8.dp
                        )
                    )

                    TextButton(
                        enabled = customValue != null &&
                                customValue in 1..720,
                        onClick = {
                            SleepTimer.start(
                                customValue ?: 1
                            )

                            onDismiss()
                        }
                    ) {
                        Text("Start")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
fun PlaybackSpeedDialog(
    onDismiss: () -> Unit
) {
    val context =
        LocalContext.current

    val speed =
        PlayerManager.playbackSpeed.value

    fun apply(
        value: Float
    ) {
        val snapped =
            (value * 20f).roundToInt() / 20f

        PlayerManager.setPlaybackSpeed(
            context,
            snapped
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Playback Speed")
        },
        text = {
            Column {
                Text(
                    text = formatSpeed(
                        speed
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = AuralArcStyle.PurpleBright,
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    )
                )

                AuralArcSlider(
                    value = speed,
                    onValueChange = {
                        apply(
                            it
                        )
                    },
                    valueRange = PlaybackSpeedPreferences.MIN_SPEED..PlaybackSpeedPreferences.MAX_SPEED,
                    steps = 29,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(
                            6.dp
                        )
                ) {
                    listOf(
                        0.75f,
                        1f,
                        1.25f,
                        1.5f,
                        2f
                    ).forEach { preset ->
                        FilterChip(
                            selected = kotlin.math.abs(
                                speed - preset
                            ) < 0.001f,
                            onClick = {
                                apply(
                                    preset
                                )
                            },
                            label = {
                                Text(
                                    formatSpeed(
                                        preset
                                    )
                                )
                            }
                        )
                    }
                }

                Text(
                    text = "Pitch stays the same. Speed is remembered.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuralArcStyle.TextMuted,
                    modifier = Modifier.padding(
                        top = 10.dp
                    )
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    apply(
                        1f
                    )
                }
            ) {
                Text("Reset")
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("Done")
            }
        }
    )
}

private fun formatSpeed(
    value: Float
): String {
    val text =
        String.format(
            Locale.US,
            "%.2f",
            value
        ).trimEnd(
            '0'
        )

    return (if (text.endsWith(".")) text + "0" else text) + "x"
}

private fun formatRemaining(
    ms: Long
): String {
    val total =
        (ms + 999L) / 1000L

    val hours =
        total / 3600L

    val minutes =
        (total % 3600L) / 60L

    val seconds =
        total % 60L

    return if (hours > 0L) {
        String.format(
            Locale.US,
            "%d:%02d:%02d",
            hours,
            minutes,
            seconds
        )
    } else {
        String.format(
            Locale.US,
            "%d:%02d",
            minutes,
            seconds
        )
    }
}