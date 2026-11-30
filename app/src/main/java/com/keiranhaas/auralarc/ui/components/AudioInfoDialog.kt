package com.keiranhaas.auralarc.ui.components

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.keiranhaas.auralarc.data.MusicTrack
import com.keiranhaas.auralarc.player.AudioSignalPath
import com.keiranhaas.auralarc.player.PlayerManager
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import com.keiranhaas.auralarc.utils.audioDetailRows
import com.keiranhaas.auralarc.utils.audioQualitySummary
import com.keiranhaas.auralarc.utils.formatSampleRate

private val WarnColor = Color(0xFFFFB300)

private enum class LineKind {
    ACCENT,
    PLAIN,
    HEADING,
    WARN
}

private class InfoLine(
    val text: String,
    val kind: LineKind = LineKind.PLAIN
)

private class StageIcon(
    val vector: ImageVector? = null,
    val badge: String = ""
)

private class AudioInfoStage(
    val title: String,
    val icon: StageIcon,
    val lines: List<InfoLine>
)

@Composable
fun AudioQualityLabel(
    track: MusicTrack?,
    modifier: Modifier = Modifier
) {
    var showInfo by remember {
        mutableStateOf(
            false
        )
    }

    Row(
        modifier = modifier
            .clip(
                AuralArcStyle.ExtraSmallShape
            )
            .clickable(
                enabled = track != null
            ) {
                showInfo =
                    true
            }
            .padding(
                vertical = 4.dp
            ),
        horizontalArrangement =
            Arrangement.Center,
        verticalAlignment =
            Alignment.CenterVertically
    ) {
        Text(
            text = audioQualitySummary(
                track
            ),
            style = MaterialTheme.typography.bodySmall,
            color = AuralArcStyle.TextSecondary,
            textAlign = TextAlign.Center
        )

        if (
            track != null
        ) {
            Spacer(
                modifier = Modifier.width(
                    5.dp
                )
            )

            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Audio info",
                tint = AuralArcStyle.TextMuted,
                modifier = Modifier.size(
                    14.dp
                )
            )
        }
    }

    if (
        showInfo &&
        track != null
    ) {
        AudioInfoDialog(
            track = track,
            onDismiss = {
                showInfo =
                    false
            }
        )
    }
}

@Composable
fun AudioInfoDialog(
    track: MusicTrack,
    onDismiss: () -> Unit
) {
    val context =
        LocalContext.current

    val stages =
        remember(
            track.uri
        ) {
            buildAudioInfoStages(
                context.applicationContext,
                track
            )
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(
                    0.94f
                )
                .widthIn(
                    max = 480.dp
                )
                .heightIn(
                    max = 720.dp
                ),
            shape = AuralArcStyle.LargeShape,
            color = AuralArcStyle.Surface
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 22.dp,
                    end = 22.dp,
                    top = 22.dp,
                    bottom = 18.dp
                )
            ) {
                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = AuralArcStyle.PurpleBright,
                        modifier = Modifier.size(
                            30.dp
                        )
                    )

                    Spacer(
                        modifier = Modifier.width(
                            14.dp
                        )
                    )

                    Text(
                        text = "Audio Info",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = AuralArcStyle.TextPrimary
                    )
                }

                Spacer(
                    modifier = Modifier.height(
                        18.dp
                    )
                )

                Column(
                    modifier = Modifier
                        .weight(
                            1f,
                            fill = false
                        )
                        .verticalScroll(
                            rememberScrollState()
                        )
                ) {
                    stages.forEachIndexed { index, stage ->
                        AudioInfoStageRow(
                            stage = stage,
                            last = index == stages.lastIndex
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioInfoStageRow(
    stage: AudioInfoStage,
    last: Boolean
) {
    val arrowColor =
        AuralArcStyle.TextSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(
                IntrinsicSize.Min
            )
    ) {
        Column(
            modifier = Modifier
                .width(
                    44.dp
                )
                .fillMaxHeight(),
            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(
                    38.dp
                ),
                contentAlignment =
                    Alignment.Center
            ) {
                if (
                    stage.icon.vector != null
                ) {
                    Icon(
                        imageVector = stage.icon.vector,
                        contentDescription = null,
                        tint = AuralArcStyle.PurpleBright,
                        modifier = Modifier.size(
                            30.dp
                        )
                    )
                } else if (
                    stage.icon.badge.isNotEmpty()
                ) {
                    Text(
                        text = stage.icon.badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AuralArcStyle.PurpleBright,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(
                                AuralArcStyle.ExtraSmallShape
                            )
                            .background(
                                AuralArcStyle.SurfaceBright
                            )
                            .padding(
                                horizontal = 5.dp,
                                vertical = 3.dp
                            )
                    )
                }
            }

            if (
                !last
            ) {
                Canvas(
                    modifier = Modifier
                        .width(
                            14.dp
                        )
                        .weight(
                            1f
                        )
                        .padding(
                            vertical = 6.dp
                        )
                ) {
                    val x =
                        size.width / 2f

                    val head =
                        5.dp.toPx()

                    drawLine(
                        color = arrowColor,
                        start = Offset(
                            x,
                            0f
                        ),
                        end = Offset(
                            x,
                            size.height - head
                        ),
                        strokeWidth = 1.5.dp.toPx()
                    )

                    val arrow =
                        Path().apply {
                            moveTo(
                                x - head,
                                size.height - head * 1.4f
                            )

                            lineTo(
                                x + head,
                                size.height - head * 1.4f
                            )

                            lineTo(
                                x,
                                size.height
                            )

                            close()
                        }

                    drawPath(
                        path = arrow,
                        color = arrowColor
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(
                    1f
                )
                .padding(
                    start = 14.dp,
                    bottom = if (
                        last
                    ) {
                        0.dp
                    } else {
                        16.dp
                    }
                )
        ) {
            Text(
                text = stage.title,
                style = MaterialTheme.typography.titleLarge,
                color = AuralArcStyle.TextPrimary
            )

            stage.lines.forEach { line ->
                when (
                    line.kind
                ) {
                    LineKind.HEADING -> Text(
                        text = line.text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuralArcStyle.TextPrimary,
                        modifier = Modifier.padding(
                            top = 10.dp
                        )
                    )

                    LineKind.ACCENT -> Text(
                        text = line.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AuralArcStyle.PurpleBright,
                        modifier = Modifier.padding(
                            top = 2.dp
                        )
                    )

                    LineKind.WARN -> Text(
                        text = line.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = WarnColor,
                        modifier = Modifier.padding(
                            top = 2.dp
                        )
                    )

                    LineKind.PLAIN -> Text(
                        text = line.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AuralArcStyle.TextPrimary,
                        modifier = Modifier.padding(
                            top = 2.dp
                        )
                    )
                }
            }
        }
    }
}

private fun buildAudioInfoStages(
    context: Context,
    track: MusicTrack
): List<AudioInfoStage> {
    val detail =
        audioDetailRows(
            track
        ).toMap()

    fun known(
        key: String
    ): String {
        val value =
            detail[key].orEmpty()

        return if (
            value == "Unavailable"
        ) {
            ""
        } else {
            value
        }
    }

    val pcmRow =
        AudioSignalPath.sourceRows(
            context
        ).firstOrNull {
            it.first == "Encoding"
        }

    val processingRows =
        AudioSignalPath.processingRows(
            context
        )

    val outputRows =
        AudioSignalPath.outputRows(
            context
        )

    fun output(
        label: String
    ): String {
        return outputRows.firstOrNull {
            it.first == label
        }?.second.orEmpty()
    }

    val manager =
        context.getSystemService(
            Context.AUDIO_SERVICE
        ) as AudioManager

    val mixerRate =
        manager.getProperty(
            AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE
        )?.toIntOrNull()

    val sourceRate =
        track.sampleRate

    val resampled =
        sourceRate > 0 &&
                mixerRate != null &&
                sourceRate != mixerRate

    val sourceRateText =
        formatSampleRate(
            sourceRate
        )

    val mixerRateText =
        if (
            mixerRate != null
        ) {
            formatSampleRate(
                mixerRate
            )
        } else {
            ""
        }

    val player =
        try {
            PlayerManager.getPlayer(
                context
            )
        } catch (_: Exception) {
            null
        }

    val libraryName =
        if (
            track.sourceType.contains(
                "Navidrome",
                ignoreCase = true
            )
        ) {
            "Navidrome"
        } else {
            "Local library"
        }

    val libraryLines =
        mutableListOf<InfoLine>()

    if (
        player != null &&
        player.mediaItemCount > 0
    ) {
        libraryLines +=
            InfoLine(
                "$libraryName - ${player.currentMediaItemIndex + 1} / ${player.mediaItemCount}",
                LineKind.ACCENT
            )
    } else {
        libraryLines +=
            InfoLine(
                libraryName,
                LineKind.ACCENT
            )
    }

    val trackLines =
        mutableListOf<InfoLine>()

    val bitrate =
        known(
            "Bitrate"
        )

    trackLines +=
        InfoLine(
            listOf(
                audioQualitySummary(
                    track
                ),
                bitrate
            ).filter {
                it.isNotBlank()
            }.joinToString(
                " "
            ),
            LineKind.ACCENT
        )

    val channels =
        known(
            "Channels"
        )

    if (
        channels.isNotBlank()
    ) {
        trackLines +=
            InfoLine(
                channels,
                LineKind.ACCENT
            )
    }

    trackLines +=
        InfoLine(
            "Gapless",
            LineKind.ACCENT
        )

    val lossless =
        known(
            "Lossless / Lossy"
        )

    if (
        lossless.isNotBlank() &&
        lossless != "Unknown"
    ) {
        trackLines +=
            InfoLine(
                lossless
            )
    }

    val codecBadge =
        known(
            "Codec"
        ).take(
            5
        ).uppercase()

    val decoderLines =
        mutableListOf(
            InfoLine(
                "Android MediaCodec (Media3)"
            )
        )

    if (
        pcmRow != null
    ) {
        decoderLines +=
            InfoLine(
                "Decodes to ${pcmRow.second}"
            )
    }

    val resamplerLines =
        if (
            resampled
        ) {
            listOf(
                InfoLine(
                    "Android resamples $sourceRateText to $mixerRateText",
                    LineKind.WARN
                )
            )
        } else {
            listOf(
                InfoLine(
                    "No resampling"
                )
            )
        }

    val dspLines =
        mutableListOf<InfoLine>()

    if (
        pcmRow != null
    ) {
        dspLines +=
            InfoLine(
                pcmRow.second,
                LineKind.ACCENT
            )
    }

    if (
        sourceRateText.isNotBlank()
    ) {
        dspLines +=
            InfoLine(
                sourceRateText,
                LineKind.ACCENT
            )
    }

    for ((label, value) in processingRows) {
        dspLines +=
            InfoLine(
                label,
                LineKind.HEADING
            )

        dspLines +=
            InfoLine(
                value,
                if (
                    value == "Off" ||
                    value == "None"
                ) {
                    LineKind.PLAIN
                } else {
                    LineKind.ACCENT
                }
            )
    }

    val outputLines =
        mutableListOf(
            InfoLine(
                "Android AudioTrack (Media3)"
            )
        )

    if (
        mixerRateText.isNotBlank()
    ) {
        outputLines +=
            InfoLine(
                "$mixerRateText mixer",
                LineKind.ACCENT
            )
    }

    val buffer =
        output(
            "Buffer size"
        )

    if (
        buffer.isNotBlank()
    ) {
        outputLines +=
            InfoLine(
                "Buffer",
                LineKind.HEADING
            )

        outputLines +=
            InfoLine(
                buffer,
                LineKind.ACCENT
            )
    }

    val bitPerfect =
        output(
            "Bit-perfect"
        )

    if (
        bitPerfect.isNotBlank()
    ) {
        outputLines +=
            InfoLine(
                "Bit-perfect",
                LineKind.HEADING
            )

        outputLines +=
            InfoLine(
                bitPerfect
            )
    }

    val device =
        output(
            "Output device"
        )

    val deviceLines =
        mutableListOf<InfoLine>()

    deviceLines +=
        InfoLine(
            device.ifBlank {
                "Unknown"
            }
        )

    if (
        resampled
    ) {
        deviceLines +=
            InfoLine(
                "$sourceRateText \u2192 $mixerRateText",
                LineKind.WARN
            )
    } else if (
        mixerRateText.isNotBlank()
    ) {
        deviceLines +=
            InfoLine(
                mixerRateText,
                LineKind.ACCENT
            )
    }

    val deviceMax =
        output(
            "Device max rate"
        )

    if (
        deviceMax.isNotBlank()
    ) {
        deviceLines +=
            InfoLine(
                "Supports up to $deviceMax",
                LineKind.ACCENT
            )
    }

    val bluetoothCodec =
        output(
            "Bluetooth codec"
        )

    if (
        bluetoothCodec.isNotBlank()
    ) {
        deviceLines +=
            InfoLine(
                "Bluetooth codec: $bluetoothCodec"
            )
    }

    val deviceIcon =
        when {
            device.contains(
                "Bluetooth",
                ignoreCase = true
            ) -> Icons.Default.Bluetooth

            device.contains(
                "USB",
                ignoreCase = true
            ) -> Icons.Default.Usb

            device.contains(
                "speaker",
                ignoreCase = true
            ) -> Icons.Default.Speaker

            else -> Icons.Default.Headphones
        }

    return listOf(
        AudioInfoStage(
            title = "Library",
            icon = StageIcon(
                vector = Icons.Default.LibraryMusic
            ),
            lines = libraryLines
        ),
        AudioInfoStage(
            title = "Track",
            icon = StageIcon(
                badge = codecBadge
            ),
            lines = trackLines
        ),
        AudioInfoStage(
            title = "Decoder",
            icon = StageIcon(
                vector = Icons.Default.Memory
            ),
            lines = decoderLines
        ),
        AudioInfoStage(
            title = "Resampler",
            icon = StageIcon(),
            lines = resamplerLines
        ),
        AudioInfoStage(
            title = "DSP",
            icon = StageIcon(
                vector = Icons.Default.GraphicEq
            ),
            lines = dspLines
        ),
        AudioInfoStage(
            title = "Output",
            icon = StageIcon(
                badge = "OUT"
            ),
            lines = outputLines
        ),
        AudioInfoStage(
            title = "Output Device",
            icon = StageIcon(
                vector = deviceIcon
            ),
            lines = deviceLines
        )
    )
}