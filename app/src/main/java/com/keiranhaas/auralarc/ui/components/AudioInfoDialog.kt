package com.keiranhaas.auralarc.ui.components

import android.content.Context
import android.media.AudioManager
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.keiranhaas.auralarc.data.MusicTrack
import com.keiranhaas.auralarc.player.AudioSignalPath
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import com.keiranhaas.auralarc.utils.audioDetailRows
import com.keiranhaas.auralarc.utils.audioQualitySummary
import com.keiranhaas.auralarc.utils.formatSampleRate

private val StatusGood = Color(0xFF4CAF50)
private val StatusWarn = Color(0xFFFFB300)

private enum class StageStatus {
    GOOD,
    INFO,
    WARN
}

private class AudioInfoStage(
    val title: String,
    val headline: String,
    val status: StageStatus,
    val rows: List<Pair<String, String>>,
    val note: String = ""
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

    val qualityTag =
        when {
            track.lossless == true &&
                    track.isHighResolution -> "Hi-Res Lossless"

            track.lossless == true -> "Lossless"
            track.lossless == false -> "Lossy"
            else -> ""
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
                    0.92f
                )
                .widthIn(
                    max = 460.dp
                )
                .heightIn(
                    max = 640.dp
                ),
            shape = AuralArcStyle.LargeShape,
            color = AuralArcStyle.Surface
        ) {
            Column(
                modifier = Modifier.padding(
                    20.dp
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.SpaceBetween,
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {
                    Text(
                        text = "Audio Info",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuralArcStyle.TextPrimary
                    )

                    if (
                        qualityTag.isNotEmpty()
                    ) {
                        Text(
                            text = qualityTag,
                            style = MaterialTheme.typography.labelMedium,
                            color = AuralArcStyle.TextPrimary,
                            modifier = Modifier
                                .clip(
                                    AuralArcStyle.ExtraSmallShape
                                )
                                .background(
                                    AuralArcStyle.SurfaceBright
                                )
                                .padding(
                                    horizontal = 10.dp,
                                    vertical = 4.dp
                                )
                        )
                    }
                }

                Spacer(
                    modifier = Modifier.height(
                        16.dp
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

                Spacer(
                    modifier = Modifier.height(
                        8.dp
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss
                    ) {
                        Text(
                            text = "Close",
                            color = AuralArcStyle.PurpleBright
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
    val color =
        when (
            stage.status
        ) {
            StageStatus.GOOD -> StatusGood
            StageStatus.WARN -> StatusWarn
            StageStatus.INFO -> AuralArcStyle.PurpleBright
        }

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
                    22.dp
                )
                .fillMaxHeight(),
            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(
                        top = 3.dp
                    )
                    .size(
                        12.dp
                    )
                    .clip(
                        CircleShape
                    )
                    .background(
                        color
                    )
            )

            if (
                !last
            ) {
                Box(
                    modifier = Modifier
                        .padding(
                            top = 4.dp
                        )
                        .width(
                            2.dp
                        )
                        .weight(
                            1f
                        )
                        .background(
                            AuralArcStyle.Divider
                        )
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(
                    1f
                )
                .padding(
                    start = 10.dp,
                    bottom = if (
                        last
                    ) {
                        0.dp
                    } else {
                        20.dp
                    }
                )
        ) {
            Text(
                text = stage.title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = AuralArcStyle.TextMuted
            )

            Text(
                text = stage.headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color
            )

            stage.rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = 5.dp
                        )
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = AuralArcStyle.TextMuted,
                        modifier = Modifier.width(
                            112.dp
                        )
                    )

                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = AuralArcStyle.TextPrimary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(
                            1f
                        )
                    )
                }
            }

            if (
                stage.note.isNotBlank()
            ) {
                Text(
                    text = stage.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = AuralArcStyle.TextMuted,
                    modifier = Modifier.padding(
                        top = 8.dp
                    )
                )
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

    val sourceRows =
        listOf(
            "Codec" to "Codec",
            "Container" to "Container",
            "Bit Depth" to "Bit depth",
            "Sample Rate" to "Sample rate",
            "Bitrate" to "Bitrate",
            "Channels" to "Channels",
            "Lossless / Lossy" to "Type"
        ).mapNotNull { (key, label) ->
            val value =
                detail[key]

            if (
                value.isNullOrBlank() ||
                value == "Unavailable"
            ) {
                null
            } else {
                label to value
            }
        }

    val source =
        AudioInfoStage(
            title = "Source",
            headline = audioQualitySummary(
                track
            ),
            status =
                if (
                    track.lossless == true
                ) {
                    StageStatus.GOOD
                } else {
                    StageStatus.INFO
                },
            rows = sourceRows
        )

    val pcmRow =
        AudioSignalPath.sourceRows(
            context
        ).firstOrNull {
            it.first == "Encoding"
        }

    val decoder =
        AudioInfoStage(
            title = "Decoder",
            headline = "Decoded to PCM",
            status = StageStatus.INFO,
            rows = buildList {
                add(
                    "Decoder" to "Android MediaCodec (Media3)"
                )

                if (
                    pcmRow != null
                ) {
                    add(
                        "PCM format" to pcmRow.second
                    )
                }
            }
        )

    val processingRows =
        AudioSignalPath.processingRows(
            context
        )

    val activeProcessing =
        processingRows.filter { (_, value) ->
            value != "Off" &&
                    value != "None" &&
                    !value.startsWith(
                        "Enabled, idle"
                    )
        }

    val processing =
        AudioInfoStage(
            title = "Processing",
            headline =
                if (
                    activeProcessing.isEmpty()
                ) {
                    "None, signal passes unchanged"
                } else {
                    "Active: " + activeProcessing.joinToString(
                        ", "
                    ) { it.first }
                },
            status =
                if (
                    activeProcessing.isEmpty()
                ) {
                    StageStatus.GOOD
                } else {
                    StageStatus.INFO
                },
            rows = processingRows
        )

    val outputRows =
        AudioSignalPath.outputRows(
            context
        )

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

    val deviceName =
        outputRows.firstOrNull {
            it.first == "Output device"
        }?.second.orEmpty()

    val resampled =
        sourceRate > 0 &&
                mixerRate != null &&
                sourceRate != mixerRate

    val outputHeadline =
        when {
            resampled ->
                "Resampled by Android: " +
                        "${formatSampleRate(sourceRate)} to " +
                        formatSampleRate(mixerRate!!)

            mixerRate != null && sourceRate == mixerRate ->
                "Matches the Android mixer rate"

            deviceName.isNotBlank() ->
                deviceName

            else ->
                "Output"
        }

    val output =
        AudioInfoStage(
            title = "Output",
            headline = outputHeadline,
            status =
                if (
                    resampled
                ) {
                    StageStatus.WARN
                } else {
                    StageStatus.GOOD
                },
            rows = outputRows.filter {
                it.first != "Bit-perfect"
            },
            note = outputRows.firstOrNull {
                it.first == "Bit-perfect"
            }?.second.orEmpty()
        )

    return listOf(
        source,
        decoder,
        processing,
        output
    )
}