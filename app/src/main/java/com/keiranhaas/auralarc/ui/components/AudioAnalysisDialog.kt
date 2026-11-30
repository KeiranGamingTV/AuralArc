package com.keiranhaas.auralarc.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.keiranhaas.auralarc.analysis.AudioAnalysisResult
import com.keiranhaas.auralarc.analysis.AudioAnalysisRunner
import com.keiranhaas.auralarc.data.MusicTrack
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import com.keiranhaas.auralarc.utils.audioDetailRows
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private class Cell(
    val label: String,
    val value: String,
    val info: String? = null,
    val sub: String? = null
)

private val InfoTexts = mapOf(
    "Nyquist" to "The highest frequency this sample rate can represent: half the sample rate.",
    "Spectral Cutoff" to "Where the audio content stops. Lossy encoders remove everything above a fixed frequency, so a low cutoff in a lossless file can mean it was made from a lossy source.",
    "Stereo" to "Correlation compares left and right. +1 is identical (mono), 0 is unrelated, and negative values mean the channels partly cancel when summed to mono.",
    "Side/Mid" to "The level of the stereo difference (side) signal compared with the shared (mid) signal. Higher means a wider stereo image.",
    "Bass" to "Share of the total spectral energy between 20 and 250 Hz, in dB relative to the whole spectrum.",
    "Mid" to "Share of the total spectral energy between 250 Hz and 4 kHz, in dB relative to the whole spectrum.",
    "Treble" to "Share of the total spectral energy between 4 and 20 kHz, in dB relative to the whole spectrum.",
    "Subsonic" to "Share of the total spectral energy below 20 Hz. High values can waste amplifier headroom.",
    "Peak" to "The loudest single sample in the file, in dB relative to digital full scale (dBFS), and when it happens.",
    "True Peak" to "The estimated peak of the reconstructed analog waveform (4x oversampled). It can exceed 0 dBFS even when no sample does, and may clip on a DAC.",
    "DC Offset" to "The average sample value, as a percentage of full scale. It should be very close to zero.",
    "RMS" to "The average power of the whole track in dBFS.",
    "Dynamic Range" to "A DR-meter style rating: the gap between the track's peaks and its loudest passages. Higher means more dynamic, lower means more compressed.",
    "Per Channel" to "Peak, RMS, crest factor (peak minus RMS) and dynamic range for each channel on its own.",
    "Loudness" to "Integrated loudness over the whole track, measured with the ITU-R BS.1770 / EBU R128 method.",
    "Range" to "Loudness range (LRA): how much the loudness varies through the track, in loudness units.",
    "PLR" to "Peak to loudness ratio: true peak minus integrated loudness. A small value usually means a heavily limited master.",
    "Max Momentary" to "The loudest 400 ms stretch, and when it happens.",
    "Max Short-Term" to "The loudest 3 second stretch, and when it happens.",
    "Headroom" to "How far the true peak sits from a -1 dBTP ceiling. Negative means the track is already above it.",
    "Clipping" to "Runs of three or more consecutive samples stuck at full scale, which usually means the waveform was flattened."
)

@Composable
fun AudioAnalysisDialog(
    track: MusicTrack,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    val isNavidrome =
        track.sourceType.contains(
            "Navidrome",
            ignoreCase = true
        ) || track.uri.startsWith(
            "http",
            ignoreCase = true
        )

    val state by produceState(
        initialValue = Pair<Boolean, AudioAnalysisResult?>(
            false,
            null
        ),
        track.uri,
        track.dateModifiedMillis
    ) {
        value = if (isNavidrome) {
            true to null
        } else {
            true to withContext(Dispatchers.IO) {
                AudioAnalysisRunner.analyze(
                    context.applicationContext,
                    track
                )
            }
        }
    }

    var infoKey by remember {
        mutableStateOf<String?>(
            null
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
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
                .heightIn(max = 760.dp),
            shape = AuralArcStyle.LargeShape,
            color = AuralArcStyle.Surface
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 22.dp,
                    end = 22.dp,
                    top = 22.dp,
                    bottom = 8.dp
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = AuralArcStyle.PurpleBright,
                        modifier = Modifier.size(30.dp)
                    )

                    Spacer(Modifier.width(14.dp))

                    Text(
                        text = "Audio Analysis",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = AuralArcStyle.TextPrimary
                    )
                }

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
                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = track.sourcePath.ifBlank {
                            track.title
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = AuralArcStyle.TextPrimary
                    )

                    Spacer(Modifier.height(14.dp))

                    HorizontalDivider(
                        color = AuralArcStyle.TextMuted.copy(
                            alpha = 0.35f
                        )
                    )

                    val result = state.second

                    if (result == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!state.first) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(
                                        color = AuralArcStyle.PurpleBright
                                    )

                                    Spacer(Modifier.height(14.dp))

                                    Text(
                                        text = "Analyzing audio...",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = AuralArcStyle.TextSecondary
                                    )
                                }
                            } else {
                                Text(
                                    text = if (isNavidrome) {
                                        "Audio analysis only runs on local files. This track streams from Navidrome."
                                    } else {
                                        "This file could not be analyzed."
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = AuralArcStyle.TextSecondary
                                )
                            }
                        }
                    } else {
                        AnalysisBody(
                            track = track,
                            result = result,
                            onInfo = {
                                infoKey = it
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss
                    ) {
                        Text(
                            text = "Close",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AuralArcStyle.TextPrimary
                        )
                    }
                }
            }
        }
    }

    infoKey?.let { key ->
        AlertDialog(
            onDismissRequest = {
                infoKey = null
            },
            title = {
                Text(key)
            },
            text = {
                Text(
                    InfoTexts[key].orEmpty()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        infoKey = null
                    }
                ) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun AnalysisBody(
    track: MusicTrack,
    result: AudioAnalysisResult,
    onInfo: (String) -> Unit
) {
    val detail = remember(track.uri) {
        audioDetailRows(track).toMap()
    }

    val codec = detail["Codec"].orEmpty().takeIf {
        it.isNotBlank() && it != "Unavailable"
    } ?: track.audioCodec

    val lossless = when (track.lossless) {
        true -> "Lossless"
        false -> "Lossy"
        null -> ""
    }

    Spacer(Modifier.height(14.dp))

    CellRow(
        listOf(
            Cell(
                "Codec",
                listOf(codec, lossless).filter {
                    it.isNotBlank()
                }.joinToString(", ").ifBlank {
                    "Unknown"
                }
            )
        ),
        1,
        onInfo
    )

    val actualKbps = if (
        track.duration > 0L &&
        track.fileSizeBytes > 0L
    ) {
        (track.fileSizeBytes * 8.0 / (track.duration / 1000.0) / 1000.0).toInt()
    } else {
        0
    }

    val kbps = if (actualKbps > 0) actualKbps else track.bitrate / 1000

    val cutoff = result.int("cutoffHz")

    CellRow(
        listOf(
            Cell("Sample Rate", khz(result.sampleRate)),
            Cell("Nyquist", khz(result.int("nyquist") ?: 0), "Nyquist"),
            Cell(
                "Spectral Cutoff",
                if (cutoff != null) "~" + khz(cutoff) else "Full band",
                "Spectral Cutoff"
            )
        ),
        3,
        onInfo
    )

    CellRow(
        listOf(
            Cell(
                "Bit Depth",
                if (track.bitDepth > 0) "${track.bitDepth} bit" else "Unknown"
            ),
            Cell("Decoded Format", result.text("format").orEmpty()),
            Cell(
                "Bitrate",
                if (kbps > 0) "$kbps kbps" else "Unknown"
            )
        ),
        3,
        onInfo
    )

    val correlation = result.num("correlation")

    CellRow(
        listOf(
            Cell("Channels", channelName(result.channels)),
            if (correlation != null) {
                Cell(
                    "Stereo",
                    "Correlation " + fmt(correlation, 2),
                    "Stereo"
                )
            } else {
                null
            }
        ),
        3,
        onInfo
    )

    val balance = result.num("balanceDb")
    val sideMid = result.num("sideMidDb")

    if (balance != null || sideMid != null) {
        CellRow(
            listOf(
                if (balance != null) {
                    Cell(
                        "Balance",
                        (if (balance >= 0) "L +" else "R +") +
                                fmt(kotlin.math.abs(balance), 2) + " dB"
                    )
                } else {
                    null
                },
                if (sideMid != null) {
                    Cell(
                        "Side/Mid",
                        fmt(sideMid, 1) + " dB",
                        "Side/Mid"
                    )
                } else {
                    null
                }
            ),
            3,
            onInfo
        )
    }

    CellRow(
        listOf(
            Cell("Duration", clock(result.frames.toDouble() / result.sampleRate)),
            Cell(
                "Size",
                if (track.fileSizeBytes > 0L) {
                    fmt(track.fileSizeBytes / 1048576.0, 2) + " MB"
                } else {
                    "Unknown"
                }
            ),
            Cell("Samples", String.format(Locale.US, "%,d", result.frames))
        ),
        3,
        onInfo
    )

    Divider()

    val gapCount = result.int("gapCount") ?: 0

    CellRow(
        listOf(
            Cell("Leading Silence", fmt(result.num("leading") ?: 0.0, 2) + " s"),
            Cell("Trailing Silence", fmt(result.num("trailing") ?: 0.0, 2) + " s")
        ),
        2,
        onInfo
    )

    CellRow(
        listOf(
            Cell(
                "Internal Gaps",
                if (gapCount == 0) {
                    "None"
                } else {
                    "$gapCount, ${fmt(result.num("gapSeconds") ?: 0.0, 1)} s total"
                }
            )
        ),
        1,
        onInfo
    )

    Divider()

    CellRow(
        listOf(
            result.num("bassDb")?.let { Cell("Bass", fmt(it, 1) + " dB", "Bass") },
            result.num("midDb")?.let { Cell("Mid", fmt(it, 1) + " dB", "Mid") },
            result.num("trebleDb")?.let { Cell("Treble", fmt(it, 1) + " dB", "Treble") }
        ),
        3,
        onInfo
    )

    CellRow(
        listOf(
            result.num("subsonicDb")?.let { Cell("Subsonic", fmt(it, 1) + " dB", "Subsonic") }
        ),
        3,
        onInfo
    )

    Divider()

    val peakDb = result.num("peakDb") ?: -120.0
    val truePeakDb = result.num("truePeakDb") ?: peakDb
    val lufs = result.num("lufs")

    CellRow(
        listOf(
            Cell(
                "Peak",
                fmt(peakDb, 2) + " dBFS",
                "Peak",
                "at " + clock(result.num("peakTime") ?: 0.0, 1)
            ),
            Cell(
                "True Peak",
                fmt(truePeakDb, 2) + " dBTP",
                "True Peak",
                "at " + clock(result.num("truePeakTime") ?: 0.0, 1)
            ),
            Cell(
                "DC Offset",
                fmt(result.num("dcPercent") ?: 0.0, 4) + "%",
                "DC Offset"
            )
        ),
        3,
        onInfo
    )

    CellRow(
        listOf(
            Cell(
                "RMS",
                fmt(result.num("rmsDb") ?: -120.0, 1) + " dBFS",
                "RMS"
            ),
            result.int("dr")?.let {
                Cell("Dynamic Range", "DR$it", "Dynamic Range")
            }
        ),
        2,
        onInfo
    )

    if (result.channelStats.isNotEmpty()) {
        val names = channelNames(result.channels)

        CellRow(
            listOf(
                Cell(
                    "Per Channel",
                    result.channelStats.mapIndexed { index, stat ->
                        names[index] + ": peak " + fmt(stat.peakDb, 1) +
                                ", RMS " + fmt(stat.rmsDb, 1) + " dBFS\n" +
                                "crest " + fmt(stat.crestDb, 1) + " dB" +
                                (stat.dynamicRange?.let { ", DR $it" } ?: "")
                    }.joinToString("\n"),
                    "Per Channel"
                )
            ),
            1,
            onInfo
        )
    }

    if (lufs != null) {
        CellRow(
            listOf(
                Cell("Loudness", fmt(lufs, 1) + " LUFS", "Loudness"),
                result.num("lra")?.let {
                    Cell("Range", fmt(it, 1) + " LU", "Range")
                },
                Cell("PLR", fmt(truePeakDb - lufs, 1) + " dB", "PLR")
            ),
            3,
            onInfo
        )

        CellRow(
            listOf(
                result.num("momentaryMax")?.let {
                    Cell(
                        "Max Momentary",
                        fmt(it, 1) + " LUFS",
                        "Max Momentary",
                        "at " + clock(result.num("momentaryTime") ?: 0.0, 1)
                    )
                },
                result.num("shortTermMax")?.let {
                    Cell(
                        "Max Short-Term",
                        fmt(it, 1) + " LUFS",
                        "Max Short-Term",
                        "at " + clock(result.num("shortTermTime") ?: 0.0, 1)
                    )
                }
            ),
            2,
            onInfo
        )

        val suggested = -18.0 - lufs
        val tagGain = track.replayGainTrackGain?.toDouble()

        CellRow(
            listOf(
                Cell("Suggested Track Gain", fmt(suggested, 2) + " dB"),
                Cell(
                    "Tag Track Gain",
                    if (tagGain != null) fmt(tagGain, 2) + " dB" else "No tag"
                )
            ),
            2,
            onInfo
        )

        CellRow(
            listOf(
                Cell("Headroom", fmt(-1.0 - truePeakDb, 2) + " dB", "Headroom"),
                Cell(
                    "After Suggested Gain",
                    fmt(truePeakDb + suggested, 2) + " dBTP"
                ),
                Cell(
                    "After Tag Gain",
                    if (tagGain != null) {
                        fmt(truePeakDb + tagGain, 2) + " dBTP"
                    } else {
                        "No tag"
                    }
                )
            ),
            3,
            onInfo
        )
    }

    val clipRuns = result.int("clipRuns") ?: 0

    CellRow(
        listOf(
            Cell(
                "Clipping",
                if (clipRuns == 0) {
                    "None"
                } else {
                    "$clipRuns spots, ${result.long("clipSamples") ?: 0L} samples"
                },
                "Clipping"
            )
        ),
        1,
        onInfo
    )

    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Divider() {
    Spacer(Modifier.height(6.dp))

    HorizontalDivider(
        color = AuralArcStyle.TextMuted.copy(
            alpha = 0.35f
        )
    )

    Spacer(Modifier.height(8.dp))
}

@Composable
private fun CellRow(
    cells: List<Cell?>,
    columns: Int,
    onInfo: (String) -> Unit
) {
    if (cells.all { it == null }) {
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        for (i in 0 until columns) {
            val cell = cells.getOrNull(i)

            Box(
                modifier = Modifier.weight(1f)
            ) {
                if (cell != null) {
                    CellView(
                        cell,
                        onInfo
                    )
                }
            }
        }
    }
}

@Composable
private fun CellView(
    cell: Cell,
    onInfo: (String) -> Unit
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = if (cell.info != null) {
                Modifier.clickable {
                    onInfo(cell.info)
                }
            } else {
                Modifier
            }
        ) {
            Text(
                text = cell.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = AuralArcStyle.PurpleBright
            )

            if (cell.info != null) {
                Spacer(Modifier.width(5.dp))

                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "About ${cell.label}",
                    tint = AuralArcStyle.PurpleBright,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(Modifier.height(3.dp))

        Text(
            text = cell.value,
            style = MaterialTheme.typography.titleMedium,
            color = AuralArcStyle.TextPrimary
        )

        if (cell.sub != null) {
            Text(
                text = cell.sub,
                style = MaterialTheme.typography.titleMedium,
                color = AuralArcStyle.TextPrimary
            )
        }
    }
}

private fun fmt(value: Double, decimals: Int): String {
    return String.format(Locale.US, "%.${decimals}f", value)
}

private fun khz(hz: Int): String {
    return fmt(hz / 1000.0, 1) + " kHz"
}

private fun clock(seconds: Double, decimals: Int = 0): String {
    val minutes = (seconds / 60.0).toInt()
    val rest = seconds - minutes * 60.0

    return if (decimals == 0) {
        String.format(Locale.US, "%d:%02d", minutes, rest.toInt())
    } else {
        String.format(Locale.US, "%d:%04.1f", minutes, rest)
    }
}

private fun channelName(count: Int): String {
    return when (count) {
        1 -> "Mono"
        2 -> "Stereo"
        6 -> "5.1"
        8 -> "7.1"
        else -> "$count channels"
    }
}

private fun channelNames(count: Int): List<String> {
    return when (count) {
        1 -> listOf("Mono")
        2 -> listOf("L", "R")
        6 -> listOf("L", "R", "C", "LFE", "Ls", "Rs")
        else -> List(count) { "Ch ${it + 1}" }
    }
}